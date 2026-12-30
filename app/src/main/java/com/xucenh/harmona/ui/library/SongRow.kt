package com.xucenh.harmona.ui.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.xucenh.harmona.R
import com.xucenh.harmona.data.Song
import com.xucenh.harmona.ui.components.AlbumArt
import com.xucenh.harmona.ui.components.lerpCornerShape
import com.xucenh.harmona.ui.components.rememberAnimatedShape

@Composable
internal fun SongRow(
    song: Song,
    isCurrent: Boolean,
    canLoadArtwork: () -> Boolean,
    onClick: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
    showArtwork: Boolean = true,
    selectionNumber: Int? = null,
    selectionMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    isDragging: Boolean = false,
) {
    val isSelected = selectionNumber != null
    val motionScheme = MaterialTheme.motionScheme
    val contentColor = if (isCurrent) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val rowAnimation = rememberAnimatedShape(
        fromShape = MaterialTheme.shapes.largeIncreased,
        toShape = CircleShape,
        targetSelected = isCurrent,
    )
    val baseContainerColor = lerp(
        start = MaterialTheme.colorScheme.surfaceContainerLow,
        stop = MaterialTheme.colorScheme.secondaryContainer,
        fraction = rowAnimation.progress.coerceIn(0f, 1f),
    )
    val containerColor = if (isDragging) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        baseContainerColor
    }
    val artworkBaseShape = MaterialTheme.shapes.medium
    val artworkShape = remember(rowAnimation.progress, artworkBaseShape) {
        lerpCornerShape(
            fromShape = artworkBaseShape,
            toShape = CircleShape,
            fraction = rowAnimation.progress,
        )
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(rowAnimation.shape)
            .background(containerColor)
            .selectionHighlight(isSelected = isSelected, shape = rowAnimation.shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = if (onLongClick != null) {
                    stringResource(R.string.action_select_song)
                } else {
                    null
                },
                role = Role.Button,
            )
            .padding(
                start = if (showArtwork) 8.dp else 24.dp,
                end = 8.dp,
                top = 8.dp,
                bottom = 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showArtwork) {
            AlbumArt(
                song = song,
                shape = artworkShape,
                modifier = Modifier.size(56.dp),
                iconSize = 26.dp,
                canLoad = canLoadArtwork,
            )
            Spacer(Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isCurrent) {
                    MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isCurrent && !selectionMode) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.Equalizer,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(4.dp))
        val trailing = when {
            selectionNumber != null -> SongRowTrailing.Number(selectionNumber)
            selectionMode -> SongRowTrailing.Empty
            else -> SongRowTrailing.Menu
        }
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = trailing,
                transitionSpec = {
                    fadeIn(motionScheme.defaultEffectsSpec()) togetherWith
                        fadeOut(motionScheme.defaultEffectsSpec())
                },
                label = "songRowTrailing",
                contentAlignment = Alignment.Center,
            ) { state ->
                when (state) {
                    SongRowTrailing.Menu -> IconButton(
                        onClick = onMenuClick,
                        shape = MenuButtonShape,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.action_song_options),
                            tint = if (isCurrent) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }

                    SongRowTrailing.Empty -> Box(Modifier.size(48.dp))

                    is SongRowTrailing.Number -> Text(
                        text = state.value.toString(),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

private sealed interface SongRowTrailing {
    data object Menu : SongRowTrailing
    data object Empty : SongRowTrailing
    data class Number(val value: Int) : SongRowTrailing
}

internal val MenuButtonShape = object : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val inset = size.width * MenuButtonHorizontalInset
        val rect = Rect(inset, 0f, size.width - inset, size.height)
        val radius = rect.width / 2f
        return Outline.Rounded(
            RoundRect(rect, CornerRadius(radius, radius)),
        )
    }
}

@Composable
internal fun Modifier.selectionHighlight(
    isSelected: Boolean,
    shape: Shape,
): Modifier {
    val progress by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "selectionProgress",
    )
    return this
        .background(
            color = MaterialTheme.colorScheme.primary.copy(
                alpha = SelectionTintAlpha * progress,
            ),
            shape = shape,
        )
        .border(
            width = SelectionBorderWidth,
            color = MaterialTheme.colorScheme.primary.copy(alpha = progress),
            shape = shape,
        )
}

private const val MenuButtonHorizontalInset = 0.16f
private val SelectionBorderWidth = 2.dp
private const val SelectionTintAlpha = 0.16f
