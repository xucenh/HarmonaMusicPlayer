package com.xucenh.harmona.data

data class PlaylistSearchResult(
    val playlist: Playlist,
    val songs: List<Song>,
)

data class LibrarySearchResults(
    val songs: List<Song> = emptyList(),
    val albums: List<AlbumCollection> = emptyList(),
    val artists: List<ArtistCollection> = emptyList(),
    val playlists: List<PlaylistSearchResult> = emptyList(),
    val genres: List<GenreCollection> = emptyList(),
) {
    val totalCount: Int
        get() = songs.size + albums.size + artists.size + playlists.size + genres.size
}

fun searchLibrary(
    songs: List<Song>,
    playlists: List<Playlist>,
    query: String,
): LibrarySearchResults {
    val term = query.trim()
    if (term.isEmpty()) return LibrarySearchResults()
    val songsById = songs.associateBy(Song::id)
    return LibrarySearchResults(
        songs = songs.search(term),
        albums = songs.toAlbums().searchAlbums(term),
        artists = songs.toArtists().searchArtists(term),
        playlists = playlists.searchPlaylists(term).map { playlist ->
            PlaylistSearchResult(
                playlist = playlist,
                songs = playlist.songIds.mapNotNull(songsById::get),
            )
        },
        genres = songs.toGenres().searchGenres(term),
    )
}

internal fun List<AlbumCollection>.searchAlbums(query: String): List<AlbumCollection> {
    val term = query.trim()
    if (term.isEmpty()) return emptyList()
    return filter { album ->
        album.name.contains(term, ignoreCase = true) ||
            album.artists.any { it.contains(term, ignoreCase = true) }
    }
}

internal fun List<ArtistCollection>.searchArtists(query: String): List<ArtistCollection> {
    val term = query.trim()
    if (term.isEmpty()) return emptyList()
    return filter { it.name.contains(term, ignoreCase = true) }
}

internal fun List<GenreCollection>.searchGenres(query: String): List<GenreCollection> {
    val term = query.trim()
    if (term.isEmpty()) return emptyList()
    return filter { it.name.contains(term, ignoreCase = true) }
}

internal fun List<Playlist>.searchPlaylists(query: String): List<Playlist> {
    val term = query.trim()
    if (term.isEmpty()) return emptyList()
    return filter { it.name.contains(term, ignoreCase = true) }
}
