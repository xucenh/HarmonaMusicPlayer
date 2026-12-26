package com.xucenh.harmona.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xucenh.harmona.R
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.ui.TrackChangeDirection
import com.xucenh.harmona.ui.components.AlbumArt
import com.xucenh.harmona.ui.components.horizontalSwipe

val MiniPlayerBarHeight = 72.dp

// Bar uses extraLargeIncreased (32dp corners) and 10dp insets, so the art
// corners follow the same curve (32dp - 10dp) for an even gap all around.
private val MiniPlayerArtShape = RoundedCornerShape(22.dp)

@Composable
fun MiniPlayerBar(
    song: Song,
    isPlaying: Boolean,
    trackDirection: TrackChangeDirection,
    onTogglePlay: () -> Unit,
    onExpand: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motionScheme = MaterialTheme.motionScheme
    Surface(
        onClick = onExpand,
        modifier = modifier
            .fillMaxWidth()
            .height(MiniPlayerBarHeight)
            .horizontalSwipe(
                onSwipeLeft = onNext,
                onSwipeRight = onPrevious,
            ),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(start = 10.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedContent(
                targetState = song,
                contentKey = { it.id },
                transitionSpec = { trackSlideTransition(trackDirection, motionScheme) },
                label = "miniPlayerTrack",
                modifier = Modifier.weight(1f).fillMaxHeight(),
            ) { targetSong ->
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AlbumArt(
                        song = targetSong,
                        shape = MiniPlayerArtShape,
                        modifier = Modifier.size(52.dp),
                        iconSize = 24.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = targetSong.title,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = targetSong.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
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
    }
}
