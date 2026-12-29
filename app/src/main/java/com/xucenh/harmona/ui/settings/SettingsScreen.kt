package com.xucenh.harmona.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.xucenh.harmona.R
import com.xucenh.harmona.data.AppSettings
import com.xucenh.harmona.data.FolderCollection
import com.xucenh.harmona.data.ThemeMode
import com.xucenh.harmona.ui.AppDestination
import com.xucenh.harmona.ui.AppDestinationMenu
import com.xucenh.harmona.ui.components.HeaderCurveRadius
import com.xucenh.harmona.ui.components.LocalScrollbarBottomInset
import com.xucenh.harmona.ui.components.ScrollbarListEndPadding
import com.xucenh.harmona.ui.components.headerCurveBackground
import com.xucenh.harmona.ui.components.headerCurveContentShape
import com.xucenh.harmona.ui.components.rememberScrollbarVisible
import com.xucenh.harmona.ui.components.verticalScrollbar
import com.xucenh.harmona.ui.theme.HarmonaTheme

private val SettingsRowGutter = 12.dp
private val SettingsHeaderVerticalPadding = 16.dp
private val SettingsHeaderRowHeight = 48.dp
// The list container is inset by SettingsRowGutter, so labels sit 24 dp from screen edges.
private val SettingsSectionLabelHorizontalPadding = 12.dp
private val SettingsSectionLabelBottomPadding = 8.dp
private val SettingsSectionGap = 24.dp
private val SettingsRowGap = 12.dp
// Same as the side gutter so the curved gap between header and list stays even all around.
private val SettingsBodyTopPadding = SettingsRowGutter
private val SettingsBodyCurvePadding = 12.dp
private val SettingsBottomContentPadding = 128.dp
private val SettingsActionHorizontalPadding = 16.dp
private val SettingsActionVerticalPadding = 14.dp
private val SettingsActionIconContainerSize = 48.dp
private val SettingsActionIconSize = 24.dp
private val SettingsActionIconGap = 12.dp

@Composable
fun SettingsScreen(
    settings: AppSettings,
    folders: List<FolderCollection>,
    appVersion: String,
    dynamicColorAvailable: Boolean,
    onSettingsChange: (AppSettings) -> Unit,
    onShareLogs: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onResetSettings: () -> Unit,
    onBack: () -> Unit,
    headerMenu: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    var excludedFoldersOpen by rememberSaveable { mutableStateOf(false) }
    var resetDialogOpen by rememberSaveable { mutableStateOf(false) }
    SettingsContent(
        settings = settings,
        folders = folders,
        appVersion = appVersion,
        dynamicColorAvailable = dynamicColorAvailable,
        onSettingsChange = onSettingsChange,
        onShareLogs = onShareLogs,
        onOpenSystemSettings = onOpenSystemSettings,
        onOpenUrl = onOpenUrl,
        onExcludedFoldersClick = { excludedFoldersOpen = true },
        onResetClick = { resetDialogOpen = true },
        headerMenu = headerMenu,
        modifier = modifier,
    )
    if (excludedFoldersOpen) {
        CompositionLocalProvider(LocalScrollbarBottomInset provides 0.dp) {
            ExcludedFoldersSheet(
                folders = folders,
                excludedFolders = settings.excludedFolders,
                onToggleFolder = { path ->
                    val updated = if (path in settings.excludedFolders) {
                        settings.excludedFolders - path
                    } else {
                        settings.excludedFolders + path
                    }
                    onSettingsChange(settings.copy(excludedFolders = updated))
                },
                onDismissRequest = { excludedFoldersOpen = false },
            )
        }
    }
    if (resetDialogOpen) {
        ResetSettingsDialog(
            onDismiss = { resetDialogOpen = false },
            onConfirm = {
                resetDialogOpen = false
                onResetSettings()
            },
        )
    }
}

@Composable
internal fun SettingsContent(
    settings: AppSettings,
    folders: List<FolderCollection>,
    appVersion: String,
    dynamicColorAvailable: Boolean,
    onSettingsChange: (AppSettings) -> Unit,
    onShareLogs: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onExcludedFoldersClick: () -> Unit,
    onResetClick: () -> Unit,
    headerMenu: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val excludedFoldersDescription = if (settings.excludedFolders.isEmpty()) {
        stringResource(R.string.settings_excluded_folders_none)
    } else {
        pluralStringResource(
            R.plurals.settings_excluded_folders_count,
            settings.excludedFolders.size,
            settings.excludedFolders.size,
        )
    }
    val githubUrl = stringResource(R.string.url_github)
    val creatorUrl = stringResource(R.string.url_creator)
    val scrollState = rememberScrollState()
    val scrollbarVisible = rememberScrollbarVisible(scrollState)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        SettingsHeader(headerMenu = headerMenu)
        Spacer(Modifier.height(SettingsBodyTopPadding))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScrollbar(scrollState)
                .padding(
                    start = SettingsRowGutter,
                    end = if (scrollbarVisible) ScrollbarListEndPadding else SettingsRowGutter,
                )
                .clip(headerCurveContentShape(radius = HeaderCurveRadius - SettingsRowGutter))
                .verticalScroll(scrollState)
                .padding(
                    top = SettingsBodyCurvePadding,
                    bottom = SettingsBottomContentPadding,
                ),
        ) {
            SettingsSection(stringResource(R.string.settings_section_appearance)) {
                SettingsThemeRow(
                    selected = settings.themeMode,
                    onSelect = { mode -> onSettingsChange(settings.copy(themeMode = mode)) },
                )
                if (dynamicColorAvailable) {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Wallpaper,
                        title = stringResource(R.string.settings_wallpaper_colors_title),
                        description = stringResource(
                            R.string.settings_wallpaper_colors_description,
                        ),
                        checked = settings.dynamicColor,
                        onCheckedChange = {
                            onSettingsChange(settings.copy(dynamicColor = it))
                        },
                    )
                }
                SettingsSwitchRow(
                    icon = Icons.Rounded.ColorLens,
                    title = stringResource(R.string.settings_album_colors_title),
                    description = stringResource(R.string.settings_album_colors_description),
                    checked = settings.albumArtColors,
                    onCheckedChange = {
                        onSettingsChange(settings.copy(albumArtColors = it))
                    },
                )
            }
            Spacer(Modifier.height(SettingsSectionGap))
            SettingsSection(stringResource(R.string.settings_section_playback)) {
                SettingsSwitchRow(
                    icon = Icons.Rounded.SkipNext,
                    title = stringResource(R.string.settings_skip_silence_title),
                    description = stringResource(R.string.settings_skip_silence_description),
                    checked = settings.skipSilence,
                    onCheckedChange = {
                        onSettingsChange(settings.copy(skipSilence = it))
                    },
                )
                SettingsSwitchRow(
                    icon = Icons.Rounded.Headphones,
                    title = stringResource(R.string.settings_pause_on_disconnect_title),
                    description = stringResource(R.string.settings_pause_on_disconnect_description),
                    checked = settings.pauseWhenHeadphonesDisconnect,
                    onCheckedChange = {
                        onSettingsChange(settings.copy(pauseWhenHeadphonesDisconnect = it))
                    },
                )
            }
            Spacer(Modifier.height(SettingsSectionGap))
            SettingsSection(stringResource(R.string.settings_section_library)) {
                SettingsSwitchRow(
                    icon = Icons.Rounded.Timer,
                    title = stringResource(R.string.settings_hide_short_clips_title),
                    description = stringResource(R.string.settings_hide_short_clips_description),
                    checked = settings.hideShortClips,
                    onCheckedChange = {
                        onSettingsChange(settings.copy(hideShortClips = it))
                    },
                )
                SettingsActionRow(
                    icon = Icons.Rounded.FolderOff,
                    title = stringResource(R.string.settings_excluded_folders_title),
                    description = excludedFoldersDescription,
                    onClick = onExcludedFoldersClick,
                )
            }
            Spacer(Modifier.height(SettingsSectionGap))
            SettingsSection(stringResource(R.string.settings_section_diagnostics)) {
                SettingsActionRow(
                    icon = Icons.Rounded.BugReport,
                    title = stringResource(R.string.action_share_logs),
                    description = stringResource(R.string.settings_share_logs_description),
                    onClick = onShareLogs,
                )
                SettingsSwitchRow(
                    icon = Icons.Rounded.Feedback,
                    title = stringResource(R.string.settings_prompt_log_share_title),
                    description = stringResource(R.string.settings_prompt_log_share_description),
                    checked = settings.promptLogShare,
                    onCheckedChange = {
                        onSettingsChange(settings.copy(promptLogShare = it))
                    },
                )
            }
            Spacer(Modifier.height(SettingsSectionGap))
            SettingsSection(stringResource(R.string.settings_section_system)) {
                SettingsActionRow(
                    icon = Icons.Rounded.Settings,
                    title = stringResource(R.string.settings_open_system_settings),
                    description = stringResource(R.string.settings_open_system_settings_description),
                    onClick = onOpenSystemSettings,
                )
            }
            Spacer(Modifier.height(SettingsSectionGap))
            SettingsSection(stringResource(R.string.settings_section_about)) {
                SettingsInfoRow(
                    icon = Icons.Rounded.Info,
                    title = stringResource(R.string.settings_app_version_title),
                    description = appVersion,
                )
                SettingsActionRow(
                    icon = Icons.Rounded.Code,
                    title = stringResource(R.string.settings_github_title),
                    description = stringResource(R.string.settings_github_description),
                    onClick = { onOpenUrl(githubUrl) },
                )
                SettingsActionRow(
                    icon = Icons.Rounded.Public,
                    title = stringResource(R.string.settings_creator_website_title),
                    description = stringResource(R.string.settings_creator_website_description),
                    onClick = { onOpenUrl(creatorUrl) },
                )
            }
            Spacer(Modifier.height(SettingsSectionGap))
            SettingsSection(stringResource(R.string.settings_section_data)) {
                SettingsActionRow(
                    icon = Icons.Rounded.RestartAlt,
                    title = stringResource(R.string.settings_reset_title),
                    description = stringResource(R.string.settings_reset_description),
                    onClick = onResetClick,
                )
            }
        }
    }
}

@Composable
private fun SettingsSection(
    label: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    SettingsSectionLabel(label)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SettingsRowGap),
        content = content,
    )
}

@Composable
private fun SettingsHeader(
    headerMenu: @Composable () -> Unit,
) {
    val headerColor = MaterialTheme.colorScheme.surfaceContainer
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .headerCurveBackground(headerColor),
    ) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(vertical = SettingsHeaderVerticalPadding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SettingsRowGutter),
                verticalAlignment = Alignment.Top,
            ) {
                headerMenu()
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp)
                        .height(SettingsHeaderRowHeight),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.displaySmallEmphasized,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLargeEmphasized,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(
            start = SettingsSectionLabelHorizontalPadding,
            end = SettingsSectionLabelHorizontalPadding,
            bottom = SettingsSectionLabelBottomPadding,
        ),
    )
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = SettingsActionHorizontalPadding,
                    vertical = SettingsActionVerticalPadding,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsIcon(icon = icon)
            Spacer(Modifier.width(SettingsActionIconGap))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.extraLargeIncreased
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = SettingsActionHorizontalPadding,
                    vertical = SettingsActionVerticalPadding,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsIcon(icon = icon)
            Spacer(Modifier.width(SettingsActionIconGap))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = null)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsThemeRow(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = SettingsActionHorizontalPadding,
                    vertical = SettingsActionVerticalPadding,
                ),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SettingsIcon(icon = Icons.Rounded.Palette)
                Spacer(Modifier.width(SettingsActionIconGap))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_theme_title),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.settings_theme_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = mode == selected,
                        onClick = { if (mode != selected) onSelect(mode) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = ThemeMode.entries.size,
                        ),
                        icon = {},
                    ) {
                        Text(
                            text = stringResource(mode.labelRes()),
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsInfoRow(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = SettingsActionHorizontalPadding,
                    vertical = SettingsActionVerticalPadding,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsIcon(icon = icon)
            Spacer(Modifier.width(SettingsActionIconGap))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsIcon(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(SettingsActionIconContainerSize)
            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(SettingsActionIconSize),
        )
    }
}

private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.System -> R.string.theme_option_system
    ThemeMode.Light -> R.string.theme_option_light
    ThemeMode.Dark -> R.string.theme_option_dark
}

@Preview(widthDp = 390, heightDp = 900, showBackground = true)
@Composable
private fun SettingsPreview() {
    HarmonaTheme {
        SettingsContent(
            settings = AppSettings(),
            folders = emptyList(),
            appVersion = "0.2.5-beta",
            dynamicColorAvailable = true,
            onSettingsChange = {},
            onShareLogs = {},
            onOpenSystemSettings = {},
            onOpenUrl = {},
            onExcludedFoldersClick = {},
            onResetClick = {},
            headerMenu = {
                AppDestinationMenu(
                    currentDestination = AppDestination.Settings,
                    onDestinationSelected = {},
                )
            },
        )
    }
}
