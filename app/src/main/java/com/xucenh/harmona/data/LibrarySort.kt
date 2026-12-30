package com.xucenh.harmona.data

enum class LibraryTab { Favorite, Tracks, Albums, Artists, Genre, Playlists, Folders }

enum class SortField { Title, Artist, Album, NewlyAdded, PlaylistOrder }

val DefaultSortFields: List<SortField> = listOf(
    SortField.Title,
    SortField.Artist,
    SortField.Album,
    SortField.NewlyAdded,
)

val PlaylistSortFields: List<SortField> = listOf(
    SortField.PlaylistOrder,
    SortField.Title,
    SortField.Artist,
    SortField.Album,
    SortField.NewlyAdded,
)

data class LibrarySort(
    val field: SortField = SortField.Title,
    val ascending: Boolean = true,
) {
    /** Selects [field], or flips the direction when it is already active. */
    fun select(field: SortField): LibrarySort =
        if (field == this.field) copy(ascending = !ascending) else defaultFor(field)

    companion object {
        fun defaultFor(field: SortField): LibrarySort =
            LibrarySort(field = field, ascending = field != SortField.NewlyAdded)
    }
}

fun List<Song>.sortFor(sort: LibrarySort): List<Song> {
    if (sort.field == SortField.PlaylistOrder) {
        return if (sort.ascending) this else reversed()
    }
    val comparator = when (sort.field) {
        SortField.Title -> compareBy(String.CASE_INSENSITIVE_ORDER, Song::title)
            .thenBy { it.id }
        SortField.Artist -> compareBy(String.CASE_INSENSITIVE_ORDER, Song::artist)
            .thenBy(String.CASE_INSENSITIVE_ORDER, Song::title)
            .thenBy { it.id }
        SortField.Album -> compareBy(String.CASE_INSENSITIVE_ORDER, Song::album)
            .thenBy(String.CASE_INSENSITIVE_ORDER, Song::title)
            .thenBy { it.id }
        SortField.NewlyAdded -> compareBy(Song::dateAddedSeconds)
            .thenBy { it.id }

        SortField.PlaylistOrder -> error("Handled above")
    }
    return sortedWith(if (sort.ascending) comparator else comparator.reversed())
}
