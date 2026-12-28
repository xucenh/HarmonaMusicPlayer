package com.xucenh.harmona.data

import java.util.Locale

data class AlbumCollection(
    val id: Long,
    val name: String,
    val artists: List<String>,
    val songs: List<Song>,
) {
    val songCount: Int get() = songs.size
    val newestAddedSeconds: Long get() = songs.maxOfOrNull { it.dateAddedSeconds } ?: 0L
}

data class ArtistCollection(
    val name: String,
    val songs: List<Song>,
    val albumCount: Int,
) {
    val songCount: Int get() = songs.size
    val newestAddedSeconds: Long get() = songs.maxOfOrNull { it.dateAddedSeconds } ?: 0L
}

data class GenreCollection(
    val name: String,
    val songs: List<Song>,
) {
    val songCount: Int get() = songs.size
    val newestAddedSeconds: Long get() = songs.maxOfOrNull { it.dateAddedSeconds } ?: 0L
}

data class FolderCollection(
    val path: String?,
    val songs: List<Song>,
) {
    val songCount: Int get() = songs.size
    val newestAddedSeconds: Long get() = songs.maxOfOrNull { it.dateAddedSeconds } ?: 0L
    val sortKey: String get() = path ?: UnknownFolderSortKey
}

private const val UnknownFolderSortKey = "\uFFFF"

data class Playlist(
    val id: Long,
    val name: String,
    val dateAddedSeconds: Long,
    val songIds: List<Long> = emptyList(),
    val isDevice: Boolean = false,
) {
    val songCount: Int get() = songIds.size
    val key: String get() = if (isDevice) deviceKey(id) else localKey(id)

    companion object {
        fun localKey(id: Long): String = "local:$id"
        fun deviceKey(id: Long): String = "device:$id"
    }
}

fun List<Song>.toAlbums(): List<AlbumCollection> =
    groupBy(::albumKey).values.map { songs ->
        AlbumCollection(
            id = songs.first().albumId,
            name = songs.first().album,
            artists = songs.map { it.artist }.distinct(),
            songs = songs,
        )
    }

fun List<Song>.toArtists(): List<ArtistCollection> =
    groupBy { it.artist.lowercase(Locale.ROOT) }.values.map { songs ->
        ArtistCollection(
            name = songs.first().artist,
            songs = songs,
            albumCount = songs.map(::albumKey).distinct().size,
        )
    }

fun List<Song>.toGenres(): List<GenreCollection> =
    groupBy { it.genre.lowercase(Locale.ROOT) }.values.map { songs ->
        GenreCollection(
            name = songs.first().genre,
            songs = songs,
        )
    }

fun List<Song>.toFolders(): List<FolderCollection> =
    groupBy(Song::folderPath).map { (path, songs) ->
        FolderCollection(path = path, songs = songs)
    }

internal fun normalizeFolderPath(relativePath: String?): String? {
    if (relativePath == null) return null
    return relativePath
        .replace('\\', '/')
        .split('/')
        .filter { it.isNotEmpty() }
        .joinToString("/")
}

internal fun folderPathFromLegacyData(data: String?, storageRoot: String?): String? {
    val normalizedData = data
        ?.replace('\\', '/')
        ?.takeIf { it.isNotBlank() }
        ?: return null
    val lastSlash = normalizedData.lastIndexOf('/')
    if (lastSlash < 0) return null
    val parent = normalizedData.substring(0, lastSlash).trimEnd('/')
    if (parent.isEmpty()) return ""
    val normalizedRoot = storageRoot?.replace('\\', '/')?.trimEnd('/')
    val relative = if (!normalizedRoot.isNullOrEmpty() &&
        (parent == normalizedRoot || parent.startsWith("$normalizedRoot/"))
    ) {
        parent.removePrefix(normalizedRoot).trimStart('/')
    } else {
        parent
    }
    return normalizeFolderPath(relative)
}

private fun albumKey(song: Song): String =
    if (song.albumId > 0L) "id:${song.albumId}" else "name:${song.album.lowercase(Locale.ROOT)}"
