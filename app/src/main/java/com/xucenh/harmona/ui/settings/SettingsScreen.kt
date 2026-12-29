package com.xucenh.harmona.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.xucenh.harmona.R
import com.xucenh.harmona.ui.AppDestination
import com.xucenh.harmona.ui.AppDestinationMenu
import com.xucenh.harmona.ui.components.headerCurveBackground
import com.xucenh.harmona.ui.theme.HarmonaTheme

private val SettingsRowGutter = 12.dp
private val SettingsHeaderVerticalPadding = 16.dp
private val SettingsHeaderRowHeight = 48.dp
private val SettingsSectionLabelHorizontalPadding = 24.dp
private val SettingsSectionLabelBottomPadding = 8.dp
private val SettingsSectionGap = 24.dp
private val SettingsBodyTopPadding = 8.dp
private val SettingsBottomContentPadding = 128.dp
private val SettingsActionHorizontalPadding = 16.dp
private val SettingsActionVerticalPadding = 14.dp
private val SettingsActionIconContainerSize = 48.dp
private val SettingsActionIconSize = 24.dp
private val SettingsActionIconGap = 12.dp

@Composable
fun SettingsScreen(
    onShareLogs: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onBack: () -> Unit,
    headerMenu: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    SettingsContent(
        onShareLogs = onShareLogs,
        onOpenSystemSettings = onOpenSystemSettings,
        headerMenu = headerMenu,
        modifier = modifier,
    )
}

@Composable
internal fun SettingsContent(
    onShareLogs: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    headerMenu: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        SettingsHeader(headerMenu = headerMenu)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = SettingsBodyTopPadding, bottom = SettingsBottomContentPadding),
        ) {
            SettingsSectionLabel(stringResource(R.string.settings_section_diagnostics))
            SettingsActionRow(
                icon = Icons.Rounded.BugReport,
                title = stringResource(R.string.action_share_logs),
                description = stringResource(R.string.settings_share_logs_description),
                onClick = onShareLogs,
                modifier = Modifier.padding(horizontal = SettingsRowGutter),
            )
            Spacer(Modifier.height(SettingsSectionGap))
            SettingsSectionLabel(stringResource(R.string.settings_section_system))
            SettingsActionRow(
                icon = Icons.Rounded.Settings,
                title = stringResource(R.string.settings_open_system_settings),
                description = stringResource(R.string.settings_open_system_settings_description),
                onClick = onOpenSystemSettings,
                modifier = Modifier.padding(horizontal = SettingsRowGutter),
            )
        }
    }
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
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp),
                ) {
                    Row(
                        modifier = Modifier.height(SettingsHeaderRowHeight),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.displaySmallEmphasized,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.settings_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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

@Preview(widthDp = 390, heightDp = 680, showBackground = true)
@Composable
private fun SettingsPreview() {
    HarmonaTheme {
        SettingsContent(
            onShareLogs = {},
            onOpenSystemSettings = {},
            headerMenu = {
                AppDestinationMenu(
                    currentDestination = AppDestination.Settings,
                    onDestinationSelected = {},
                )
            },
        )
    }
}
