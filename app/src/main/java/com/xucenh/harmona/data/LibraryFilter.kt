package com.xucenh.harmona.data

internal const val SHORT_CLIP_THRESHOLD_MS = 30_000L

internal fun Song.isVisibleInLibrary(settings: AppSettings): Boolean {
    val hiddenShortClip = settings.hideShortClips &&
        durationMs in 1 until SHORT_CLIP_THRESHOLD_MS
    val folderExcluded = settings.excludedFolders.isNotEmpty() &&
        folderPath != null && folderPath in settings.excludedFolders
    return !hiddenShortClip && !folderExcluded
}

internal data class FolderChoice(val path: String, val songCount: Int)

internal fun excludedFolderChoices(
    folders: List<FolderCollection>,
    excludedFolders: Set<String>,
): List<FolderChoice> {
    val counts = HashMap<String, Int>()
    for (folder in folders) {
        val path = folder.path ?: continue
        counts[path] = (counts[path] ?: 0) + folder.songCount
    }
    val paths = (counts.keys + excludedFolders).toSortedSet()
    return paths.map { path -> FolderChoice(path = path, songCount = counts[path] ?: 0) }
}
