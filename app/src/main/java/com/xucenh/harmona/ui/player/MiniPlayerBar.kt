package com.xucenh.harmona.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xucenh.harmona.R
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.ui.components.AlbumArt
import com.xucenh.harmona.ui.components.TrackCarousel

val MiniPlayerBarHeight = 72.dp
internal val MiniPlayerBarMarginHorizontal = 16.dp
internal val MiniPlayerBarMarginVertical = 12.dp
internal val MiniPlayerArtSize = 52.dp
internal val MiniPlayerArtInset = 10.dp
internal val MiniPlayerArtCorner = 22.dp
internal val MiniPlayerTextArtGap = 12.dp

// Bar uses extraLargeIncreased (32dp corners) and 10dp insets, so the inner
// content follows the same curve (32dp - 10dp) for an even gap all around.
internal val MiniPlayerContentShape = RoundedCornerShape(MiniPlayerArtCorner)

/**
 * Content of the mini player bar. The morphing player host owns the bar's background, bounds and
 * reveal/expand transforms; this composable fills the bounds it is given.
 */
@Composable
fun MiniPlayerBar(
    song: Song,
    previousSongs: List<Song>,
    nextSongs: List<Song>,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onExpand: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    showArtwork: Boolean = true,
    showText: Boolean = true,
    carouselBoundsModifier: Modifier = Modifier,
    titleBoundsModifier: Modifier = Modifier,
    artistBoundsModifier: Modifier = Modifier,
    modifier: Modifier = Modifier,
) {
    val barShape = MaterialTheme.shapes.extraLargeIncreased
    val interactionSource = remember { MutableInteractionSource() }
    val trackContent: @Composable (Song) -> Unit = { targetSong ->
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showArtwork) {
                AlbumArt(
                    song = targetSong,
                    shape = MiniPlayerContentShape,
                    modifier = Modifier.size(MiniPlayerArtSize),
                    iconSize = 24.dp,
                )
            } else {
                // The host's shared album art draws this slot while the surface morphs.
                Spacer(Modifier.size(MiniPlayerArtSize))
            }
            Spacer(Modifier.width(MiniPlayerTextArtGap))
            val isCurrent = targetSong.id == song.id
            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(if (showText) Modifier else Modifier.alpha(0f)),
            ) {
                Text(
                    text = targetSong.title,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (isCurrent) titleBoundsModifier else Modifier),
                )
                Text(
                    text = targetSong.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (isCurrent) artistBoundsModifier else Modifier),
                )
            }
        }
    }
    Box(modifier = modifier.fillMaxSize()) {
        // Foreground row is intentionally unclipped so the carousel's bouncy
        // overshoot can draw past the bar instead of being cut.
        Row(
            modifier = Modifier
                .matchParentSize()
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onExpand,
                )
                .padding(
                    start = MiniPlayerArtInset,
                    top = MiniPlayerArtInset,
                    end = 8.dp,
                    bottom = MiniPlayerArtInset,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrackCarousel(
                song = song,
                previousSongs = previousSongs,
                nextSongs = nextSongs,
                onPrevious = onPrevious,
                onNext = onNext,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(carouselBoundsModifier),
                clipShape = MiniPlayerContentShape,
                content = trackContent,
            )
            Spacer(Modifier.width(8.dp))
            FilledTonalIconButton(onClick = onTogglePlay) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(
                        if (isPlaying) R.string.action_pause else R.string.action_play,
                    ),
                )
            }
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(barShape)
                .indication(
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true),
                ),
        )
    }
}
