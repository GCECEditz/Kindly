package com.example.screens

import java.util.UUID
import com.example.data.NotificationEventType
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.MainViewModel
import com.example.Screen
import com.example.data.Donation
import com.example.data.DonationRepository
import com.example.data.KindlyUtils
import com.example.data.NgoTotal
import com.example.data.Statuses
import com.example.ui.theme.*
import kotlinx.coroutines.launch

data class DonationDisplayItem(
    val donation: Donation,
    val ngoName: String,
    val ngoInitials: String,
    val campaignTitle: String
)

@Composable
fun DonationHistoryScreen(
    vm: MainViewModel,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf("ALL") }

    var totalDonated by remember { mutableStateOf(0.0) }
    var donationsCount by remember { mutableStateOf(0) }
    var donations by remember { mutableStateOf<List<DonationDisplayItem>>(emptyList()) }
    var ngoTotals by remember { mutableStateOf<List<NgoTotal>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    fun deriveInitials(name: String): String {
        val words = name.trim().split("\\s+".toRegex())
        return when {
            words.isEmpty() -> "NG"
            words.size == 1 -> words[0].take(2).uppercase()
            else -> "${words[0].take(1)}${words[1].take(1)}".uppercase()
        }
    }

    fun loadData() {
        scope.launch {
            isLoading = true
            val userId = KindlyUtils.currentUserUid()
            DonationRepository.expireStalePending(userId)
            totalDonated = DonationRepository.sumConfirmedByDonor(userId)
            donationsCount = DonationRepository.countConfirmedByDonor(userId)
            ngoTotals = DonationRepository.recomputeNgoTotals(userId)

            val campaigns = DonationRepository.listCampaigns(userId)
            val campMap = campaigns.associateBy { it.ngoId }
            val rawDonations = DonationRepository.getMyDonations(userId)

            donations = rawDonations.map { d ->
                val camp = campMap[d.ngoId]
                val ngoName = camp?.ngoName ?: d.ngoId
                val title = camp?.title ?: ngoName
                val initials = deriveInitials(ngoName)
                DonationDisplayItem(
                    donation = d,
                    ngoName = ngoName,
                    ngoInitials = initials,
                    campaignTitle = title
                )
            }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        loadData()
    }

    val filters = listOf("ALL", "CONFIRMED", "PENDING", "RETRACTED", "FAILED", "EXPIRED", "REFUNDED", "VOIDED")

    val filteredList = remember(filter, donations) {
        if (filter == "ALL") donations
        else donations.filter { it.donation.status.equals(filter, ignoreCase = true) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KindlyBackground)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.navigateBack() }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = KindlyInk
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "DONATION HISTORY",
                fontFamily = GoogleSans,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = KindlyInk
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = KindlyTeal)
            }
        } else {
            // StatCards row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(15.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    StatCard(
                        title = "TOTAL DONATED",
                        value = KindlyUtils.formatRm(totalDonated),
                        icon = Icons.Filled.Favorite
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    StatCard(
                        title = "DONATIONS MADE",
                        value = donationsCount.toString(),
                        icon = Icons.Filled.History
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Confirmed donations only. Filter by status below.",
                fontFamily = GoogleSans,
                fontSize = 11.sp,
                color = KindlySage,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Filter chips row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filters.forEach { f ->
                    val isSelected = (filter == f)
                    val backgroundColor = if (isSelected) KindlyCoral.copy(alpha = 0.1f) else Color.Transparent
                    val borderColor = if (isSelected) KindlyInk else KindlyMist
                    val textColor = if (isSelected) KindlyInk else KindlySage

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(backgroundColor)
                            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                            .clickable { filter = f }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = f,
                            fontFamily = GoogleSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = textColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (filteredList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No donations with this status yet.",
                        fontFamily = GoogleSans,
                        fontSize = 13.sp,
                        color = KindlySage
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(15.dp),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    items(filteredList) { item ->
                        RealDonationHistoryCard(item = item, vm = vm, onStatusUpdated = { loadData() })
                    }

                    // Per-NGO totals report (Requirement 2.6)
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "PER-NGO TOTALS (REPORT)",
                            fontFamily = GoogleSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = KindlyInk,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp, bottom = 4.dp)
                        )
                    }

                    if (ngoTotals.isEmpty()) {
                        item {
                            Text(
                                text = "No confirmed donations yet.",
                                fontFamily = GoogleSans,
                                fontSize = 12.sp,
                                color = KindlySage
                            )
                        }
                    } else {
                        items(ngoTotals) { ngoTotal ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, KindlyMist),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = ngoTotal.ngoName,
                                            fontFamily = GoogleSans,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = KindlyInk,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = KindlyUtils.formatRm(ngoTotal.confirmedSum),
                                            fontFamily = GoogleSans,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            color = KindlyInk
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Kindly 5% (${KindlyUtils.formatRm(ngoTotal.fee)}) · NGO receives 95% (${KindlyUtils.formatRm(ngoTotal.toNgo)}, gateway fees borne by NGO)",
                                        fontFamily = GoogleSans,
                                        fontSize = 12.sp,
                                        color = KindlySage
                                    )
                                }
                            }
                        }

                        // Grand total card
                        item {
                            val grandSum = ngoTotals.sumOf { it.confirmedSum }
                            val grandSplit = KindlyUtils.splitFees(grandSum)
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, KindlyMist),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "TOTAL (ALL NGOS)",
                                            fontFamily = GoogleSans,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = KindlyTeal,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = KindlyUtils.formatRm(grandSum),
                                            fontFamily = GoogleSans,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            color = KindlyTeal
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Kindly 5% (${KindlyUtils.formatRm(grandSplit.platformFee)}) · NGO receives 95% (${KindlyUtils.formatRm(grandSplit.ngoShare)}, gateway fees borne by NGO)",
                                        fontFamily = GoogleSans,
                                        fontSize = 12.sp,
                                        color = KindlySage
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RealDonationHistoryCard(
    item: DonationDisplayItem,
    vm: MainViewModel,
    onStatusUpdated: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showRetractDialog by remember { mutableStateOf(false) }
    var showRemoveDialog by remember { mutableStateOf(false) }

    val donation = item.donation
    val statusUpper = donation.status.uppercase()

    val deletableStatuses = setOf(
        Statuses.Donation.FAILED.uppercase(),
        Statuses.Donation.RETRACTED.uppercase(),
        Statuses.Donation.EXPIRED.uppercase(),
        Statuses.Donation.REFUNDED.uppercase(),
        Statuses.Donation.VOIDED.uppercase()
    )

    if (showRetractDialog) {
        AlertDialog(
            onDismissRequest = { showRetractDialog = false },
            title = {
                Text(
                    text = "RETRACT DONATION",
                    color = KindlyInk,
                    fontWeight = FontWeight.Bold,
                    fontFamily = GoogleSans
                )
            },
            text = {
                Text(
                    text = "This pending donation will be marked RETRACTED and excluded from all totals.",
                    color = KindlyInk.copy(alpha = 0.6f),
                    fontFamily = GoogleSans
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val current = DonationRepository.getDonationById(donation.donationId)
                            if (current != null && current.status.equals(Statuses.Donation.PENDING, ignoreCase = true)) {
                                val success = DonationRepository.updateDonationStatus(donation.donationId, Statuses.Donation.RETRACTED)
                                if (success) {
                                    val notificationId = UUID.randomUUID().toString()

                                    KindlyUtils.logActivity(
                                        userId = KindlyUtils.currentUserUid(),
                                        title = "DONATION RETRACTED",
                                        message = "${KindlyUtils.formatRm(donation.amount)} to ${item.ngoName}",
                                        type = NotificationEventType.DONATION,
                                        notificationId = notificationId
                                    )
                                    Toast.makeText(context, "Donation retracted", Toast.LENGTH_SHORT).show()
                                    vm.addFeedNotification(
                                        message = "DONATION RETRACTED: ${KindlyUtils.formatRm(donation.amount)} to ${item.ngoName}",
                                        eventType = NotificationEventType.DONATION,
                                        notificationId = notificationId
                                    )
                                    onStatusUpdated()
                                } else {
                                    Toast.makeText(context, "Failed to retract donation", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Toast.makeText(context, "Only pending donations can be retracted.", Toast.LENGTH_SHORT).show()
                            }
                            showRetractDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "RETRACT",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showRetractDialog = false }) {
                    Text(
                        text = "CANCEL",
                        color = KindlyInk
                    )
                }
            }
        )
    }

    if (showRemoveDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveDialog = false },
            title = {
                Text(
                    text = "REMOVE ENTRY",
                    color = KindlyInk,
                    fontWeight = FontWeight.Bold,
                    fontFamily = GoogleSans
                )
            },
            text = {
                Text(
                    text = "Remove this entry from your history?",
                    color = KindlyInk.copy(alpha = 0.6f),
                    fontFamily = GoogleSans
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val success = DonationRepository.deleteDonation(donation.donationId)
                            if (success) {
                                Toast.makeText(context, "Entry removed", Toast.LENGTH_SHORT).show()
                                onStatusUpdated()
                            } else {
                                Toast.makeText(context, "Cannot remove this donation.", Toast.LENGTH_SHORT).show()
                            }
                            showRemoveDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "REMOVE",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveDialog = false }) {
                    Text(
                        text = "CANCEL",
                        color = KindlyInk
                    )
                }
            }
        )
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, KindlyMist),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .border(1.dp, KindlyCoral, CircleShape)
                        .background(KindlyCoral.copy(alpha = 0.15f), CircleShape)
                ) {
                    Text(
                        text = item.ngoInitials,
                        fontFamily = GoogleSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = KindlyCoral
                    )
                }
                Spacer(modifier = Modifier.width(15.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.ngoName,
                        fontFamily = GoogleSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = KindlyInk
                    )
                    Text(
                        text = item.campaignTitle,
                        fontFamily = GoogleSans,
                        fontSize = 12.sp,
                        color = KindlySage
                    )
                    Text(
                        text = donation.createdAt?.take(10) ?: "",
                        fontFamily = GoogleSans,
                        fontSize = 11.sp,
                        color = KindlySage
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = KindlyUtils.formatRm(donation.amount),
                            fontFamily = GoogleSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = KindlyInk
                        )
                        val hasMenu = statusUpper == Statuses.Donation.PENDING.uppercase() ||
                                statusUpper in deletableStatuses ||
                                (BuildConfig.DEBUG && statusUpper == Statuses.Donation.CONFIRMED.uppercase())

                        if (hasMenu) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Box {
                                var showMenu by remember { mutableStateOf(false) }
                                IconButton(
                                    onClick = { showMenu = true },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreVert,
                                        contentDescription = "Donation options",
                                        tint = KindlyInk
                                    )
                                }
                                DropdownMenu(
                                    expanded = showMenu,
                                    onDismissRequest = { showMenu = false }
                                ) {
                                    if (statusUpper == Statuses.Donation.PENDING.uppercase()) {
                                        DropdownMenuItem(
                                            text = { Text("Complete payment", color = KindlyInk) },
                                            onClick = {
                                                showMenu = false
                                                scope.launch {
                                                    val paid = vm.payPendingDonation(donation.donationId, item.ngoName, item.campaignTitle)
                                                    if (paid) {
                                                        vm.navigateTo(Screen.PaymentResult)
                                                    } else {
                                                        Toast.makeText(context, "Only pending donations can be paid.", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Edit donation", color = KindlyInk) },
                                            onClick = {
                                                showMenu = false
                                                vm.editingDonationId = donation.donationId
                                                vm.navigateTo(Screen.Donate)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Retract donation", color = Color.Red) },
                                            onClick = {
                                                showMenu = false
                                                showRetractDialog = true
                                            }
                                        )
                                    }

                                    if (statusUpper in deletableStatuses) {
                                        DropdownMenuItem(
                                            text = { Text("Remove entry", color = Color.Red) },
                                            onClick = {
                                                showMenu = false
                                                showRemoveDialog = true
                                            }
                                        )
                                    }

                                    if (BuildConfig.DEBUG && statusUpper == Statuses.Donation.CONFIRMED.uppercase()) {
                                        DropdownMenuItem(
                                            text = { Text("MARK REFUNDED", color = Color.Red) },
                                            onClick = {
                                                showMenu = false
                                                scope.launch {
                                                    DonationRepository.updateDonationStatus(donation.donationId, Statuses.Donation.REFUNDED)
                                                    Toast.makeText(context, "Marked REFUNDED — excluded from totals", Toast.LENGTH_SHORT).show()
                                                    onStatusUpdated()
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("MARK VOIDED", color = Color.Red) },
                                            onClick = {
                                                showMenu = false
                                                scope.launch {
                                                    DonationRepository.updateDonationStatus(donation.donationId, Statuses.Donation.VOIDED)
                                                    Toast.makeText(context, "Marked VOIDED — excluded from totals", Toast.LENGTH_SHORT).show()
                                                    onStatusUpdated()
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    val chipColor = statusColor(statusUpper)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(chipColor.copy(alpha = 0.15f))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = statusUpper,
                            fontFamily = GoogleSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = chipColor
                        )
                    }
                }
            }

            if (statusUpper == Statuses.Donation.CONFIRMED.uppercase()) {
                Spacer(modifier = Modifier.height(8.dp))
                val ngoShareVal = donation.ngoShare ?: (donation.amount * 0.95)
                val platformFeeVal = donation.platformFee ?: (donation.amount * 0.05)
                Text(
                    text = "NGO receives 95%: ${KindlyUtils.formatRm(ngoShareVal)}",
                    fontFamily = GoogleSans,
                    fontSize = 11.sp,
                    color = KindlySage
                )
                Text(
                    text = "Platform fee 5%: ${KindlyUtils.formatRm(platformFeeVal)}",
                    fontFamily = GoogleSans,
                    fontSize = 11.sp,
                    color = KindlySage
                )
            }

            val msg = donation.personalMessage
            if (!msg.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = msg,
                    fontFamily = GoogleSans,
                    fontSize = 12.sp,
                    color = KindlySage
                )
            }
        }
    }
}

private fun statusColor(status: String): Color = when (status) {
    "CONFIRMED" -> KindlyTeal
    "PENDING" -> KindlySage
    else -> Color.Red
}
