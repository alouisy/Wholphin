package com.github.damontecres.wholphin.homeflix

import org.jellyfin.sdk.model.api.LyricLine
import org.jellyfin.sdk.model.extensions.ticks

private const val MS_PER_CHARACTER = 110L
private const val MIN_LINE_MS = 1_000L

/**
 * When each part of a lyric line is sung
 *
 * If the server has word timings, they are used. Otherwise, only the start of the line is known, so
 * the text is assumed to be sung at a constant speed until the next line, but no slower than
 * [MS_PER_CHARACTER] so that a line does not crawl through a long instrumental break.
 */
class KaraokeTiming private constructor(
    private val points: List<Point>,
) {
    private data class Point(
        val timeMs: Long,
        val character: Int,
    )

    /**
     * How many characters have been sung at the given position. The fraction is the progress within
     * the next character.
     */
    fun charactersSungAt(positionMs: Long): Float {
        val next = points.indexOfFirst { it.timeMs > positionMs }
        return when (next) {
            -1 -> {
                points.last().character.toFloat()
            }

            0 -> {
                0f
            }

            else -> {
                val from = points[next - 1]
                val to = points[next]
                val fraction = (positionMs - from.timeMs).toFloat() / (to.timeMs - from.timeMs)
                from.character + (to.character - from.character) * fraction
            }
        }
    }

    companion object {
        /**
         * @param nextStartMs when the following line starts, or null if this is the last one
         * @return null if the line is not synced
         */
        fun of(
            line: LyricLine,
            nextStartMs: Long?,
        ): KaraokeTiming? {
            val startMs = line.start?.ticks?.inWholeMilliseconds ?: return null
            val length = line.text.length
            val estimatedEndMs =
                startMs +
                    (length * MS_PER_CHARACTER)
                        .coerceAtLeast(MIN_LINE_MS)
                        .coerceAtMost(nextStartMs?.minus(startMs)?.coerceAtLeast(1L) ?: Long.MAX_VALUE)

            val cues = line.cues.orEmpty().sortedBy { it.start }
            if (cues.isEmpty()) {
                return KaraokeTiming(listOf(Point(startMs, 0), Point(estimatedEndMs, length)))
            }

            val points = mutableListOf<Point>()

            fun add(
                timeMs: Long,
                character: Int,
            ) {
                // Never go backwards, even if the timings from the server are inconsistent
                val previous = points.lastOrNull()
                points +=
                    Point(
                        timeMs.coerceAtLeast(previous?.timeMs ?: timeMs),
                        character.coerceIn(previous?.character ?: 0, length),
                    )
            }
            cues.forEachIndexed { index, cue ->
                val cueStartMs = cue.start.ticks.inWholeMilliseconds
                val cueEndMs =
                    cue.end?.ticks?.inWholeMilliseconds
                        ?: cues.getOrNull(index + 1)?.start?.ticks?.inWholeMilliseconds
                        ?: estimatedEndMs
                add(cueStartMs, cue.position)
                add(cueEndMs, cue.endPosition)
            }
            return KaraokeTiming(points)
        }
    }
}
