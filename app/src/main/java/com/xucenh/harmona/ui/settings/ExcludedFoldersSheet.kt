package com.xucenh.harmona.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xucenh.harmona.R
import com.xucenh.harmona.data.FolderChoice
import com.xucenh.harmona.data.FolderCollection
import com.xucenh.harmona.data.excludedFolderChoices
import com.xucenh.harmona.ui.components.DrawerHandle
import com.xucenh.harmona.ui.components.ScrollbarListEndPadding
import com.xucenh.harmona.ui.components.rememberScrollbarVisible
import com.xucenh.harmona.ui.components.verticalScrollbar

private const val ExcludedFoldersHeightFraction = 0.82f
private val ExcludedFoldersHorizontalPadding = 20.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExcludedFoldersSheet(
    folders: List<FolderCollection>,
    excludedFolders: Set<String>,
    onToggleFolder: (String) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val sheetShape = MaterialTheme.shapes.extraLargeIncreased.copy(
        bottomStart = CornerSize(0),
        bottomEnd = CornerSize(0),
    )
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = sheetShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            ExcludedFoldersContent(
                folders = folders,
                excludedFolders = excludedFolders,
                onToggleFolder = onToggleFolder,
                onDone = onDismissRequest,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(maxHeight * ExcludedFoldersHeightFraction),
            )
        }
    }
}

@Composable
internal fun ExcludedFoldersContent(
    folders: List<FolderCollection>,
    excludedFolders: Set<String>,
    onToggleFolder: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val choices = remember(folders, excludedFolders) {
        excludedFolderChoices(folders, excludedFolders)
    }
    val listState = rememberLazyListState()
    val scrollbarVisible = rememberScrollbarVisible(listState)
    Column(modifier = modifier.navigationBarsPadding()) {
        DrawerHandle(Modifier.align(Alignment.CenterHorizontally))
        Text(
            text = stringResource(R.string.settings_excluded_folders_title),
            style = MaterialTheme.typography.headlineSmallEmphasized,
            modifier = Modifier.padding(horizontal = ExcludedFoldersHorizontalPadding),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.excluded_folders_sheet_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = ExcludedFoldersHorizontalPadding),
        )
        Spacer(Modifier.height(12.dp))
        if (choices.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = ExcludedFoldersHorizontalPadding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.excluded_folders_empty_title),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.excluded_folders_empty_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScrollbar(listState),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = if (scrollbarVisible) ScrollbarListEndPadding - 4.dp else 12.dp,
                    top = 8.dp,
                    bottom = 8.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(choices, key = { it.path }) { choice ->
                    ExcludedFolderRow(
                        choice = choice,
                        excluded = choice.path in excludedFolders,
                        onToggle = { onToggleFolder(choice.path) },
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        FilledTonalButton(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ExcludedFoldersHorizontalPadding)
                .padding(bottom = 12.dp),
        ) {
            Text(
                text = stringResource(R.string.action_done),
                style = MaterialTheme.typography.labelLargeEmphasized,
            )
        }
    }
}

@Composable
private fun ExcludedFolderRow(
    choice: FolderChoice,
    excluded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.largeIncreased
    val leafName = if (choice.path.isEmpty()) {
        stringResource(R.string.folder_internal_storage)
    } else {
        choice.path.substringAfterLast('/')
    }
    val pathLabel = if (choice.path.isEmpty()) {
        stringResource(R.string.folder_root_path)
    } else {
        choice.path
    }
    val countText = pluralStringResource(
        R.plurals.library_collection_song_count,
        choice.songCount,
        choice.songCount,
    )
    val indicatorColor = if (excluded) MaterialTheme.colorScheme.primary else Color.Transparent
    val iconColor = if (excluded) MaterialTheme.colorScheme.onPrimary else Color.Transparent
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .toggleable(
                value = excluded,
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = leafName,
                style = MaterialTheme.typography.titleMediumEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(
                    R.string.excluded_folders_row_subtitle,
                    pathLabel,
                    countText,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(indicatorColor)
                .then(
                    if (excluded) {
                        Modifier
                    } else {
                        Modifier.border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (excluded) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
