package com.gocalsd.eyesUpLive.settings

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import android.os.Build
import com.gocalsd.eyesUpLive.GhostEyePreview
import com.gocalsd.eyesUpLive.R
import com.gocalsd.eyesUpLive.listeners.NotificationAlertStatus
import com.gocalsd.eyesUpLive.listeners.SensorGazeCapabilities

private val GhostDarkColorScheme = darkColorScheme(
    primary = Color(0xff59eaff),
    onPrimary = Color(0xff00272f),
    primaryContainer = Color(0xff004e5c),
    onPrimaryContainer = Color(0xffb5f4ff),
    secondary = Color(0xff89cedb),
    onSecondary = Color(0xff06353e),
    secondaryContainer = Color(0xff133845),
    onSecondaryContainer = Color(0xffb5f4ff),
    background = Color(0xff040a12),
    onBackground = Color(0xffe1f3f8),
    surface = Color(0xff07101b),
    onSurface = Color(0xffe1f3f8),
    surfaceContainerLow = Color(0xff0b1624),
    surfaceContainer = Color(0xff0f1c2d),
    surfaceContainerHigh = Color(0xff16273c),
    onSurfaceVariant = Color(0xff92aebc),
    outline = Color(0xff385268),
    outlineVariant = Color(0xff1e3144),
)

/**
 * Material 3 dark theme wrapper for the EyesUpLive customization interface using
 * [GhostDarkColorScheme].
 */
@Composable
fun GhostTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GhostDarkColorScheme,
        content = content
    )
}

/**
 * Top-level Compose customization screen hosting the live [PreviewCard], tabbed setting sections
 * ([SettingsSection]), wallpaper action bar, [DisclaimerDialog], and [UpdatesDialog].
 *
 * Communicates strictly through unidirectional state and callbacks provided by
 * [com.gocalsd.eyesUpLive.MainActivity]:
 * - [settings] / [onUpdateSettings] / [onResetSettings] bind to [GhostSettingsStore].
 * - [onBackgroundPicked] / [onRemoveBackground] / [onSyncMaterialWallpaper] / [onSetWallpaper]
 *   delegate photo import, Material You sync, and live wallpaper activation.
 * - [otaState] and update callbacks coordinate in-app GitHub release checks, current release
 *   download telemetry, and APK installation.
 */
@Composable
fun GhostWallpaperSetup(
    settings: GhostSettings = GhostSettings(),
    onUpdateSettings: ((GhostSettings) -> GhostSettings) -> Unit = {},
    onResetSettings: () -> Unit = {},
    onSetWallpaper: () -> Unit = {},
    onBackgroundPicked: (Uri) -> Unit = {},
    onRemoveBackground: () -> Unit = {},
    onSyncMaterialWallpaper: () -> Unit = {},
    isApplyingWallpaper: Boolean = false,
    backgroundStatusMessage: String? = null,
    initialTabIndex: Int = 0,
    initialShowDisclaimer: Boolean = false,
    otaState: OtaUiState = OtaUiState(),
    onCheckForUpdates: () -> Unit = {},
    onToggleAutoCheck: (Boolean) -> Unit = {},
    onToggleIncludePrereleases: (Boolean) -> Unit = {},
    onDownloadAndInstallUpdate: (GitHubRelease) -> Unit = {},
    onCancelDownload: () -> Unit = {},
    onOpenReleasePage: (String) -> Unit = {},
    onGrantInstallPermission: () -> Unit = {},
    onEnsureCurrentReleaseInfo: () -> Unit = {},
    initialShowUpdates: Boolean = false,
    onOpenAppSettings: () -> Unit = {},
    notificationAlertStatus: NotificationAlertStatus = NotificationAlertStatus.OFF,
    unreadNotificationCount: Int = 0,
    onToggleNotificationAlerts: (Boolean) -> Unit = {},
    onOpenNotificationAccess: () -> Unit = {},
    onTestNotificationAlert: () -> Unit = {},
) {
    var fullScreenPreview by rememberSaveable { mutableStateOf(false) }
    var showDisclaimerDialog by rememberSaveable { mutableStateOf(initialShowDisclaimer) }
    var showUpdatesDialog by rememberSaveable { mutableStateOf(initialShowUpdates) }

    LaunchedEffect(showDisclaimerDialog) {
        if (showDisclaimerDialog) {
            onEnsureCurrentReleaseInfo()
        }
    }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onBackgroundPicked(uri)
        }
    }
    val launchPhotoPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        if (fullScreenPreview) {
            Box(modifier = Modifier.fillMaxSize()) {
                GhostEyePreview(
                    settings = settings,
                    modifier = Modifier.fillMaxSize()
                )
                FilledTonalButton(
                    onClick = { fullScreenPreview = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(16.dp)
                ) {
                    Text("Back to settings")
                }
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                val isWide = maxWidth >= 600.dp
                val initialSection = SettingsSection.entries.getOrElse(initialTabIndex) { SettingsSection.EYE }
                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        PreviewCard(
                            settings = settings,
                            otaState = otaState,
                            onExpandPreview = { fullScreenPreview = true },
                            onShowDisclaimer = { showDisclaimerDialog = true },
                            onShowUpdates = {
                                showUpdatesDialog = true
                                if (otaState.outcome == null && !otaState.isChecking) {
                                    onCheckForUpdates()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        SettingsAndActionsColumn(
                            settings = settings,
                            onUpdateSettings = onUpdateSettings,
                            onResetSettings = onResetSettings,
                            onSetWallpaper = onSetWallpaper,
                            onChooseBackground = launchPhotoPicker,
                            onRemoveBackground = onRemoveBackground,
                            onSyncMaterialWallpaper = onSyncMaterialWallpaper,
                            isApplyingWallpaper = isApplyingWallpaper,
                            backgroundStatusMessage = backgroundStatusMessage,
                            onOpenAppSettings = onOpenAppSettings,
                            notificationAlertStatus = notificationAlertStatus,
                            unreadNotificationCount = unreadNotificationCount,
                            onToggleNotificationAlerts = onToggleNotificationAlerts,
                            onOpenNotificationAccess = onOpenNotificationAccess,
                            onTestNotificationAlert = onTestNotificationAlert,
                            initialSection = initialSection,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PreviewCard(
                            settings = settings,
                            otaState = otaState,
                            onExpandPreview = { fullScreenPreview = true },
                            onShowDisclaimer = { showDisclaimerDialog = true },
                            onShowUpdates = {
                                showUpdatesDialog = true
                                if (otaState.outcome == null && !otaState.isChecking) {
                                    onCheckForUpdates()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.38f)
                        )
                        SettingsAndActionsColumn(
                            settings = settings,
                            onUpdateSettings = onUpdateSettings,
                            onResetSettings = onResetSettings,
                            onSetWallpaper = onSetWallpaper,
                            onChooseBackground = launchPhotoPicker,
                            onRemoveBackground = onRemoveBackground,
                            onSyncMaterialWallpaper = onSyncMaterialWallpaper,
                            isApplyingWallpaper = isApplyingWallpaper,
                            backgroundStatusMessage = backgroundStatusMessage,
                            onOpenAppSettings = onOpenAppSettings,
                            notificationAlertStatus = notificationAlertStatus,
                            unreadNotificationCount = unreadNotificationCount,
                            onToggleNotificationAlerts = onToggleNotificationAlerts,
                            onOpenNotificationAccess = onOpenNotificationAccess,
                            onTestNotificationAlert = onTestNotificationAlert,
                            initialSection = initialSection,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.62f)
                        )
                    }
                }
            }
        }
    }

    if (showDisclaimerDialog) {
        DisclaimerDialog(
            currentVersionName = otaState.currentVersionName,
            currentReleaseInfo = otaState.currentReleaseInfo,
            outcome = otaState.outcome,
            isChecking = otaState.isChecking,
            hasUpdateAvailable = otaState.hasUpdateAvailable,
            onOpenUpdates = {
                showDisclaimerDialog = false
                showUpdatesDialog = true
                if (otaState.outcome == null && !otaState.isChecking) {
                    onCheckForUpdates()
                }
            },
            onDismiss = { showDisclaimerDialog = false },
        )
    }

    if (showUpdatesDialog) {
        UpdatesDialog(
            otaState = otaState,
            onCheckNow = onCheckForUpdates,
            onToggleAutoCheck = onToggleAutoCheck,
            onToggleIncludePrereleases = onToggleIncludePrereleases,
            onDownloadAndInstall = onDownloadAndInstallUpdate,
            onCancelDownload = onCancelDownload,
            onOpenReleasePage = onOpenReleasePage,
            onGrantInstallPermission = onGrantInstallPermission,
            onDismiss = { showUpdatesDialog = false },
        )
    }
}

/**
 * Interactive preview card embedding [com.gocalsd.eyesUpLive.GhostEyePreview] alongside top-bar
 * actions to expand fullscreen, inspect app info/disclaimer, or open OTA updates (with an
 * indicator badge when [OtaUiState.hasUpdateAvailable] is true).
 */
@Composable
private fun PreviewCard(
    settings: GhostSettings,
    otaState: OtaUiState,
    onExpandPreview: () -> Unit,
    onShowDisclaimer: () -> Unit,
    onShowUpdates: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            GhostEyePreview(
                settings = settings,
                modifier = Modifier.fillMaxSize()
            )
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 16.dp, top = 16.dp, end = 68.dp, bottom = 16.dp)
            ) {
                Text(
                    text = "Eyes Up Live",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val gazeLead = if (settings.eyeTrackingEnabled) {
                    "Tilt phone to meet gaze"
                } else {
                    "Drag to look"
                }
                Text(
                    text = when (settings.shellEffect) {
                        ShellEffect.RUST -> "$gazeLead • Shake device to shed rust"
                        ShellEffect.FROST -> "$gazeLead • Shake device to shatter ice"
                        ShellEffect.ELECTRICAL_SURGE -> "$gazeLead • Shake device to flare surge"
                        ShellEffect.COSMIC -> "$gazeLead • Shake device for stardust"
                        ShellEffect.FLORA -> "$gazeLead • Shake device to scatter petals"
                        ShellEffect.SOLAR -> "$gazeLead • Shake device to flare solar flames"
                        ShellEffect.NONE -> "$gazeLead • Move phone to flare"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val disclaimerDescription = stringResource(R.string.disclaimer_button_description)
            val iconTint = MaterialTheme.colorScheme.onSecondaryContainer
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
            ) {
                FilledTonalIconButton(
                    onClick = onShowDisclaimer,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                        contentColor = iconTint,
                    ),
                    modifier = Modifier.semantics { contentDescription = disclaimerDescription },
                ) {
                    InfoBadgeIcon(
                        tint = iconTint,
                        modifier = Modifier.size(20.dp),
                    )
                }
                if (otaState.hasUpdateAvailable) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .border(1.dp, MaterialTheme.colorScheme.surfaceContainerLow, CircleShape),
                    )
                }
            }
            val latestRelease = otaState.latestAvailableRelease
            val updatePillLabel = when {
                otaState.isChecking -> "Checking…"
                latestRelease != null -> {
                    val verLabel = latestRelease.parsedVersion?.normalizedString ?: latestRelease.tagName
                    "Update v$verLabel"
                }
                else -> "v${otaState.currentVersionName}"
            }
            FilledTonalButton(
                onClick = onShowUpdates,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                colors = if (otaState.hasUpdateAvailable) {
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                } else {
                    ButtonDefaults.filledTonalButtonColors()
                },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp),
            ) {
                Text(
                    text = updatePillLabel,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            FilledTonalButton(
                onClick = onExpandPreview,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
            ) {
                Text("Full preview")
            }
        }
    }
}

@Composable
private fun InfoBadgeIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.1f
        val radius = (size.minDimension - strokeWidth) / 2f
        drawCircle(
            color = tint,
            radius = radius,
            style = Stroke(width = strokeWidth),
        )
        // Dot of "i"
        drawCircle(
            color = tint,
            radius = strokeWidth * 0.68f,
            center = Offset(size.width / 2f, size.height * 0.31f),
        )
        // Stem of "i"
        drawLine(
            color = tint,
            start = Offset(size.width / 2f, size.height * 0.46f),
            end = Offset(size.width / 2f, size.height * 0.72f),
            strokeWidth = strokeWidth * 1.15f,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Minimal vector share glyph (three connected nodes) used in the About dialog's share action.
 */
@Composable
private fun ShareBadgeIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val dotRadius = minOf(w, h) * 0.145f
        val strokeWidth = minOf(w, h) * 0.10f
        val left = Offset(w * 0.22f, h * 0.50f)
        val topRight = Offset(w * 0.76f, h * 0.22f)
        val bottomRight = Offset(w * 0.76f, h * 0.78f)
        drawLine(
            color = color,
            start = left,
            end = topRight,
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = left,
            end = bottomRight,
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        drawCircle(color = color, radius = dotRadius, center = left)
        drawCircle(color = color, radius = dotRadius, center = topRight)
        drawCircle(color = color, radius = dotRadius, center = bottomRight)
    }
}

/**
 * About and legal disclaimer dialog showing the installed version name, live GitHub download count
 * for the matching release ([currentReleaseInfo]), creator & Google Play developer links, a share
 * action for the current release direct download, legal attribution notice, and a shortcut to
 * [UpdatesDialog].
 */
@Composable
private fun DisclaimerDialog(
    currentVersionName: String,
    currentReleaseInfo: CurrentReleaseInfo,
    outcome: UpdateCheckOutcome?,
    isChecking: Boolean,
    hasUpdateAvailable: Boolean,
    onOpenUpdates: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val linkColor = MaterialTheme.colorScheme.primary
    val creatorPrefix = stringResource(R.string.disclaimer_creator_prefix)
    val creatorBrand = stringResource(R.string.disclaimer_creator_brand)
    val creatorUrl = stringResource(R.string.disclaimer_creator_url)
    val playStorePrefix = stringResource(R.string.disclaimer_play_store_prefix)
    val playStoreLabel = stringResource(R.string.disclaimer_play_store_label)
    val playStoreUrl = stringResource(R.string.disclaimer_play_store_url)
    val shareChooserTitle = stringResource(R.string.disclaimer_share_chooser_title)

    fun buildExternalLinkText(prefix: String, label: String, url: String) =
        buildAnnotatedString {
            append(prefix.trimEnd())
            append(' ')
            withLink(
                LinkAnnotation.Url(
                    url = url,
                    styles = TextLinkStyles(
                        style = SpanStyle(
                            color = linkColor,
                            fontWeight = FontWeight.Medium,
                            textDecoration = TextDecoration.Underline,
                        ),
                    ),
                    linkInteractionListener = {
                        try {
                            uriHandler.openUri(url)
                        } catch (_: Exception) {
                            // Ignore if no browser or Play Store activity can handle the URL.
                        }
                    },
                ),
            ) {
                append(label)
            }
        }

    val creatorText = remember(creatorPrefix, creatorBrand, creatorUrl, linkColor) {
        buildExternalLinkText(creatorPrefix, creatorBrand, creatorUrl)
    }
    val playStoreText = remember(playStorePrefix, playStoreLabel, playStoreUrl, linkColor) {
        buildExternalLinkText(playStorePrefix, playStoreLabel, playStoreUrl)
    }

    val downloadsText = when {
        currentReleaseInfo is CurrentReleaseInfo.Loaded ->
            "Current release downloads: ${OtaUpdater.formatCount(currentReleaseInfo.release.totalDownloadCount)}"
        currentReleaseInfo is CurrentReleaseInfo.Loading || isChecking ->
            "Current release downloads: Checking GitHub…"
        currentReleaseInfo is CurrentReleaseInfo.NotFound ->
            "Current release downloads: Not published on GitHub yet"
        currentReleaseInfo is CurrentReleaseInfo.Unavailable ->
            "Current release downloads: Unavailable"
        else ->
            "Current release downloads: —"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = stringResource(R.string.disclaimer_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.disclaimer_app_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = creatorText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = playStoreText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Installed version: v$currentVersionName",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = downloadsText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalButton(
                    onClick = {
                        val payload = OtaUpdater.buildShareReleasePayload(
                            currentVersionName = currentVersionName,
                            currentReleaseInfo = currentReleaseInfo,
                            outcome = outcome,
                        )
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, payload.subject)
                            putExtra(Intent.EXTRA_TEXT, payload.message)
                        }
                        try {
                            context.startActivity(Intent.createChooser(shareIntent, shareChooserTitle))
                        } catch (_: Exception) {
                            // Ignore if no share target is available.
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ShareBadgeIcon(
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.disclaimer_share_release))
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.disclaimer_legal_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onOpenUpdates) {
                Text(if (hasUpdateAvailable) "Update available" else "Check for updates")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.disclaimer_close))
            }
        },
    )
}

/**
 * Modal OTA update manager UI presenting update check status, release notes, recent release
 * history with download counts, auto-check / pre-release toggles, download progress, and install
 * permission actions backed by [OtaUpdater].
 */
@Composable
private fun UpdatesDialog(
    otaState: OtaUiState,
    onCheckNow: () -> Unit,
    onToggleAutoCheck: (Boolean) -> Unit,
    onToggleIncludePrereleases: (Boolean) -> Unit,
    onDownloadAndInstall: (GitHubRelease) -> Unit,
    onCancelDownload: () -> Unit,
    onOpenReleasePage: (String) -> Unit,
    onGrantInstallPermission: () -> Unit,
    onDismiss: () -> Unit,
) {
    val outcome = otaState.outcome
    val currentVersion = outcome?.currentVersion ?: AppVersion.parseOrNull(otaState.currentVersionName)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "App updates",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Installed: v${otaState.currentVersionName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        when {
                            otaState.isChecking -> {
                                Text(
                                    text = "Checking GitHub releases…",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                )
                            }

                            outcome is UpdateCheckOutcome.UpdateAvailable -> {
                                val release = outcome.latestRelease
                                val apk = release.apkAsset
                                Text(
                                    text = "Update available: ${release.tagName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                val dateStr = OtaUpdater.formatPublishedDate(release.publishedAt)
                                val metaParts = buildList {
                                    if (release.displayTitle != release.tagName) add(release.displayTitle)
                                    if (dateStr.isNotEmpty()) add(dateStr)
                                    if (apk != null) {
                                        val sizeLabel = OtaUpdater.formatByteSize(apk.sizeBytes)
                                        if (sizeLabel.isNotEmpty()) add(sizeLabel)
                                    }
                                }
                                if (metaParts.isNotEmpty()) {
                                    Text(
                                        text = metaParts.joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (release.body.isNotBlank()) {
                                    ReleaseChangelogBox(changelog = release.body)
                                }
                                if (otaState.isDownloading) {
                                    val progress = if (otaState.totalBytes > 0L) {
                                        (otaState.downloadedBytes.toFloat() / otaState.totalBytes.toFloat())
                                            .coerceIn(0f, 1f)
                                    } else {
                                        null
                                    }
                                    if (progress != null) {
                                        LinearProgressIndicator(
                                            progress = { progress },
                                            modifier = Modifier.fillMaxWidth(),
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            modifier = Modifier.fillMaxWidth(),
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        )
                                    }
                                    val downloadedLabel = OtaUpdater.formatByteSize(otaState.downloadedBytes)
                                    val totalLabel = OtaUpdater.formatByteSize(otaState.totalBytes)
                                    Text(
                                        text = if (totalLabel.isNotEmpty()) {
                                            "Downloading $downloadedLabel / $totalLabel"
                                        } else {
                                            "Downloading update…"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedButton(
                                        onClick = onCancelDownload,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text("Cancel download")
                                    }
                                } else {
                                    if (otaState.needsInstallPermission) {
                                        Text(
                                            text = "Allow app installs from EyesUpLive in Android settings to install the downloaded APK.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Button(
                                            onClick = onGrantInstallPermission,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text("Allow installs in Settings")
                                        }
                                    } else if (apk != null) {
                                        Button(
                                            onClick = { onDownloadAndInstall(release) },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text("Download & install")
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenReleasePage(release.htmlUrl) },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text("Open release on GitHub")
                                    }
                                }
                                if (!otaState.downloadError.isNullOrBlank()) {
                                    Text(
                                        text = otaState.downloadError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }

                            outcome is UpdateCheckOutcome.UpToDate -> {
                                Text(
                                    text = "You're up to date",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Latest release ${outcome.latestRelease.tagName} matches or precedes v${otaState.currentVersionName}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (outcome.latestRelease.body.isNotBlank()) {
                                    ReleaseChangelogBox(
                                        changelog = outcome.latestRelease.body,
                                        maxHeight = 140.dp,
                                    )
                                }
                            }

                            outcome is UpdateCheckOutcome.NoReleasesFound -> {
                                Text(
                                    text = "No published releases yet",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "No matching GitHub releases were found for ${OtaUpdater.GITHUB_OWNER}/${OtaUpdater.GITHUB_REPO}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            outcome is UpdateCheckOutcome.Error -> {
                                Text(
                                    text = "Update check failed",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                Text(
                                    text = outcome.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            else -> {
                                Text(
                                    text = "Tap Check now to compare your installed version against recent GitHub releases.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .toggleable(
                                value = otaState.autoCheckEnabled,
                                role = Role.Switch,
                                onValueChange = onToggleAutoCheck,
                            )
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Check on startup",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Switch(
                            checked = otaState.autoCheckEnabled,
                            onCheckedChange = null,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .toggleable(
                                value = otaState.includePrereleases,
                                role = Role.Switch,
                                onValueChange = onToggleIncludePrereleases,
                            )
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Include pre-releases",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Switch(
                            checked = otaState.includePrereleases,
                            onCheckedChange = null,
                        )
                    }
                }

                val recentReleases = outcome?.recentReleases.orEmpty()
                if (recentReleases.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Recent releases",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recentReleases.take(5).forEach { release ->
                            val relation = release.relationTo(currentVersion)
                            val badgeText = when (relation) {
                                VersionRelation.NEWER -> "Newer"
                                VersionRelation.CURRENT -> "Installed"
                                VersionRelation.OLDER -> "Older"
                                VersionRelation.UNKNOWN -> "Release"
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenReleasePage(release.htmlUrl) },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = release.displayTitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val dateStr = OtaUpdater.formatPublishedDate(release.publishedAt)
                                        val sub = buildList {
                                            if (release.tagName.isNotBlank()) add(release.tagName)
                                            if (dateStr.isNotEmpty()) add(dateStr)
                                            if (release.isPrerelease) add("Pre-release")
                                        }.joinToString(" • ")
                                        if (sub.isNotEmpty()) {
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = when (relation) {
                                            VersionRelation.NEWER -> MaterialTheme.colorScheme.primaryContainer
                                            VersionRelation.CURRENT -> MaterialTheme.colorScheme.secondaryContainer
                                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                    ) {
                                        Text(
                                            text = badgeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when (relation) {
                                                VersionRelation.NEWER -> MaterialTheme.colorScheme.onPrimaryContainer
                                                VersionRelation.CURRENT -> MaterialTheme.colorScheme.onSecondaryContainer
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onCheckNow,
                enabled = !otaState.isChecking && !otaState.isDownloading,
            ) {
                Text("Check now")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.disclaimer_close))
            }
        },
    )
}

/**
 * Scrollable changelog container with a subtle Material 3 vertical scrollbar and bottom scroll
 * fade so long GitHub release notes remain readable inside [UpdatesDialog] without truncation.
 */
@Composable
private fun ReleaseChangelogBox(
    changelog: String,
    modifier: Modifier = Modifier,
    maxHeight: Dp = 180.dp,
) {
    val scrollState = rememberScrollState()
    val canScroll = scrollState.maxValue > 0
    val thumbColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
    val containerColor = MaterialTheme.colorScheme.surfaceContainer

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(
                        start = 10.dp,
                        top = 8.dp,
                        bottom = 8.dp,
                        end = if (canScroll) 16.dp else 10.dp,
                    ),
            ) {
                Text(
                    text = changelog,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (canScroll) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val trackWidth = 3.dp.toPx()
                    val endPadding = 5.dp.toPx()
                    val verticalPadding = 8.dp.toPx()
                    val trackHeight = (size.height - verticalPadding * 2f).coerceAtLeast(1f)
                    val totalContent = size.height + scrollState.maxValue.toFloat()
                    val thumbHeight = (trackHeight * (size.height / totalContent))
                        .coerceIn(20.dp.toPx(), trackHeight)
                    val scrollFraction = (scrollState.value.toFloat() / scrollState.maxValue.toFloat())
                        .coerceIn(0f, 1f)
                    val thumbTop = verticalPadding + (trackHeight - thumbHeight) * scrollFraction
                    val trackX = size.width - endPadding - trackWidth
                    val radius = CornerRadius(trackWidth / 2f, trackWidth / 2f)

                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(trackX, verticalPadding),
                        size = Size(trackWidth, trackHeight),
                        cornerRadius = radius,
                    )
                    drawRoundRect(
                        color = thumbColor,
                        topLeft = Offset(trackX, thumbTop),
                        size = Size(trackWidth, thumbHeight),
                        cornerRadius = radius,
                    )
                }

                if (scrollState.canScrollForward) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(20.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, containerColor),
                                ),
                            ),
                    )
                }
            }
        }
    }
}

private enum class SettingsSection(val label: String) {
    EYE("Eye"),
    SHELL("Shell"),
    EFFECTS("Effects"),
    BACKGROUND("Backdrop"),
}

/**
 * Tabbed configuration panel rendering the controls for the selected [SettingsSection] (`EYE`,
 * `SHELL`, `EFFECTS`, or `BACKGROUND`) and bottom reset / apply-wallpaper action buttons.
 */
@Composable
private fun SettingsAndActionsColumn(
    settings: GhostSettings,
    onUpdateSettings: ((GhostSettings) -> GhostSettings) -> Unit,
    onResetSettings: () -> Unit,
    onSetWallpaper: () -> Unit,
    onChooseBackground: () -> Unit,
    onRemoveBackground: () -> Unit,
    onSyncMaterialWallpaper: () -> Unit,
    isApplyingWallpaper: Boolean,
    backgroundStatusMessage: String?,
    onOpenAppSettings: () -> Unit,
    notificationAlertStatus: NotificationAlertStatus,
    unreadNotificationCount: Int,
    onToggleNotificationAlerts: (Boolean) -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onTestNotificationAlert: () -> Unit,
    modifier: Modifier = Modifier,
    initialSection: SettingsSection = SettingsSection.EYE,
) {
    val isModified = settings != GhostSettings()
    var activeSection by rememberSaveable { mutableStateOf(initialSection) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                PrimaryScrollableTabRow(
                    selectedTabIndex = activeSection.ordinal,
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.primary,
                    edgePadding = 16.dp,
                    divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) },
                ) {
                    SettingsSection.entries.forEach { section ->
                        Tab(
                            selected = activeSection == section,
                            onClick = { activeSection = section },
                            text = { Text(section.label, maxLines = 1, softWrap = false) },
                            selectedContentColor = MaterialTheme.colorScheme.primary,
                            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clipToBounds()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (activeSection) {
                        SettingsSection.EYE -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Ghost gender",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = settings.ghostGender.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                SingleChoiceSegmentedButtonRow(
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    val genders = GhostGender.entries
                                    genders.forEachIndexed { index, genderOption ->
                                        SegmentedButton(
                                            selected = settings.ghostGender == genderOption,
                                            onClick = {
                                                onUpdateSettings { it.copy(ghostGender = genderOption) }
                                            },
                                            shape = SegmentedButtonDefaults.itemShape(
                                                index = index,
                                                count = genders.size,
                                            ),
                                            colors = SegmentedButtonDefaults.colors(
                                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                activeBorderColor = MaterialTheme.colorScheme.primary,
                                                inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                            ),
                                            icon = {},
                                        ) {
                                            Text(
                                                text = genderOption.label,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            ColorSection(
                                title = "Eye color",
                                subtitle = "Core lens and gyro flare tint",
                                swatchGroupLabel = "Eye color",
                                presets = GhostSettings.PRESET_COLORS,
                                colorInt = settings.eyeColor,
                                onColorChange = { color ->
                                    onUpdateSettings { it.copy(eyeColor = color) }
                                }
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .toggleable(
                                        value = settings.eyeFocusFlareEnabled,
                                        role = Role.Switch,
                                        onValueChange = { enabled ->
                                            onUpdateSettings { it.copy(eyeFocusFlareEnabled = enabled) }
                                        }
                                    )
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = "Retina focus & flare",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Randomly adjusts focus and flares the eye",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = settings.eyeFocusFlareEnabled,
                                    onCheckedChange = null
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .toggleable(
                                        value = settings.eyeStretchEnabled,
                                        role = Role.Switch,
                                        onValueChange = { enabled ->
                                            onUpdateSettings { it.copy(eyeStretchEnabled = enabled) }
                                        }
                                    )
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = "Retina stretch",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Separates the retina halves as if stretching",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = settings.eyeStretchEnabled,
                                    onCheckedChange = null
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            val sensorContext = LocalContext.current
                            val sensorCapabilities = remember(sensorContext) {
                                SensorGazeCapabilities.inspect(sensorContext)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .toggleable(
                                        value = settings.eyeTrackingEnabled,
                                        role = Role.Switch,
                                        onValueChange = { enabled ->
                                            onUpdateSettings { it.copy(eyeTrackingEnabled = enabled) }
                                        },
                                    )
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = "Motion gaze",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Keeps eye contact on tilt, peeks on proximity & adapts to light",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = settings.eyeTrackingEnabled,
                                    onCheckedChange = null,
                                )
                            }

                            AnimatedVisibility(
                                visible = settings.eyeTrackingEnabled,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut(),
                            ) {
                                SensorGazeStatusBanner(
                                    capabilities = sensorCapabilities,
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .toggleable(
                                        value = settings.notificationAlertsEnabled,
                                        role = Role.Switch,
                                        onValueChange = onToggleNotificationAlerts,
                                    )
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = "Incoming transmissions",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Glance up, flare & pulse beacon on new notifications",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = settings.notificationAlertsEnabled,
                                    onCheckedChange = null,
                                )
                            }

                            val showNotifStatus = settings.notificationAlertsEnabled ||
                                notificationAlertStatus == NotificationAlertStatus.NEEDS_NOTIFICATION_ACCESS
                            AnimatedVisibility(
                                visible = showNotifStatus,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut(),
                            ) {
                                NotificationAlertsStatusBanner(
                                    status = notificationAlertStatus,
                                    unreadCount = unreadNotificationCount,
                                    onOpenNotificationAccess = onOpenNotificationAccess,
                                    onOpenAppSettings = onOpenAppSettings,
                                    onTestAlert = onTestNotificationAlert,
                                )
                            }
                        }

                        SettingsSection.SHELL -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Shell style",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = settings.shellStyle.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    GhostShellStyle.entries.forEach { styleOption ->
                                        val isSelected = settings.shellStyle == styleOption
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                onUpdateSettings { it.copy(shellStyle = styleOption) }
                                            },
                                            label = {
                                                Text(
                                                    text = styleOption.label,
                                                    maxLines = 1,
                                                )
                                            },
                                            leadingIcon = {
                                                ShellStyleGlyph(
                                                    style = styleOption,
                                                    tint = if (isSelected) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                )
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = isSelected,
                                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                                selectedBorderColor = MaterialTheme.colorScheme.primary,
                                            ),
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Ghost size",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = settings.ghostSize.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                SingleChoiceSegmentedButtonRow(
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    val sizes = GhostSize.entries
                                    sizes.forEachIndexed { index, sizeOption ->
                                        SegmentedButton(
                                            selected = settings.ghostSize == sizeOption,
                                            onClick = {
                                                onUpdateSettings { it.copy(ghostSize = sizeOption) }
                                            },
                                            shape = SegmentedButtonDefaults.itemShape(
                                                index = index,
                                                count = sizes.size,
                                            ),
                                            colors = SegmentedButtonDefaults.colors(
                                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                activeBorderColor = MaterialTheme.colorScheme.primary,
                                                inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                            ),
                                            icon = {},
                                        ) {
                                            Text(
                                                text = sizeOption.label,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .toggleable(
                                        value = settings.unlockFlareEnabled,
                                        role = Role.Switch,
                                        onValueChange = { enabled ->
                                            onUpdateSettings { it.copy(unlockFlareEnabled = enabled) }
                                        },
                                    )
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = "Flare on unlock",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Flare the Ghost open when unlocking the screen",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = settings.unlockFlareEnabled,
                                    onCheckedChange = null,
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            ColorSection(
                                title = "Shell primary",
                                subtitle = "Main armor plates and wings",
                                swatchGroupLabel = "Shell primary",
                                presets = GhostSettings.SHELL_PRESET_COLORS,
                                allowBrightness = true,
                                colorInt = settings.shellPrimaryColor,
                                onColorChange = { color ->
                                    onUpdateSettings { it.copy(shellPrimaryColor = color) }
                                }
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            ColorSection(
                                title = "Shell secondary",
                                subtitle = settings.shellStyle.secondaryAccentDescription,
                                swatchGroupLabel = "Shell secondary",
                                presets = GhostSettings.SHELL_PRESET_COLORS,
                                allowBrightness = true,
                                colorInt = settings.shellSecondaryColor,
                                onColorChange = { color ->
                                    onUpdateSettings { it.copy(shellSecondaryColor = color) }
                                },
                                trailingAction = if (settings.shellSecondaryColor != settings.shellPrimaryColor) {
                                    {
                                        TextButton(
                                            onClick = {
                                                onUpdateSettings {
                                                    it.copy(shellSecondaryColor = it.shellPrimaryColor)
                                                }
                                            }
                                        ) {
                                            Text("Match primary")
                                        }
                                    }
                                } else {
                                    null
                                }
                            )
                        }

                        SettingsSection.EFFECTS -> {
                            EffectDropdownField(
                                title = "Shell effect",
                                selectedLabel = settings.shellEffect.label,
                                selectedDescription = settings.shellEffect.description,
                                options = ShellEffect.entries,
                                optionLabel = { it.label },
                                optionDescription = { it.description },
                                isSelected = { it == settings.shellEffect },
                                onSelect = { effect ->
                                    onUpdateSettings { it.copy(shellEffect = effect) }
                                }
                            )

                            AnimatedVisibility(
                                visible = settings.shellEffect != ShellEffect.NONE,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    val effectNote = when (settings.shellEffect) {
                                        ShellEffect.RUST -> "Rust builds up over time, slowing movement and animations. Shake your phone to knock the rust off and revive the Ghost."
                                        ShellEffect.FROST -> "Frost and ice build up faster when cool and slow movement. If internal device temperature rises above average, ice breaks off on its own, refuses to form when hot, and stresses the retina. Shake to shatter ice."
                                        ShellEffect.ELECTRICAL_SURGE -> "Angular energy webs crackle along the shell in your eye color. Shake to flare spikes outward, or charge your device to supercharge flares into an overcharged dynamo burst."
                                        ShellEffect.COSMIC -> "Deep cosmos and nebula clouds fill the shell. Shake your phone to flare the galaxy core and scatter stardust."
                                        ShellEffect.FLORA -> "Lush moss, curling vines, leaves, and blossoms grow across the shell. Shake your phone to sway the foliage and scatter petals."
                                        ShellEffect.SOLAR -> "Solar flames radiate around the shell while glowing scorch marks ignite and char the armor. Shake your phone to erupt an intense solar burst."
                                        ShellEffect.NONE -> ""
                                    }
                                    Text(
                                        text = effectNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            EffectDropdownField(
                                title = "Eye effect",
                                selectedLabel = settings.eyeEffect.label,
                                selectedDescription = settings.eyeEffect.description,
                                options = EyeEffect.entries,
                                optionLabel = { it.label },
                                optionDescription = { it.description },
                                isSelected = { it == settings.eyeEffect },
                                onSelect = { effect ->
                                    onUpdateSettings { it.copy(eyeEffect = effect) }
                                }
                            )

                            AnimatedVisibility(
                                visible = settings.eyeEffect != EyeEffect.NONE,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                ColorSection(
                                    title = "Effect color",
                                    subtitle = "${settings.eyeEffect.label} tint",
                                    swatchGroupLabel = "Effect color",
                                    presets = GhostSettings.PRESET_COLORS,
                                    colorInt = settings.eyeEffectColor,
                                    onColorChange = { color ->
                                        onUpdateSettings { it.copy(eyeEffectColor = color) }
                                    },
                                    trailingAction = if (settings.eyeEffectColor != settings.eyeColor) {
                                        {
                                            TextButton(
                                                onClick = {
                                                    onUpdateSettings { it.copy(eyeEffectColor = it.eyeColor) }
                                                }
                                            ) {
                                                Text("Match eye")
                                            }
                                        }
                                    } else {
                                        null
                                    }
                                )
                            }
                        }

                        SettingsSection.BACKGROUND -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Custom background",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = if (settings.hasCustomBackground) {
                                            "Custom photo active behind the Ghost"
                                        } else {
                                            "Pick a photo from your library to display behind the Ghost"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    FilledTonalButton(
                                        onClick = onChooseBackground,
                                        enabled = !isApplyingWallpaper,
                                        modifier = Modifier.weight(1f).height(48.dp),
                                    ) {
                                        Text(
                                            if (settings.hasCustomBackground) "Change photo" else "Choose photo",
                                        )
                                    }
                                    if (settings.hasCustomBackground) {
                                        OutlinedButton(
                                            onClick = onRemoveBackground,
                                            enabled = !isApplyingWallpaper,
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Text("Remove")
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .toggleable(
                                        value = settings.backgroundBlurEnabled,
                                        enabled = settings.hasCustomBackground,
                                        role = Role.Switch,
                                        onValueChange = { enabled ->
                                            onUpdateSettings { it.copy(backgroundBlurEnabled = enabled) }
                                        },
                                    )
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = "Background blur",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (settings.hasCustomBackground) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                    Text(
                                        text = "Soften the background photo for clearer contrast",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = settings.backgroundBlurEnabled,
                                    enabled = settings.hasCustomBackground,
                                    onCheckedChange = null,
                                )
                            }

                            AnimatedVisibility(
                                visible = settings.hasCustomBackground && settings.backgroundBlurEnabled,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically(),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Blur intensity",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = "${(settings.backgroundBlurIntensity * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Slider(
                                        value = settings.backgroundBlurIntensity.coerceIn(0.05f, 1f),
                                        onValueChange = { intensity ->
                                            onUpdateSettings {
                                                it.copy(backgroundBlurIntensity = intensity.coerceIn(0.05f, 1f))
                                            }
                                        },
                                        valueRange = 0.05f..1f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = MaterialTheme.colorScheme.primary,
                                            activeTrackColor = MaterialTheme.colorScheme.primary,
                                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        ),
                                    )
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Material You color sync",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Your custom background is also applied as the normal system wallpaper and reported via WallpaperColors so Android generates dynamic Material colors from it.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (settings.hasCustomBackground) {
                                        TextButton(
                                            onClick = onSyncMaterialWallpaper,
                                            enabled = !isApplyingWallpaper,
                                        ) {
                                            Text("Apply as system wallpaper now")
                                        }
                                    }
                                    if (backgroundStatusMessage != null) {
                                        Text(
                                            text = backgroundStatusMessage,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isModified) {
                OutlinedButton(
                    onClick = onResetSettings,
                    enabled = !isApplyingWallpaper,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Reset")
                }
            }
            Button(
                onClick = onSetWallpaper,
                enabled = !isApplyingWallpaper,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .widthIn(max = 320.dp)
                    .fillMaxWidth()
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(if (isApplyingWallpaper) "Applying…" else "Set live wallpaper")
            }
        }
    }
}

@Composable
private fun ColorSection(
    title: String,
    subtitle: String,
    swatchGroupLabel: String,
    presets: List<Pair<String, Int>>,
    colorInt: Int,
    onColorChange: (Int) -> Unit,
    allowBrightness: Boolean = false,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    var hsvState by remember {
        val initial = FloatArray(3)
        AndroidColor.colorToHSV(colorInt, initial)
        mutableStateOf(Triple(initial[0], initial[1], initial[2]))
    }
    LaunchedEffect(colorInt) {
        val currentFromHsv = AndroidColor.HSVToColor(
            floatArrayOf(hsvState.first, hsvState.second, hsvState.third)
        )
        if (currentFromHsv != colorInt) {
            val parsed = FloatArray(3)
            AndroidColor.colorToHSV(colorInt, parsed)
            hsvState = Triple(parsed[0], parsed[1], parsed[2])
        }
    }
    val hue = hsvState.first
    val saturation = hsvState.second
    val brightness = if (allowBrightness) hsvState.third else 1f
    val currentColor = Color(colorInt)
    val hexLabel = String.format("#%06X", 0xFFFFFF and colorInt)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(currentColor)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                trailingAction?.invoke()
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = hexLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            presets.forEach { (name, presetColor) ->
                val isSelected = presetColor == colorInt
                ColorSwatchButton(
                    name = "$swatchGroupLabel: $name",
                    color = Color(presetColor),
                    selected = isSelected,
                    onClick = { onColorChange(presetColor) }
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hue",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${hue.toInt()}°",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 4.dp)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xffff0000),
                                Color(0xffffff00),
                                Color(0xff00ff00),
                                Color(0xff00ffff),
                                Color(0xff0000ff),
                                Color(0xffff00ff),
                                Color(0xffff0000),
                            )
                        )
                    )
            )
            Slider(
                value = hue,
                onValueChange = { newHue ->
                    val adjustedSaturation = if (saturation < 0.08f) 0.75f else saturation
                    val adjustedBrightness = if (allowBrightness && brightness < 0.08f) 0.85f else brightness
                    hsvState = Triple(newHue, adjustedSaturation, adjustedBrightness)
                    onColorChange(
                        AndroidColor.HSVToColor(
                            floatArrayOf(newHue, adjustedSaturation, adjustedBrightness)
                        )
                    )
                },
                valueRange = 0f..360f,
                colors = SliderDefaults.colors(
                    thumbColor = currentColor,
                    activeTrackColor = currentColor,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Saturation",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${(saturation * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Slider(
                value = if (allowBrightness) saturation.coerceIn(0f, 1f) else saturation.coerceIn(0.05f, 1f),
                onValueChange = { newSaturation ->
                    val adjustedBrightness = if (allowBrightness && brightness < 0.08f) 0.85f else brightness
                    hsvState = Triple(hue, newSaturation, adjustedBrightness)
                    onColorChange(
                        AndroidColor.HSVToColor(
                            floatArrayOf(hue, newSaturation, adjustedBrightness)
                        )
                    )
                },
                valueRange = if (allowBrightness) 0f..1f else 0.05f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = currentColor,
                    activeTrackColor = currentColor,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            )
        }

        if (allowBrightness) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Brightness",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${(brightness * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 4.dp)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Black,
                                    Color(AndroidColor.HSVToColor(floatArrayOf(hue, saturation, 1f))),
                                )
                            )
                        )
                )
                Slider(
                    value = brightness.coerceIn(0f, 1f),
                    onValueChange = { newBrightness ->
                        hsvState = Triple(hue, saturation, newBrightness)
                        onColorChange(
                            AndroidColor.HSVToColor(
                                floatArrayOf(hue, saturation, newBrightness)
                            )
                        )
                    },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = currentColor,
                        activeTrackColor = currentColor,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                )
            }
        }
    }
}

@Composable
private fun SensorGazeStatusBanner(
    capabilities: SensorGazeCapabilities,
) {
    val dotColor = if (capabilities.hasAnySensor) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.error
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 5.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = capabilities.summaryLabel(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun NotificationAlertsStatusBanner(
    status: NotificationAlertStatus,
    unreadCount: Int,
    onOpenNotificationAccess: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onTestAlert: () -> Unit,
) {
    val dotColor = when (status) {
        NotificationAlertStatus.CONNECTED -> MaterialTheme.colorScheme.primary
        NotificationAlertStatus.CONNECTING -> MaterialTheme.colorScheme.secondary
        NotificationAlertStatus.NEEDS_NOTIFICATION_ACCESS -> Color(0xffffb347)
        NotificationAlertStatus.OFF -> MaterialTheme.colorScheme.outline
    }
    val statusText = when (status) {
        NotificationAlertStatus.CONNECTED -> {
            val countLabel = when (unreadCount) {
                0 -> "All clear"
                1 -> "1 unread transmission"
                else -> "$unreadCount unread transmissions"
            }
            "Notification listener active ($countLabel). Only alert status is observed — message text is never read."
        }
        NotificationAlertStatus.CONNECTING ->
            "Connecting to system notification listener…"
        NotificationAlertStatus.NEEDS_NOTIFICATION_ACCESS -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                "Grant Notification Access so Ghost can detect incoming alerts (no text is ever read). On Android 13+, if the switch is restricted, open App Info ▸ ⋮ ▸ Allow restricted settings first."
            } else {
                "Grant Notification Access so Ghost can detect incoming alerts (message text is never read)."
            }
        }
        NotificationAlertStatus.OFF ->
            "Incoming transmission alerts are off."
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 5.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                when (status) {
                    NotificationAlertStatus.NEEDS_NOTIFICATION_ACCESS -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            TextButton(
                                onClick = onOpenAppSettings,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text("App Info")
                            }
                        }
                        TextButton(
                            onClick = onOpenNotificationAccess,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            Text("Grant Access")
                        }
                    }
                    NotificationAlertStatus.CONNECTED,
                    NotificationAlertStatus.CONNECTING,
                    -> {
                        TextButton(
                            onClick = onTestAlert,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            Text("Test alert")
                        }
                    }
                    NotificationAlertStatus.OFF -> Unit
                }
            }
        }
    }
}

@Composable
private fun ColorSwatchButton(
    name: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val ringColor = MaterialTheme.colorScheme.onSurface
    val checkColor = if (color.luminance() > 0.5f) Color(0xff041017) else Color.White

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = name
                this.selected = selected
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(if (selected) 36.dp else 32.dp)
                .clip(CircleShape)
                .background(color)
                .then(
                    if (selected) {
                        Modifier.border(2.5.dp, ringColor, CircleShape)
                    } else {
                        Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Canvas(modifier = Modifier.size(16.dp)) {
                    drawLine(
                        color = checkColor,
                        start = Offset(size.width * 0.2f, size.height * 0.54f),
                        end = Offset(size.width * 0.43f, size.height * 0.76f),
                        strokeWidth = 2.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = checkColor,
                        start = Offset(size.width * 0.43f, size.height * 0.76f),
                        end = Offset(size.width * 0.82f, size.height * 0.28f),
                        strokeWidth = 2.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> EffectDropdownField(
    title: String,
    selectedLabel: String,
    selectedDescription: String,
    options: List<T>,
    optionLabel: (T) -> String,
    optionDescription: (T) -> String,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded },
            modifier = Modifier
                .widthIn(max = 488.dp)
                .fillMaxWidth()
        ) {
            OutlinedTextField(
                value = selectedLabel,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                supportingText = { Text(selectedDescription) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                options.forEach { option ->
                    val selected = isSelected(option)
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    text = optionLabel(option),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    text = optionDescription(option),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        onClick = {
                            onSelect(option)
                            expanded = false
                        },
                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                    )
                }
            }
        }
    }
}

@Composable
private fun ShellStyleGlyph(
    style: GhostShellStyle,
    tint: Color,
) {
    Canvas(modifier = Modifier.size(16.dp)) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val r = size.minDimension * 0.42f
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        when (style) {
            GhostShellStyle.CLASSIC -> {
                val p = Path().apply {
                    moveTo(cx, cy - r)
                    lineTo(cx + r, cy)
                    lineTo(cx, cy + r)
                    lineTo(cx - r, cy)
                    close()
                }
                drawPath(p, color = tint, style = stroke)
                drawCircle(color = tint, radius = r * 0.28f, center = Offset(cx, cy))
            }
            GhostShellStyle.SPHERE -> {
                drawCircle(color = tint, radius = r * 0.92f, center = Offset(cx, cy), style = stroke)
                drawCircle(color = tint, radius = r * 0.28f, center = Offset(cx, cy))
            }
            GhostShellStyle.HEX_BASTION -> {
                val p = Path().apply {
                    for (i in 0 until 6) {
                        val a = Math.toRadians((i * 60.0) - 90.0)
                        val px = cx + (kotlin.math.cos(a) * r).toFloat()
                        val py = cy + (kotlin.math.sin(a) * r).toFloat()
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                drawPath(p, color = tint, style = stroke)
                drawCircle(color = tint, radius = r * 0.26f, center = Offset(cx, cy))
            }
            GhostShellStyle.ASTROLABE -> {
                drawCircle(color = tint, radius = r * 0.96f, center = Offset(cx, cy), style = stroke)
                drawCircle(color = tint, radius = r * 0.62f, center = Offset(cx, cy), style = stroke)
                drawLine(color = tint, start = Offset(cx, cy - r * 1.1f), end = Offset(cx, cy - r * 0.62f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(cx, cy + r * 0.62f), end = Offset(cx, cy + r * 1.1f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawCircle(color = tint, radius = r * 0.22f, center = Offset(cx, cy))
            }
            GhostShellStyle.VALKYRIE -> {
                val p = Path().apply {
                    moveTo(cx - r * 0.95f, cy - r * 0.45f)
                    lineTo(cx, cy + r * 0.95f)
                    lineTo(cx + r * 0.95f, cy - r * 0.45f)
                    moveTo(cx - r * 0.55f, cy - r * 0.95f)
                    lineTo(cx, cy - r * 0.45f)
                    lineTo(cx + r * 0.55f, cy - r * 0.95f)
                }
                drawPath(p, color = tint, style = stroke)
                drawCircle(color = tint, radius = r * 0.24f, center = Offset(cx, cy))
            }
            GhostShellStyle.PRISM_MONOLITH -> {
                val top = Path().apply {
                    moveTo(cx, cy - r * 1.05f)
                    lineTo(cx + r * 0.38f, cy - r * 0.42f)
                    lineTo(cx - r * 0.38f, cy - r * 0.42f)
                    close()
                }
                val bot = Path().apply {
                    moveTo(cx, cy + r * 1.05f)
                    lineTo(cx + r * 0.38f, cy + r * 0.42f)
                    lineTo(cx - r * 0.38f, cy + r * 0.42f)
                    close()
                }
                drawPath(top, color = tint, style = stroke)
                drawPath(bot, color = tint, style = stroke)
                drawLine(color = tint, start = Offset(cx - r * 0.96f, cy), end = Offset(cx - r * 0.56f, cy), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(cx + r * 0.56f, cy), end = Offset(cx + r * 0.96f, cy), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawCircle(color = tint, radius = r * 0.22f, center = Offset(cx, cy))
            }
            GhostShellStyle.LUCENT_COWL -> {
                val cowl = Path().apply {
                    // Swept V-cowl peaks wrapping around the eye into a pointed gorget chin
                    moveTo(cx - r * 0.34f, cy - r * 0.52f)
                    lineTo(cx - r * 0.88f, cy - r * 0.95f)
                    lineTo(cx - r * 0.94f, cy + r * 0.24f)
                    lineTo(cx, cy + r * 1.02f)
                    lineTo(cx + r * 0.94f, cy + r * 0.24f)
                    lineTo(cx + r * 0.88f, cy - r * 0.95f)
                    lineTo(cx + r * 0.34f, cy - r * 0.52f)
                }
                drawPath(cowl, color = tint, style = stroke)
                drawCircle(color = tint, radius = r * 0.24f, center = Offset(cx, cy - r * 0.05f))
            }
        }
    }
}

@Preview(showBackground = true, name = "Ghost settings (default)")
@Composable
private fun GhostSettingsDefaultPreview() {
    GhostTheme {
        GhostWallpaperSetup()
    }
}

@Preview(showBackground = true, name = "Ghost settings (shell tab)")
@Composable
private fun GhostSettingsShellPreview() {
    GhostTheme {
        GhostWallpaperSetup(
            settings = GhostSettings(
                shellPrimaryColor = 0xffd63447.toInt(),
                shellSecondaryColor = 0xffffd166.toInt(),
            ),
            initialTabIndex = 1,
        )
    }
}

@Preview(showBackground = true, name = "Ghost settings (effects tab)")
@Composable
private fun GhostSettingsEffectsPreview() {
    GhostTheme {
        GhostWallpaperSetup(
            settings = GhostSettings(
                eyeColor = 0xffffb347.toInt(),
                eyeEffect = EyeEffect.ELECTRICAL_FIELD,
                eyeEffectColor = 0xffb366ff.toInt(),
                shellEffect = ShellEffect.RUST,
            ),
            initialTabIndex = 2,
        )
    }
}

@Preview(showBackground = true, name = "Ghost settings (sphere shell)")
@Composable
private fun GhostSettingsSpherePreview() {
    GhostTheme {
        GhostWallpaperSetup(
            settings = GhostSettings(
                shellStyle = GhostShellStyle.SPHERE,
            ),
            initialTabIndex = 1,
        )
    }
}
