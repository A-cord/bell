package com.mocharealm.accompanist.lyrics.ui.profile

import com.mocharealm.accompanist.lyrics.ui.preparation.MeasuredLyricsLine

import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import com.mocharealm.accompanist.lyrics.core.model.karaoke.KaraokeSyllable
import com.mocharealm.accompanist.lyrics.ui.internal.text.*

object LatinProfile : DefaultLyricsProfile() {
    override fun prepare(
        line: MeasuredLyricsLine,
        group: List<KaraokeSyllable>,
        measurer: TextMeasurer,
        style: TextStyle,
    ): List<ProfileTextUnit> =
        bindSyllableAnimations(line, super.prepare(line, group, measurer, style))

    override fun effects(
        units: List<ProfileTextUnit>,
        accompaniment: Boolean,
    ): ProfileGroupEffects {
        val duration =
            (units.maxOfOrNull { it.end } ?: 0).toLong() - (units.minOfOrNull { it.start } ?: 0)
        val timingCount = units.sumOf { it.timing.size }
        val enabled =
            !accompaniment && timingCount > 1 && duration >= 1000 && duration / timingCount > 200
        return ProfileGroupEffects(
            scale = enabled,
            glow = enabled,
            // Keep the original shared glow layer while the sharp glyphs use safe animation
            // units. This preserves the intended halo without duplicating blurred glyph edges.
            glowAsGroup = true,
            staggerLift = !accompaniment,
        )
    }

    // Keep each Unicode grapheme independently animated. Touching ink is not a reason
    // to merge adjacent Latin letters into one animation unit ("aa", "as", "fl", etc.).
    // Grapheme boundaries still keep combining marks and surrogate pairs together.
    override fun protectUnits(units: List<ProfileTextUnit>): List<ProfileTextUnit> =
        protectShapedUnits(units, requireClearInk = false)

    override fun matches(syllable: KaraokeSyllable) =
        syllable.content.any {
            it in 'A'..'Z' ||
                it in 'a'..'z' ||
                it.code in 0x00C0..0x024F ||
                it.code in 0x1E00..0x1EFF
        }

    override fun prepareWithLayout(
        group: List<KaraokeSyllable>,
        measurer: TextMeasurer,
        style: TextStyle,
        initialLayout: TextLayoutResult?,
    ): List<ProfileTextUnit> {
        val content = group.joinToString("") { it.content }
        // Preserve the caller's exact typography and font-feature settings, including liga/clig.
        // Do not override fontFeatureSettings; each grapheme remains its own animation unit.
        val layout =
            initialLayout?.takeIf { it.layoutInput.text.text == content }
                ?: measurer.measure(content, style, softWrap = false)
        val result = mutableListOf<ProfileTextUnit>()
        var offset = 0
        for (syllable in group) {
            val animation = ProfileAnimationUnit(syllable.start, syllable.end)
            val boundaries = graphemeBoundaries(syllable.content)
            val starts = syllable.content.indices.filter { boundaries[it] }
            val ends = starts.mapIndexed { i, begin ->
                starts.getOrNull(i + 1) ?: syllable.content.length
            }
            val syllableUnits = ArrayList<ProfileTextUnit>(starts.size)
            for (i in starts.indices) {
                val localStart = starts[i]
                val localEnd = ends[i]
                var left = Float.POSITIVE_INFINITY
                var right = Float.NEGATIVE_INFINITY
                // Use the shaped character ink bounds, not cursor advances. Cursor advances
                // can bisect overhanging glyphs and create the rare detached/ghost fragments.
                for (character in localStart until localEnd) {
                    val bounds = layout.getBoundingBox(offset + character)
                    left = minOf(left, bounds.left)
                    right = maxOf(right, bounds.right)
                }
                if (!left.isFinite() || !right.isFinite() || right <= left) {
                    val a = layout.getHorizontalPosition(offset + localStart, true)
                    val b = layout.getHorizontalPosition(offset + localEnd, true)
                    left = minOf(a, b)
                    right = maxOf(a, b)
                }
                val start = syllable.start +
                    ((syllable.end.toLong() - syllable.start) * i / starts.size).toInt()
                val finish = syllable.start +
                    ((syllable.end.toLong() - syllable.start) * (i + 1) / starts.size).toInt()
                val range = TextRange(offset + localStart, offset + localEnd)
                syllableUnits.add(
                    ProfileTextUnit(
                        layout, left, right, start, finish,
                        if (i == 0) syllable.phonetic else null,
                        timing = listOf(ProfileTiming(start, finish, 0f, right - left, range)),
                        sourceStart = syllable.start,
                        animation = animation,
                        sourceRange = range,
                    )
                )
            }
            // A real OpenType ligature is one painted glyph. Its component characters have
            // identical shaped bounds, so keep only that glyph cluster together; ordinary
            // adjacent letters (including touching/overhanging pairs) stay independently timed.
            var i = 0
            while (i < syllableUnits.size) {
                val first = syllableUnits[i]
                var j = i + 1
                while (j < syllableUnits.size &&
                    kotlin.math.abs(syllableUnits[j].left - first.left) < 0.5f &&
                    kotlin.math.abs(syllableUnits[j].right - first.right) < 0.5f
                ) j++
                if (j == i + 1) {
                    result.add(first)
                } else {
                    val last = syllableUnits[j - 1]
                    result.add(first.copy(
                        left = minOf(first.left, last.left),
                        right = maxOf(first.right, last.right),
                        start = first.start,
                        end = last.end,
                        timing = syllableUnits.subList(i, j).flatMap { it.timing },
                        sourceRange = TextRange(first.sourceRange!!.min, last.sourceRange!!.max),
                    ))
                }
                i = j
            }
            offset += syllable.content.length
        }
        return result
    }
}
