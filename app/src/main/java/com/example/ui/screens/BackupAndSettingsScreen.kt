package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.AppRoutes
import com.example.R
import com.example.auth.signOutFromGoogle
import com.example.data.repository.UserRole
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.notifications.AlertCategory
import com.example.notifications.NotificationHelper
import com.example.ui.components.OwnerPinDialog
import com.example.ui.theme.*
import com.example.util.formatDateTime
import com.example.viewmodel.ShopViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@Composable
fun BackupAndSettingsScreen(
    viewModel: ShopViewModel,
    onSignedOut: () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val role by viewModel.activeRole.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val shop by viewModel.shopSettings.collectAsStateWithLifecycle()

    val currentUser = remember(context) {
        if (FirebaseApp.getApps(context).isNotEmpty()) Firebase.auth.currentUser else null
    }
    var showOwnerPinDialog by remember { mutableStateOf(false) }

    // Live notification permission state synced on return from App Info settings
    val lifecycleOwner = LocalLifecycleOwner.current
    var notificationsEnabled by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }
    val fcmConfigured = remember(context) { NotificationHelper.isFirebaseConfigured(context) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsEnabled = NotificationHelper.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsEnabled = granted && NotificationHelper.hasNotificationPermission(context)
        if (notificationsEnabled) {
            viewModel.emitMessage(
                if (language == AppLanguage.HI) "नोटिफिकेशन अलर्ट चालू हो गए हैं"
                else "Notification alerts enabled"
            )
        } else {
            viewModel.emitMessage(
                if (language == AppLanguage.HI) "अनुमति बंद है — App Info से चालू करें"
                else "Permission denied — enable it from App Info"
            )
        }
    }

    // Shop Profile editable fields
    var shopName by remember(shop) { mutableStateOf(shop?.shopName ?: "Aravalli Steel PVC Furniture") }
    var shopLocation by remember(shop) { mutableStateOf(shop?.shopLocation ?: "Modasa, Gujarat") }
    var shopPhone by remember(shop) { mutableStateOf(shop?.shopPhone ?: "") }
    var gstNumber by remember(shop) { mutableStateOf(shop?.gstNumber ?: "") }
    var ownerName by remember(shop) { mutableStateOf(shop?.ownerName ?: currentUser?.displayName ?: "Owner") }
    var ownerPin by remember(shop) { mutableStateOf(shop?.ownerPinHash ?: "1234") }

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
                        if (language == AppLanguage.HI) "लोकल बैकअप फ़ाइल सेव हो गई"
                        else "Local backup file exported successfully"
                    )
                    NotificationHelper.notifyCatalogOrApkUpdate(
                        context = context,
                        title = "Backup Ready for Update",
                        message = "Local JSON backup saved. Safe to update or install a new APK build.",
                        targetRoute = AppRoutes.BACKUP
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
        modifier = Modifier.fillMaxSize().testTag("backup_settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Account & Role Mode Switch (Feature 17: Owner & Staff Login)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_aravalli_brand_logo),
                                contentDescription = s.appTitle,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(2.dp)
                                    .clip(CircleShape)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                currentUser?.displayName ?: "Shop Account",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                currentUser?.email ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (role != UserRole.OWNER) showOwnerPinDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (role == UserRole.OWNER) CopperBrass else MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)
                            ),
                            modifier = Modifier.weight(1f).testTag("switch_owner_mode_button")
                        ) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.ownerMode)
                        }
                        Button(
                            onClick = { viewModel.switchToStaffMode() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (role == UserRole.STAFF) CopperBrass else MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)
                            ),
                            modifier = Modifier.weight(1f).testTag("switch_staff_mode_button")
                        ) {
                            Icon(Icons.Filled.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.staffMode)
                        }
                    }

                    Text(
                        text = if (role == UserRole.OWNER) {
                            if (language == AppLanguage.HI) "ओनर मोड: पूर्ण अधिकार (बैकअप, डिलीट, रिपोर्ट व सेटिंग्स)"
                            else "Owner Mode: Full permissions (Delete, Restore, Shop Settings)"
                        } else {
                            if (language == AppLanguage.HI) "स्टाफ मोड: बिलिंग, ग्राहक, माप और हाज़िरी (डिलीट व सेटिंग्स सुरक्षित)"
                            else "Staff Mode: Billing, Customers, Measurements & Attendance (Delete & Settings locked)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // 2. Cloud Sync Status Card (Feature 16: Automatic Offline to Online Sync)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            if (syncStatus.isCloudEnabled && syncStatus.isOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                            contentDescription = null,
                            tint = if (syncStatus.isCloudEnabled && syncStatus.isOnline) SyncOnlineTeal else ExpenseAmber
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.cloudBackupTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (!syncStatus.isCloudEnabled) {
                                    if (language == AppLanguage.HI) "Firebase लॉगिन निष्क्रिय • केवल फोन में डेटा सेव"
                                    else "Firebase login inactive • Saving on phone only"
                                } else {
                                    buildString {
                                        append(if (syncStatus.isOnline) s.onlineSynced else s.offlineMode)
                                        append(" • ")
                                        append("${syncStatus.pendingCount} ${s.pendingSyncLabel}")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (!syncStatus.isCloudEnabled) ExpenseAmber else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!syncStatus.isCloudEnabled) {
                        Text(
                            text = if (language == AppLanguage.HI)
                                "इस APK में Firebase सेटअप फ़ाइल (google-services.json) नहीं है, इसलिए अभी सारा डेटा केवल आपके फोन में सेव हो रहा है। Google Login और Firebase Cloud Sync चालू करने के लिए GitHub Secrets में GOOGLE_SERVICES_JSON जोड़कर नया APK डाउनलोड करें।"
                            else
                                "This APK was built without google-services.json, so data is currently stored locally on this phone. Add GOOGLE_SERVICES_JSON in GitHub Secrets and rebuild the APK to enable Google Login & Firebase Cloud Sync.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                        modifier = Modifier.fillMaxWidth().testTag("sync_now_button")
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
                }
            }
        }

        // 2b. Notifications & Permissions Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("notifications_settings_card"),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            if (notificationsEnabled) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                            contentDescription = null,
                            tint = if (notificationsEnabled) SyncOnlineTeal else ExpenseAmber
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (language == AppLanguage.HI) "नोटिफिकेशन और अनुमतियाँ" else "Notifications & Permissions",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (notificationsEnabled) {
                                    if (language == AppLanguage.HI) "चालू • बिलिंग, रिपोर्ट और एस्टीमेट अलर्ट"
                                    else "Enabled • Billing, report & estimate alerts"
                                } else {
                                    if (language == AppLanguage.HI) "बंद • अलर्ट पाने के लिए अनुमति दें"
                                    else "Not enabled • Allow permission to receive alerts"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (notificationsEnabled) SyncOnlineTeal else ExpenseAmber
                            )
                        }
                    }

                    Text(
                        text = if (fcmConfigured) {
                            if (language == AppLanguage.HI) "Firebase Cloud Messaging (Push): सक्रिय • चैनल: ${NotificationHelper.CHANNEL_ID}"
                            else "Firebase Cloud Messaging (Push): Active • Channel: ${NotificationHelper.CHANNEL_ID}"
                        } else {
                            if (language == AppLanguage.HI) "केवल लोकल अलर्ट सक्रिय (google-services.json नहीं है)"
                            else "Local alerts active (google-services.json absent)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsEnabled) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    NotificationHelper.openAppNotificationSettings(context)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("enable_notifications_button")
                        ) {
                            Icon(Icons.Filled.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (notificationsEnabled) {
                                    if (language == AppLanguage.HI) "अलर्ट सेटिंग्स" else "Alert Settings"
                                } else {
                                    if (language == AppLanguage.HI) "अलर्ट चालू करें" else "Enable Alerts"
                                },
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = { NotificationHelper.openAppInfoSettings(context) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("open_app_info_button")
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (language == AppLanguage.HI) "App Info खोलें" else "Open App Info",
                                maxLines = 1
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            val sent = NotificationHelper.showAlertNotification(
                                context = context,
                                title = "Aravalli XSale",
                                message = if (language == AppLanguage.HI)
                                    "बिलिंग, उधार, स्टाफ हिसाब, माप, सिंक और अपडेट नोटिफिकेशन चालू हैं।"
                                else
                                    "Udhar, PDF, staff/carpenter, measurements, sync & update alerts are active.",
                                targetRoute = AppRoutes.DASHBOARD
                            )
                            if (!sent) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    NotificationHelper.openAppInfoSettings(context)
                                }
                            } else {
                                viewModel.emitMessage(
                                    if (language == AppLanguage.HI) "टेस्ट अलर्ट भेजा गया"
                                    else "Test alert sent"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("test_notification_button")
                    ) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (language == AppLanguage.HI) "टेस्ट अलर्ट भेजें" else "Send Test Alert")
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                    Text(
                        text = if (language == AppLanguage.HI) "वर्कफ़्लो अलर्ट प्रकार" else "Workflow Alert Categories",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )

                    val categories = remember(language) {
                        listOf(
                            AlertCategory.UDHAR_PAYMENT to if (language == AppLanguage.HI) "उधार और पेमेंट रिमाइंडर" else "Udhar & payment reminders",
                            AlertCategory.PDF_WHATSAPP to if (language == AppLanguage.HI) "PDF बिल और WhatsApp शेयर" else "PDF bill & WhatsApp share",
                            AlertCategory.STAFF_CARPENTER to if (language == AppLanguage.HI) "स्टाफ और कारपेंटर हिसाब" else "Staff & carpenter hisab",
                            AlertCategory.MEASUREMENT_FOLLOWUP to if (language == AppLanguage.HI) "साइट माप और कोटेशन फ़ॉलो-अप" else "Site measurement & quotations",
                            AlertCategory.CLOUD_SYNC to if (language == AppLanguage.HI) "क्लाउड सिंक (सफल/त्रुटि)" else "Room & Firestore sync status",
                            AlertCategory.CATALOG_APK to if (language == AppLanguage.HI) "कैटलॉग और APK अपडेट" else "Catalog & APK build reminders"
                        )
                    }

                    categories.forEach { (category, label) ->
                        var checked by remember(category) {
                            mutableStateOf(NotificationHelper.isCategoryEnabled(context, category))
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = checked,
                                onCheckedChange = { enabled ->
                                    checked = enabled
                                    NotificationHelper.setCategoryEnabled(context, category, enabled)
                                },
                                modifier = Modifier.testTag("switch_${category.prefKey}")
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val sent = NotificationHelper.notifyCatalogOrApkUpdate(
                                context = context,
                                title = "APK Build & Backup Reminder",
                                message = if (language == AppLanguage.HI)
                                    "नया APK इंस्टॉल करने से पहले लोकल JSON बैकअप सेव कर लें।"
                                else
                                    "Export a local JSON backup before installing a new GitHub APK build.",
                                targetRoute = AppRoutes.BACKUP
                            )
                            if (sent) {
                                viewModel.emitMessage(
                                    if (language == AppLanguage.HI) "APK बैकअप रिमाइंडर भेजा गया"
                                    else "APK backup reminder sent"
                                )
                            } else {
                                viewModel.emitMessage(
                                    if (language == AppLanguage.HI) "नोटिफिकेशन अनुमति चालू करें"
                                    else "Enable notifications permission first"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("apk_update_reminder_button")
                    ) {
                        Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (language == AppLanguage.HI) "APK अपडेट रिमाइंडर" else "Send APK Update Reminder")
                    }
                }
            }
        }

        // 3. Local JSON Backup & Restore (Feature 16)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.FolderZip, contentDescription = null, tint = CopperBrass)
                        Text(s.localBackupTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = if (language == AppLanguage.HI)
                            "पूरे Room डेटाबेस का .json बैकअप सेव करें या पुरानी फ़ाइल से बिना डुप्लीकेट के रिस्टोर करें।"
                        else
                            "Export your entire offline Room database to a .json file or restore cleanly without duplicates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(
                            onClick = {
                                exportJsonLauncher.launch("AravalliXSale_Backup_${System.currentTimeMillis()}.json")
                            },
                            modifier = Modifier.weight(1f).testTag("export_backup_button")
                        ) {
                            Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.exportJsonBackup, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                if (role == UserRole.OWNER) {
                                    importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                } else {
                                    viewModel.emitMessage(s.ownerOnlyAction)
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("import_backup_button")
                        ) {
                            Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.importJsonBackup, maxLines = 1)
                        }
                    }
                }
            }
        }

        // 4. Language Toggle Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("App Language / भाषा", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                if (language == AppLanguage.HI) "हिन्दी (Hindi)" else "English",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = { viewModel.toggleLanguage() },
                        modifier = Modifier.testTag("settings_language_toggle")
                    ) {
                        Text(if (language == AppLanguage.HI) "Switch to English" else "हिन्दी में बदलें")
                    }
                }
            }
        }

        // 5. Shop Profile, GST & Owner PIN Settings (Owner editable)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(s.shopProfileSettings, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    val isEditable = role == UserRole.OWNER
                    OutlinedTextField(
                        value = shopName,
                        onValueChange = { shopName = it },
                        enabled = isEditable,
                        label = { Text("Shop Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = shopLocation,
                        onValueChange = { shopLocation = it },
                        enabled = isEditable,
                        label = { Text(s.address) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = shopPhone,
                            onValueChange = { shopPhone = it },
                            enabled = isEditable,
                            label = { Text(s.phone) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = gstNumber,
                            onValueChange = { gstNumber = it.uppercase() },
                            enabled = isEditable,
                            label = { Text("GSTIN") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ownerName,
                            onValueChange = { ownerName = it },
                            enabled = isEditable,
                            label = { Text("Owner Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = ownerPin,
                            onValueChange = { if (it.length <= 6) ownerPin = it },
                            enabled = isEditable,
                            label = { Text(s.ownerPinSetting) },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (isEditable) {
                        Button(
                            onClick = {
                                viewModel.saveShopProfile(
                                    shopName = shopName.trim(),
                                    shopLocation = shopLocation.trim(),
                                    shopPhone = shopPhone.trim(),
                                    gstNumber = gstNumber.trim(),
                                    ownerName = ownerName.trim(),
                                    ownerPin = ownerPin.trim()
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("save_shop_profile_button")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.save)
                        }
                    } else {
                        Text(s.ownerOnlyAction, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // 6. Sign Out Button (shown when authenticated with Firebase)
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
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = s.signOut)
                    Spacer(Modifier.width(8.dp))
                    Text(s.signOut, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showOwnerPinDialog) {
        OwnerPinDialog(
            onVerify = { pin -> viewModel.verifyAndSwitchToOwner(pin) },
            onDismiss = { showOwnerPinDialog = false }
        )
    }
}
