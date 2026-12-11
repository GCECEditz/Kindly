package com.example.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.MainViewModel
import com.example.Screen
import com.example.data.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.temporal.ChronoUnit

@Composable
fun ProfileScreen(
    vm: MainViewModel,
    modifier: Modifier = Modifier
) {
    var showLogoutDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    var totalFundsDonated by remember { mutableStateOf(0.0) }
    var donationsMadeCount by remember { mutableStateOf(0) }
    var ngosSupportedCount by remember { mutableStateOf(0) }

    var proposalsCreatedCount by remember { mutableStateOf(0) }
    var proposalsApprovedCount by remember { mutableStateOf(0) }

    var pendingDonations by remember { mutableStateOf<List<DonationDisplayItem>>(emptyList()) }

    fun deriveInitials(name: String): String {
        val words = name.trim().split("\\s+".toRegex())
        return when {
            words.isEmpty() -> "NG"
            words.size == 1 -> words[0].take(2).uppercase()
            else -> "${words[0].take(1)}${words[1].take(1)}".uppercase()
        }
    }

    fun formatExpiresIn(expiresAtIso: String?): String {
        if (expiresAtIso.isNullOrBlank()) return "Expires soon"
        return try {
            val exp = Instant.parse(expiresAtIso)
            val now = Instant.now()
            val days = ChronoUnit.DAYS.between(now, exp)
            if (days <= 0) {
                val hours = ChronoUnit.HOURS.between(now, exp)
                if (hours <= 0) "Expired" else "Expires in ${hours}h"
            } else {
                "Expires in ${days}d"
            }
        } catch (e: Exception) {
            "Expires soon"
        }
    }

    LaunchedEffect(Unit) {
        vm.loadProfile()
        scope.launch {
            val userId = KindlyUtils.currentUserUid()
            DonationRepository.expireStalePending(userId)

            totalFundsDonated = DonationRepository.sumConfirmedByDonor(userId)
            donationsMadeCount = DonationRepository.countConfirmedByDonor(userId)
            ngosSupportedCount = DonationRepository.countDistinctConfirmedNgos(userId)

            proposalsCreatedCount = ProposalRepository.countMyProposals(userId)
            proposalsApprovedCount = ProposalRepository.countMyProposalsByStatus(userId, Statuses.Proposal.APPROVED)

            val campaigns = DonationRepository.listCampaigns(userId)
            val campMap = campaigns.associateBy { it.ngoId }
            val rawPending = DonationRepository.getMyDonations(userId).filter { it.status.equals(Statuses.Donation.PENDING, ignoreCase = true) }

            pendingDonations = rawPending.map { d ->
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
        }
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
                text = "PROFILE",
                fontFamily = GoogleSans,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = KindlyInk
            )
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = { showLogoutDialog = true }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = "Logout",
                    tint = KindlyCoral
                )
            }
        }

        if (showLogoutDialog) {
            AlertDialog(
                onDismissRequest = { showLogoutDialog = false },
                title = {
                    Text(
                        text = "Log Out",
                        color = KindlyInk,
                        fontWeight = FontWeight.Bold,
                        fontFamily = GoogleSans
                    )
                },
                text = {
                    Text(
                        text = "Are you sure you want to log out?",
                        color = KindlyInk.copy(alpha = 0.6f),
                        fontFamily = GoogleSans
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            vm.logout()
                            showLogoutDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = KindlyTeal),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Log Out",
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showLogoutDialog = false }) {
                        Text(
                            text = "Cancel",
                            color = KindlyInk
                        )
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Profile silhouette photo
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(110.dp)
                    .clip(CircleShape)
                    .border(3.dp, KindlyMist, CircleShape)
                    .background(KindlyMist.copy(alpha = 0.3f), CircleShape)
            ) {
                Text(
                    text = vm.userInitials,
                    fontFamily = GoogleSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 40.sp,
                    color = KindlyCoral
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // User details
            Text(
                text = if (vm.loggedInDisplayName.isBlank()) "KINDLY USER" else vm.loggedInDisplayName.uppercase(),
                fontFamily = GoogleSans,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = KindlyInk
            )
            if (vm.loggedInEmail.isNotBlank()) {
                Text(
                    text = vm.loggedInEmail,
                    fontFamily = GoogleSans,
                    fontSize = 13.sp,
                    color = KindlyMist
                )
            }
            if (vm.isLoggedIn) {
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .background(KindlyTeal.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "Verified account",
                        fontFamily = GoogleSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = KindlyTeal
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                StatCard(
                    title = "TOTAL FUNDS RAISED",
                    value = KindlyUtils.formatRm(totalFundsDonated),
                    icon = Icons.Filled.AttachMoney
                )
            }
            item {
                StatCard(
                    title = "DONORS REACHED",
                    value = donationsMadeCount.toString(),
                    icon = Icons.Filled.History
                )
            }
            item {
                StatCard(
                    title = "NGOS PARTNERED",
                    value = ngosSupportedCount.toString(),
                    icon = Icons.Filled.Handshake
                )
            }
            item {
                StatCard(
                    title = "PROPOSALS CREATED",
                    value = proposalsCreatedCount.toString(),
                    icon = Icons.AutoMirrored.Filled.InsertDriveFile
                )
            }
            item {
                StatCard(
                    title = "PROPOSALS APPROVED",
                    value = proposalsApprovedCount.toString(),
                    icon = Icons.Filled.TaskAlt
                )
            }

            // PENDING DONATIONS SECTION (Scope 1.3.2)
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "PENDING DONATIONS",
                    fontFamily = GoogleSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = KindlyInk
                )
            }

            if (pendingDonations.isEmpty()) {
                item {
                    Text(
                        text = "No pending donations.",
                        fontFamily = GoogleSans,
                        fontSize = 13.sp,
                        color = KindlySage
                    )
                }
            } else {
                items(pendingDonations) { item ->
                    val pending = item.donation
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, KindlyMist),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                vm.editingDonationId = pending.donationId
                                vm.navigateTo(Screen.Donate)
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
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
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = formatExpiresIn(pending.expiresAt),
                                    fontFamily = GoogleSans,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.sp,
                                    color = KindlyCoral
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = KindlyUtils.formatRm(pending.amount),
                                    fontFamily = GoogleSans,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = KindlyInk
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "TAP TO EDIT",
                                    fontFamily = GoogleSans,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = KindlyTeal
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedButton(
            onClick = { vm.navigateTo(Screen.EditProfile) },
            border = BorderStroke(1.dp, KindlyInk),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Text(
                text = "EDIT PROFILE",
                fontFamily = GoogleSans,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = KindlyInk
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    icon: ImageVector
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, KindlyMist),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = title,
                    fontFamily = GoogleSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = KindlySage
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = value,
                    fontFamily = GoogleSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = KindlyInk
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .background(KindlyInk.copy(alpha = 0.1f), CircleShape)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = KindlyInk,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
