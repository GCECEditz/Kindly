package com.example.screens

import android.content.Intent
import android.graphics.Bitmap
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.MainViewModel
import com.example.Screen
import kotlinx.coroutines.launch
import com.example.ui.theme.KindlyBackground
import com.example.ui.theme.KindlyCoral
import com.example.ui.theme.KindlyInk
import com.example.ui.theme.KindlyMist
import com.example.ui.theme.KindlySage
import com.example.ui.theme.KindlyTeal
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import java.util.Locale

// ======================================================
// GENERATE REAL QR CODE
// ======================================================

fun generateQrBitmap(
    content: String,
    size: Int = 700
): Bitmap? {

    if (content.isBlank()) {
        return null
    }

    return try {

        val bitMatrix =
            MultiFormatWriter().encode(
                content,
                BarcodeFormat.QR_CODE,
                size,
                size
            )

        Bitmap.createBitmap(
            size,
            size,
            Bitmap.Config.RGB_565
        ).apply {

            for (x in 0 until size) {

                for (y in 0 until size) {

                    setPixel(
                        x,
                        y,
                        if (bitMatrix[x, y]) {
                            android.graphics.Color.BLACK
                        } else {
                            android.graphics.Color.WHITE
                        }
                    )
                }
            }
        }

    } catch (e: Exception) {
        null
    }
}

// ======================================================
// QR SCREEN
// ======================================================
@Composable
fun QrCodeScreen(
    vm: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Controls NGO dropdown
    var dropdownExpanded by remember {
        mutableStateOf(false)
    }
    /*
     * Every time:
     *
     * selected NGO changes
     * OR
     * logged-in user changes
     *
     * reload Supabase progress.
     */
    LaunchedEffect(
        vm.selectedNgo.id,
        vm.loggedInEmail
    ) {

        vm.loadFundraisingProgress(
            vm.selectedNgo.id
        )
    }

    // ==================================================
    // CALCULATE PROGRESS
    // ==================================================

    val progressPercent =

        if (vm.qrGoalAmount > 0.0) {
            (
                    vm.qrRaisedAmount /
                            vm.qrGoalAmount
                    )
                .toFloat()
                .coerceIn(
                    0f,
                    1f
                )
        } else {
            0f
        }

    // ==================================================
    // GENERATE QR FROM SUPABASE qr_content
    // ==================================================

    val qrBitmap = remember(
        vm.qrContent
    ) {
        generateQrBitmap(
            vm.qrContent
        )
    }

    // Dialog States for Manual Initializer & Delete Confirmation
    var showConfigureDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    var inputStartingAmount by remember(vm.selectedNgo.id, vm.qrRaisedAmount) { mutableStateOf(vm.qrRaisedAmount.toString()) }
    var inputGoalAmount by remember(vm.selectedNgo.id, vm.qrGoalAmount) { mutableStateOf(vm.qrGoalAmount.toString()) }
    var inputDonationUrl by remember(vm.selectedNgo.id, vm.qrContent) { mutableStateOf(vm.qrContent) }
    var configureError by remember { mutableStateOf<String?>(null) }
    var isSimulating by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    // ==================================================
    // MAIN SCREEN
    // ==================================================

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(KindlyBackground),
        horizontalAlignment =
            Alignment.CenterHorizontally,
        contentPadding =
            PaddingValues(
                bottom = 32.dp
            )
    ) {

        // ==================================================
        // HEADER
        // ==================================================

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 15.dp,
                        vertical = 15.dp
                    ),
                verticalAlignment =
                    Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        vm.navigateBack()
                    }
                ) {
                    Icon(
                        imageVector =
                            Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription =
                            "Back",
                        tint =
                            KindlyInk
                    )
                }

                Spacer(
                    modifier =
                        Modifier.width(10.dp)
                )

                Text(
                    text =
                        "TRACK PROGRESS & QR",

                    fontFamily =
                        GoogleSans,

                    fontWeight =
                        FontWeight.Bold,

                    fontSize =
                        20.sp,

                    color =
                        KindlyInk,

                    modifier = Modifier.weight(1f)
                )

                IconButton(onClick = {
                    inputStartingAmount = vm.qrRaisedAmount.toString()
                    inputGoalAmount = vm.qrGoalAmount.toString()
                    inputDonationUrl = vm.qrContent
                    configureError = null
                    showConfigureDialog = true
                }) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit"
                    )
                }

                IconButton(onClick = {
                    showDeleteDialog = true
                }) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }


        // ==================================================
        // NGO DROPDOWN
        // ==================================================

        item {
            Text(
                text =
                    "Choose an NGO to support",

                fontFamily =
                    GoogleSans,

                fontWeight =
                    FontWeight.Bold,

                fontSize =
                    15.sp,

                color =
                    KindlyCoral,

                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 30.dp
                        )
            )

            Spacer(
                modifier =
                    Modifier.height(8.dp)
            )

            Box(

                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 30.dp
                        )

            ) {

                // Dropdown button
                OutlinedButton(

                    onClick = {

                        dropdownExpanded =
                            true

                    },

                    modifier =
                        Modifier.fillMaxWidth(),

                    shape =
                        RoundedCornerShape(
                            12.dp
                        ),

                    border =
                        BorderStroke(
                            1.dp,
                            KindlyInk
                        )

                ) {
                    Text(

                        text =
                            vm.selectedNgo.name,

                        color =
                            KindlyInk,

                        fontWeight =
                            FontWeight.Bold,

                        modifier =
                            Modifier.weight(1f),

                        textAlign =
                            TextAlign.Start

                    )
                    Text(
                        text = "▼",
                        color = KindlyInk
                    )

                }


                // Actual dropdown
                DropdownMenu(
                    expanded =
                        dropdownExpanded,

                    onDismissRequest = {
                        dropdownExpanded =
                            false
                    },

                    modifier =
                        Modifier
                            .fillMaxWidth(
                                0.85f
                            ),

                    containerColor =
                        Color.White
                ) {
                    vm.ngos.forEach { ngo ->
                        DropdownMenuItem(
                            text = {

                                Text(

                                    text =
                                        ngo.name,

                                    color =
                                        KindlyInk,

                                    fontWeight =

                                        if (
                                            ngo.id ==
                                            vm.selectedNgo.id
                                        ) {

                                            FontWeight.Bold

                                        } else {

                                            FontWeight.Normal

                                        }
                                )
                            },
                            onClick = {
                                dropdownExpanded =
                                    false
                                /*
                                 * Change NGO
                                 * +
                                 * load Supabase data
                                 */
                                vm.selectNgoForQr(
                                    ngo
                                )

                            }
                        )
                    }
                }
            }
            Spacer(
                modifier =
                    Modifier.height(24.dp)
            )

            // ==================================================
            // SELECTED NGO NAME
            // ==================================================

            Text(
                text =
                    vm.selectedNgo.name,

                fontFamily =
                    GoogleSans,

                fontWeight =
                    FontWeight.Bold,

                fontSize =
                    24.sp,

                color =
                    KindlyInk,

                textAlign =
                    TextAlign.Center,

                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 24.dp
                        )
            )
            Text(
                text =
                    "SDG 17: Partnerships for the Goals",

                fontFamily =
                    GoogleSans,

                fontWeight =
                    FontWeight.Medium,

                fontSize =
                    14.sp,

                color =
                    KindlySage,

                textAlign =
                    TextAlign.Center,

                modifier =
                    Modifier.fillMaxWidth()
            )
            Spacer(
                modifier =
                    Modifier.height(20.dp)
            )


            // ==================================================
            // NGO INITIAL LOGO
            // ==================================================

            Box(
                contentAlignment =
                    Alignment.Center,
                modifier =
                    Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(
                            KindlyMist.copy(
                                alpha = 0.2f
                            )
                        )
                        .border(
                            1.dp,
                            KindlyMist,
                            CircleShape
                        )
            ) {
                Text(
                    text =
                        vm.selectedNgo.initials,

                    fontWeight =
                        FontWeight.Bold,

                    fontSize =
                        26.sp,

                    color =
                        KindlyCoral
                )
            }
            Spacer(
                modifier =
                    Modifier.height(20.dp)
            )

        }


        // ==================================================
        // QR CODE
        // ==================================================



        item {
            Card(
                modifier = Modifier
                    .size(230.dp)
                    .clickable(enabled = qrBitmap != null && !vm.qrIsLoading && !isSimulating) {
                        scope.launch {
                            isSimulating = true
                            try {
                                val donatedAmount = vm.simulateQrDonation(
                                    vm.selectedNgo.id,
                                    vm.selectedNgo.name
                                )
                                if (donatedAmount > 0.0) {
                                    Toast.makeText(
                                        context,
                                        "RM ${String.format(Locale.US, "%.2f", donatedAmount)} donated to ${vm.selectedNgo.name} — thank you!",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } else {
                                    Toast.makeText(
                                        context,
                                        "Simulation failed — check Logcat (QR_DONATION)",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            } finally {
                                isSimulating = false
                            }
                        }
                    },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(2.dp, KindlyInk)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        vm.qrIsLoading || isSimulating -> {
                            CircularProgressIndicator(color = KindlyInk)
                        }
                        qrBitmap != null -> {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "Donation QR for ${vm.selectedNgo.name}",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        else -> {
                            Text(
                                text = "QR not available",
                                color = KindlyCoral,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // ==================================================
        // PROGRESS BAR
        // ==================================================

        item {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 30.dp
                        ),
                horizontalAlignment =
                    Alignment.CenterHorizontally
            ) {
                Text(
                    text =
                        "DONATION PROGRESS",

                    fontFamily =
                        GoogleSans,

                    fontWeight =
                        FontWeight.Bold,

                    fontSize =
                        16.sp,

                    color =
                        KindlyInk
                )
                Spacer(
                    modifier =
                        Modifier.height(12.dp)
                )

                // ==================================================
                // PROGRESS BAR
                // ==================================================

                LinearProgressIndicator(
                    progress = {
                        progressPercent
                    },
                    color =
                        KindlyTeal,
                    trackColor =
                        KindlyMist.copy(
                            alpha = 0.3f
                        ),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(
                                16.dp
                            )
                            .clip(
                                RoundedCornerShape(
                                    8.dp
                                )
                            )
                )
                Spacer(
                    modifier =
                        Modifier.height(10.dp)
                )
                Text(
                    text =
                        "${(progressPercent * 100).toInt()}% RAISED",

                    fontFamily =
                        GoogleSans,

                    fontWeight =
                        FontWeight.Bold,

                    fontSize =
                        18.sp,

                    color =
                        KindlyInk
                )

                // ==================================================
                // TOTAL NGO PROGRESS
                // ==================================================

                Text(
                    text =
                        "RM ${
                            String.format(
                                Locale.US,
                                "%.2f",
                                vm.qrRaisedAmount
                            )
                        } / RM ${
                            String.format(
                                Locale.US,
                                "%.2f",
                                vm.qrGoalAmount
                            )
                        } Goal",
                    fontFamily =
                        GoogleSans,
                    fontWeight =
                        FontWeight.Medium,
                    fontSize =
                        14.sp,
                    color =
                        KindlyCoral
                )
                Spacer(
                    modifier =
                        Modifier.height(6.dp)
                )

                // ==================================================
                // MILESTONE BADGES
                // ==================================================
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val milestones = listOf(25, 50, 75, 100)
                    milestones.forEach { m ->
                        val achieved = (progressPercent * 100) >= m
                        val badgeColor = if (achieved) Color.White else KindlyInk
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (achieved) KindlyTeal else KindlyMist.copy(alpha = 0.3f),
                            modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "$m%",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Badge",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
                Spacer(
                    modifier = Modifier.height(14.dp)
                )

                // ==================================================
                // PERSONAL CONTRIBUTION
                // ==================================================

                Text(
                    text =
                        "Your Contribution: RM ${
                            String.format(
                                Locale.US,
                                "%.2f",
                                vm.qrMyDonation
                            )
                        }",
                    fontFamily =
                        GoogleSans,
                    fontWeight =
                        FontWeight.SemiBold,
                    fontSize =
                        14.sp,
                    color =
                        KindlyTeal
                )
                Spacer(
                    modifier =
                        Modifier.height(10.dp)
                )

                // ==================================================
                // ERROR
                // ==================================================

                vm.qrError?.let { message ->
                    Spacer(
                        modifier =
                            Modifier.height(
                                10.dp
                            )
                    )
                    Text(
                        text =
                            message,
                        color =
                            MaterialTheme
                                .colorScheme
                                .error,
                        fontSize =
                            12.sp,
                        textAlign =
                            TextAlign.Center
                    )
                }

                Spacer(
                    modifier =
                        Modifier.height(24.dp)
                )

                Text(
                    text =
                        "Thank you for supporting our partnership.",
                    fontFamily =
                        GoogleSans,
                    fontWeight =
                        FontWeight.Bold,
                    fontSize =
                        14.sp,
                    color =
                        KindlySage,
                    textAlign =
                        TextAlign.Center
                )

                Spacer(
                    modifier =
                        Modifier.height(16.dp)
                )

                // Pre-select this NGO in the donate form via vm.selectedDonationNgoId
                Button(
                    onClick = {
                        vm.selectedDonationNgoId = vm.selectedNgo.id
                        vm.navigateTo(Screen.Donate)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KindlyTeal
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text =
                            "DONATE TO THIS NGO",
                        fontFamily =
                            GoogleSans,
                        fontWeight =
                            FontWeight.Bold,
                        fontSize =
                            16.sp,
                        color =
                            Color.White
                    )
                }
                Spacer(
                    modifier = Modifier.height(10.dp)
                )
                OutlinedButton(
                    onClick = {
                        val pdfFile = vm.generateCampaignReportPdf()
                        if (pdfFile != null && pdfFile.exists()) {
                            Toast.makeText(context, "Report generated: ${pdfFile.name}", Toast.LENGTH_LONG).show()
                            // Share intent
                            try {
                                val uri = androidx.core.content.FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    pdfFile
                                )
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Campaign Performance Report"))
                            } catch (e: Exception) {
                                Log.e("QrCodeScreen", "Failed to share PDF", e)
                            }
                        } else {
                            Toast.makeText(context, "Failed to generate report PDF", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = KindlyInk
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "GENERATE REPORT",
                        fontFamily = GoogleSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }
        }
    }

    // ==================================================
    // CONFIGURE CAMPAIGN DIALOG (MANUAL PROGRESS INITIALIZER)
    // ==================================================

    if (showConfigureDialog) {
        // Live per-field validation as the user types
        val startingTrimmed = inputStartingAmount.trim()
        val startingParsed = startingTrimmed.toDoubleOrNull()
        val startingFieldError: String? = when {
            startingTrimmed.isEmpty() -> "Starting amount is required."
            startingParsed == null || !startingParsed.isFinite() -> "Enter a valid number (e.g. 150.00)."
            startingParsed < 0.0 -> "Starting amount cannot be negative (< RM 0.00)."
            startingParsed < vm.qrRaisedAmount ->
                "Cannot be less than current raised amount (RM ${String.format(Locale.US, "%.2f", vm.qrRaisedAmount)})."
            else -> null
        }

        val goalTrimmed = inputGoalAmount.trim()
        val goalParsed = goalTrimmed.toDoubleOrNull()
        val goalFieldError: String? = when {
            goalTrimmed.isEmpty() -> "Goal amount is required."
            goalParsed == null || !goalParsed.isFinite() -> "Enter a valid number (e.g. 500.00)."
            goalParsed <= 0.0 -> "Goal amount must be greater than RM 0.00."
            startingParsed != null && startingParsed.isFinite() && goalParsed < startingParsed ->
                "Goal amount cannot be less than starting amount (RM ${String.format(Locale.US, "%.2f", startingParsed)})."
            else -> null
        }

        val urlTrimmed = inputDonationUrl.trim()
        val urlFieldError: String? = when {
            urlTrimmed.isEmpty() -> "Donation channel URL is required."
            !urlTrimmed.startsWith("http://") && !urlTrimmed.startsWith("https://") ->
                "URL must start with http:// or https://"
            urlTrimmed.length <= 8 || urlTrimmed.contains(" ") ->
                "Enter a valid web address without spaces."
            else -> null
        }

        val hasValidationErrors = startingFieldError != null || goalFieldError != null || urlFieldError != null

        AlertDialog(
            onDismissRequest = {
                if (!isSaving) {
                    configureError = null
                    showConfigureDialog = false
                }
            },
            title = { Text("Configure Campaign / Progress", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = inputStartingAmount,
                        onValueChange = {
                            inputStartingAmount = it
                            configureError = null
                        },
                        label = { Text("Starting Raised Amount (RM)") },
                        isError = startingFieldError != null,
                        supportingText = {
                            if (startingFieldError != null) {
                                Text(text = startingFieldError, color = MaterialTheme.colorScheme.error)
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = inputGoalAmount,
                        onValueChange = {
                            inputGoalAmount = it
                            configureError = null
                        },
                        label = { Text("Goal Amount (RM)") },
                        isError = goalFieldError != null,
                        supportingText = {
                            if (goalFieldError != null) {
                                Text(text = goalFieldError, color = MaterialTheme.colorScheme.error)
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = inputDonationUrl,
                        onValueChange = {
                            inputDonationUrl = it
                            configureError = null
                        },
                        label = { Text("Donation Channel URL (http/https)") },
                        isError = urlFieldError != null,
                        supportingText = {
                            if (urlFieldError != null) {
                                Text(text = urlFieldError, color = MaterialTheme.colorScheme.error)
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        singleLine = true,
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Server / Supabase save errors appear here
                    if (configureError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = configureError!!,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSaving && !hasValidationErrors,
                    onClick = {
                        val starting = startingParsed ?: return@TextButton
                        val goal = goalParsed ?: return@TextButton

                        scope.launch {
                            isSaving = true
                            configureError = null
                            try {
                                val res = vm.saveManualProgressRecord(vm.selectedNgo.id, starting, goal, urlTrimmed)
                                if (res.isSuccess) {
                                    showConfigureDialog = false
                                    Toast.makeText(context, "Campaign progress updated successfully", Toast.LENGTH_SHORT).show()
                                } else {
                                    configureError = res.exceptionOrNull()?.message ?: "Failed to save progress"
                                }
                            } finally {
                                isSaving = false
                            }
                        }
                    }
                ) {
                    Text(if (isSaving) "Saving..." else "Save")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        configureError = null
                        showConfigureDialog = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // ==================================================
    // DELETE / RESET PROGRESS CONFIRMATION DIALOG
    // ==================================================
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Progress Record?", fontWeight = FontWeight.Bold) },
            text = { Text("This will delete the fundraising progress record for ${vm.selectedNgo.name} and reset its tracking amounts.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            val success = vm.deleteProgressRecord(vm.selectedNgo.id)
                            if (success) {
                                showDeleteDialog = false
                                Toast.makeText(context, "Campaign progress record deleted and reset", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Failed to delete progress record", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    Text("Delete & Reset", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
