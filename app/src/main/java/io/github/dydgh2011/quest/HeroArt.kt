package io.github.dydgh2011.quest

import android.annotation.SuppressLint
import android.content.Context
import androidx.annotation.DrawableRes

/**
 * Hero sprites per equipment tier (res/drawable-nodpi/hero_tier_01 … 10, imported by
 * tools/sprites/import_hero.py). Shared by the app screens and the widget.
 *
 * Animation: extra frames are found by name — hero_tier_01_f2.png, hero_tier_01_f3.png, … —
 * so adding frames needs no code change. All frames of a tier must be the same size.
 * They are only played while [ANIMATE] is true; otherwise frame 1 is shown still.
 */
object HeroArt {
    /** Play idle frames when a tier has more than one. Off until real animation art exists. */
    const val ANIMATE = false

    /** Time each frame stays on screen. */
    const val FRAME_MS = 300

    private const val MAX_FRAMES = 12

    private val tiers = intArrayOf(
        R.drawable.hero_tier_01, R.drawable.hero_tier_02, R.drawable.hero_tier_03,
        R.drawable.hero_tier_04, R.drawable.hero_tier_05, R.drawable.hero_tier_06,
        R.drawable.hero_tier_07, R.drawable.hero_tier_08, R.drawable.hero_tier_09,
        R.drawable.hero_tier_10,
    )

    private val frameCache = mutableMapOf<Int, List<Int>>()

    @DrawableRes
    fun drawableFor(tier: Int): Int = tiers[(tier - 1).coerceIn(0, tiers.lastIndex)]

    /** Drawables to cycle through for [tier]: frame 1 plus any _f2, _f3, … that exist. */
    @SuppressLint("DiscouragedApi") // lookup by name is the point: frames are optional files
    fun framesFor(context: Context, tier: Int): List<Int> {
        val t = (tier - 1).coerceIn(0, tiers.lastIndex) + 1
        if (!ANIMATE) return listOf(drawableFor(t))
        return frameCache.getOrPut(t) {
            val res = context.resources
            val extra = (2..MAX_FRAMES)
                .map { res.getIdentifier("hero_tier_%02d_f%d".format(t, it), "drawable", context.packageName) }
                .takeWhile { it != 0 }
            listOf(drawableFor(t)) + extra
        }
    }
}
