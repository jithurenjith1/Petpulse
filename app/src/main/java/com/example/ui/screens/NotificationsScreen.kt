package com.petpulse.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petpulse.app.data.model.AppNotification
import com.petpulse.app.data.model.NotificationTarget
import com.petpulse.app.data.model.notificationIcon
import com.petpulse.app.data.model.notificationTimeLabel

/**
 * The inbox behind the bell.
 *
 * One merged list, newest first, fed entirely by data the app already reads:
 * lost pet alerts, order status, booking status, support replies, vaccination due
 * dates and the care plan expiry. There is no notifications collection - see
 * PetViewModel.notifications for how each row is derived.
 *
 * [onOpen] is called with the row's target; MainActivity turns that into the right
 * screen. [onScreenOpened] fires once when the inbox is shown, which is when the
 * read marker is stamped and the badge clears.
 */
@Composable
fun NotificationsScreen(
    notifications: List<AppNotification> = emptyList(),
    onBack: () -> Unit = {},
    onOpen: (NotificationTarget) -> Unit = {},
    onScreenOpened: () -> Unit = {}
) {
    LaunchedEffect(Unit) { onScreenOpened() }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Surface(color = Color(0xFFC02A18)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onBack) {
                    Text("\u2190", fontSize = 20.sp, color = Color.White)
                }
                Text(
                    "Notifications",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
        }

        if (notifications.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("\uD83D\uDD14", fontSize = 44.sp)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Nothing new",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Lost pet alerts, order and booking updates, support replies, vaccination reminders and plan expiry all land here.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        "Open 5km SOS",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 11.dp)
                            .clickable { onOpen(NotificationTarget.LOST_PET_ALERTS) }
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        notifications.size.toString() + if (notifications.size == 1) " update" else " updates",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(notifications, key = { it.id }) { row ->
                    NotificationRow(row = row, onClick = { onOpen(row.target) })
                }
            }
        }
    }
}

/** icon | title + one-line detail | relative time. The whole card is the tap target. */
@Composable
private fun NotificationRow(row: AppNotification, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(notificationIcon(row.kind), fontSize = 20.sp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    row.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (row.detail.isNotBlank()) {
                    Text(
                        row.detail,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                notificationTimeLabel(row.shownAt, row.isDueDate),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
