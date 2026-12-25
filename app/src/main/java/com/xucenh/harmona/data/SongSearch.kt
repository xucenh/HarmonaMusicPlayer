package com.xucenh.harmona.data

fun List<Song>.search(query: String): List<Song> {
    val term = query.trim()
    if (term.isEmpty()) return emptyList()
    return filter { song ->
        songMatchesQuery(
            title = song.title,
            artist = song.artist,
            album = song.album,
            query = term,
        )
    }
}

internal fun songMatchesQuery(
    title: String,
    artist: String,
    album: String,
    query: String,
): Boolean {
    val term = query.trim()
    if (term.isEmpty()) return false
    return title.contains(term, ignoreCase = true) ||
        artist.contains(term, ignoreCase = true) ||
        album.contains(term, ignoreCase = true)
}
