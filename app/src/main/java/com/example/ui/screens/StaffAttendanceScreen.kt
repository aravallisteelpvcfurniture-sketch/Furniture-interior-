package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.StaffEntity
import com.example.data.repository.UserRole
import com.example.localization.LocalAppStrings
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.*
import com.example.util.dialPhone
import com.example.util.formatDate
import com.example.util.formatDateKey
import com.example.util.formatMonthKey
import com.example.util.formatRupees
import com.example.viewmodel.ShopViewModel
import java.util.Calendar

@Composable
fun StaffAttendanceScreen(
    viewModel: ShopViewModel
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val staffList by viewModel.staffList.collectAsStateWithLifecycle()
    val attendance by viewModel.attendanceList.collectAsStateWithLifecycle()
    val role by viewModel.activeRole.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Daily Attendance, 1 = Staff Roster
    var dayOffset by remember { mutableIntStateOf(0) }
    var editingStaff by remember { mutableStateOf<StaffEntity?>(null) }
    var showStaffDialog by remember { mutableStateOf(false) }
    var deleteStaffTarget by remember { mutableStateOf<StaffEntity?>(null) }
    var advanceDialogStaff by remember { mutableStateOf<StaffEntity?>(null) }

    val selectedCal = remember(dayOffset) {
        Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, dayOffset) }
    }
    val dateKey = formatDateKey(selectedCal.timeInMillis)
    val monthKey = formatMonthKey(selectedCal.timeInMillis)

    Box(modifier = Modifier.fillMaxSize().testTag("staff_screen")) {
        Column(modifier = Modifier.fillMaxSize()) {
            TabRow(selectedTabIndex = selectedTab, containerColor = MaterialTheme.colorScheme.surface) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(s.attendance) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("${s.staffList} (${staffList.size})") })
            }

            if (selectedTab == 0) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = { dayOffset-- }) { Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous Day") }
                        Text(formatDate(selectedCal.timeInMillis), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { dayOffset++ }) { Icon(Icons.Filled.ChevronRight, contentDescription = "Next Day") }
                    }
                }

                val activeStaff = staffList.filter { it.active }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                            val monthRecs = attendance.filter { it.staffId == member.id && it.dateKey.startsWith(monthKey) }
                            val presentDays = monthRecs.sumOf {
                                when (it.status) {
                                    "PRESENT" -> 1.0
                                    "HALF_DAY" -> 0.5
                                    else -> 0.0
                                }
                            }
                            val monthAdvance = monthRecs.sumOf { it.advancePaid }
                            val earned = (presentDays * member.dailyWage) - monthAdvance

                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(member.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text(
                                                "${member.role} • ${formatRupees(member.dailyWage)}/day • Month: $presentDays d",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(formatRupees(earned.coerceAtLeast(0.0)), style = MonoMetricMedium, color = CreditGreen, fontWeight = FontWeight.Bold)
                                            if (monthAdvance > 0) {
                                                Text("Adv: ${formatRupees(monthAdvance)}", style = MaterialTheme.typography.labelSmall, color = ExpenseAmber)
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                        val statuses = listOf(
                                            "PRESENT" to s.present,
                                            "HALF_DAY" to s.halfDay,
                                            "ABSENT" to s.absent,
                                            "LEAVE" to s.leave
                                        )
                                        statuses.forEach { (code, label) ->
                                            val isSelected = todayRec?.status == code
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = {
                                                    viewModel.markAttendance(
                                                        staff = member,
                                                        dateKey = dateKey,
                                                        status = code,
                                                        overtimeHours = todayRec?.overtimeHours ?: 0.0,
                                                        advancePaid = todayRec?.advancePaid ?: 0.0,
                                                        note = todayRec?.note ?: ""
                                                    )
                                                },
                                                label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            if (todayRec != null && (todayRec.overtimeHours > 0 || todayRec.advancePaid > 0))
                                                "OT: ${todayRec.overtimeHours}h • Adv: ${formatRupees(todayRec.advancePaid)}"
                                            else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        TextButton(onClick = { advanceDialogStaff = member }) {
                                            Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("${s.overtimeHrs} / ${s.advancePaid}", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (staffList.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.PersonAdd,
                                message = s.noRecordsYet,
                                actionLabel = s.addStaff,
                                onAction = { editingStaff = null; showStaffDialog = true }
                            )
                        }
                    } else {
                        items(staffList, key = { it.id }) { member ->
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(member.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("${member.role} • ${member.phone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            "${s.dailyWage}: ${formatRupees(member.dailyWage)} • ${s.monthlySalary}: ${formatRupees(member.monthlySalary)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (member.phone.isNotBlank()) {
                                        IconButton(onClick = { dialPhone(context, member.phone) }) {
                                            Icon(Icons.Filled.Call, contentDescription = "Call")
                                        }
                                    }
                                    if (role == UserRole.OWNER) {
                                        IconButton(onClick = { editingStaff = member; showStaffDialog = true }) {
                                            Icon(Icons.Filled.Edit, contentDescription = s.edit)
                                        }
                                        IconButton(onClick = { deleteStaffTarget = member }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = s.delete, tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (role == UserRole.OWNER) {
            ExtendedFloatingActionButton(
                onClick = { editingStaff = null; showStaffDialog = true },
                icon = { Icon(Icons.Filled.PersonAdd, contentDescription = null) },
                text = { Text(s.addStaff) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("add_staff_fab")
            )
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
        var otText by remember { mutableStateOf(if ((existing?.overtimeHours ?: 0.0) == 0.0) "" else existing!!.overtimeHours.toString()) }
        var advText by remember { mutableStateOf(if ((existing?.advancePaid ?: 0.0) == 0.0) "" else existing!!.advancePaid.toString()) }
        var note by remember { mutableStateOf(existing?.note ?: "") }
        AlertDialog(
            onDismissRequest = { advanceDialogStaff = null },
            title = { Text("${member.name} ($dateKey)") },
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
                Button(onClick = {
                    viewModel.markAttendance(
                        staff = member,
                        dateKey = dateKey,
                        status = existing?.status ?: "PRESENT",
                        overtimeHours = otText.toDoubleOrNull() ?: 0.0,
                        advancePaid = advText.toDoubleOrNull() ?: 0.0,
                        note = note.trim()
                    )
                    advanceDialogStaff = null
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { advanceDialogStaff = null }) { Text(s.cancel) } }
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
private fun StaffEditorDialog(
    initial: StaffEntity?,
    onSave: (StaffEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var roleText by remember { mutableStateOf(initial?.role ?: "Fitter") }
    var dailyWageText by remember { mutableStateOf(if ((initial?.dailyWage ?: 0.0) == 0.0) "" else initial!!.dailyWage.toString()) }
    var monthlyText by remember { mutableStateOf(if ((initial?.monthlySalary ?: 0.0) == 0.0) "" else initial!!.monthlySalary.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.addStaff) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("${s.name} *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(s.phone) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Fitter", "Welder", "Carpenter", "Helper").forEach { r ->
                        FilterChip(selected = roleText == r, onClick = { roleText = r }, label = { Text(r, style = MaterialTheme.typography.labelSmall) })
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
                enabled = name.trim().isNotEmpty()
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}
