package com.petpulse.app.ui.screens

import com.petpulse.app.ui.components.shareOrderReceiptPdf
import com.petpulse.app.ui.components.shareOrderReceipt
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petpulse.app.R
import com.petpulse.app.data.model.AdminOrder
import com.petpulse.app.data.model.ServiceBooking
import com.petpulse.app.data.model.Review
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material3.MaterialTheme
import com.petpulse.app.ui.components.StarRow
import com.petpulse.app.ui.components.WriteReviewDialog
import com.petpulse.app.ui.components.formatRating

// ---- App palette ----
private val CoralPrimary = Color(0xFF6A4C93)
private val CreamBg = Color(0xFFFBF6F0)
private val TealAccent = Color(0xFF1D7A6E)
private val TealLight = Color(0xFFD6EBE6)
private val AmberGold = Color(0xFFA87A1F)
private val AmberLight = Color(0xFFF6ECD8)
private val DarkText = Color(0xFF241F2B)
private val TextGray = Color(0xFF5A5265)
private val BorderColor = Color(0xFFE6DCF2)
private val DeliveredGreen = Color(0xFF2E7D32)
private val GreenLight = Color(0xFFDDEEDC)
private val CancelledRed = Color(0xFFB3392E)
private val CancelledLight = Color(0xFFF7DCD9)

/**
 * My Orders screen — two tabs:
 * "Orders" shows the signed-in customer's real Firestore orders with LIVE status
 * (Placed / Out for Delivery / Delivered) and a "Buy Again" button.
 * "Bookings" shows doctor consultations and trainer requests with LIVE status
 * (Requested / Confirmed / Completed / Cancelled).
 */
@Composable
fun MyOrdersScreen(
    orders: List<AdminOrder>,
    bookings: List<ServiceBooking> = emptyList(),
    dealerReviews: List<Review> = emptyList(),
    onSubmitDealerReview: (String, Int, String, String) -> Unit = { _, _, _, _ -> },
    onConfirmReceived: (String) -> Unit = {},
    onCancelOrder: (String) -> Unit = {},
    onDeleteOrder: (String) -> Unit = {},
    onDeleteBooking: (String) -> Unit = {},
    onDeleteOrders: (List<String>) -> Unit = {},
    onDeleteBookings: (List<String>) -> Unit = {},
    onBuyAgain: (AdminOrder) -> Unit,
    onClose: () -> Unit,
    initialTab: Int = 0
) {
    val context = LocalContext.current
    // 0 = Orders, 1 = Bookings. [initialTab] lets the notification inbox open the
    // tab the tapped row belongs to instead of always landing on Orders.
    var selectedTab by remember { mutableStateOf(initialTab.coerceIn(0, 1)) }
    var pendingDeleteOrder by remember { mutableStateOf<AdminOrder?>(null) }
    var pendingDeleteBooking by remember { mutableStateOf<ServiceBooking?>(null) }
    // Order awaiting the customer's cancel confirmation (hoisted above the
    // LazyColumn, never inside a lazy content lambda).
    var pendingCancelOrder by remember { mutableStateOf<AdminOrder?>(null) }
    var pendingClearOrders by remember { mutableStateOf(false) }
    var pendingClearBookings by remember { mutableStateOf(false) }
    val finishedOrders = orders.filter { it.status == "DELIVERED" || it.status == "CANCELLED" }
    val finishedBookings = bookings.filter { it.status == "COMPLETED" || it.status == "CANCELLED" }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {

            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.onBackground)
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(Modifier.width(4.dp))
                Icon(
                    if (selectedTab == 0) Icons.Default.LocalShipping else Icons.Default.EventAvailable,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        if (selectedTab == 0) "My Orders" else "My Bookings",
                        color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp
                    )
                    Text("Live status updates", color = TealLight, fontSize = 11.sp)
                }
            }

            // Tab switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.onBackground)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("Orders") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White
                    )
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text("Bookings") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White
                    )
                )
            }

            if (selectedTab == 0) {
                // ---------- ORDERS TAB ----------
                if (orders.isEmpty()) {
                    EmptyState(
                        icon = { Icon(Icons.Default.ShoppingBag, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(64.dp)) },
                        title = "No orders yet",
                        message = "Your orders will appear here with live\ndelivery status after you shop. 🐾"
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 16.dp)
                    ) {
                        if (finishedOrders.isNotEmpty()) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    OutlinedButton(onClick = { pendingClearOrders = true }) {
                                        Text(
                                            stringResource(R.string.admin_reset_finished, finishedOrders.size),
                                            fontSize = 12.sp,
                                            color = CancelledRed
                                        )
                                    }
                                }
                            }
                        }
                        items(orders, key = { it.id }) { order ->
                            MyOrderCard(
                                order = order,
                                dealerReviews = dealerReviews,
                                onSubmitDealerReview = onSubmitDealerReview,
                                onBuyAgain = { onBuyAgain(order) },
                                onShareReceipt = {
                                    // A PDF is what people forward and print. If the file
                                    // cannot be written, fall back to the text receipt.
                                    if (!shareOrderReceiptPdf(context, order)) {
                                        shareOrderReceipt(context, order)
                                    }
                                },
                                onRequestCancel = { pendingCancelOrder = order },
                                onRequestDelete = { pendingDeleteOrder = order },
                                onCallDealer = { phone ->
                                    if (phone.isNotBlank()) {
                                        try {
                                            context.startActivity(
                                                Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                                            )
                                        } catch (_: Exception) { }
                                    }
                                }
                            )
                        }
                    }
                }
            } else {
                // ---------- BOOKINGS TAB ----------
                if (bookings.isEmpty()) {
                    EmptyState(
                        icon = { Icon(Icons.Default.EventAvailable, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(64.dp)) },
                        title = "No bookings yet",
                        message = "Your doctor consultations and trainer\nrequests will appear here. 🩺"
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 16.dp)
                    ) {
                        if (finishedBookings.isNotEmpty()) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    OutlinedButton(onClick = { pendingClearBookings = true }) {
                                        Text(
                                            stringResource(R.string.admin_reset_finished, finishedBookings.size),
                                            fontSize = 12.sp,
                                            color = CancelledRed
                                        )
                                    }
                                }
                            }
                        }
                        items(bookings, key = { it.id }) { booking ->
                            MyBookingCard(
                                booking = booking,
                                onConfirmReceived = { onConfirmReceived(booking.id) },
                                onRequestDelete = { pendingDeleteBooking = booking },
                                onCall = { phone ->
                                    if (phone.isNotBlank()) {
                                        try {
                                            context.startActivity(
                                                Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                                            )
                                        } catch (_: Exception) { }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
    pendingCancelOrder?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingCancelOrder = null },
            title = { Text(stringResource(R.string.order_cancel_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.order_cancel_body)) },
            confirmButton = {
                TextButton(onClick = {
                    onCancelOrder(target.id)
                    pendingCancelOrder = null
                }) {
                    Text(stringResource(R.string.order_cancel_confirm), color = CancelledRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCancelOrder = null }) {
                    Text(stringResource(R.string.admin_cancel))
                }
            }
        )
    }
    pendingDeleteOrder?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteOrder = null },
            title = { Text(stringResource(R.string.order_delete_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.order_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteOrder(target.id)
                    pendingDeleteOrder = null
                }) {
                    Text(stringResource(R.string.admin_delete), color = CancelledRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteOrder = null }) {
                    Text(stringResource(R.string.admin_cancel))
                }
            }
        )
    }
    pendingDeleteBooking?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteBooking = null },
            title = { Text(stringResource(R.string.booking_delete_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.booking_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteBooking(target.id)
                    pendingDeleteBooking = null
                }) {
                    Text(stringResource(R.string.admin_delete), color = CancelledRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteBooking = null }) {
                    Text(stringResource(R.string.admin_cancel))
                }
            }
        )
    }
    if (pendingClearOrders) {
        AlertDialog(
            onDismissRequest = { pendingClearOrders = false },
            title = { Text(stringResource(R.string.admin_reset_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.admin_reset_orders_body, finishedOrders.size)) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteOrders(finishedOrders.map { it.id })
                    pendingClearOrders = false
                }) {
                    Text(stringResource(R.string.admin_delete), color = CancelledRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingClearOrders = false }) {
                    Text(stringResource(R.string.admin_cancel))
                }
            }
        )
    }
    if (pendingClearBookings) {
        AlertDialog(
            onDismissRequest = { pendingClearBookings = false },
            title = { Text(stringResource(R.string.admin_reset_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.admin_reset_bookings_body, finishedBookings.size)) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteBookings(finishedBookings.map { it.id })
                    pendingClearBookings = false
                }) {
                    Text(stringResource(R.string.admin_delete), color = CancelledRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingClearBookings = false }) {
                    Text(stringResource(R.string.admin_cancel))
                }
            }
        )
    }
}

@Composable
private fun EmptyState(icon: @Composable () -> Unit, title: String, message: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        icon()
        Spacer(Modifier.height(16.dp))
        Text(title, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            message,
            color = TextGray,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
    }
}

@Composable
private fun MyOrderCard(
    order: AdminOrder,
    dealerReviews: List<Review> = emptyList(),
    onSubmitDealerReview: (String, Int, String, String) -> Unit = { _, _, _, _ -> },
    onBuyAgain: () -> Unit,
    onCallDealer: (String) -> Unit,
    onShareReceipt: () -> Unit = {},
    onRequestCancel: () -> Unit = {},
    onRequestDelete: () -> Unit = {}
) {
    val dateText = if (order.createdAt > 0) {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(order.createdAt))
    } else ""
    var showDealerReview by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {

            // Header: order number + status chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "#${order.orderNumber}",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    if (dateText.isNotEmpty()) {
                        Text(dateText, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    }
                }
                StatusChip(status = order.status)
            }

            Spacer(Modifier.height(10.dp))

            // Items
            order.items.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "${item.name}  ×${item.quantity}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text("₹${(item.priceInr * item.quantity).toInt()}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
            }

            // Optional accident-cover add-on chosen at checkout (arranged by our team).
            if (order.accidentCover) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.order_accident_cover_line),
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Total (COD)", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("₹${order.totalInr.toInt()}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }

            // Dealer row when assigned
            if (order.status == "ASSIGNED" && order.dealerName.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TealLight, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.LocalShipping, contentDescription = null, tint = TealAccent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Delivery partner: ${order.dealerName}", color = TealAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("Your order is on the way!", color = TealAccent, fontSize = 11.sp)
                    }
                    if (order.dealerPhone.isNotBlank()) {
                        Button(
                            onClick = { onCallDealer(order.dealerPhone) },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Default.Call, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Call", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Cancel is offered ONLY while the order is still at "NEW" (Order
            // Placed) - the single status the customer is still allowed to change.
            // It is never shown once the order is ASSIGNED (out for delivery) or
            // DELIVERED.
            if (order.status == "NEW") {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onRequestCancel,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(40.dp)
                ) {
                    Text(
                        stringResource(R.string.order_cancel_action),
                        color = CancelledRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Buy Again
            Button(
                onClick = onBuyAgain,
                modifier = Modifier.fillMaxWidth().height(42.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(Icons.Default.Replay, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Buy Again", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }

            Spacer(Modifier.height(8.dp))

            OutlinedButton(
                onClick = onShareReceipt,
                modifier = Modifier.fillMaxWidth().height(40.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Receipt", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            // Delete is offered only for a FINISHED order (DELIVERED / CANCELLED).
            if (order.status == "DELIVERED" || order.status == "CANCELLED") {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onRequestDelete,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(40.dp)
                ) {
                    Text(
                        stringResource(R.string.order_delete_action),
                        color = CancelledRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Dealer / delivery-partner review - only after the order is DELIVERED.
            // The partner that fulfilled the order is order.dealerName; a customer
            // may rate them once (and only once) the order shows DELIVERED.
            if (order.status == "DELIVERED" && order.dealerName.isNotBlank()) {
                val dealerRatings = dealerReviews.filter { it.dealerName == order.dealerName }
                val dealerAverage = if (dealerRatings.isEmpty()) 0.0 else dealerRatings.map { it.rating }.average()
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = TealLight,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = stringResource(R.string.review_dealer_partner_label, order.dealerName),
                            color = TealAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        if (dealerRatings.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StarRow(rating = dealerAverage.toInt(), starSize = 13)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(
                                        R.string.review_dealer_summary,
                                        formatRating(dealerAverage),
                                        dealerRatings.size
                                    ),
                                    color = TextGray,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { showDealerReview = true },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.review_dealer_action),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDealerReview) {
        WriteReviewDialog(
            title = stringResource(R.string.review_dealer_dialog_title),
            onDismiss = { showDealerReview = false },
            onSubmit = { rating, text ->
                onSubmitDealerReview(order.dealerName, rating, text, order.id)
                showDealerReview = false
            }
        )
    }
}

@Composable
private fun MyBookingCard(
    booking: ServiceBooking,
    onConfirmReceived: () -> Unit,
    onCall: (String) -> Unit,
    onRequestDelete: () -> Unit = {}
) {
    val dateText = if (booking.createdAt > 0) {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(booking.createdAt))
    } else ""

    val typeLabel = when (booking.type) {
        "DOCTOR" -> "Doctor Consultation"
        "GROOMING" -> "Grooming Service"
        "BOARDING" -> "Boarding / Sitter"
        "SUBSCRIPTION" -> "Food Subscription"
        else -> "Trainer Visit"
    }
    val typeIcon = when (booking.type) {
        "DOCTOR" -> Icons.Default.MedicalServices
        "GROOMING" -> Icons.Default.ContentCut
        "BOARDING" -> Icons.Default.EventAvailable
        "SUBSCRIPTION" -> Icons.Default.ShoppingBag
        else -> Icons.Default.FitnessCenter
    }
    val typeTint = when (booking.type) {
        "DOCTOR" -> MaterialTheme.colorScheme.primary
        "GROOMING" -> AmberGold
        "BOARDING" -> TealAccent
        "SUBSCRIPTION" -> MaterialTheme.colorScheme.primary
        else -> TealAccent
    }
    val roleLabel = when (booking.type) {
        "DOCTOR" -> "Doctor"
        "GROOMING" -> "Groomer"
        "BOARDING" -> "Sitter"
        "SUBSCRIPTION" -> "Partner"
        else -> "Trainer"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {

            // Header: type + status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        typeIcon,
                        contentDescription = null,
                        tint = typeTint,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text(
                            typeLabel,
                            color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 14.sp
                        )
                        if (dateText.isNotEmpty()) {
                            Text(dateText, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        }
                    }
                }
                BookingStatusChip(status = booking.status)
            }

            Spacer(Modifier.height(10.dp))

            // Details
            if (booking.providerName.isNotBlank()) {
                DetailRow("Doctor", booking.providerName)
            }
            if (booking.petName.isNotBlank()) {
                DetailRow("Pet", booking.petName)
            }
            if (booking.serviceInfo.isNotBlank()) {
                DetailRow("Service", booking.serviceInfo)
            }
            if (booking.dateLabel.isNotBlank() || booking.slot.isNotBlank()) {
                DetailRow("Schedule", "${booking.dateLabel} ${booking.slot}".trim())
            }
            if (booking.feeInr > 0) {
                DetailRow("Fee (pay directly)", "₹${booking.feeInr.toInt()}")
            }
            if (booking.notes.isNotBlank()) {
                DetailRow("Notes", booking.notes)
            }

            // Confirmed: show assigned person + call
            if (booking.status == "CONFIRMED" && booking.assignedName.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TealLight, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(
                        typeIcon,
                        contentDescription = null, tint = TealAccent, modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "$roleLabel: ${booking.assignedName}",
                            color = TealAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp
                        )
                        Text("Confirmed — they will reach you at your schedule", color = TealAccent, fontSize = 11.sp)
                    }
                    if (booking.assignedPhone.isNotBlank()) {
                        Button(
                            onClick = { onCall(booking.assignedPhone) },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Default.Call, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Call", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Customer confirms the service was received -> booking becomes COMPLETED
            if (booking.status == "CONFIRMED") {
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onConfirmReceived,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DeliveredGreen),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Service Received \u2713", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    "Tap once the service is done - this marks the booking completed.",
                    color = TextGray, fontSize = 10.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // Delete is offered only for a FINISHED booking (COMPLETED / CANCELLED).
            if (booking.status == "COMPLETED" || booking.status == "CANCELLED") {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onRequestDelete,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(40.dp)
                ) {
                    Text(
                        stringResource(R.string.booking_delete_action),
                        color = CancelledRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        Text(
            value,
            color = DarkText, fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.End
        )
    }
}

@Composable
private fun StatusChip(status: String) {
    val (label, bg, fg) = when (status) {
        "NEW" -> Triple("Order Placed", AmberLight, AmberGold)
        "ASSIGNED" -> Triple("Out for Delivery", TealLight, TealAccent)
        "DELIVERED" -> Triple("Delivered \u2713", GreenLight, DeliveredGreen)
        "CANCELLED" -> Triple("Cancelled", CancelledLight, CancelledRed)
        else -> Triple("In progress", AmberLight, AmberGold)
    }
    ChipContent(label, bg, fg)
}

@Composable
private fun BookingStatusChip(status: String) {
    val (label, bg, fg) = when (status) {
        "NEW" -> Triple("Requested", AmberLight, AmberGold)
        "CONFIRMED" -> Triple("Confirmed", TealLight, TealAccent)
        "COMPLETED" -> Triple("Completed \u2713", GreenLight, DeliveredGreen)
        "CANCELLED" -> Triple("Cancelled", CancelledLight, CancelledRed)
        else -> Triple(status, AmberLight, AmberGold)
    }
    ChipContent(label, bg, fg)
}

@Composable
private fun ChipContent(label: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .background(bg, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(label, color = fg, fontWeight = FontWeight.Bold, fontSize = 11.sp)
    }
}
