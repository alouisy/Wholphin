package com.github.damontecres.wholphin.homeflix

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.github.damontecres.wholphin.ui.tryRequestFocus
import com.github.damontecres.wholphin.ui.util.rememberDelayedNestedScroll
import kotlinx.coroutines.delay
import org.jellyfin.sdk.model.api.LyricDto
import org.jellyfin.sdk.model.api.LyricLine
import org.jellyfin.sdk.model.extensions.ticks

private const val UNSUNG_ALPHA = .4f

/** Where the current line sits in the list, from the top */
private const val CURRENT_LINE_POSITION = .4f

/**
 * Lyrics that scroll with the music and fill in as they are sung
 *
 * Used in place of [com.github.damontecres.wholphin.ui.detail.music.LyricsContent], with the same
 * focus behavior: scrolling stops while a line has focus, and clicking on a line seeks to it.
 */
@Composable
fun KaraokeLyrics(
    player: Player,
    lyricsHaveFocus: Boolean,
    lyrics: LyricDto?,
    currentLyricPosition: Int?,
    onClick: (LyricLine) -> Unit,
    onFocusLyrics: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lines = lyrics?.lyrics.orEmpty()
    val offsetMs =
        lyrics
            ?.metadata
            ?.offset
            ?.ticks
            ?.inWholeMilliseconds ?: 0L
    val focusRequesters = remember(lyrics) { List(lines.size) { FocusRequester() } }
    val listState = rememberLazyListState(currentLyricPosition ?: 0)

    if (!lyricsHaveFocus) {
        LaunchedEffect(lyrics, currentLyricPosition) {
            if (currentLyricPosition != null && currentLyricPosition in lines.indices) {
                val viewport = listState.layoutInfo.viewportSize.height
                listState.animateScrollToItem(
                    index = currentLyricPosition,
                    scrollOffset = -(viewport * CURRENT_LINE_POSITION).toInt(),
                )
            }
        }
    }

    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier =
            modifier
                .nestedScroll(rememberDelayedNestedScroll(yDelay = .66f))
                .focusProperties {
                    onEnter = {
                        focusRequesters.getOrNull(currentLyricPosition ?: 0)?.tryRequestFocus()
                    }
                }.onFocusChanged { onFocusLyrics.invoke(it.hasFocus) },
    ) {
        itemsIndexed(lines) { index, line ->
            val timing =
                remember(lines, index) {
                    KaraokeTiming.of(
                        line = line,
                        nextStartMs = lines.getOrNull(index + 1)?.start?.ticks?.inWholeMilliseconds,
                    )
                }
            LyricLineRow(
                line = line,
                timing = timing,
                state =
                    when {
                        // Not synced or not started yet
                        currentLyricPosition == null -> LineState.PLAIN
                        index == currentLyricPosition -> LineState.CURRENT
                        else -> LineState.INACTIVE
                    },
                player = player,
                offsetMs = offsetMs,
                onClick = { onClick.invoke(line) },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequesters[index])
                        .onFocusChanged { if (it.isFocused) onFocusLyrics.invoke(true) },
            )
        }
    }
}

private enum class LineState {
    PLAIN,
    CURRENT,
    INACTIVE,
}

@Composable
private fun LyricLineRow(
    line: LyricLine,
    timing: KaraokeTiming?,
    state: LineState,
    player: Player,
    offsetMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val sungColor = MaterialTheme.colorScheme.onSurface
    val filling = state == LineState.CURRENT && timing != null

    // Both are only read while drawing, so filling in a line never recomposes or measures it
    var charactersSung by remember { mutableFloatStateOf(0f) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }

    if (filling) {
        LaunchedEffect(timing, player, offsetMs) {
            while (true) {
                charactersSung = timing.charactersSungAt(player.currentPosition + offsetMs)
                if (player.isPlaying) withFrameNanos { } else delay(150)
            }
        }
    }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = Color.Transparent,
                focusedContainerColor = MaterialTheme.colorScheme.border.copy(alpha = .33f),
            ),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f, pressedScale = .9f),
        modifier = modifier,
    ) {
        Text(
            text = line.text.ifBlank { " " },
            style = MaterialTheme.typography.headlineSmall,
            color =
                if (!filling && (focused || state != LineState.INACTIVE)) {
                    sungColor
                } else {
                    sungColor.copy(alpha = UNSUNG_ALPHA)
                },
            onTextLayout = { layout = it },
            modifier =
                Modifier
                    .padding(8.dp)
                    .drawWithContent {
                        drawContent()
                        if (filling) {
                            layout?.let { drawSungText(it, charactersSung, sungColor) }
                        }
                    },
        )
    }
}

/**
 * Draws the first [charactersSung] characters over the text, which may wrap over several rows
 */
private fun DrawScope.drawSungText(
    layout: TextLayoutResult,
    charactersSung: Float,
    color: Color,
) {
    for (row in 0..<layout.lineCount) {
        val start = layout.getLineStart(row)
        val end = layout.getLineEnd(row, visibleEnd = true)
        if (charactersSung <= start) break

        val rtl = layout.getParagraphDirection(start) == ResolvedTextDirection.Rtl
        val left = layout.getLineLeft(row)
        val right = layout.getLineRight(row)

        fun edgeAt(character: Int) =
            when {
                character < end -> layout.getHorizontalPosition(character, usePrimaryDirection = true)
                rtl -> left
                else -> right
            }

        val character = charactersSung.toInt()
        val edge =
            if (character >= end) {
                edgeAt(end)
            } else {
                val from = edgeAt(character)
                from + (edgeAt(character + 1) - from) * (charactersSung - character)
            }
        clipRect(
            left = if (rtl) edge else left,
            top = layout.getLineTop(row),
            right = if (rtl) right else edge,
            bottom = layout.getLineBottom(row),
        ) {
            drawText(layout, color = color)
        }
    }
}
