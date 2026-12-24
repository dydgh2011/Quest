package io.github.dydgh2011.quest.domain

/** Before/after pair so the UI can tell whether to play the level-up animation. */
data class GameUpdate(val before: CharacterState, val after: CharacterState) {
    val levelBefore: Int get() = before.level
    val levelAfter: Int get() = after.level
    val leveledUp: Boolean get() = levelAfter > levelBefore
}

data class BonusSettlement(val update: GameUpdate, val bonusGranted: Boolean)

/**
 * The rules for XP and stats. It only hears "a quest of this stat/difficulty was checked or
 * un-checked" — where the quest came from (QuestSource) or how it was judged
 * (CompletionVerifier) is not its concern.
 */
object GameEngine {
    fun complete(state: CharacterState, stat: Stat, difficulty: Difficulty): GameUpdate =
        applyReward(state, stat, GameConfig.rewardFor(difficulty), sign = +1)

    fun uncomplete(state: CharacterState, stat: Stat, difficulty: Difficulty): GameUpdate =
        applyReward(state, stat, GameConfig.rewardFor(difficulty), sign = -1)

    /**
     * Makes the all-clear bonus match today's progress: grants it when the day just became
     * all-clear, takes it back when it stopped being so (un-check, or a new quest added today).
     * Call after every change to today's quests; calling it again with the same inputs does nothing.
     *
     * @param bonusGranted whether today's bonus is currently paid out (stored per day by the caller).
     */
    fun settleAllClearBonus(
        state: CharacterState,
        bonusGranted: Boolean,
        progress: DayProgress,
    ): BonusSettlement {
        val shouldBeGranted = progress.isAllClear
        val delta = when {
            shouldBeGranted && !bonusGranted -> GameConfig.ALL_CLEAR_BONUS_XP
            !shouldBeGranted && bonusGranted -> -GameConfig.ALL_CLEAR_BONUS_XP
            else -> 0
        }
        return BonusSettlement(GameUpdate(state, addXp(state, delta)), shouldBeGranted)
    }

    private fun applyReward(state: CharacterState, stat: Stat, reward: Reward, sign: Int): GameUpdate {
        val newStat = (state.stat(stat) + sign * reward.statPoints).coerceAtLeast(0)
        val after = addXp(state, sign * reward.xp).copy(stats = state.stats + (stat to newStat))
        return GameUpdate(state, after)
    }

    private fun addXp(state: CharacterState, delta: Int): CharacterState =
        state.copy(totalXp = (state.totalXp + delta).coerceAtLeast(0))
}
