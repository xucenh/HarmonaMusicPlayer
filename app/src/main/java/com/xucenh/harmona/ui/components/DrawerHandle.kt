package com.xucenh.harmona.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

private val DrawerHandleWidth = 36.dp
private val DrawerHandleHeight = 4.dp
private val DrawerHandlePadding = 8.dp

@Composable
fun DrawerHandle(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(vertical = DrawerHandlePadding)
            .size(width = DrawerHandleWidth, height = DrawerHandleHeight)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
    )
}
