package com.example.util

import com.example.data.local.AttendanceEntity
import com.example.data.local.StaffEntity
import java.util.Calendar

data class DailyAttendanceSummary(
    val presentCount: Int,
    val halfDayCount: Int,
    val absentCount: Int,
    val leaveCount: Int
)

data class StaffRangeAttendanceReport(
    val staff: StaffEntity,
    val fromDateKey: String,
    val toDateKey: String,
    val presentCount: Int,
    val halfDayCount: Int,
    val absentCount: Int,
    val leaveCount: Int,
    val effectiveWorkingDays: Double,
    val totalOvertimeHours: Double,
    val totalAdvancePaid: Double,
    val records: List<AttendanceEntity>
)

object StaffAttendanceUtils {

    fun summarizeDay(
        activeStaff: List<StaffEntity>,
        attendance: List<AttendanceEntity>,
        dateKey: String
    ): DailyAttendanceSummary {
        val activeIds = activeStaff.map { it.id }.toSet()
        val dayRecords = attendance.filter { it.dateKey == dateKey && it.staffId in activeIds }
        return DailyAttendanceSummary(
            presentCount = dayRecords.count { it.status == "PRESENT" },
            halfDayCount = dayRecords.count { it.status == "HALF_DAY" },
            absentCount = dayRecords.count { it.status == "ABSENT" },
            leaveCount = dayRecords.count { it.status == "LEAVE" }
        )
    }

    /**
     * Computes a [fromMillis, toMillis] inclusive range ending on [anchorMillis]
     * going back [months] calendar months (e.g., 1, 3, or 4 months).
     */
    fun quickMonthRangeEndingAt(anchorMillis: Long, months: Int): Pair<Long, Long> {
        val safeMonths = months.coerceAtLeast(1)
        val endMillis = ReportPeriodUtils.endOfDayMillis(anchorMillis)
        val startCal = Calendar.getInstance().apply {
            timeInMillis = ReportPeriodUtils.startOfDayMillis(anchorMillis)
            add(Calendar.MONTH, -safeMonths)
            add(Calendar.DAY_OF_YEAR, 1)
        }
        val startMillis = ReportPeriodUtils.startOfDayMillis(startCal.timeInMillis)
        return startMillis to endMillis
    }

    fun buildStaffRangeReport(
        staff: StaffEntity,
        attendance: List<AttendanceEntity>,
        fromMillis: Long,
        toMillis: Long
    ): StaffRangeAttendanceReport {
        val startMillis = ReportPeriodUtils.startOfDayMillis(minOf(fromMillis, toMillis))
        val endMillis = ReportPeriodUtils.endOfDayMillis(maxOf(fromMillis, toMillis))
        val fromKey = formatDateKey(startMillis)
        val toKey = formatDateKey(endMillis)

        // Lexicographical yyyy-MM-dd comparison is exact for ISO-8601 date keys.
        val matched = attendance
            .filter { it.staffId == staff.id && it.dateKey in fromKey..toKey }
            .sortedBy { it.dateKey }

        val p = matched.count { it.status == "PRESENT" }
        val h = matched.count { it.status == "HALF_DAY" }
        val a = matched.count { it.status == "ABSENT" }
        val l = matched.count { it.status == "LEAVE" }
        val effectiveDays = p + (0.5 * h)

        return StaffRangeAttendanceReport(
            staff = staff,
            fromDateKey = fromKey,
            toDateKey = toKey,
            presentCount = p,
            halfDayCount = h,
            absentCount = a,
            leaveCount = l,
            effectiveWorkingDays = effectiveDays,
            totalOvertimeHours = matched.sumOf { it.overtimeHours },
            totalAdvancePaid = matched.sumOf { it.advancePaid },
            records = matched
        )
    }

    fun statusShortCode(status: String?): String = when (status) {
        "PRESENT" -> "P"
        "HALF_DAY" -> "H"
        "ABSENT" -> "A"
        "LEAVE" -> "L"
        else -> "-"
    }

    fun statusDisplayLabel(status: String?): String = when (status) {
        "PRESENT" -> "Present (P)"
        "HALF_DAY" -> "Half Day (H)"
        "ABSENT" -> "Absent (A)"
        "LEAVE" -> "Leave (L)"
        else -> "Not Marked"
    }
}
