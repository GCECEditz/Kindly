package com.example.screens

import com.example.data.NotificationEventType
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.MainViewModel
import com.example.Screen
import com.example.data.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun DonateScreen(
    vm: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val editingId = vm.editingDonationId
    val isEditMode = editingId != null

    var campaigns by remember { mutableStateOf<List<DonationCampaignItem>>(emptyList()) }
    var selectedCampaign by remember { mutableStateOf<DonationCampaignItem?>(null) }
    var isLoadingCampaigns by remember { mutableStateOf(true) }

    var amountText by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("") } // "fpx", "card", "ewallet"
    var donorName by remember { mutableStateOf("") } // Default empty for anonymous
    var message by remember { mutableStateOf("") }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }

    val amount = amountText.toDoubleOrNull() ?: 0.0
    val isAmountValid = KindlyUtils.validateDonationAmount(amountText)
    val feeSplit = KindlyUtils.splitFees(amount)

    LaunchedEffect(editingId) {
        isLoadingCampaigns = true
        val list = DonationRepository.listCampaigns(KindlyUtils.currentUserUid())
        campaigns = list

        if (isEditMode && editingId != null) {
            val existing = DonationRepository.getDonationById(editingId)
            if (existing != null) {
                amountText = String.format(java.util.Locale.US, "%.2f", existing.amount)
                paymentMethod = existing.paymentMethod
                donorName = existing.donorDisplayName ?: ""
                message = existing.personalMessage ?: ""
                selectedCampaign = list.find { it.ngoId == existing.ngoId } ?: list.firstOrNull()
            }
        } else {
            val preSelectedId = vm.selectedDonationNgoId
            val match = if (preSelectedId != null) list.find { it.ngoId == preSelectedId } else null
            selectedCampaign = match ?: list.firstOrNull()
        }
        isLoadingCampaigns = false
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KindlyBackground)
            .verticalScroll(rememberScrollState())
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                vm.editingDonationId = null
                vm.navigateBack()
            }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = KindlyInk
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (isEditMode) "EDIT DONATION" else "MAKE A DONATION",
                fontFamily = GoogleSans,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = KindlyInk
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (isLoadingCampaigns) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = KindlyTeal)
            }
        } else {
            // CHOOSE A CAMPAIGN section
            Text(
                text = "CHOOSE A CAMPAIGN",
                fontFamily = GoogleSans,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = KindlyInk,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                if (isEditMode) {
                    // Campaign cannot be changed in edit mode
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, KindlyMist),
                        color = Color.White
                    ) {
                        Text(
                            text = selectedCampaign?.title ?: "Selected Campaign",
                            fontFamily = GoogleSans,
                            color = KindlyInk,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = { dropdownExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, KindlyInk),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White)
                    ) {
                        Text(
                            text = selectedCampaign?.title ?: "Select Campaign",
                            fontFamily = GoogleSans,
                            color = KindlyInk,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Start
                        )
                        Text(
                            text = "▼",
                            color = KindlyInk,
                            fontSize = 12.sp
                        )
                    }

                    DropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false },
                        modifier = Modifier.background(Color.White)
                    ) {
                        campaigns.forEach { campaign ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = campaign.title,
                                        fontFamily = GoogleSans,
                                        color = KindlyInk,
                                        fontWeight = if (campaign.ngoId == selectedCampaign?.ngoId) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    selectedCampaign = campaign
                                    dropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            selectedCampaign?.let { campaign ->
                Text(
                    text = "by ${campaign.ngoName}",
                    fontFamily = GoogleSans,
                    fontSize = 12.sp,
                    color = KindlySage,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // DONATION AMOUNT (RM) section
            Text(
                text = "DONATION AMOUNT (RM)",
                fontFamily = GoogleSans,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = KindlyInk,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))

            val quickAmounts = listOf("5.00" to "RM 5", "10.00" to "RM 10", "20.00" to "RM 20", "50.00" to "RM 50", "100.00" to "RM 100")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickAmounts.forEach { (valStr, label) ->
                    val isSelected = (amountText == valStr)
                    if (isSelected) {
                        Button(
                            onClick = { amountText = valStr },
                            colors = ButtonDefaults.buttonColors(containerColor = KindlyTeal),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                text = label,
                                fontFamily = GoogleSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color.White
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = { amountText = valStr },
                            border = BorderStroke(1.dp, KindlyMist),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                text = label,
                                fontFamily = GoogleSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = KindlyInk
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = amountText,
                onValueChange = { newValue ->
                    if (newValue.all { it.isDigit() || it == '.' }) {
                        amountText = newValue
                    }
                },
                label = {
                    Text(
                        text = "Enter a custom amount (RM)",
                        fontFamily = GoogleSans,
                        color = KindlySage
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = if (amountText.isNotEmpty() && !isAmountValid) KindlyCoral else KindlyInk,
                    unfocusedBorderColor = if (amountText.isNotEmpty() && !isAmountValid) KindlyCoral else KindlyMist,
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(12.dp)
            )

            if (amountText.isNotEmpty() && !isAmountValid) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Enter a valid amount up to 2 decimal places.",
                    fontFamily = GoogleSans,
                    fontSize = 12.sp,
                    color = KindlyCoral,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // PAYMENT METHOD section
            Text(
                text = "PAYMENT METHOD",
                fontFamily = GoogleSans,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = KindlyInk,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))

            val paymentMethods = listOf(
                "fpx" to "FPX",
                "card" to "Card",
                "ewallet" to "E-wallet"
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                paymentMethods.forEach { (code, label) ->
                    val isSelected = (paymentMethod == code)
                    if (isSelected) {
                        Button(
                            onClick = { paymentMethod = code },
                            colors = ButtonDefaults.buttonColors(containerColor = KindlyTeal),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = label,
                                fontFamily = GoogleSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = { paymentMethod = code },
                            border = BorderStroke(1.dp, KindlyMist),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = label,
                                fontFamily = GoogleSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = KindlyInk
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // YOUR DETAILS section
            Text(
                text = "YOUR DETAILS",
                fontFamily = GoogleSans,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = KindlyInk,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = donorName,
                onValueChange = { donorName = it },
                label = {
                    Text(
                        text = "Display name (optional)",
                        fontFamily = GoogleSans,
                        color = KindlySage
                    )
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = KindlyInk,
                    unfocusedBorderColor = KindlyMist,
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(12.dp)
            )

            Text(
                text = "Leave blank to donate anonymously.",
                fontFamily = GoogleSans,
                fontSize = 12.sp,
                color = KindlySage,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // MESSAGE TO THE NGO (OPTIONAL) section
            Text(
                text = "MESSAGE TO THE NGO (OPTIONAL)",
                fontFamily = GoogleSans,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = KindlyInk,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                label = {
                    Text(
                        text = "Write an encouraging message...",
                        fontFamily = GoogleSans,
                        color = KindlySage
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = KindlyInk,
                    unfocusedBorderColor = KindlyMist,
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // DONATION SUMMARY section
            Text(
                text = "DONATION SUMMARY",
                fontFamily = GoogleSans,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = KindlyInk,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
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
                                text = "Campaign",
                                fontFamily = GoogleSans,
                                fontSize = 12.sp,
                                color = KindlySage
                            )
                            Text(
                                text = selectedCampaign?.title ?: "",
                                fontFamily = GoogleSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = KindlyInk,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1.5f)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "You donate",
                                fontFamily = GoogleSans,
                                fontSize = 12.sp,
                                color = KindlySage
                            )
                            Text(
                                text = KindlyUtils.formatRm(amount),
                                fontFamily = GoogleSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = KindlyInk
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "NGO receives (95%)",
                                fontFamily = GoogleSans,
                                fontSize = 12.sp,
                                color = KindlySage
                            )
                            Text(
                                text = KindlyUtils.formatRm(feeSplit.ngoShare),
                                fontFamily = GoogleSans,
                                fontSize = 13.sp,
                                color = Color.Black
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Platform fee (5%, borne by NGO)",
                                fontFamily = GoogleSans,
                                fontSize = 12.sp,
                                color = KindlySage
                            )
                            Text(
                                text = KindlyUtils.formatRm(feeSplit.platformFee),
                                fontFamily = GoogleSans,
                                fontSize = 13.sp,
                                color = Color.Black
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "You pay exactly ${KindlyUtils.formatRm(amount)} — Kindly never adds charges for donors.",
                            fontFamily = GoogleSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = KindlyTeal
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            val isFormValid = isAmountValid && paymentMethod.isNotBlank() && selectedCampaign != null && !isProcessing

            if (isEditMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            val currentCampaign = selectedCampaign ?: return@Button
                            if (!isFormValid) return@Button
                            isProcessing = true

                            scope.launch {
                                if (editingId != null) {
                                    // Edit mode: re-check status first
                                    val current = DonationRepository.getDonationById(editingId)
                                    if (current == null || current.status != Statuses.Donation.PENDING) {
                                        Toast.makeText(context, "Only pending donations can be edited.", Toast.LENGTH_SHORT).show()
                                        vm.editingDonationId = null
                                        isProcessing = false
                                        vm.navigateBack()
                                        return@launch
                                    }

                                    val success = DonationRepository.updateEditableFields(
                                        id = editingId,
                                        amount = amount,
                                        paymentMethod = paymentMethod,
                                        personalMessage = message,
                                        donorDisplayName = donorName
                                    )

                                    if (success) {
                                        Toast.makeText(context, "Donation updated", Toast.LENGTH_SHORT).show()
                                        vm.addFeedNotification(
                                            message = "DONATION UPDATED: ${KindlyUtils.formatRm(amount)} — ${currentCampaign.title}",
                                            eventType = NotificationEventType.DONATION
                                        )
                                        vm.editingDonationId = null
                                        isProcessing = false
                                        vm.navigateBack()
                                    } else {
                                        Toast.makeText(context, "Failed to update donation.", Toast.LENGTH_SHORT).show()
                                        isProcessing = false
                                    }
                                }
                            }
                        },
                        enabled = isFormValid,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KindlyTeal,
                            disabledContainerColor = KindlyMist.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isProcessing) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                        } else {
                            Text(
                                text = "SAVE CHANGES",
                                fontFamily = GoogleSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                lineHeight = 17.sp,
                                textAlign = TextAlign.Center,
                                color = Color.White
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val editing = editingId ?: return@OutlinedButton
                            if (!isFormValid) return@OutlinedButton
                            isProcessing = true

                            scope.launch {
                                val current = DonationRepository.getDonationById(editing)
                                if (current == null || !current.status.equals(Statuses.Donation.PENDING, ignoreCase = true)) {
                                    Toast.makeText(context, "Only pending donations can be paid.", Toast.LENGTH_SHORT).show()
                                    vm.editingDonationId = null
                                    isProcessing = false
                                    vm.navigateBack()
                                    return@launch
                                }

                                val success = DonationRepository.updateEditableFields(
                                    id = editing,
                                    amount = amount,
                                    paymentMethod = paymentMethod,
                                    personalMessage = message,
                                    donorDisplayName = donorName
                                )

                                if (!success) {
                                    Toast.makeText(context, "Failed to update donation.", Toast.LENGTH_SHORT).show()
                                    isProcessing = false
                                    return@launch
                                }

                                val match = campaigns.find { it.ngoId == current.ngoId }
                                val paid = vm.payPendingDonation(editing, match?.ngoName ?: current.ngoId, match?.title ?: "")
                                vm.editingDonationId = null
                                isProcessing = false

                                if (paid) {
                                    vm.navigateTo(Screen.PaymentResult)
                                } else {
                                    Toast.makeText(context, "Unable to complete payment — the donation stays as a pending draft.", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        enabled = isFormValid,
                        border = BorderStroke(1.dp, KindlyMist),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isProcessing) {
                            CircularProgressIndicator(color = KindlyTeal, modifier = Modifier.size(24.dp))
                        } else {
                            Text(
                                text = "PAY NOW",
                                fontFamily = GoogleSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                lineHeight = 17.sp,
                                textAlign = TextAlign.Center,
                                color = KindlyInk
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            val currentCampaign = selectedCampaign ?: return@OutlinedButton
                            if (!isFormValid) return@OutlinedButton
                            isProcessing = true

                            scope.launch {
                                val pendingId = DonationRepository.insertPendingDonation(
                                    donorId = KindlyUtils.currentUserUid(),
                                    ngoId = currentCampaign.ngoId,
                                    amount = amount,
                                    paymentMethod = paymentMethod,
                                    personalMessage = message,
                                    donorDisplayName = donorName
                                )
                                isProcessing = false

                                if (pendingId == null) {
                                    Toast.makeText(context, "Failed to save draft. Please try again.", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Draft saved — pay later from Donation History or Profile.", Toast.LENGTH_LONG).show()
                                    vm.addFeedNotification(
                                        message = "DONATION DRAFT SAVED: ${KindlyUtils.formatRm(amount)} to ${currentCampaign.ngoName}",
                                        eventType = NotificationEventType.DONATION
                                    )
                                    vm.selectedDonationNgoId = null
                                    vm.navigateBack()
                                }
                            }
                        },
                        enabled = isFormValid,
                        border = BorderStroke(1.dp, KindlyMist),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isProcessing) {
                            CircularProgressIndicator(color = KindlyTeal, modifier = Modifier.size(24.dp))
                        } else {
                            Text(
                                text = "SAVE AS DRAFT",
                                fontFamily = GoogleSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                lineHeight = 17.sp,
                                textAlign = TextAlign.Center,
                                color = KindlyInk
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val currentCampaign = selectedCampaign ?: return@Button
                            if (!isFormValid) return@Button
                            isProcessing = true

                            scope.launch {
                                val donorId = KindlyUtils.currentUserUid()
                                val pendingId = DonationRepository.insertPendingDonation(
                                    donorId = donorId,
                                    ngoId = currentCampaign.ngoId,
                                    amount = amount,
                                    paymentMethod = paymentMethod,
                                    personalMessage = message,
                                    donorDisplayName = donorName
                                )

                                if (pendingId == null) {
                                    Toast.makeText(context, "Failed to initiate donation. Please try again.", Toast.LENGTH_SHORT).show()
                                    isProcessing = false
                                    return@launch
                                }

                                val paid = vm.payPendingDonation(pendingId, currentCampaign.ngoName, currentCampaign.title)
                                if (paid) {
                                    vm.selectedDonationNgoId = null
                                    isProcessing = false
                                    vm.navigateTo(Screen.PaymentResult)
                                } else {
                                    Toast.makeText(context, "Unable to complete payment — the donation stays as a pending draft.", Toast.LENGTH_LONG).show()
                                    isProcessing = false
                                }
                            }
                        },
                        enabled = isFormValid,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KindlyTeal,
                            disabledContainerColor = KindlyMist.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isProcessing) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                        } else {
                            Text(
                                text = "PROCEED TO\nPAYMENT",
                                fontFamily = GoogleSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                lineHeight = 17.sp,
                                textAlign = TextAlign.Center,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
