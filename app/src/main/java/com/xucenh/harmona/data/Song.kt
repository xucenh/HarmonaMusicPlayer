package com.xucenh.harmona.data

import android.net.Uri

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val albumId: Long,
    val durationMs: Long,
    val dateAddedSeconds: Long,
    val contentUri: Uri,
    val artworkUri: Uri?,
    val folderPath: String?,
)
