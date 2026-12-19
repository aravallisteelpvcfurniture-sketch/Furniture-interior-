package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AttendanceEntity
import com.example.data.local.StaffEntity
import com.example.data.repository.UserRole
import com.example.localization.LocalAppStrings
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.*
import com.example.util.*
import com.example.viewmodel.ShopViewModel
import java.util.Locale

private enum class StaffDatePickerTarget {
    DAILY_DATE,
    RANGE_FROM,
    RANGE_TO
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffAttendanceScreen(
    viewModel: ShopViewModel
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val staffList by viewModel.staffList.collectAsStateWithLifecycle()
    val attendance by viewModel.attendanceList.collectAsStateWithLifecycle()
    val shop by viewModel.shopSettings.collectAsStateWithLifecycle()
    val role by viewModel.activeRole.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Daily Attendance, 1 = Roster
    var selectedDateMillis by remember {
        mutableLongStateOf(ReportPeriodUtils.startOfDayMillis(System.currentTimeMillis()))
    }
    var quickStaffName by remember { mutableStateOf("") }

    var editingStaff by remember { mutableStateOf<StaffEntity?>(null) }
    var showStaffDialog by remember { mutableStateOf(false) }
    var deleteStaffTarget by remember { mutableStateOf<StaffEntity?>(null) }
    var advanceDialogStaff by remember { mutableStateOf<StaffEntity?>(null) }
    var showRangeModal by remember { mutableStateOf(false) }

    // Range PDF modal state (default 4 Months ending on selectedDateMillis)
    var rangeStaffId by remember { mutableStateOf("") }
    var rangePresetMonths by remember { mutableStateOf<Int?>(4) }
    val initialRange = remember(selectedDateMillis) {
        StaffAttendanceUtils.quickMonthRangeEndingAt(selectedDateMillis, 4)
    }
    var rangeFromMillis by remember { mutableLongStateOf(initialRange.first) }
    var rangeToMillis by remember { mutableLongStateOf(initialRange.second) }

    var activeDatePicker by remember { mutableStateOf<StaffDatePickerTarget?>(null) }

    val activeStaff = remember(staffList) { staffList.filter { it.active } }
    val dateKey = remember(selectedDateMillis) { formatDateKey(selectedDateMillis) }
    val dateLabel = remember(selectedDateMillis) { formatDate(selectedDateMillis) }
    val daySummary = remember(activeStaff, attendance, dateKey) {
        StaffAttendanceUtils.summarizeDay(activeStaff, attendance, dateKey)
    }

    LaunchedEffect(activeStaff) {
        if (rangeStaffId.isBlank() && activeStaff.isNotEmpty()) {
            rangeStaffId = activeStaff.first().id
        } else if (activeStaff.isNotEmpty() && activeStaff.none { it.id == rangeStaffId }) {
            rangeStaffId = activeStaff.first().id
        }
    }

    fun addQuickStaff() {
        val trimmed = quickStaffName.trim()
        if (trimmed.isNotEmpty()) {
            viewModel.saveStaff(StaffEntity(name = trimmed, role = "Staff", active = true))
            quickStaffName = ""
            focusManager.clearFocus()
        }
    }

    fun triggerDayPdf() {
        PdfGenerator.printOrShareDayAttendancePdf(
            context = context,
            dateKey = dateKey,
            dateLabel = dateLabel,
            activeStaff = activeStaff,
            attendance = attendance,
            summary = daySummary,
            shop = shop
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ReportCanvasCream)
            .testTag("staff_screen")
    ) {
        // Top Action Bar: Daily/Roster pill + compact "Range PDF" and "Day PDF" buttons on right
        Surface(
            color = SurfaceWhite,
            border = BorderStroke(1.dp, AppleBorderLight),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactSegmentPill(
                        label = "Daily",
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.testTag("staff_tab_daily")
                    )
                    CompactSegmentPill(
                        label = "Roster (${activeStaff.size})",
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.testTag("staff_tab_roster")
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            val preset = rangePresetMonths ?: 4
                            val range = StaffAttendanceUtils.quickMonthRangeEndingAt(selectedDateMillis, preset)
                            rangeFromMillis = range.first
                            rangeToMillis = range.second
                            if (rangeStaffId.isBlank() && activeStaff.isNotEmpty()) {
                                rangeStaffId = activeStaff.first().id
                            }
                            showRangeModal = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AppleBorderLight),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = SurfaceWhite,
                            contentColor = AppleDarkInk
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("staff_range_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DateRange,
                            contentDescription = "Range PDF",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Range PDF",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    Button(
                        onClick = { triggerDayPdf() },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppleDarkInk,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("staff_day_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PictureAsPdf,
                            contentDescription = "Day PDF",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Day PDF",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Date switcher bar: < [YYYY-MM-DD] >
                item {
                    Surface(
                        color = SurfaceWhite,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, AppleBorderLight),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { selectedDateMillis = ReportPeriodUtils.shiftDay(selectedDateMillis, -1) },
                                modifier = Modifier.testTag("staff_prev_day_button")
                            ) {
                                Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous Day", tint = AppleDarkInk)
                            }
                            Surface(
                                onClick = { activeDatePicker = StaffDatePickerTarget.DAILY_DATE },
                                shape = RoundedCornerShape(10.dp),
                                color = AppleSurfaceMuted,
                                border = BorderStroke(1.dp, AppleBorderLight),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("staff_date_picker_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CalendarToday,
                                        contentDescription = null,
                                        tint = AppleTextMuted,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "$dateKey ($dateLabel)",
                                        color = AppleDarkInk,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = { selectedDateMillis = ReportPeriodUtils.shiftDay(selectedDateMillis, 1) },
                                modifier = Modifier.testTag("staff_next_day_button")
                            ) {
                                Icon(Icons.Filled.ChevronRight, contentDescription = "Next Day", tint = AppleDarkInk)
                            }
                        }
                    }
                }

                // 2. 4 KPI Cards: Present (P), Half Day (H), Absent (A), Leave (L - छुट्टी)
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AttendanceKpiMiniCard(
                            code = "P",
                            label = "Present",
                            count = daySummary.presentCount,
                            accent = CreditGreen,
                            bg = CreditGreenBg,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_present_count")
                        )
                        AttendanceKpiMiniCard(
                            code = "H",
                            label = "Half Day",
                            count = daySummary.halfDayCount,
                            accent = ExpenseAmber,
                            bg = ExpenseAmberBg,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_half_day_count")
                        )
                        AttendanceKpiMiniCard(
                            code = "A",
                            label = "Absent",
                            count = daySummary.absentCount,
                            accent = UdharRed,
                            bg = UdharRedBg,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_absent_count")
                        )
                        AttendanceKpiMiniCard(
                            code = "L",
                            label = "Leave (छुट्टी)",
                            count = daySummary.leaveCount,
                            accent = LeaveBlue,
                            bg = LeaveBlueBg,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_leave_count")
                        )
                    }
                }

                // 3. Inline Add Staff Row: text input + "+ Add" button
                item {
                    Surface(
                        color = SurfaceWhite,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, AppleBorderLight),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = quickStaffName,
                                onValueChange = { quickStaffName = it },
                                placeholder = { Text("New staff name...", color = AppleTextMuted) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { addQuickStaff() }),
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = AppleSurfaceMuted,
                                    unfocusedContainerColor = AppleSurfaceMuted,
                                    focusedBorderColor = AppleDarkInk,
                                    unfocusedBorderColor = AppleBorderLight,
                                    focusedTextColor = AppleDarkInk,
                                    unfocusedTextColor = AppleDarkInk
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_add_staff_input")
                            )
                            Button(
                                onClick = { addQuickStaff() },
                                enabled = quickStaffName.trim().isNotEmpty(),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AppleDarkInk,
                                    contentColor = Color.White,
                                    disabledContainerColor = AppleSurfacePill,
                                    disabledContentColor = AppleTextMuted
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("quick_add_staff_button")
                            ) {
                                Text("+ Add", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // 4. Staff List with P / H / A / L status buttons
                if (activeStaff.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Groups,
                            message = s.noRecordsYet,
                            actionLabel = s.addStaff,
                            onAction = { editingStaff = null; showStaffDialog = true }
                        )
                    }
                } else {
                    items(activeStaff, key = { "att_${it.id}" }) { member ->
                        val todayRec = attendance.firstOrNull { it.staffId == member.id && it.dateKey == dateKey }
                        StaffDailyAttendanceCard(
                            member = member,
                            todayRec = todayRec,
                            onSelectStatus = { statusCode ->
                                viewModel.markAttendance(
                                    staff = member,
                                    dateKey = dateKey,
                                    status = statusCode,
                                    overtimeHours = todayRec?.overtimeHours ?: 0.0,
                                    advancePaid = todayRec?.advancePaid ?: 0.0,
                                    note = todayRec?.note ?: ""
                                )
                            },
                            onOpenOtAdvance = { advanceDialogStaff = member },
                            onOpenHistoryPdf = {
                                rangeStaffId = member.id
                                val range = StaffAttendanceUtils.quickMonthRangeEndingAt(
                                    selectedDateMillis,
                                    rangePresetMonths ?: 4
                                )
                                rangeFromMillis = range.first
                                rangeToMillis = range.second
                                showRangeModal = true
                            }
                        )
                    }
                }
            }
        } else {
            // Staff Roster Tab (for detailed wage, role, phone, call, edit, delete management)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Button(
                        onClick = { editingStaff = null; showStaffDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppleDarkInk,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("roster_add_staff_button")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(s.addStaff, fontWeight = FontWeight.Bold)
                    }
                }

                if (staffList.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.PersonAdd,
                            message = s.noRecordsYet
                        )
                    }
                } else {
                    items(staffList, key = { it.id }) { member ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                            border = BorderStroke(1.dp, AppleBorderLight),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = member.name,
                                        color = AppleDarkInk,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${member.role} • ${member.phone.ifBlank { "No phone" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AppleTextMuted
                                    )
                                    Text(
                                        text = "${s.dailyWage}: ${formatRupees(member.dailyWage)} • ${s.monthlySalary}: ${formatRupees(member.monthlySalary)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppleDarkInk,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                if (member.phone.isNotBlank()) {
                                    IconButton(onClick = { dialPhone(context, member.phone) }) {
                                        Icon(Icons.Filled.Call, contentDescription = "Call", tint = AppleDarkInk)
                                    }
                                }
                                if (role == UserRole.OWNER) {
                                    IconButton(onClick = { editingStaff = member; showStaffDialog = true }) {
                                        Icon(Icons.Filled.Edit, contentDescription = s.edit, tint = AppleDarkInk)
                                    }
                                    IconButton(onClick = { deleteStaffTarget = member }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = s.delete, tint = UdharRed)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Staff History / 4-Month Report Modal ("Range PDF")
    if (showRangeModal) {
        val selectedMember = activeStaff.firstOrNull { it.id == rangeStaffId } ?: activeStaff.firstOrNull()
        val liveRangeReport = remember(selectedMember, attendance, rangeFromMillis, rangeToMillis) {
            selectedMember?.let {
                StaffAttendanceUtils.buildStaffRangeReport(
                    staff = it,
                    attendance = attendance,
                    fromMillis = rangeFromMillis,
                    toMillis = rangeToMillis
                )
            }
        }

        StaffRangeReportModal(
            staffList = activeStaff,
            selectedStaff = selectedMember,
            selectedPresetMonths = rangePresetMonths,
            fromMillis = rangeFromMillis,
            toMillis = rangeToMillis,
            previewReport = liveRangeReport,
            onSelectStaff = { rangeStaffId = it.id },
            onSelectQuickMonths = { months ->
                rangePresetMonths = months
                val shifted = StaffAttendanceUtils.quickMonthRangeEndingAt(selectedDateMillis, months)
                rangeFromMillis = shifted.first
                rangeToMillis = shifted.second
            },
            onPickFromDate = { activeDatePicker = StaffDatePickerTarget.RANGE_FROM },
            onPickToDate = { activeDatePicker = StaffDatePickerTarget.RANGE_TO },
            onGeneratePdf = {
                liveRangeReport?.let { report ->
                    PdfGenerator.printOrShareStaffRangeAttendancePdf(
                        context = context,
                        report = report,
                        shop = shop
                    )
                }
                showRangeModal = false
            },
            onDismiss = { showRangeModal = false }
        )
    }

    // Material 3 DatePickerDialog shared across daily switcher & range modal
    activeDatePicker?.let { target ->
        val initialLocal = when (target) {
            StaffDatePickerTarget.DAILY_DATE -> selectedDateMillis
            StaffDatePickerTarget.RANGE_FROM -> rangeFromMillis
            StaffDatePickerTarget.RANGE_TO -> rangeToMillis
        }
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = ReportPeriodUtils.localDayToUtcDatePickerMillis(initialLocal)
        )
        DatePickerDialog(
            onDismissRequest = { activeDatePicker = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { utc ->
                            val pickedLocal = ReportPeriodUtils.utcDatePickerMillisToLocalDay(utc)
                            when (target) {
                                StaffDatePickerTarget.DAILY_DATE -> selectedDateMillis = pickedLocal
                                StaffDatePickerTarget.RANGE_FROM -> {
                                    rangePresetMonths = null
                                    rangeFromMillis = pickedLocal
                                    if (rangeFromMillis > rangeToMillis) {
                                        rangeToMillis = ReportPeriodUtils.endOfDayMillis(pickedLocal)
                                    }
                                }
                                StaffDatePickerTarget.RANGE_TO -> {
                                    rangePresetMonths = null
                                    rangeToMillis = ReportPeriodUtils.endOfDayMillis(pickedLocal)
                                    if (rangeToMillis < rangeFromMillis) {
                                        rangeFromMillis = ReportPeriodUtils.startOfDayMillis(pickedLocal)
                                    }
                                }
                            }
                        }
                        activeDatePicker = null
                    }
                ) {
                    Text("OK", color = AppleDarkInk, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { activeDatePicker = null }) {
                    Text(s.cancel, color = AppleTextMuted)
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showStaffDialog) {
        StaffEditorDialog(
            initial = editingStaff,
            onSave = { viewModel.saveStaff(it); showStaffDialog = false },
            onDismiss = { showStaffDialog = false }
        )
    }

    advanceDialogStaff?.let { member ->
        val existing = attendance.firstOrNull { it.staffId == member.id && it.dateKey == dateKey }
        var otText by remember {
            mutableStateOf(if ((existing?.overtimeHours ?: 0.0) == 0.0) "" else existing!!.overtimeHours.toString())
        }
        var advText by remember {
            mutableStateOf(if ((existing?.advancePaid ?: 0.0) == 0.0) "" else existing!!.advancePaid.toString())
        }
        var note by remember { mutableStateOf(existing?.note ?: "") }
        AlertDialog(
            onDismissRequest = { advanceDialogStaff = null },
            containerColor = SurfaceWhite,
            title = { Text("${member.name} ($dateKey)", color = AppleDarkInk, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = otText,
                        onValueChange = { otText = it },
                        label = { Text(s.overtimeHrs) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = advText,
                        onValueChange = { advText = it },
                        label = { Text(s.advancePaid) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(s.notes) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.markAttendance(
                            staff = member,
                            dateKey = dateKey,
                            status = existing?.status ?: "PRESENT",
                            overtimeHours = otText.toDoubleOrNull() ?: 0.0,
                            advancePaid = advText.toDoubleOrNull() ?: 0.0,
                            note = note.trim()
                        )
                        advanceDialogStaff = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppleDarkInk, contentColor = Color.White)
                ) { Text(s.save) }
            },
            dismissButton = {
                TextButton(onClick = { advanceDialogStaff = null }) {
                    Text(s.cancel, color = AppleTextMuted)
                }
            }
        )
    }

    deleteStaffTarget?.let { target ->
        ConfirmDeleteDialog(
            title = s.confirmDelete,
            message = "${target.name} — ${s.confirmDeleteMessage}",
            onConfirm = { viewModel.deleteStaff(target); deleteStaffTarget = null },
            onDismiss = { deleteStaffTarget = null }
        )
    }
}

@Composable
private fun CompactSegmentPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) AppleDarkInk else AppleSurfacePill,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                color = if (selected) Color.White else AppleDarkInk,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AttendanceKpiMiniCard(
    code: String,
    label: String,
    count: Int,
    accent: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        border = BorderStroke(1.dp, AppleBorderLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(bg)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = code,
                    color = accent,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = count.toString(),
                style = MonoMetricLarge,
                color = AppleDarkInk,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = AppleTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StaffDailyAttendanceCard(
    member: StaffEntity,
    todayRec: AttendanceEntity?,
    onSelectStatus: (String) -> Unit,
    onOpenOtAdvance: () -> Unit,
    onOpenHistoryPdf: () -> Unit
) {
    val currentStatus = todayRec?.status
    val (statusLabel, statusTint, statusBg) = when (currentStatus) {
        "PRESENT" -> Triple("Present (P)", CreditGreen, CreditGreenBg)
        "HALF_DAY" -> Triple("Half Day (H)", ExpenseAmber, ExpenseAmberBg)
        "ABSENT" -> Triple("Absent (A)", UdharRed, UdharRedBg)
        "LEAVE" -> Triple("Leave (छुट्टी)", LeaveBlue, LeaveBlueBg)
        else -> Triple("Not Marked", AppleTextMuted, AppleSurfacePill)
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        border = BorderStroke(1.dp, AppleBorderLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = member.name,
                        color = AppleDarkInk,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = buildString {
                        append(member.role.ifBlank { "Staff" })
                        if (member.dailyWage > 0) append(" • ${formatRupees(member.dailyWage)}/d")
                        if (todayRec != null && (todayRec.overtimeHours > 0 || todayRec.advancePaid > 0)) {
                            append(" • OT ${formatNumber(todayRec.overtimeHours)}h")
                            if (todayRec.advancePaid > 0) append(" • Adv ${formatRupees(todayRec.advancePaid)}")
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppleTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusBg
                ) {
                    Text(
                        text = statusLabel,
                        color = statusTint,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // 4 Status Buttons: P (Green), H (Amber), A (Red), L (Blue)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StatusActionButton(
                    code = "P",
                    selected = currentStatus == "PRESENT",
                    activeColor = CreditGreen,
                    onClick = { onSelectStatus("PRESENT") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("status_p_${member.id}")
                )
                StatusActionButton(
                    code = "H",
                    selected = currentStatus == "HALF_DAY",
                    activeColor = ExpenseAmber,
                    onClick = { onSelectStatus("HALF_DAY") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("status_h_${member.id}")
                )
                StatusActionButton(
                    code = "A",
                    selected = currentStatus == "ABSENT",
                    activeColor = UdharRed,
                    onClick = { onSelectStatus("ABSENT") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("status_a_${member.id}")
                )
                StatusActionButton(
                    code = "L",
                    selected = currentStatus == "LEAVE",
                    activeColor = LeaveBlue,
                    onClick = { onSelectStatus("LEAVE") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("status_l_${member.id}")
                )
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onOpenHistoryPdf,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.History, contentDescription = null, tint = AppleTextMuted, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("4-Month PDF", color = AppleTextMuted, style = MaterialTheme.typography.labelSmall)
                }

                TextButton(
                    onClick = onOpenOtAdvance,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Payments, contentDescription = null, tint = AppleDarkInk, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("OT / Adv", color = AppleDarkInk, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun StatusActionButton(
    code: String,
    selected: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) activeColor else AppleSurfaceMuted,
        border = BorderStroke(1.dp, if (selected) activeColor else AppleBorderLight),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = code,
                color = if (selected) Color.White else AppleDarkInk,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StaffRangeReportModal(
    staffList: List<StaffEntity>,
    selectedStaff: StaffEntity?,
    selectedPresetMonths: Int?,
    fromMillis: Long,
    toMillis: Long,
    previewReport: StaffRangeAttendanceReport?,
    onSelectStaff: (StaffEntity) -> Unit,
    onSelectQuickMonths: (Int) -> Unit,
    onPickFromDate: () -> Unit,
    onPickToDate: () -> Unit,
    onGeneratePdf: () -> Unit,
    onDismiss: () -> Unit
) {
    var staffDropdownExpanded by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = SurfaceWhite,
            tonalElevation = 0.dp,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, AppleBorderLight),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp)
                .testTag("staff_range_modal")
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Staff History Report",
                            style = MaterialTheme.typography.titleMedium,
                            color = AppleDarkInk,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "1 to 4 Months Attendance PDF",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppleTextMuted
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = AppleDarkInk)
                    }
                }

                // Staff Dropdown (<select>)
                ExposedDropdownMenuBox(
                    expanded = staffDropdownExpanded,
                    onExpandedChange = { staffDropdownExpanded = !staffDropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedStaff?.name ?: "No staff added",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Select Staff") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = staffDropdownExpanded) },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = AppleSurfaceMuted,
                            unfocusedContainerColor = AppleSurfaceMuted,
                            focusedBorderColor = AppleDarkInk,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleDarkInk,
                            unfocusedTextColor = AppleDarkInk
                        ),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("range_modal_staff_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = staffDropdownExpanded,
                        onDismissRequest = { staffDropdownExpanded = false },
                        containerColor = SurfaceWhite
                    ) {
                        staffList.forEach { member ->
                            DropdownMenuItem(
                                text = { Text("${member.name} (${member.role})", color = AppleDarkInk) },
                                onClick = {
                                    onSelectStaff(member)
                                    staffDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                // Quick Range Chips: 1 Month, 3 Months, 4 Months
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(1 to "1 Month", 3 to "3 Months", 4 to "4 Months").forEach { (months, label) ->
                        val active = selectedPresetMonths == months
                        Surface(
                            onClick = { onSelectQuickMonths(months) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) AppleDarkInk else AppleSurfaceMuted,
                            border = BorderStroke(1.dp, if (active) AppleDarkInk else AppleBorderLight),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("quick_range_${months}m")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                Text(
                                    text = label,
                                    color = if (active) Color.White else AppleDarkInk,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Manual From Date and To Date pickers
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ModalDateFieldButton(
                        label = "From Date",
                        value = formatDateKey(fromMillis),
                        onClick = onPickFromDate,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("range_modal_from_date")
                    )
                    ModalDateFieldButton(
                        label = "To Date",
                        value = formatDateKey(toMillis),
                        onClick = onPickToDate,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("range_modal_to_date")
                    )
                }

                // Live KPI Summary Strip: P, H, A, L, Effective Working Days = P + 0.5*H
                previewReport?.let { rep ->
                    Surface(
                        color = ReportCanvasCream,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, AppleBorderLight),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("P: ${rep.presentCount}", color = CreditGreen, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text("H: ${rep.halfDayCount}", color = ExpenseAmber, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text("A: ${rep.absentCount}", color = UdharRed, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text("L: ${rep.leaveCount}", color = LeaveBlue, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                            val effStr = if (rep.effectiveWorkingDays % 1.0 == 0.0) {
                                rep.effectiveWorkingDays.toInt().toString()
                            } else {
                                String.format(Locale.getDefault(), "%.1f", rep.effectiveWorkingDays)
                            }
                            Text(
                                text = "Effective Working Days (P + 0.5×H): $effStr",
                                color = AppleDarkInk,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Button(
                    onClick = onGeneratePdf,
                    enabled = selectedStaff != null,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppleDarkInk,
                        contentColor = Color.White,
                        disabledContainerColor = AppleSurfacePill,
                        disabledContentColor = AppleTextMuted
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("range_modal_pdf_nikalein_button")
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("PDF Nikalein", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ModalDateFieldButton(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = AppleSurfaceMuted,
        border = BorderStroke(1.dp, AppleBorderLight),
        modifier = modifier.heightIn(min = 52.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = AppleTextMuted
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = AppleDarkInk,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun StaffEditorDialog(
    initial: StaffEntity?,
    onSave: (StaffEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var roleText by remember { mutableStateOf(initial?.role ?: "Fitter") }
    var dailyWageText by remember {
        mutableStateOf(if ((initial?.dailyWage ?: 0.0) == 0.0) "" else initial!!.dailyWage.toString())
    }
    var monthlyText by remember {
        mutableStateOf(if ((initial?.monthlySalary ?: 0.0) == 0.0) "" else initial!!.monthlySalary.toString())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = { Text(s.addStaff, color = AppleDarkInk, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("${s.name} *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(s.phone) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Fitter", "Welder", "Carpenter", "Helper").forEach { r ->
                        FilterChip(
                            selected = roleText == r,
                            onClick = { roleText = r },
                            label = { Text(r, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = dailyWageText,
                    onValueChange = {
                        dailyWageText = it
                        val d = it.toDoubleOrNull()
                        if (d != null) monthlyText = (d * 30).toLong().toString()
                    },
                    label = { Text(s.dailyWage) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = monthlyText,
                    onValueChange = { monthlyText = it },
                    label = { Text(s.monthlySalary) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isNotEmpty()) {
                        onSave(
                            (initial ?: StaffEntity()).copy(
                                name = name.trim(),
                                phone = phone.trim(),
                                role = roleText,
                                dailyWage = dailyWageText.toDoubleOrNull() ?: 0.0,
                                monthlySalary = monthlyText.toDoubleOrNull() ?: 0.0,
                                active = true
                            )
                        )
                    }
                },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = AppleDarkInk, contentColor = Color.White)
            ) { Text(s.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(s.cancel, color = AppleTextMuted)
            }
        }
    )
}
