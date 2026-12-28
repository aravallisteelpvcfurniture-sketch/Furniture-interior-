package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.AppRoutes
import com.example.auth.signOutFromGoogle
import com.example.localization.AppLanguage
import com.example.ui.components.RedNumericBadge
import com.example.ui.theme.*
import com.example.viewmodel.ShopViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth

private data class MenuLabels(
    val groupBusinessTools: String,
    val groupDocumentsData: String,
    val groupAppSettings: String,
    val staff: String,
    val staffSub: String,
    val carpenter: String,
    val carpenterSub: String,
    val report: String,
    val reportSub: String,
    val aiAssistant: String,
    val aiAssistantSub: String,
    val pdfBills: String,
    val pdfBillsSub: String,
    val siteMeasurements: String,
    val siteMeasurementsSub: String,
    val udharHisab: String,
    val udharHisabSub: String,
    val offlineSyncStatus: String,
    val language: String,
    val darkMode: String,
    val darkOn: String,
    val darkOff: String,
    val backupRestore: String,
    val backupRestoreSub: String,
    val shopProfile: String,
    val helpSupport: String,
    val helpSupportSub: String,
    val logOut: String,
    val logOutSubSignedIn: String,
    val logOutSubOffline: String,
    val syncedLabel: String,
    val offlineSafeLabel: String,
    val syncPendingLabel: String,
    val helpDialogTitle: String,
    val callOwner: String,
    val visitWebsite: String,
    val close: String,
    val logoutConfirmTitle: String,
    val logoutConfirmBody: String,
    val cancel: String
)

private fun menuLabelsFor(lang: AppLanguage): MenuLabels = when (lang) {
    AppLanguage.HI -> MenuLabels(
        groupBusinessTools = "BUSINESS TOOLS",
        groupDocumentsData = "DOCUMENTS & DATA",
        groupAppSettings = "APP SETTINGS",
        staff = "स्टाफ़",
        staffSub = "हाजिरी और वेतन रिकॉर्ड",
        carpenter = "कारपेंटर",
        carpenterSub = "काम और दैनिक/Sq.Ft हिसाब",
        report = "दैनिक/मासिक रिपोर्ट",
        reportSub = "PDF बिक्री व कैशफ़्लो रिपोर्ट",
        aiAssistant = "AI शॉप असिस्टेंट",
        aiAssistantSub = "कोटेशन, रेट और स्मार्ट मदद",
        pdfBills = "PDF बिल",
        pdfBillsSub = "इनवॉइस और WhatsApp शेयर",
        siteMeasurements = "साइट माप",
        siteMeasurementsSub = "SS 304 रेलिंग और PVC माप",
        udharHisab = "उधार व हिसाब",
        udharHisabSub = "ग्राहक खाता और बकाया",
        offlineSyncStatus = "ऑफ़लाइन सिंक स्थिति",
        language = "भाषा",
        darkMode = "डार्क मोड",
        darkOn = "चालू",
        darkOff = "बंद",
        backupRestore = "बैकअप और रिस्टोर",
        backupRestoreSub = "लोकल JSON एक्सपोर्ट / इम्पोर्ट",
        shopProfile = "दुकान प्रोफ़ाइल",
        helpSupport = "सहायता व सपोर्ट",
        helpSupportSub = "पता, फ़ोन और उपयोग जानकारी",
        logOut = "लॉग आउट",
        logOutSubSignedIn = "Google खाते से साइन आउट करें",
        logOutSubOffline = "लोकल ऑफ़लाइन मोड सक्रिय",
        syncedLabel = "सिंक",
        offlineSafeLabel = "ऑफ़लाइन सेफ़",
        syncPendingLabel = "पेंडिंग",
        helpDialogTitle = "सहायता व सपोर्ट",
        callOwner = "कॉल करें",
        visitWebsite = "वेबसाइट खोलें",
        close = "बंद करें",
        logoutConfirmTitle = "लॉग आउट करें?",
        logoutConfirmBody = "साइन आउट करने से पहले आपका लोकल Room डेटा फ़ोन में सुरक्षित रहेगा।",
        cancel = "रद्द करें"
    )
    AppLanguage.GU -> MenuLabels(
        groupBusinessTools = "BUSINESS TOOLS",
        groupDocumentsData = "DOCUMENTS & DATA",
        groupAppSettings = "APP SETTINGS",
        staff = "સ્ટાફ",
        staffSub = "હાજરી અને પગાર રેકોર્ડ",
        carpenter = "કારપેન્ટર",
        carpenterSub = "કામ અને દૈનિક/Sq.Ft હિસાબ",
        report = "દૈનિક/માસિક રિપોર્ટ",
        reportSub = "PDF વેચાણ અને કેશફ્લો",
        aiAssistant = "AI શોપ આસિસ્ટન્ટ",
        aiAssistantSub = "ક્વોટેશન, રેટ અને સ્માર્ટ મદદ",
        pdfBills = "PDF બિલ",
        pdfBillsSub = "ઇન્વોઇસ અને WhatsApp શેર",
        siteMeasurements = "સાઇટ માપ",
        siteMeasurementsSub = "SS 304 રેલિંગ અને PVC માપ",
        udharHisab = "ઉધાર અને હિસાબ",
        udharHisabSub = "ગ્રાહક ખાતું અને બાકી",
        offlineSyncStatus = "ઓફલાઇન સિંક સ્થિતિ",
        language = "ભાષા",
        darkMode = "ડાર્ક મોડ",
        darkOn = "ચાલુ",
        darkOff = "બંધ",
        backupRestore = "બેકઅપ અને રિસ્ટોર",
        backupRestoreSub = "લોકલ JSON એક્સપોર્ટ / ઇમ્પોર્ટ",
        shopProfile = "દુકાન પ્રોફાઇલ",
        helpSupport = "મદદ અને સપોર્ટ",
        helpSupportSub = "સરનામું, ફોન અને સહાય",
        logOut = "લોગ આઉટ",
        logOutSubSignedIn = "Google ખાતામાંથી સાઇન આઉટ કરો",
        logOutSubOffline = "લોકલ ઓફલાઇન મોડ સક્રિય",
        syncedLabel = "સિંક",
        offlineSafeLabel = "ઓફલાઇન સેફ",
        syncPendingLabel = "પેન્ડિંગ",
        helpDialogTitle = "મદદ અને સપોર્ટ",
        callOwner = "કોલ કરો",
        visitWebsite = "વેબસાઇટ ખોલો",
        close = "બંધ કરો",
        logoutConfirmTitle = "લોગ આઉટ કરશો?",
        logoutConfirmBody = "સાઇન આઉટ કરતાં પહેલાં તમારો લોકલ Room ડેટા ફોનમાં સુરક્ષિત રહેશે.",
        cancel = "રદ કરો"
    )
    AppLanguage.EN -> MenuLabels(
        groupBusinessTools = "BUSINESS TOOLS",
        groupDocumentsData = "DOCUMENTS & DATA",
        groupAppSettings = "APP SETTINGS",
        staff = "Staff",
        staffSub = "Attendance & daily wage records",
        carpenter = "Carpenter",
        carpenterSub = "Work logs & Sq.Ft / fixed hisab",
        report = "Daily/Monthly Report",
        reportSub = "Printable PDF sales & cashflow",
        aiAssistant = "AI Shop Assistant",
        aiAssistantSub = "Quotes, pricing & instant help",
        pdfBills = "PDF Bills",
        pdfBillsSub = "Invoices & WhatsApp sharing",
        siteMeasurements = "Site Measurements",
        siteMeasurementsSub = "SS 304 railings & PVC quotes",
        udharHisab = "Udhar & Hisab",
        udharHisabSub = "Customer khata & dues",
        offlineSyncStatus = "Offline Sync Status",
        language = "Language",
        darkMode = "Dark Mode",
        darkOn = "Enabled",
        darkOff = "Light theme active",
        backupRestore = "Backup & Restore",
        backupRestoreSub = "Local JSON export / import",
        shopProfile = "Shop Profile",
        helpSupport = "Help & Support",
        helpSupportSub = "Address, phone & quick support",
        logOut = "Log Out",
        logOutSubSignedIn = "Sign out from Google account",
        logOutSubOffline = "Local offline mode active",
        syncedLabel = "Synced",
        offlineSafeLabel = "Offline Safe",
        syncPendingLabel = "Pending",
        helpDialogTitle = "Help & Support",
        callOwner = "Call Shop",
        visitWebsite = "Website",
        close = "Close",
        logoutConfirmTitle = "Log Out?",
        logoutConfirmBody = "Your local Room database remains safely stored on this device.",
        cancel = "Cancel"
    )
}

@Composable
fun MoreToolsScreen(
    viewModel: ShopViewModel,
    onNavigateToRoute: (String) -> Unit,
    onSignedOut: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val language by viewModel.language.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val profile by viewModel.businessProfile.collectAsStateWithLifecycle()
    val labels = remember(language) { menuLabelsFor(language) }

    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val staff by viewModel.staffList.collectAsStateWithLifecycle()
    val carpenterWorks by viewModel.carpenterWorks.collectAsStateWithLifecycle()
    val measurements by viewModel.measurements.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val unreadReminderCount by viewModel.unreadReminderCount.collectAsStateWithLifecycle()

    val currentUser = remember(context) {
        if (FirebaseApp.getApps(context).isNotEmpty()) Firebase.auth.currentUser else null
    }

    var showHelpDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    val syncBadgeText = when {
        !syncStatus.isCloudEnabled -> labels.offlineSafeLabel
        syncStatus.isSyncing -> "..."
        syncStatus.pendingCount > 0 -> "${syncStatus.pendingCount} ${labels.syncPendingLabel}"
        syncStatus.isOnline -> labels.syncedLabel
        else -> labels.offlineSafeLabel
    }
    val syncAccent = when {
        !syncStatus.isCloudEnabled -> ExpenseAmber
        syncStatus.isOnline && syncStatus.pendingCount == 0 -> SyncOnlineTeal
        else -> ExpenseAmber
    }
    val syncSubtitle = when {
        !syncStatus.isCloudEnabled -> "Room offline storage active"
        syncStatus.isOnline -> "Online • ${syncStatus.pendingCount} pending"
        else -> "Offline • ${syncStatus.pendingCount} queued"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("more_tools_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Group 1: BUSINESS TOOLS
        item {
            MenuGroupCard(
                headerTitle = labels.groupBusinessTools,
                testTag = "menu_group_business_tools"
            ) {
                MenuActionRow(
                    title = labels.staff,
                    subtitle = labels.staffSub,
                    icon = Icons.Filled.Groups,
                    iconTint = SyncOnlineTeal,
                    iconBg = SyncOnlineBg,
                    badgeText = "${staff.size}",
                    testTag = "menu_item_staff",
                    onClick = { onNavigateToRoute(AppRoutes.STAFF) }
                )
                MenuRowDivider()
                MenuActionRow(
                    title = labels.carpenter,
                    subtitle = labels.carpenterSub,
                    icon = Icons.Filled.Handyman,
                    iconTint = CopperBrass,
                    iconBg = CopperContainer,
                    badgeText = "${carpenterWorks.size}",
                    testTag = "menu_item_carpenter",
                    onClick = { onNavigateToRoute(AppRoutes.CARPENTER) }
                )
                MenuRowDivider()
                MenuActionRow(
                    title = labels.report,
                    subtitle = labels.reportSub,
                    icon = Icons.Filled.Assessment,
                    iconTint = CreditGreen,
                    iconBg = CreditGreenBg,
                    badgeText = "PDF",
                    testTag = "menu_item_reports",
                    onClick = { onNavigateToRoute(AppRoutes.REPORTS) }
                )
                MenuRowDivider()
                MenuActionRow(
                    title = labels.aiAssistant,
                    subtitle = labels.aiAssistantSub,
                    icon = Icons.Filled.AutoAwesome,
                    iconTint = BrushedGoldLight,
                    iconBg = MorningGloryBlueDark,
                    badgeText = "AI",
                    badgeBg = GoldContainerLight,
                    badgeTint = OnGoldContainerLight,
                    testTag = "menu_item_ai_assistant",
                    onClick = { onNavigateToRoute(AppRoutes.AI_ASSISTANT) }
                )
            }
        }

        // Group 2: DOCUMENTS & DATA
        item {
            MenuGroupCard(
                headerTitle = labels.groupDocumentsData,
                testTag = "menu_group_documents_data"
            ) {
                MenuActionRow(
                    title = labels.pdfBills,
                    subtitle = labels.pdfBillsSub,
                    icon = Icons.Filled.PictureAsPdf,
                    iconTint = MorningGloryBlueDark,
                    iconBg = SoftSkySurface,
                    badgeText = "${sales.size}",
                    testTag = "menu_item_pdf_bills",
                    onClick = { onNavigateToRoute(AppRoutes.SALES) }
                )
                MenuRowDivider()
                MenuActionRow(
                    title = labels.siteMeasurements,
                    subtitle = labels.siteMeasurementsSub,
                    icon = Icons.Filled.Straighten,
                    iconTint = Color(0xFFB45309),
                    iconBg = GoldContainerLight,
                    badgeText = "${measurements.size}",
                    testTag = "menu_item_site_measurements",
                    onClick = { onNavigateToRoute(AppRoutes.MEASUREMENTS) }
                )
                MenuRowDivider()
                MenuActionRow(
                    title = labels.udharHisab,
                    subtitle = labels.udharHisabSub,
                    icon = Icons.Filled.AccountBalanceWallet,
                    iconTint = CrispAlertRed,
                    iconBg = CrispAlertRedBg,
                    badgeText = "${customers.size}",
                    testTag = "menu_item_udhar_hisab",
                    onClick = { onNavigateToRoute(AppRoutes.KHATA) }
                )
                MenuRowDivider()
                MenuActionRow(
                    title = labels.offlineSyncStatus,
                    subtitle = syncSubtitle,
                    icon = if (syncStatus.isCloudEnabled && syncStatus.isOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                    iconTint = syncAccent,
                    iconBg = syncAccent.copy(alpha = 0.14f),
                    badgeText = syncBadgeText,
                    badgeBg = syncAccent.copy(alpha = 0.14f),
                    badgeTint = syncAccent,
                    testTag = "menu_item_sync_status",
                    onClick = {
                        if (syncStatus.isCloudEnabled) {
                            viewModel.syncNow()
                        } else {
                            onNavigateToRoute(AppRoutes.BACKUP)
                        }
                    }
                )
            }
        }

        // Group 3: APP SETTINGS
        item {
            MenuGroupCard(
                headerTitle = labels.groupAppSettings,
                testTag = "menu_group_app_settings"
            ) {
                // Language (HI / EN / GU) Toggle Row
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("menu_item_language"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(SoftSkySurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Translate,
                                contentDescription = labels.language,
                                tint = MorningGloryBlueDark,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Text(
                            text = labels.language,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    LanguagePillToggle(
                        selected = language,
                        onSelect = { viewModel.setLanguage(it) }
                    )
                }

                MenuRowDivider()

                // Inline Dark Mode Switch Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .clickable { viewModel.setDarkMode(!isDarkMode) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("menu_item_dark_mode"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (isDarkMode) MorningGloryDarkSurfaceHigh else GoldContainerLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isDarkMode) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                            contentDescription = labels.darkMode,
                            tint = if (isDarkMode) BrushedGoldLight else Color(0xFFB45309),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = labels.darkMode,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = if (isDarkMode) labels.darkOn else labels.darkOff,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Switch(
                        checked = isDarkMode,
                        onCheckedChange = { viewModel.setDarkMode(it) },
                        modifier = Modifier.testTag("menu_dark_mode_switch")
                    )
                }

                MenuRowDivider()

                MenuActionRow(
                    title = labels.backupRestore,
                    subtitle = labels.backupRestoreSub,
                    icon = Icons.Filled.Backup,
                    iconTint = MorningGloryBlue,
                    iconBg = Color(0xFFE0E7FF),
                    redBadgeCount = unreadReminderCount,
                    testTag = "menu_item_backup_restore",
                    onClick = { onNavigateToRoute(AppRoutes.BACKUP) }
                )
                MenuRowDivider()
                MenuActionRow(
                    title = labels.shopProfile,
                    subtitle = profile.shopName,
                    icon = Icons.Filled.Storefront,
                    iconTint = MorningGloryBlueDark,
                    iconBg = SoftSkySurface,
                    testTag = "menu_item_shop_profile",
                    onClick = { onNavigateToRoute(AppRoutes.BACKUP) }
                )
                MenuRowDivider()
                MenuActionRow(
                    title = labels.helpSupport,
                    subtitle = labels.helpSupportSub,
                    icon = Icons.Filled.SupportAgent,
                    iconTint = SyncOnlineTeal,
                    iconBg = SyncOnlineBg,
                    testTag = "menu_item_help_support",
                    onClick = { showHelpDialog = true }
                )
                MenuRowDivider()
                MenuActionRow(
                    title = labels.logOut,
                    subtitle = if (currentUser != null) labels.logOutSubSignedIn else labels.logOutSubOffline,
                    icon = Icons.AutoMirrored.Filled.Logout,
                    iconTint = CrispAlertRed,
                    iconBg = CrispAlertRedBg,
                    titleColor = if (currentUser != null) CrispAlertRed else MaterialTheme.colorScheme.onSurface,
                    testTag = "menu_item_log_out",
                    onClick = {
                        if (currentUser != null) {
                            showLogoutDialog = true
                        } else {
                            viewModel.emitMessage(labels.logOutSubOffline)
                        }
                    }
                )
            }
        }
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.SupportAgent,
                    contentDescription = null,
                    tint = MorningGloryBlueDark
                )
            },
            title = {
                Text(labels.helpDialogTitle, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(profile.shopName, fontWeight = FontWeight.Bold)
                    Text(profile.owners, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    Text(profile.address, style = MaterialTheme.typography.bodySmall)
                    Text("Phone: ${profile.phone}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(profile.website, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showHelpDialog = false
                        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${profile.phone.filter { it.isDigit() || it == '+' }}"))
                        runCatching { context.startActivity(dialIntent) }
                    }
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(labels.callOwner)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            showHelpDialog = false
                            val url = if (profile.website.startsWith("http")) profile.website else "https://${profile.website}"
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        }
                    ) {
                        Text(labels.visitWebsite)
                    }
                    TextButton(onClick = { showHelpDialog = false }) {
                        Text(labels.close)
                    }
                }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            icon = {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = CrispAlertRed)
            },
            title = {
                Text(labels.logoutConfirmTitle, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(labels.logoutConfirmBody, style = MaterialTheme.typography.bodyMedium)
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CrispAlertRed, contentColor = Color.White),
                    onClick = {
                        showLogoutDialog = false
                        signOutFromGoogle(
                            credentialManager = credentialManager,
                            scope = scope,
                            onBeforeSignOut = { viewModel.stopSyncBeforeSignOut() },
                            onSignOutComplete = onSignedOut
                        )
                    }
                ) {
                    Text(labels.logOut, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(labels.cancel)
                }
            }
        )
    }
}

@Composable
private fun MenuGroupCard(
    headerTitle: String,
    testTag: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = headerTitle,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 12.5.sp,
                letterSpacing = 0.8.sp,
                fontWeight = FontWeight.ExtraBold
            ),
            color = MorningGloryBlueDark,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun MenuActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    badgeText: String? = null,
    badgeBg: Color = SoftSkySurface,
    badgeTint: Color = MorningGloryBlueDark,
    redBadgeCount: Int = 0,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(21.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (redBadgeCount > 0) {
            RedNumericBadge(count = redBadgeCount)
        } else if (!badgeText.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = badgeBg
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = badgeTint,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun LanguagePillToggle(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit
) {
    val options = listOf(AppLanguage.HI to "HI • हिन्दी", AppLanguage.EN to "EN • English", AppLanguage.GU to "GU • ગુજરાતી")
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(999.dp),
        color = SoftSkySurface,
        border = BorderStroke(1.dp, MorningGloryCardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { (lang, label) ->
                val isSelected = selected == lang
                val code = lang.name.lowercase()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isSelected) MorningGloryBlueDark else Color.Transparent)
                        .border(
                            width = if (isSelected) 1.dp else 0.dp,
                            color = if (isSelected) BrushedGold else Color.Transparent,
                            shape = RoundedCornerShape(999.dp)
                        )
                        .clickable { onSelect(lang) }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("menu_lang_$code"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) Color.White else MorningGloryBlueDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 66.dp, end = 14.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    )
}
