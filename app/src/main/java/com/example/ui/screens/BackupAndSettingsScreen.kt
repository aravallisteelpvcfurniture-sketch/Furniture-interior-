package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.signOutFromGoogle
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.menuStringsFor
import com.example.reminders.BusinessProfile
import com.example.reminders.ReminderNotificationHelper
import com.example.reminders.ReminderSettings
import com.example.reminders.SilentReminderManager
import com.example.ui.components.BusinessLogoAvatar
import com.example.ui.components.RedNumericBadge
import com.example.ui.theme.ExpenseAmber
import com.example.ui.theme.SyncOnlineTeal
import com.example.util.formatDateTime
import com.example.viewmodel.ShopViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BackupAndSettingsScreen(
    viewModel: ShopViewModel,
    onSignedOut: () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val language by viewModel.language.collectAsStateWithLifecycle()
    val ms = remember(language) { menuStringsFor(language) }
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val profile by viewModel.businessProfile.collectAsStateWithLifecycle()
    val remSettings by viewModel.reminderSettings.collectAsStateWithLifecycle()
    val unreadReminderCount by viewModel.unreadReminderCount.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    var notificationsAllowed by remember(context) {
        mutableStateOf(ReminderNotificationHelper.areNotificationsEnabled(context))
    }
    var permissionDeniedOnce by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsAllowed = granted && ReminderNotificationHelper.areNotificationsEnabled(context)
        if (granted) {
            permissionDeniedOnce = false
            viewModel.syncStatusBarRemindersNow()
        } else {
            permissionDeniedOnce = true
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsAllowed = ReminderNotificationHelper.areNotificationsEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val currentUser = remember(context) {
        if (FirebaseApp.getApps(context).isNotEmpty()) Firebase.auth.currentUser else null
    }

    var showEditProfileDialog by remember { mutableStateOf(false) }
    var editingStartTime by remember { mutableStateOf<Boolean?>(null) }

    val isActiveNow = remember(remSettings) {
        SilentReminderManager.isWithinActiveHours(
            SilentReminderManager.currentMinutesOfDay(),
            remSettings.startMinutesOfDay,
            remSettings.endMinutesOfDay
        )
    }

    // Zero-permission Android Photo Picker for custom logo upload
    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.uploadCustomLogo(uri)
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = viewModel.exportBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                }.onSuccess {
                    viewModel.emitMessage(
                        when (language) {
                            AppLanguage.HI -> "लोकल बैकअप फ़ाइल सेव हो गई"
                            AppLanguage.GU -> "લોકલ બેકઅપ ફાઇલ સેવ થઈ ગઈ"
                            AppLanguage.EN -> "Local backup file exported successfully"
                        }
                    )
                }.onFailure {
                    viewModel.emitMessage("Export failed: ${it.localizedMessage}")
                }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: throw IllegalStateException("Empty file")
                }.onSuccess { rawJson ->
                    viewModel.importBackupJson(rawJson)
                }.onFailure {
                    viewModel.emitMessage("Restore failed: ${it.localizedMessage}")
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("backup_settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Clickable Business & Owner Profile Card with Interlocking AS Monogram Logo + Camera Button
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showEditProfileDialog = true }
                    .testTag("business_profile_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        BusinessLogoAvatar(
                            customLogoPath = profile.customLogoPath,
                            contentDescription = profile.shopName,
                            size = 72.dp,
                            showCameraButton = true,
                            onCameraClick = {
                                logoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = profile.shopName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = profile.owners,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Edit,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = ms.tapToEditProfile,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ProfileInfoLine(Icons.Filled.LocationOn, profile.address)
                        ProfileInfoLine(Icons.Filled.Call, profile.phone)
                        ProfileInfoLine(Icons.Filled.Language, profile.website)
                        if (profile.gstNumber.isNotBlank()) {
                            ProfileInfoLine(Icons.Filled.Badge, "GSTIN: ${profile.gstNumber}")
                        }
                    }
                }
            }
        }

        // 2. Appearance (Dark Mode Slate & Gold) & Instant 3-Language Switcher (HI / EN / GU)
        item {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("appearance_language_card"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(ms.appearanceSection, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                if (isDarkMode) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(ms.darkModeLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (isDarkMode) ms.darkModeSubtitleOn else ms.darkModeSubtitleOff,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = isDarkMode,
                            onCheckedChange = { viewModel.setDarkMode(it) },
                            modifier = Modifier.testTag("dark_mode_switch")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Text(ms.languageLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(AppLanguage.HI, AppLanguage.EN, AppLanguage.GU).forEach { lang ->
                                val selected = language == lang
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.setLanguage(lang) },
                                    label = {
                                        Text(
                                            text = lang.label,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("lang_chip_${lang.code}"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Business Reminders & Status-Bar Full-Text Alerts (Strict: Udhar & Site Measurements only)
        item {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("silent_reminders_card"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            if (notificationsAllowed) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsPaused,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ms.silentRemindersTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                ms.silentRemindersSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (unreadReminderCount > 0) {
                            RedNumericBadge(
                                count = unreadReminderCount,
                                modifier = Modifier.testTag("settings_reminders_red_badge")
                            )
                        }
                    }

                    // Status-bar BigTextStyle permission card with clear in-app explanation
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (notificationsAllowed) {
                            SyncOnlineTeal.copy(alpha = 0.08f)
                        } else {
                            ExpenseAmber.copy(alpha = 0.10f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (notificationsAllowed) SyncOnlineTeal.copy(alpha = 0.35f) else ExpenseAmber.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("status_bar_permission_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    if (notificationsAllowed) Icons.Filled.CheckCircle else Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = if (notificationsAllowed) SyncOnlineTeal else ExpenseAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        ms.statusBarSectionTitle,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        if (notificationsAllowed) ms.statusBarEnabledLabel else ms.statusBarDisabledLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                ms.statusBarPermissionExplanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                ms.businessBadgeHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (!notificationsAllowed) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !ReminderNotificationHelper.hasPostNotificationPermission(context)) {
                                        Button(
                                            onClick = {
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("allow_notifications_button")
                                        ) {
                                            Icon(Icons.Filled.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(ms.allowRemindersBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    if (permissionDeniedOnce || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || ReminderNotificationHelper.hasPostNotificationPermission(context)) {
                                        OutlinedButton(
                                            onClick = { ReminderNotificationHelper.openAppInfoSettings(context) },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("open_app_info_button")
                                        ) {
                                            Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(ms.openAppInfoBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = { viewModel.sendTestFullTextReminder() },
                                        enabled = remSettings.enabled,
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("send_test_reminder_button")
                                    ) {
                                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(ms.sendTestReminderBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    OutlinedButton(
                                        onClick = { ReminderNotificationHelper.openAppInfoSettings(context) },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("open_app_info_button")
                                    ) {
                                        Icon(Icons.Filled.Settings, contentDescription = ms.openAppInfoBtn, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    // Master toggle
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ms.silentRemindersMaster, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (isActiveNow) ms.activeWindowHint else ms.outsideHoursHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isActiveNow && remSettings.enabled) SyncOnlineTeal else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = remSettings.enabled,
                            onCheckedChange = { enabled ->
                                viewModel.updateReminderSettings(remSettings.copy(enabled = enabled))
                            },
                            modifier = Modifier.testTag("silent_reminders_master_switch")
                        )
                    }

                    // Interval selector: 30 min, 1 hr, 2 hr, 4 hr
                    Text(ms.intervalLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReminderSettings.ALLOWED_INTERVALS.forEach { minutes ->
                            val label = when (minutes) {
                                30 -> "30 min"
                                60 -> "1 hr"
                                120 -> "2 hr"
                                else -> "4 hr"
                            }
                            val selected = remSettings.intervalMinutes == minutes
                            FilterChip(
                                selected = selected,
                                enabled = remSettings.enabled,
                                onClick = {
                                    viewModel.updateReminderSettings(remSettings.copy(intervalMinutes = minutes))
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("interval_chip_$minutes"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }

                    // Active hours window: default 09:00 to 20:00
                    Text(ms.activeHoursLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { editingStartTime = true },
                            enabled = remSettings.enabled,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("active_hours_start_button")
                        ) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("${ms.startTimeLabel}: ${SilentReminderManager.formatMinutesAsTime(remSettings.startMinutesOfDay)}", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { editingStartTime = false },
                            enabled = remSettings.enabled,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("active_hours_end_button")
                        ) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("${ms.endTimeLabel}: ${SilentReminderManager.formatMinutesAsTime(remSettings.endMinutesOfDay)}", maxLines = 1)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                    // 4 Category Toggles
                    Text(ms.categoriesLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)

                    ReminderCategoryRow(
                        title = ms.catUdhar,
                        subtitle = null,
                        checked = remSettings.udharDueEnabled,
                        enabled = remSettings.enabled,
                        testTag = "rem_cat_udhar",
                        onCheckedChange = { viewModel.updateReminderSettings(remSettings.copy(udharDueEnabled = it)) }
                    )
                    ReminderCategoryRow(
                        title = ms.catMeasurements,
                        subtitle = ms.catMeasurementsSub,
                        checked = remSettings.pendingMeasurementsEnabled,
                        enabled = remSettings.enabled,
                        testTag = "rem_cat_measurements",
                        onCheckedChange = { viewModel.updateReminderSettings(remSettings.copy(pendingMeasurementsEnabled = it)) }
                    )
                    ReminderCategoryRow(
                        title = ms.catUnsharedPdf,
                        subtitle = null,
                        checked = remSettings.unsharedPdfBillsEnabled,
                        enabled = remSettings.enabled,
                        testTag = "rem_cat_unshared_pdf",
                        onCheckedChange = { viewModel.updateReminderSettings(remSettings.copy(unsharedPdfBillsEnabled = it)) }
                    )
                    ReminderCategoryRow(
                        title = ms.catSyncStatus,
                        subtitle = null,
                        checked = remSettings.syncStatusEnabled,
                        enabled = remSettings.enabled,
                        testTag = "rem_cat_sync",
                        onCheckedChange = { viewModel.updateReminderSettings(remSettings.copy(syncStatusEnabled = it)) }
                    )

                    FilledTonalButton(
                        onClick = { viewModel.evaluateSilentReminders(forcePreview = true) },
                        enabled = remSettings.enabled,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("preview_silent_banner_button")
                    ) {
                        Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(ms.previewBannerBtn)
                    }
                }
            }
        }

        // 4. Safe Cloud Sync & Local JSON Backup Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("cloud_backup_card"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            if (syncStatus.isCloudEnabled && syncStatus.isOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                            contentDescription = null,
                            tint = if (syncStatus.isCloudEnabled && syncStatus.isOnline) SyncOnlineTeal else ExpenseAmber
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.cloudBackupTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (!syncStatus.isCloudEnabled) {
                                    when (language) {
                                        AppLanguage.HI -> "ऑफलाइन मोड • डेटा फोन में सुरक्षित सेव हो रहा है"
                                        AppLanguage.GU -> "ઓફલાઇન મોડ • ડેટા ફોનમાં સુરક્ષિત છે"
                                        AppLanguage.EN -> "Offline safe • Saving locally on device"
                                    }
                                } else {
                                    "${if (syncStatus.isOnline) s.onlineSynced else s.offlineMode} • ${syncStatus.pendingCount} ${s.pendingSyncLabel}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (!syncStatus.isCloudEnabled) ExpenseAmber else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (syncStatus.lastSyncedAtMillis > 0L) {
                        Text(
                            "Last synced: ${formatDateTime(syncStatus.lastSyncedAtMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SyncOnlineTeal
                        )
                    }
                    if (!syncStatus.lastError.isNullOrBlank()) {
                        Text(
                            syncStatus.lastError!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Button(
                        onClick = { viewModel.syncNow() },
                        enabled = !syncStatus.isSyncing && syncStatus.isCloudEnabled,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("sync_now_button")
                    ) {
                        if (syncStatus.isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text(s.syncingNow)
                        } else {
                            Icon(Icons.Filled.Sync, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(s.syncNow)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                    Text(s.localBackupTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                exportJsonLauncher.launch("AravalliXSale_Backup_${System.currentTimeMillis()}.json")
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_backup_button")
                        ) {
                            Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.exportJsonBackup, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("import_backup_button")
                        ) {
                            Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.importJsonBackup, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // 5. Sign Out (shown only when signed in with Firebase Auth)
        if (currentUser != null) {
            item {
                OutlinedButton(
                    onClick = {
                        signOutFromGoogle(
                            credentialManager = credentialManager,
                            scope = scope,
                            onBeforeSignOut = { viewModel.stopSyncBeforeSignOut() },
                            onSignOutComplete = onSignedOut
                        )
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = s.signOut)
                    Spacer(Modifier.width(8.dp))
                    Text(s.signOut, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // Edit Business Profile Modal
    if (showEditProfileDialog) {
        EditBusinessProfileDialog(
            profile = profile,
            strings = ms,
            cancelLabel = s.cancel,
            saveLabel = s.save,
            onUploadLogo = {
                logoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onResetLogo = { viewModel.resetLogoToDefault() },
            onSave = { updated ->
                viewModel.saveBusinessProfile(updated)
                showEditProfileDialog = false
            },
            onDismiss = { showEditProfileDialog = false }
        )
    }

    // Active Hours Time Picker Modal
    val isStart = editingStartTime
    if (isStart != null) {
        val currentMin = if (isStart) remSettings.startMinutesOfDay else remSettings.endMinutesOfDay
        val pickerState = rememberTimePickerState(
            initialHour = currentMin / 60,
            initialMinute = currentMin % 60,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { editingStartTime = null },
            title = { Text(if (isStart) "${ms.activeHoursLabel} — ${ms.startTimeLabel}" else "${ms.activeHoursLabel} — ${ms.endTimeLabel}") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                Button(
                    onClick = {
                        val chosen = pickerState.hour * 60 + pickerState.minute
                        viewModel.updateReminderSettings(
                            if (isStart) remSettings.copy(startMinutesOfDay = chosen)
                            else remSettings.copy(endMinutesOfDay = chosen)
                        )
                        editingStartTime = null
                    }
                ) { Text(s.save) }
            },
            dismissButton = {
                TextButton(onClick = { editingStartTime = null }) { Text(s.cancel) }
            }
        )
    }
}

@Composable
private fun ProfileInfoLine(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ReminderCategoryRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun EditBusinessProfileDialog(
    profile: BusinessProfile,
    strings: com.example.localization.MenuSettingsStrings,
    cancelLabel: String,
    saveLabel: String,
    onUploadLogo: () -> Unit,
    onResetLogo: () -> Unit,
    onSave: (BusinessProfile) -> Unit,
    onDismiss: () -> Unit
) {
    var shopName by remember(profile) { mutableStateOf(profile.shopName) }
    var owners by remember(profile) { mutableStateOf(profile.owners) }
    var address by remember(profile) { mutableStateOf(profile.address) }
    var phone by remember(profile) { mutableStateOf(profile.phone) }
    var website by remember(profile) { mutableStateOf(profile.website) }
    var gstNumber by remember(profile) { mutableStateOf(profile.gstNumber) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.editProfileTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BusinessLogoAvatar(
                        customLogoPath = profile.customLogoPath,
                        contentDescription = profile.shopName,
                        size = 64.dp,
                        showCameraButton = false
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        FilledTonalButton(
                            onClick = onUploadLogo,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("dialog_upload_logo_button")
                        ) {
                            Icon(Icons.Filled.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.uploadLogo, maxLines = 1)
                        }
                        if (!profile.customLogoPath.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = onResetLogo,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("dialog_reset_logo_button")
                            ) {
                                Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.resetLogo, maxLines = 1)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = shopName,
                    onValueChange = { shopName = it },
                    label = { Text(strings.shopNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_shop_name")
                )
                OutlinedTextField(
                    value = owners,
                    onValueChange = { owners = it },
                    label = { Text(strings.ownersLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_owners")
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(strings.addressLabel) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_address")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(strings.phoneLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_phone")
                )
                OutlinedTextField(
                    value = website,
                    onValueChange = { website = it },
                    label = { Text(strings.websiteLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_website")
                )
                OutlinedTextField(
                    value = gstNumber,
                    onValueChange = { gstNumber = it.uppercase() },
                    label = { Text(strings.gstOptionalLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_gst")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        profile.copy(
                            shopName = shopName.trim().ifBlank { BusinessProfile.DEFAULT_SHOP_NAME },
                            owners = owners.trim().ifBlank { BusinessProfile.DEFAULT_OWNERS },
                            address = address.trim().ifBlank { BusinessProfile.DEFAULT_ADDRESS },
                            phone = phone.trim().ifBlank { BusinessProfile.DEFAULT_PHONE },
                            website = website.trim().ifBlank { BusinessProfile.DEFAULT_WEBSITE },
                            gstNumber = gstNumber.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("edit_profile_save_button")
            ) {
                Text(saveLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(cancelLabel) }
        }
    )
}
