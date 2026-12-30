package com.xucenh.harmona.ui

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.xucenh.harmona.R

enum class AppDestination(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    Library(R.string.library_title, Icons.Rounded.LibraryMusic),
    Rooms(R.string.rooms_title, Icons.Rounded.Groups),
    Settings(R.string.settings_title, Icons.Rounded.Settings),
}
