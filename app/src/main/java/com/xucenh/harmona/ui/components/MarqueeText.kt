package com.xucenh.harmona.ui.components

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private const val MARQUEE_INITIAL_DELAY_MS = 2_500
private const val MARQUEE_REPEAT_DELAY_MS = 1_200
private val MARQUEE_VELOCITY = 40.dp

/**
 * Single-line text that scrolls horizontally in a loop when it is wider than its container.
 * Shows the start of the text for a moment before scrolling to the end and repeating.
 */
@Composable
fun MarqueeText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    Text(
        text = text,
        style = style,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        modifier = modifier.fillMaxWidth().basicMarquee(
            iterations = Int.MAX_VALUE,
            initialDelayMillis = MARQUEE_INITIAL_DELAY_MS,
            repeatDelayMillis = MARQUEE_REPEAT_DELAY_MS,
            velocity = MARQUEE_VELOCITY,
        ),
    )
}
