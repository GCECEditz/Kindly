package com.example.screens

import java.util.UUID
import com.example.data.NotificationEventType
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.example.MainViewModel
import com.example.Screen
import com.example.data.KindlyUtils
import com.example.data.ProposalRepository
import com.example.data.ProposalWithNgo
import com.example.data.Statuses
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ProposalsScreen(
    vm: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(true) }
    var isError by remember { mutableStateOf(false) }
    var proposals by remember { mutableStateOf<List<ProposalWithNgo>>(emptyList()) }

    var sendDialogProposal by remember { mutableStateOf<ProposalWithNgo?>(null) }
    var decisionDialogProposal by remember { mutableStateOf<ProposalWithNgo?>(null) }
    var decisionChoice by remember { mutableStateOf<String?>(null) }
    var deleteDialogProposal by remember { mutableStateOf<ProposalWithNgo?>(null) }

    fun loadProposals() {
        scope.launch {
            isLoading = true
            isError = false
            try {
                val userId = KindlyUtils.currentUserUid()
                proposals = ProposalRepository.getMyProposals(userId)
            } catch (e: Exception) {
                isError = true
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadProposals()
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
                text = "PROPOSALS",
                fontFamily = GoogleSans,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = KindlyInk
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 20.dp)
        ) {
            when {
                isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = KindlyTeal
                    )
                }
                isError -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { loadProposals() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Couldn't load proposals — tap to retry",
                            fontFamily = GoogleSans,
                            fontSize = 14.sp,
                            color = KindlyCoral,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                proposals.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No proposals yet — tap NEW PROPOSAL to start your first one.",
                            fontFamily = GoogleSans,
                            fontSize = 14.sp,
                            color = KindlySage,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(15.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(proposals) { item ->
                            val prop = item.proposal
                            Card(
                                onClick = {
                                    vm.editingProposalId = prop.proposalId
                                    vm.selectedNgoId = null
                                    vm.navigateTo(Screen.ProposalEditor)
                                },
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
                                                text = prop.title,
                                                fontFamily = GoogleSans,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                                color = KindlyInk,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = item.ngoName,
                                                fontFamily = GoogleSans,
                                                fontSize = 12.sp,
                                                color = KindlySage
                                            )
                                            val dateStr = prop.updatedAt ?: prop.createdAt
                                            Text(
                                                text = "Updated " + formatDate(dateStr),
                                                fontFamily = GoogleSans,
                                                fontSize = 11.sp,
                                                color = KindlySage
                                            )
                                        }

                                        val chipColor = proposalStatusColor(prop.status)
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(chipColor.copy(alpha = 0.15f))
                                                .padding(horizontal = 10.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = prop.status.uppercase(),
                                                fontFamily = GoogleSans,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                color = chipColor
                                            )
                                        }
                                    }

                                    if (!prop.documentUrl.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = prop.documentUrl,
                                            fontFamily = GoogleSans,
                                            fontSize = 12.sp,
                                            color = KindlyTeal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.clickable {
                                                try {
                                                    val intent = Intent(Intent.ACTION_VIEW, prop.documentUrl.toUri())
                                                    context.startActivity(intent)
                                                } catch (e: Exception) {
                                                    // ignore
                                                }
                                            }
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = prop.body,
                                        fontFamily = GoogleSans,
                                        fontSize = 13.sp,
                                        color = Color.Black,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Action buttons based on status
                                        when (prop.status.lowercase()) {
                                            Statuses.Proposal.DRAFT -> {
                                                TextButton(
                                                    onClick = {
                                                        if (prop.status.lowercase() != Statuses.Proposal.DRAFT) {
                                                            Toast.makeText(context, "This proposal has already been sent.", Toast.LENGTH_SHORT).show()
                                                        } else {
                                                            sendDialogProposal = item
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(0.dp)
                                                ) {
                                                    Text(
                                                        text = "SEND TO NGO",
                                                        fontFamily = GoogleSans,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
                                                        color = KindlyTeal
                                                    )
                                                }
                                            }
                                            Statuses.Proposal.SENT -> {
                                                TextButton(
                                                    onClick = {
                                                        decisionDialogProposal = item
                                                        decisionChoice = null
                                                    },
                                                    contentPadding = PaddingValues(0.dp)
                                                ) {
                                                    Text(
                                                        text = "RECORD DECISION",
                                                        fontFamily = GoogleSans,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
                                                        color = KindlyTeal
                                                    )
                                                }
                                            }
                                            else -> {
                                                Spacer(modifier = Modifier.width(1.dp))
                                            }
                                        }

                                        IconButton(
                                            onClick = { deleteDialogProposal = item },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "Delete",
                                                tint = KindlySage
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

        // + NEW PROPOSAL Button
        Button(
            onClick = {
                vm.editingProposalId = null
                vm.selectedNgoId = null
                vm.navigateTo(Screen.SelectNgo)
            },
            colors = ButtonDefaults.buttonColors(containerColor = KindlyTeal),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 15.dp)
                .height(54.dp)
        ) {
            Text(
                text = "+ NEW PROPOSAL",
                fontFamily = GoogleSans,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = Color.White
            )
        }
    }

    // Send Confirmation Dialog
    if (sendDialogProposal != null) {
        val target = sendDialogProposal!!
        AlertDialog(
            onDismissRequest = { sendDialogProposal = null },
            title = { Text("SEND TO NGO", fontFamily = GoogleSans, fontWeight = FontWeight.Bold, color = KindlyInk) },
            text = { Text("This marks the proposal as SENT and opens your email app. Continue?", fontFamily = GoogleSans, color = KindlyInk) },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val now = Instant.now().toString()
                            val success = ProposalRepository.updateProposalStatus(
                                target.proposal.proposalId,
                                Statuses.Proposal.SENT,
                                sentAt = now
                            )
                            if (success) {
                                val notificationId = UUID.randomUUID().toString()

                                KindlyUtils.logActivity(
                                    userId = KindlyUtils.currentUserUid(),
                                    title = "PROPOSAL SENT",
                                    message = "${target.proposal.title} sent to ${target.ngoName}",
                                    type = NotificationEventType.PROPOSAL,
                                    notificationId = notificationId
                                )

                                vm.addFeedNotification(
                                    message = "PROPOSAL SUBMITTED: ${target.proposal.title}\n" +
                                            "NGO: ${target.ngoName}",
                                    eventType = NotificationEventType.PROPOSAL,
                                    notificationId = notificationId
                                )
                                Toast.makeText(context, "Proposal sent to ${target.ngoName}", Toast.LENGTH_SHORT).show()
                                // Open email app
                                try {
                                    val mailUri = Uri.parse("mailto:${target.ngoContactEmail}?subject=${Uri.encode(target.proposal.title)}&body=${Uri.encode(target.proposal.body)}")
                                    val intent = Intent(Intent.ACTION_SENDTO, mailUri)
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Proposal marked as sent, but no email app found", Toast.LENGTH_SHORT).show()
                                }
                                loadProposals()
                            } else {
                                Toast.makeText(context, "Failed to send proposal", Toast.LENGTH_SHORT).show()
                            }
                            sendDialogProposal = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = KindlyTeal),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("CONTINUE", fontFamily = GoogleSans, fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { sendDialogProposal = null }) {
                    Text("CANCEL", fontFamily = GoogleSans, color = KindlyInk)
                }
            }
        )
    }

    // Record Decision Dialog
    if (decisionDialogProposal != null) {
        val target = decisionDialogProposal!!
        AlertDialog(
            onDismissRequest = { decisionDialogProposal = null },
            title = { Text("RECORD DECISION", fontFamily = GoogleSans, fontWeight = FontWeight.Bold, color = KindlyInk) },
            text = {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val isApproved = decisionChoice == Statuses.Proposal.APPROVED
                        if (isApproved) {
                            Button(
                                onClick = { decisionChoice = Statuses.Proposal.APPROVED },
                                colors = ButtonDefaults.buttonColors(containerColor = KindlyTeal),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("APPROVED", fontFamily = GoogleSans, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { decisionChoice = Statuses.Proposal.APPROVED },
                                border = BorderStroke(1.dp, KindlyMist),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("APPROVED", fontFamily = GoogleSans, fontWeight = FontWeight.Bold, color = KindlyInk)
                            }
                        }

                        val isRejected = decisionChoice == Statuses.Proposal.REJECTED
                        if (isRejected) {
                            Button(
                                onClick = { decisionChoice = Statuses.Proposal.REJECTED },
                                colors = ButtonDefaults.buttonColors(containerColor = KindlyCoral),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("REJECTED", fontFamily = GoogleSans, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { decisionChoice = Statuses.Proposal.REJECTED },
                                border = BorderStroke(1.dp, KindlyMist),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("REJECTED", fontFamily = GoogleSans, fontWeight = FontWeight.Bold, color = KindlyInk)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val choice = decisionChoice ?: return@Button
                        scope.launch {
                            val success = ProposalRepository.updateProposalStatus(
                                target.proposal.proposalId,
                                choice
                            )
                            if (success) {
                                val notificationId = UUID.randomUUID().toString()

                                val actionTitle =
                                    if (choice == Statuses.Proposal.APPROVED) {
                                        "PROPOSAL APPROVED"
                                    } else {
                                        "PROPOSAL REJECTED"
                                    }

                                KindlyUtils.logActivity(
                                    userId = KindlyUtils.currentUserUid(),
                                    title = actionTitle,
                                    message = target.proposal.title,
                                    type = NotificationEventType.PROPOSAL,
                                    notificationId = notificationId
                                )

                                vm.addFeedNotification(
                                    message = "$actionTitle: ${target.proposal.title}\n" +
                                            "NGO: ${target.ngoName}",
                                    eventType = NotificationEventType.PROPOSAL,
                                    notificationId = notificationId
                                )
                                if (choice == Statuses.Proposal.APPROVED) {
                                    Toast.makeText(context, "Proposal marked APPROVED", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Proposal marked REJECTED", Toast.LENGTH_SHORT).show()
                                }
                                loadProposals()
                            } else {
                                Toast.makeText(context, "Failed to record decision", Toast.LENGTH_SHORT).show()
                            }
                            decisionDialogProposal = null
                            decisionChoice = null
                        }
                    },
                    enabled = decisionChoice != null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KindlyTeal,
                        disabledContainerColor = KindlyMist.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("CONFIRM", fontFamily = GoogleSans, fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { decisionDialogProposal = null }) {
                    Text("CANCEL", fontFamily = GoogleSans, color = KindlyInk)
                }
            }
        )
    }

    // Delete Confirmation Dialog
    if (deleteDialogProposal != null) {
        val target = deleteDialogProposal!!
        AlertDialog(
            onDismissRequest = { deleteDialogProposal = null },
            title = { Text("DELETE PROPOSAL", fontFamily = GoogleSans, fontWeight = FontWeight.Bold, color = KindlyInk) },
            text = { Text("Delete this proposal? This cannot be undone.", fontFamily = GoogleSans, color = KindlyInk) },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val success = ProposalRepository.deleteProposal(target.proposal.proposalId)
                            if (success) {
                                val notificationId = UUID.randomUUID().toString()

                                KindlyUtils.logActivity(
                                    userId = KindlyUtils.currentUserUid(),
                                    title = "PROPOSAL DELETED",
                                    message = target.proposal.title,
                                    type = NotificationEventType.PROPOSAL,
                                    notificationId = notificationId
                                )

                                vm.addFeedNotification(
                                    message = "PROPOSAL DELETED: ${target.proposal.title}\n" +
                                            "NGO: ${target.ngoName}",
                                    eventType = NotificationEventType.PROPOSAL,
                                    notificationId = notificationId
                                )
                                Toast.makeText(context, "Proposal deleted", Toast.LENGTH_SHORT).show()
                                loadProposals()
                            } else {
                                Toast.makeText(context, "Failed to delete proposal", Toast.LENGTH_SHORT).show()
                            }
                            deleteDialogProposal = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = KindlyCoral),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("DELETE", fontFamily = GoogleSans, fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteDialogProposal = null }) {
                    Text("CANCEL", fontFamily = GoogleSans, color = KindlyInk)
                }
            }
        )
    }
}

private fun formatDate(isoString: String?): String {
    if (isoString.isNullOrBlank()) return ""
    return try {
        val instant = Instant.parse(isoString)
        val formatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.US).withZone(ZoneId.systemDefault())
        formatter.format(instant)
    } catch (e: Exception) {
        isoString.take(10)
    }
}

private fun proposalStatusColor(status: String): Color = when (status.lowercase()) {
    Statuses.Proposal.APPROVED -> KindlyTeal
    Statuses.Proposal.SENT -> KindlyInk
    Statuses.Proposal.REJECTED -> KindlyCoral
    else -> KindlySage
}
