package io.github.dydgh2011.quest.domain

import java.time.LocalDate
import java.time.LocalDateTime

/** One row of today's list. */
data class TodayItem(val quest: Quest, val done: Boolean) {
    /** The automatic planning quest: it cannot be checked by hand. */
    val isAuto: Boolean get() = quest.id == PlanningQuest.ID
}

data class TodayView(
    val date: LocalDate,
    val items: List<TodayItem>,
    val character: CharacterState,
) {
    val progress: DayProgress get() = DayProgress(items.count { it.done }, items.size)
}

sealed interface ToggleOutcome {
    data class Changed(val update: GameUpdate) : ToggleOutcome
    data object NotFound : ToggleOutcome
    /** The quest is not on today's list (e.g. a weekday it doesn't repeat on). */
    data object NotToday : ToggleOutcome
    /** The planning quest completes by itself. */
    data object AutoQuest : ToggleOutcome
    data class Rejected(val reason: String) : ToggleOutcome
}

/**
 * The use cases of the game: check/un-check, quest edits and day closing, on top of a [GameStore].
 *
 * Every public call first runs [sync], which closes any finished days that were missed
 * (phone off, WorkManager late) and brings today's derived state up to date — so callers never
 * see a stale day, whichever of app, widget or background job touches the data first.
 */
class QuestGame(
    private val store: GameStore,
    private val now: () -> LocalDateTime = LocalDateTime::now,
    private val verifier: CompletionVerifier = ManualCheckVerifier,
    private val closer: DayCloser = DayCloser(),
    sourceFactory: (GameStore) -> QuestSource = { s -> UserQuestSource { s.quests() } },
) {
    private val source: QuestSource = sourceFactory(store)

    fun today(): LocalDate = GameDay.dateOf(now())

    /** Close missed days and refresh today. Safe to call any number of times. */
    suspend fun sync(): Unit = store.transaction { syncLocked(today()) }

    suspend fun todayView(): TodayView = store.transaction {
        val today = today()
        syncLocked(today)
        val done = store.completions(today).map { it.questId }.toSet()
        val items = todaysQuests(today).map { TodayItem(it, it.id in done) }
        TodayView(today, items, store.character())
    }

    suspend fun toggle(questId: Long): ToggleOutcome = store.transaction {
        val today = today()
        syncLocked(today)
        if (questId == PlanningQuest.ID) return@transaction ToggleOutcome.AutoQuest
        val quest = store.quest(questId) ?: return@transaction ToggleOutcome.NotFound
        if (!quest.isScheduledOn(today)) return@transaction ToggleOutcome.NotToday

        val before = store.character()
        val existing = store.completions(today).find { it.questId == questId }
        if (existing != null) {
            store.saveCharacter(GameEngine.uncomplete(before, existing.stat, existing.difficulty).after)
            store.removeCompletion(today, questId)
            setOneTimeDoneOn(quest, null)
        } else {
            val verdict = verifier.verify(quest, today)
            if (verdict is Verification.Rejected) return@transaction ToggleOutcome.Rejected(verdict.reason)
            store.saveCharacter(GameEngine.complete(before, quest.stat, quest.difficulty).after)
            store.addCompletion(Completion(today, questId, quest.stat, quest.difficulty))
            setOneTimeDoneOn(quest, today)
        }
        reconcileToday(today)
        ToggleOutcome.Changed(GameUpdate(before, store.character()))
    }

    /**
     * Adds a quest. A new daily quest only counts from today on; a one-time TODO
     * without an explicit date (date before today) is moved to today.
     */
    suspend fun addQuest(quest: Quest): Long = store.transaction {
        val today = today()
        syncLocked(today)
        val schedule = when (val s = quest.schedule) {
            is QuestSchedule.Repeating -> s.copy(startDate = today)
            is QuestSchedule.OneTime -> QuestSchedule.OneTime(maxOf(s.date, today), doneOn = null)
        }
        val id = store.insertQuest(quest.copy(id = 0, schedule = schedule))
        reconcileToday(today)
        id
    }

    /** Edits name/stat/difficulty/schedule. Today's completion (if any) keeps its original reward. */
    suspend fun updateQuest(quest: Quest): Unit = store.transaction {
        val today = today()
        syncLocked(today)
        val old = store.quest(quest.id) ?: return@transaction
        val schedule = when (val s = quest.schedule) {
            is QuestSchedule.Repeating ->
                s.copy(startDate = (old.schedule as? QuestSchedule.Repeating)?.startDate ?: today)
            is QuestSchedule.OneTime -> {
                // Moving a done TODO past its done day re-opens it.
                val doneOn = (old.schedule as? QuestSchedule.OneTime)?.doneOn
                    // A daily quest checked today and turned into a TODO counts as done today.
                    ?: today.takeIf { store.completions(today).any { c -> c.questId == quest.id } }
                s.copy(doneOn = doneOn?.takeIf { !it.isBefore(s.date) })
            }
        }
        store.updateQuest(quest.copy(schedule = schedule))
        reconcileToday(today)
    }

    /** Deletes a quest. If it was checked today, that XP is taken back; earlier days keep theirs. */
    suspend fun deleteQuest(id: Long): Unit = store.transaction {
        val today = today()
        syncLocked(today)
        store.deleteQuest(id)
        reconcileToday(today)
    }

    // ---- internals (always called inside a transaction) ----

    private suspend fun syncLocked(today: LocalDate) {
        closePendingDays(today)
        reconcileToday(today)
    }

    private suspend fun todaysQuests(today: LocalDate): List<Quest> {
        val quests = source.questsFor(today)
        return if (store.dayState(today).planningQuestAdded) quests + PlanningQuest.questFor(today) else quests
    }

    private suspend fun closePendingDays(today: LocalDate) {
        val last = store.lastClosedDate()
        if (last == null) {
            // First launch: nothing before today can be judged.
            store.setLastClosedDate(today.minusDays(1))
            return
        }
        val dates = GameDay.datesToClose(last, today)
        if (dates.isEmpty()) return

        var character = store.character()
        for (date in dates) {
            val dayState = store.dayState(date)
            val ids = source.questsFor(date).map { it.id }.toMutableSet()
            if (dayState.planningQuestAdded) ids += PlanningQuest.ID
            val completed = store.completions(date).count { it.questId in ids }
            val summary = DaySummary(date, DayProgress(completed, ids.size))
            character = closer.close(character, listOf(summary))
            store.saveDayState(dayState.copy(summary = summary))
        }
        store.saveCharacter(character)
        store.setLastClosedDate(today.minusDays(1))
    }

    /**
     * Makes today's stored state agree with the rules after any change:
     * drops completions of quests no longer on today's list (refunding them),
     * adds/auto-completes the planning quest, and settles the all-clear bonus.
     */
    private suspend fun reconcileToday(today: LocalDate) {
        val originalCharacter = store.character()
        val originalDayState = store.dayState(today)
        var character = originalCharacter
        var dayState = originalDayState
        val scheduled = source.questsFor(today)
        val tomorrowCount = source.questsFor(today.plusDays(1)).size

        val planningOn = PlanningQuest.belongsToToday(dayState.planningQuestAdded, tomorrowCount)
        dayState = dayState.copy(planningQuestAdded = planningOn)

        val validIds = scheduled.map { it.id }.toMutableSet()
        if (planningOn) validIds += PlanningQuest.ID

        val completions = store.completions(today).toMutableList()
        completions.filter { it.questId !in validIds }.forEach { c ->
            character = GameEngine.uncomplete(character, c.stat, c.difficulty).after
            store.removeCompletion(today, c.questId)
            completions.remove(c)
        }

        if (planningOn) {
            val shouldBeDone = PlanningQuest.isDone(tomorrowCount)
            val existing = completions.find { it.questId == PlanningQuest.ID }
            if (shouldBeDone && existing == null) {
                val c = Completion(today, PlanningQuest.ID, GameConfig.PLANNING_QUEST_STAT, GameConfig.PLANNING_QUEST_DIFFICULTY)
                character = GameEngine.complete(character, c.stat, c.difficulty).after
                store.addCompletion(c)
                completions += c
            } else if (!shouldBeDone && existing != null) {
                character = GameEngine.uncomplete(character, existing.stat, existing.difficulty).after
                store.removeCompletion(today, PlanningQuest.ID)
                completions.remove(existing)
            }
        }

        val progress = DayProgress(completions.size, validIds.size)
        val settled = GameEngine.settleAllClearBonus(character, dayState.bonusGranted, progress)
        character = settled.update.after
        dayState = dayState.copy(bonusGranted = settled.bonusGranted)
        // Write only on change: reads also run sync, and a no-op write would wake every
        // observer again (Room re-emits on any write), looping forever.
        if (character != originalCharacter) store.saveCharacter(character)
        if (dayState != originalDayState) store.saveDayState(dayState)
    }

    private suspend fun setOneTimeDoneOn(quest: Quest, doneOn: LocalDate?) {
        val s = quest.schedule
        if (s is QuestSchedule.OneTime) store.updateQuest(quest.copy(schedule = s.copy(doneOn = doneOn)))
    }
}
