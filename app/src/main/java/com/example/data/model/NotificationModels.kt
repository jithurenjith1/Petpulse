package com.petpulse.app.data.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * One row in the notification inbox.
 *
 * The inbox has no collection of its own: every row below is derived from data
 * the app already reads (lost_pet_alerts, orders, bookings, support_tickets and
 * the caller's own users/{uid} document). Nothing here is written back except
 * `notificationsReadAt`, which is what the bell badge counts from.
 */
enum class NotificationKind { LOST_PET, ORDER, BOOKING, SUPPORT, VACCINATION, CARE_PLAN }

/** Where a tap on the row should land. Resolved to a real screen by MainActivity. */
enum class NotificationTarget { LOST_PET_ALERTS, MY_ORDERS, MY_BOOKINGS, SUPPORT, VACCINATIONS, CARE_PLAN }

/**
 * @param sortAt     ordering key, newest first. For an event row this is when the
 *                   event happened. For a due-date row (vaccination, plan expiry)
 *                   it is when the row BECAME news (due date minus the reminder
 *                   window), so a reminder due next week does not sit on top of
 *                   something that happened an hour ago.
 * @param shownAt    the time printed on the row (event time, or the due date).
 * @param isDueDate  true for rows that describe a date that has not arrived yet;
 *                   the label then reads "due in 3d" / "overdue by 2d" instead of
 *                   "3d ago".
 * @param targetId   id of the underlying document (order / booking / ticket), so a
 *                   tap can be made specific later without changing this model.
 */
data class AppNotification(
    val id: String,
    val kind: NotificationKind,
    val title: String,
    val detail: String,
    val sortAt: Long,
    val shownAt: Long,
    val isDueDate: Boolean = false,
    val target: NotificationTarget,
    val targetId: String = ""
)

/** Icon shown at the start of the row. Emoji, like the rest of the app's lists. */
fun notificationIcon(kind: NotificationKind): String = when (kind) {
    NotificationKind.LOST_PET -> "\uD83D\uDC3E"      // paw prints
    NotificationKind.ORDER -> "\uD83D\uDCE6"          // package
    NotificationKind.BOOKING -> "\uD83D\uDCC5"        // calendar
    NotificationKind.SUPPORT -> "\uD83D\uDCAC"        // speech balloon
    NotificationKind.VACCINATION -> "\uD83D\uDC89"    // syringe
    NotificationKind.CARE_PLAN -> "\u2B50"            // star
}

/**
 * Relative time for a row, in the app's own words.
 *
 * Event rows read "just now" / "12m ago" / "3h ago" / "2d ago" and fall back to a
 * plain date past a week. Due-date rows read "due today" / "due in 5d" /
 * "overdue by 2d". [now] is a parameter so this stays testable and so a whole list
 * renders against one clock reading.
 */
fun notificationTimeLabel(
    shownAt: Long,
    isDueDate: Boolean = false,
    now: Long = System.currentTimeMillis()
): String {
    if (shownAt <= 0L) return ""
    val diff = shownAt - now
    val future = diff > 0
    val absMs = abs(diff)
    val minutes = absMs / 60_000L
    val hours = absMs / 3_600_000L
    val days = absMs / 86_400_000L

    if (isDueDate) {
        return when {
            days == 0L -> "due today"
            future && days <= 60L -> "due in ${days}d"
            !future && days <= 60L -> "overdue by ${days}d"
            else -> shortDate(shownAt)
        }
    }
    return when {
        minutes < 1L -> "just now"
        minutes < 60L -> if (future) "in ${minutes}m" else "${minutes}m ago"
        hours < 24L -> if (future) "in ${hours}h" else "${hours}h ago"
        days < 7L -> if (future) "in ${days}d" else "${days}d ago"
        else -> shortDate(shownAt)
    }
}

private fun shortDate(millis: Long): String =
    SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(millis))

/**
 * Parses the free-text dates the app already stores (lost_pet_alerts.date is
 * written as "yyyy-MM-dd HH:mm"; vaccination nextDueDate is typed by the user in
 * any of the formats below). Returns 0 when nothing matches - callers must treat
 * 0 as "unknown time", never as 1970.
 */
fun parseLooseDateMillis(raw: String): Long {
    val value = raw.trim()
    if (value.isEmpty()) return 0L
    val patterns = listOf(
        "yyyy-MM-dd HH:mm", "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd",
        "dd MMM yyyy", "d MMM yyyy", "MMM d, yyyy", "MMM d yyyy",
        "d MMMM yyyy", "dd/MM/yyyy", "dd-MM-yyyy", "dd/MM/yy"
    )
    for (pattern in patterns) {
        try {
            val parsed = SimpleDateFormat(pattern, Locale.ENGLISH).parse(value)
            if (parsed != null) return parsed.time
        } catch (_: Exception) {
            // try the next format
        }
    }
    return 0L
}

/**
 * A vaccination the caller's pets are due for. Built by
 * FirestorePetRepository.loadVaccinationReminders() straight from
 * users/{uid}/pets/{petId}/vaccinations/{id} - no new collection, no copy.
 */
data class DueVaccination(
    val petName: String,
    val vaccineName: String,
    val dueDateRaw: String,
    val dueAtMillis: Long,
    val overdue: Boolean
)
