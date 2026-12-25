package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.ui.theme.*
import com.example.util.formatRupees
import com.example.util.shareTextMessage
import com.example.viewmodel.AiChatMessage
import com.example.viewmodel.AiUiState
import com.example.viewmodel.ShopAiViewModel
import com.example.viewmodel.ShopViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AiAssistantScreen(
    shopViewModel: ShopViewModel,
    aiViewModel: ShopAiViewModel = viewModel()
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val language by shopViewModel.language.collectAsStateWithLifecycle()
    val metrics by shopViewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val balances by shopViewModel.customerBalances.collectAsStateWithLifecycle()
    val catalog by shopViewModel.catalogItems.collectAsStateWithLifecycle()
    val staff by shopViewModel.staffList.collectAsStateWithLifecycle()

    val uiState by aiViewModel.uiState.collectAsStateWithLifecycle()
    val messages by aiViewModel.messages.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val listState = rememberLazyListState()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bmp = loadScaledBitmap(context, uri, maxDim = 1024)
                if (bmp != null) {
                    selectedBitmap = bmp
                } else {
                    shopViewModel.emitMessage("Could not load selected image")
                }
            }
        }
    }

    val shopContextSummary = remember(metrics, balances, catalog, staff) {
        val topDebtors = balances.filter { it.netUdhar > 0.0 }
            .sortedByDescending { it.netUdhar }
            .take(5)
            .joinToString("; ") { "${it.customer.name}: ${formatRupees(it.netUdhar)}" }
            .ifBlank { "None" }
        val catalogSnapshot = catalog.take(6).joinToString("; ") {
            "${it.name} (${formatRupees(it.pricePerUnit)}/${it.unit})"
        }
        buildString {
            appendLine("Total Sales Billed: ${formatRupees(metrics.totalSales)} (${metrics.billsCount} bills)")
            appendLine("Total Received: ${formatRupees(metrics.totalReceived)}")
            appendLine("Total Pending Udhar: ${formatRupees(metrics.totalUdhar)}")
            appendLine("Total Purchases & Expenses: ${formatRupees(metrics.totalExpenses)}")
            appendLine("Net Cashflow: ${formatRupees(metrics.netCashflow)}")
            appendLine("Active Customers: ${metrics.customerCount}, Staff Count: ${staff.size}")
            appendLine("Top Pending Udhar Customers: $topDebtors")
            if (catalogSnapshot.isNotBlank()) appendLine("PVC/Steel Catalog Rates: $catalogSnapshot")
        }
    }

    val isBusy = uiState is AiUiState.Loading || uiState is AiUiState.Streaming

    LaunchedEffect(messages.size, uiState) {
        if (messages.isNotEmpty() || uiState is AiUiState.Streaming) {
            listState.animateScrollToItem(index = (messages.size).coerceAtLeast(0))
        }
    }

    fun submitPrompt(prompt: String, bitmap: Bitmap? = selectedBitmap) {
        if (isBusy) return
        aiViewModel.sendMessage(
            userPrompt = prompt,
            shopContextSummary = shopContextSummary,
            language = language,
            attachedImage = bitmap
        )
        inputText = ""
        selectedBitmap = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ai_assistant_screen")
    ) {
        // Live Shop Snapshot Header Banner
        Surface(
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(CopperBrass),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = s.aiAssistantTitle,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = s.aiAssistantTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = s.aiAssistantSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = CopperBrassLight
                            )
                        }
                    }
                    if (messages.isNotEmpty()) {
                        TextButton(
                            onClick = { aiViewModel.clearChat() },
                            colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                            modifier = Modifier.testTag("ai_clear_chat_button")
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = s.aiClearChat, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.aiClearChat, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                // Live context pills
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ContextMetricChip("${s.totalSale}: ${formatRupees(metrics.totalSales)}")
                    ContextMetricChip("${s.udharDue}: ${formatRupees(metrics.totalUdhar)}")
                    ContextMetricChip("${s.expenses}: ${formatRupees(metrics.totalExpenses)}")
                }
            }
        }

        // Quick Action Prompts Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val quickPrompts = listOf(
                Triple(
                    s.aiQuickBusinessHealth,
                    Icons.Filled.Analytics,
                    if (language == AppLanguage.HI)
                        "मेरी दुकान के अभी के सेल, जमा, उधार और खर्च का विश्लेषण करके 3 व्यावहारिक सुझाव दें।"
                    else
                        "Analyze my current sales, collections, pending udhar, and expenses and give 3 actionable steps to improve cashflow."
                ),
                Triple(
                    s.aiQuickUdharReminder,
                    Icons.Filled.MarkChatUnread,
                    if (language == AppLanguage.HI)
                        "मेरे बकाया उधार वाले ग्राहकों के लिए हिंदी और गुजराती/अंग्रेज़ी में एक विनम्र WhatsApp पेमेंट रिमाइंडर मैसेज लिखें।"
                    else
                        "Draft a polite, professional WhatsApp payment reminder message for my top pending Udhar customers."
                ),
                Triple(
                    s.aiQuickQuoteAdvice,
                    Icons.Filled.Kitchen,
                    if (language == AppLanguage.HI)
                        "10x8 फीट L-Shape Waterproof PVC मॉड्यूलर किचन और 25 Rft SS 304 ग्लास रेलिंग के लिए ग्राहक को समझाने हेतु मटेरियल व अनुमानित बजट बताएं।"
                    else
                        "Give a clear customer-friendly breakdown and rough estimate checklist for a 10x8 ft L-Shape Waterproof PVC modular kitchen and 25 Rft SS 304 glass railing."
                ),
                Triple(
                    s.aiQuickCostTips,
                    Icons.Filled.Savings,
                    if (language == AppLanguage.HI)
                        "PVC फर्नीचर व स्टील रेलिंग वर्कशॉप में मटेरियल वेस्टेज कम करने और मुनाफा बढ़ाने के 5 तरीके बताएं।"
                    else
                        "Share 5 practical ways to reduce sheet/pipe wastage and increase profit margins in a PVC furniture & SS railing workshop."
                )
            )
            quickPrompts.forEachIndexed { idx, (label, icon, prompt) ->
                AssistChip(
                    onClick = { submitPrompt(prompt, null) },
                    enabled = !isBusy,
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = CopperBrass) },
                    modifier = Modifier.testTag("ai_quick_prompt_$idx")
                )
            }
        }

        // Conversation Feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty() && uiState is AiUiState.Idle) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(CopperContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = CopperBrass, modifier = Modifier.size(28.dp))
                            }
                            Text(
                                text = if (language == AppLanguage.HI)
                                    "नमस्ते! मैं आपका Aravalli XSale AI सहायक हूँ।"
                                else
                                    "Hello! I am your Aravalli XSale AI Business Assistant.",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (language == AppLanguage.HI)
                                    "ऊपर दिए गए क्विक बटन दबाएँ, अपना सवाल लिखें, या किसी किचन/बालकनी की फोटो जोड़कर तुरंत सुझाव पाएँ।"
                                else
                                    "Tap a quick action above, ask any shop question, or attach a customer's kitchen or balcony site photo for instant guidance.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                ChatBubble(
                    message = msg,
                    onCopy = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("AI Reply", msg.text))
                        shopViewModel.emitMessage(if (language == AppLanguage.HI) "मैसेज कॉपी हो गया" else "Copied to clipboard")
                    },
                    onShare = {
                        shareTextMessage(context, s.aiAssistantTitle, msg.text)
                    }
                )
            }

            // Loading / Streaming bubble
            when (val state = uiState) {
                is AiUiState.Loading -> {
                    item(key = "ai_loading") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CopperBrass)
                                Text(s.aiThinking, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                is AiUiState.Streaming -> {
                    item(key = "ai_streaming") {
                        ChatBubble(
                            message = AiChatMessage(isUser = false, text = state.text),
                            isStreaming = true,
                            onCopy = {},
                            onShare = {}
                        )
                    }
                }
                is AiUiState.Error -> {
                    item(key = "ai_error") {
                        val isAppCheckOrOffline = remember(state.message) {
                            state.message.contains("App Check", ignoreCase = true) ||
                                state.message.contains("Template-Only", ignoreCase = true) ||
                                state.message.contains("token", ignoreCase = true) ||
                                state.message.contains("offline", ignoreCase = true) ||
                                state.message.contains("network", ignoreCase = true)
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth().testTag("ai_error_card"),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (isAppCheckOrOffline) {
                                    Text(
                                        text = when (language) {
                                            AppLanguage.HI -> "ऑफलाइन सुरक्षित: Room डेटाबेस, PDF बिल, व्हाट्सएप शेयर, कारपेंटर/स्टाफ हिसाब और सभी एस्टीमेटर बिना AI के भी 100% चालू हैं।"
                                            AppLanguage.GU -> "ઓફલાઇન સુરક્ષિત: Room ડેટાબેઝ, PDF બિલ, WhatsApp શેર, કાર્પેન્ટર/સ્ટાફ હિસાબ અને બધા એસ્ટિમેટર AI વગર પણ 100% ચાલુ છે."
                                            AppLanguage.EN -> "Room offline fallback active: billing, PDFs, WhatsApp share, staff/carpenter hisab, and all estimators keep working normally."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { aiViewModel.retryLastRequest() },
                                    modifier = Modifier.align(Alignment.End).testTag("ai_retry_button")
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        when (language) {
                                            AppLanguage.HI -> "पुनः प्रयास करें"
                                            AppLanguage.GU -> "ફરી પ્રયાસ કરો"
                                            AppLanguage.EN -> "Retry"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                else -> Unit
            }
        }

        // Attached Photo Preview Bar
        selectedBitmap?.let { bmp ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = s.aiAttachPhoto,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Text(
                        text = s.aiAttachPhoto,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { selectedBitmap = null }) {
                        Icon(Icons.Filled.Close, contentDescription = s.cancel)
                    }
                }
            }
        }

        // Bottom Input Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isBusy,
                    modifier = Modifier.testTag("ai_attach_photo_button")
                ) {
                    Icon(
                        Icons.Filled.AddPhotoAlternate,
                        contentDescription = s.aiAttachPhoto,
                        tint = CopperBrass
                    )
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text(s.aiAskPlaceholder, style = MaterialTheme.typography.bodySmall) },
                    maxLines = 3,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_prompt_input")
                )

                FilledIconButton(
                    onClick = { submitPrompt(inputText) },
                    enabled = !isBusy && (inputText.isNotBlank() || selectedBitmap != null),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                }
            }
        }
    }
}

@Composable
private fun ContextMetricChip(text: String) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.14f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ChatBubble(
    message: AiChatMessage,
    isStreaming: Boolean = false,
    onCopy: () -> Unit,
    onShare: () -> Unit
) {
    val isUser = message.isUser
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            border = if (isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            modifier = Modifier.widthIn(max = 330.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                message.attachedImage?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Attached photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )
                if (!isUser && !isStreaming) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(onClick = onCopy, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Filled.ContentCopy,
                                contentDescription = "Copy",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = onShare, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Filled.Share,
                                contentDescription = "Share",
                                tint = CopperBrass,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private suspend fun loadScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return@withContext null
            val scale = minOf(1f, maxDim.toFloat() / maxOf(raw.width, raw.height).coerceAtLeast(1))
            if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    raw,
                    (raw.width * scale).toInt().coerceAtLeast(1),
                    (raw.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                raw
            }
        }.getOrNull()
    }
