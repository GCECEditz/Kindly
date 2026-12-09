package com.example.screens

import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap
import com.example.SocialDraft
import java.text.SimpleDateFormat
import java.util.Date
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.MainViewModel
import com.example.R
import com.example.ui.theme.KindlyBackground
import com.example.ui.theme.KindlyCoral
import com.example.ui.theme.KindlyInk
import com.example.ui.theme.KindlyMist
import com.example.ui.theme.KindlySage
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

@Composable
fun SocialMediaScreen(
    vm: MainViewModel,
    modifier: Modifier = Modifier
) {

    val context =
        LocalContext.current
    val qrBitmap =
        remember(vm.qrContent) {

            generateQrBitmap(
                vm.qrContent
            )
        }

    // ==========================================
    // DEFAULT POST MESSAGE
    // ==========================================

    val defaultPostText =
        "Support ${vm.selectedNgo.name} in our TARUMT partnership! " +
                "We are raising funds to support our NGO partnership under SDG 17: " +
                "Partnerships for the Goals. Donate today with Kindly!"


    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KindlyBackground)
    ) {

        // ==========================================
        // HEADER
        // ==========================================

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
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = KindlyInk
                )
            }


            Spacer(
                modifier =
                    Modifier.weight(1f)
            )


            Text(
                text =
                    "SOCIAL MEDIA",

                fontFamily =
                    GoogleSans,

                fontWeight =
                    FontWeight.Bold,

                fontSize =
                    20.sp,

                color =
                    KindlyInk
            )


            Spacer(
                modifier =
                    Modifier.weight(1f)
            )
        }


        HorizontalDivider(
            color =
                KindlyInk,

            thickness =
                2.dp,

            modifier =
                Modifier.padding(
                    horizontal = 20.dp
                )
        )


        Spacer(
            modifier =
                Modifier.height(20.dp)
        )


        // ==========================================
        // DESCRIPTION
        // ==========================================

        Text(
            text =
                "Choose a social media platform to create a fundraising post.",

            fontFamily =
                GoogleSans,

            fontWeight =
                FontWeight.Medium,

            fontSize =
                14.sp,

            color =
                KindlyCoral,

            textAlign =
                TextAlign.Center,

            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 24.dp
                    )
        )


        Spacer(
            modifier =
                Modifier.height(20.dp)
        )


        // ==========================================
        // SOCIAL MEDIA PLATFORM LIST
        // ==========================================

        val platforms =
            listOf(
                "INSTAGRAM",
                "FACEBOOK",
                "REDNOTE (小紅書)",
                "TIKTOK"
            )


        LazyColumn(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(
                        horizontal = 20.dp
                    ),

            verticalArrangement =
                Arrangement.spacedBy(
                    15.dp
                )
        ) {


            // Social media platform cards
            items(platforms) { platform ->

                Card(
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White
                    ),
                    border = BorderStroke(1.dp, KindlyMist),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {

                            if (qrBitmap == null) {
                                Toast.makeText(
                                    context,
                                    "QR code not available.",
                                    Toast.LENGTH_SHORT
                                ).show()

                                return@clickable
                            }

                            val posterBitmap =
                                generateFundraisingPoster(
                                    context = context,
                                    ngoName = vm.selectedNgo.name,
                                    qrBitmap = qrBitmap,
                                    raisedAmount = vm.qrRaisedAmount,
                                    goalAmount = vm.qrGoalAmount
                                )

                            val posterPath =
                                vm.saveSocialPoster(posterBitmap)

                            if (posterPath != null) {
                                vm.createSocialDraft(
                                    platform = platform,
                                    text = defaultPostText,
                                    ngoId = vm.selectedNgo.id,
                                    ngoName = vm.selectedNgo.name,
                                    posterPath = posterPath
                                )

                                Toast.makeText(
                                    context,
                                    "Fundraising draft saved successfully.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                Toast.makeText(
                                    context,
                                    "Unable to save fundraising poster.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val logo = when (platform) {
                            "INSTAGRAM" -> R.drawable.instagram_logo
                            "FACEBOOK" -> R.drawable.facebook_logo
                            "REDNOTE (小紅書)" -> R.drawable.rednote_logo
                            "TIKTOK" -> R.drawable.tiktok_logo
                            else -> R.drawable.instagram_logo
                        }

                        Image(
                            painter = painterResource(id = logo),
                            contentDescription = platform,
                            modifier = Modifier.size(48.dp)
                        )

                        Spacer(Modifier.width(15.dp))

                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = platform,
                                fontFamily = GoogleSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = KindlyInk
                            )

                            Spacer(Modifier.height(3.dp))

                            Text(
                                text = "Create fundraising post",
                                fontFamily = GoogleSans,
                                fontSize = 12.sp,
                                color = KindlySage
                            )
                        }

                        Text(
                            text = ">",
                            fontFamily = GoogleSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = KindlyInk
                        )
                    }
                }
            }

            // Saved posts heading
            item {
                HorizontalDivider(color = KindlyMist)

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "SAVED POSTS (${vm.socialDrafts.size})",
                    fontFamily = GoogleSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = KindlyInk
                )
            }

            // Empty saved posts state
            if (vm.socialDrafts.isEmpty()) {
                item {
                    Text(
                        text = "No saved posts yet.",
                        fontSize = 14.sp,
                        color = Color.Gray,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Display saved social media drafts
            items(
                items = vm.socialDrafts,
                key = { it.id }
            ) { draft ->
                SocialDraftCard(
                    vm = vm,
                    draft = draft,
                    platforms = platforms
                )
            }
        }





        // ==========================================
        // BOTTOM INFORMATION
        // ==========================================

        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 20.dp,
                        vertical = 10.dp
                    )
                    .border(
                        1.dp,
                        KindlyMist,
                        RoundedCornerShape(
                            8.dp
                        )
                    )
                    .background(
                        Color.White
                    ),

            contentAlignment =
                Alignment.Center
        ) {


            Text(
                text =
                    "Select a platform to generate a fundraising draft. Manage and share your saved posts below.",

                fontFamily =
                    GoogleSans,

                fontSize =
                    12.sp,

                color =
                    KindlyMist,

                textAlign =
                    TextAlign.Center,

                modifier =
                    Modifier.padding(
                        20.dp
                    )
            )
        }


        Spacer(
            modifier =
                Modifier.height(
                    15.dp
                )
        )
    }
}

// ==========================================
// OPEN WEBSITE IF APP IS NOT INSTALLED
// ==========================================
private fun generateFundraisingPoster(
    context: Context,
    ngoName: String,
    qrBitmap: Bitmap,
    raisedAmount: Double,
    goalAmount: Double
): Bitmap {

    val width = 1080
    val height = 1350

    val bitmap = Bitmap.createBitmap(
        width,
        height,
        Bitmap.Config.ARGB_8888
    )

    val canvas = Canvas(bitmap)

    canvas.drawColor(
        AndroidColor.WHITE
    )


    val titlePaint = Paint().apply {
        color = AndroidColor.rgb(18, 59, 56) // KindlyInk
        textSize = 70f
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
        isAntiAlias = true
    }


    val ngoPaint = Paint().apply {
        color = AndroidColor.rgb(194, 78, 46) // KindlyCoral
        textSize = 48f
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
        isAntiAlias = true
    }


    val normalPaint = Paint().apply {
        color = AndroidColor.DKGRAY
        textSize = 42f
        textAlign = Paint.Align.CENTER
        isAntiAlias = true
    }


    val progressPaint = Paint().apply {
        color = AndroidColor.rgb(14, 124, 102) // KindlyTeal
        textSize = 46f
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
        isAntiAlias = true
    }


    canvas.drawText(
        "Kindly",
        width / 2f,
        120f,
        titlePaint
    )


    canvas.drawText(
        "SUPPORT",
        width / 2f,
        220f,
        normalPaint
    )


    canvas.drawText(
        ngoName.uppercase(),
        width / 2f,
        300f,
        ngoPaint
    )


    val qrSize = 520

    val scaledQr =
        Bitmap.createScaledBitmap(
            qrBitmap,
            qrSize,
            qrSize,
            true
        )


    val qrLeft =
        (width - qrSize) / 2f

    val qrTop =
        380f


    canvas.drawBitmap(
        scaledQr,
        qrLeft,
        qrTop,
        null
    )


    canvas.drawText(
        "Scan to Donate",
        width / 2f,
        970f,
        normalPaint
    )


    canvas.drawText(
        "RM ${
            String.format(
                Locale.US,
                "%.2f",
                raisedAmount
            )
        } / RM ${
            String.format(
                Locale.US,
                "%.2f",
                goalAmount
            )
        } Raised",
        width / 2f,
        1060f,
        progressPaint
    )


    canvas.drawText(
        "TAR UMT × SDG 17 Partnership",
        width / 2f,
        1180f,
        normalPaint
    )


    canvas.drawText(
        "Powered by Kindly",
        width / 2f,
        1260f,
        normalPaint
    )

    return bitmap
}

private fun savePosterToCache(
    context: Context,
    bitmap: Bitmap
): Uri? {

    return try {

        val imagesFolder =
            File(
                context.cacheDir,
                "shared_images"
            )

        if (!imagesFolder.exists()) {
            imagesFolder.mkdirs()
        }


        val imageFile =
            File(
                imagesFolder,
                "unifunder_fundraising.png"
            )


        FileOutputStream(
            imageFile
        ).use { outputStream ->

            bitmap.compress(
                Bitmap.CompressFormat.PNG,
                100,
                outputStream
            )
        }


        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            imageFile
        )

    } catch (e: Exception) {

        null
    }
}

private fun shareFundraisingPoster(
    context: Context,
    platform: String,
    imageUri: Uri,
    postText: String
) {
    if (platform == "TIKTOK") {

        val packages =
            listOf(
                "com.zhiliaoapp.musically",
                "com.ss.android.ugc.trill"
            )

        var installedPackage: String? = null

        for (pkg in packages) {

            try {

                context.packageManager
                    .getPackageInfo(
                        pkg,
                        0
                    )

                installedPackage = pkg
                break

            } catch (e: Exception) {
            }
        }


        if (installedPackage != null) {

            try {

                val intent =
                    Intent(
                        Intent.ACTION_SEND
                    ).apply {

                        type = "image/*"

                        putExtra(
                            Intent.EXTRA_STREAM,
                            imageUri
                        )

                        clipData =
                            android.content.ClipData.newUri(
                                context.contentResolver,
                                "Kindly Fundraising Poster",
                                imageUri
                            )

                        addFlags(
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )

                        setPackage(
                            installedPackage
                        )
                    }


                context.startActivity(
                    intent
                )

                return

            } catch (e: Exception) {

                e.printStackTrace()

                Toast.makeText(
                    context,
                    "TikTok is installed but cannot receive the image.",
                    Toast.LENGTH_LONG
                ).show()

                return
            }
        }


        // TikTok not installed
        try {

            val playStoreIntent =
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(
                        "market://details?id=com.zhiliaoapp.musically"
                    )
                )

            context.startActivity(
                playStoreIntent
            )

        } catch (e: Exception) {

            val browserIntent =
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(
                        "https://play.google.com/store/apps/details?id=com.zhiliaoapp.musically"
                    )
                )

            context.startActivity(
                browserIntent
            )
        }

        return
    }

    val packageName =
        when (platform) {

            "INSTAGRAM" ->
                "com.instagram.android"

            "FACEBOOK" ->
                "com.facebook.katana"

            "REDNOTE (小紅書)" ->
                "com.xingin.xhs"

            else ->
                null
        }


    try {

        val shareIntent =
            Intent(
                Intent.ACTION_SEND
            ).apply {

                type = "image/png"

                putExtra(
                    Intent.EXTRA_STREAM,
                    imageUri
                )

                if (platform != "REDNOTE (小紅書)") {
                    putExtra(
                        Intent.EXTRA_TEXT,
                        postText
                    )
                }

                clipData =
                    android.content.ClipData.newUri(
                        context.contentResolver,
                        "Kindly Fundraising Poster",
                        imageUri
                    )

                addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )

                if (packageName != null) {
                    setPackage(packageName)
                }
            }

        context.startActivity(
            shareIntent
        )

    } catch (e: Exception) {

        if (packageName != null) {

            try {

                val playStoreIntent =
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse(
                            "market://details?id=$packageName"
                        )
                    )

                context.startActivity(
                    playStoreIntent
                )

            } catch (e: Exception) {

                val browserIntent =
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse(
                            "https://play.google.com/store/apps/details?id=$packageName"
                        )
                    )

                context.startActivity(
                    browserIntent
                )
            }

        } else {

            Toast.makeText(
                context,
                "$platform could not be opened.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
@Composable
private fun SocialDraftCard(
    vm: MainViewModel,
    draft: SocialDraft,
    platforms: List<String>
) {
    val context = LocalContext.current

    var showEditDialog by remember {
        mutableStateOf(false)
    }

    var showDeleteDialog by remember {
        mutableStateOf(false)
    }

    var showPostedDialog by remember {
        mutableStateOf(false)
    }

    var editedText by remember(draft.text) {
        mutableStateOf(draft.text)
    }

    var editedPlatform by remember(draft.platform) {
        mutableStateOf(draft.platform)
    }

    val poster = remember(draft.posterPath) {
        if (draft.posterPath.isNotBlank()) {
            BitmapFactory.decodeFile(draft.posterPath)
        } else {
            null
        }
    }

    val formattedDate = remember(draft.createdAt) {
        SimpleDateFormat(
            "dd MMM yyyy, hh:mm a",
            Locale.getDefault()
        ).format(Date(draft.createdAt))
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        border = BorderStroke(
            1.dp,
            KindlyMist
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Platform and publication status
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = draft.platform,
                    fontFamily = GoogleSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = KindlyInk,
                    modifier = Modifier.weight(1f)
                )

                Text(
                    text = if (draft.isPosted)
                        "POSTED" else "DRAFT",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = if (draft.isPosted)
                        Color(0xFF16803C)
                    else
                        KindlyCoral
                )
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = draft.ngoName,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = KindlyInk
            )

            Text(
                text = formattedDate,
                fontSize = 12.sp,
                color = Color.Gray
            )

            Spacer(Modifier.height(12.dp))

            // Saved poster preview
            if (poster != null) {
                Image(
                    bitmap = poster.asImageBitmap(),
                    contentDescription = "Fundraising poster",
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1080f / 1350f)
                        .border(
                            1.dp,
                            KindlyMist,
                            RoundedCornerShape(8.dp)
                        )
                )
            } else {
                Text(
                    text = "Poster unavailable",
                    color = Color.Gray,
                    fontSize = 13.sp
                )
            }

            Spacer(Modifier.height(12.dp))

            // Caption
            Text(
                text = draft.text,
                fontSize = 14.sp,
                color = KindlyInk
            )

            Spacer(Modifier.height(10.dp))

            HorizontalDivider(color = KindlyMist)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.SpaceBetween
            ) {
                TextButton(
                    enabled = !draft.isPosted,
                    onClick = {
                        editedText = draft.text
                        editedPlatform = draft.platform
                        showEditDialog = true
                    }
                ) {
                    Text(
                        "Edit",
                        color = KindlyCoral
                    )
                }

                TextButton(
                    onClick = {
                        val file = File(draft.posterPath)

                        if (!file.isFile) {
                            Toast.makeText(
                                context,
                                "Poster file not found.",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            try {
                                val uri = if (draft.platform == "REDNOTE (小紅書)") {

                                    savePosterToGallery(
                                        context = context,
                                        posterPath = draft.posterPath
                                    ) ?: error("Unable to export poster to Gallery")

                                } else {

                                    FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        file
                                    )
                                }

                                shareFundraisingPoster(
                                    context = context,
                                    platform = draft.platform,
                                    imageUri = uri,
                                    postText = draft.text
                                )
                            } catch (e: Exception) {
                                Toast.makeText(
                                    context,
                                    "Unable to share poster.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                ) {
                    Text(
                        "Share",
                        color = KindlyInk
                    )
                }

                TextButton(
                    onClick = {
                        showDeleteDialog = true
                    }
                ) {
                    Text(
                        "Delete",
                        color = KindlyCoral
                    )
                }
            }

            if (!draft.isPosted) {
                Button(
                    onClick = {
                        showPostedDialog = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KindlyCoral
                    )
                ) {
                    Text("Mark as posted")
                }
            }
        }
    }

    // Edit draft dialog
    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = {
                showEditDialog = false
            },
            title = {
                Text("Edit social media draft")
            },
            text = {
                Column {
                    Text("Social media platform")

                    platforms.forEach { platform ->
                        Row(
                            verticalAlignment =
                                Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    editedPlatform = platform
                                }
                        ) {
                            RadioButton(
                                selected =
                                    editedPlatform == platform,
                                onClick = {
                                    editedPlatform = platform
                                }
                            )

                            Text(
                                text = platform,
                                fontSize = 13.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = editedText,
                        onValueChange = {
                            editedText = it
                        },
                        label = {
                            Text("Caption")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 5
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = editedText.isNotBlank(),
                    onClick = {
                        vm.updateSocialDraft(
                            id = draft.id,
                            platform = editedPlatform,
                            text = editedText.trim()
                        )

                        showEditDialog = false

                        Toast.makeText(
                            context,
                            "Draft updated successfully.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showEditDialog = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Delete confirmation dialog
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = {
                showDeleteDialog = false
            },
            title = {
                Text("Delete saved post?")
            },
            text = {
                Text(
                    "The saved post and its local poster will be deleted. " +
                            "This will not delete anything from social media."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val deleted =
                            vm.deleteSocialDraft(draft.id)

                        showDeleteDialog = false

                        Toast.makeText(
                            context,
                            if (deleted)
                                "Post deleted successfully."
                            else
                                "Unable to delete post.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                ) {
                    Text(
                        "Delete",
                        color = KindlyCoral
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Publication confirmation dialog
    if (showPostedDialog) {
        AlertDialog(
            onDismissRequest = {
                showPostedDialog = false
            },
            title = {
                Text("Confirm publication")
            },
            text = {
                Text(
                    "Have you successfully published this post " +
                            "on ${draft.platform}?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.markSocialDraftAsPosted(draft.id)

                        showPostedDialog = false

                        Toast.makeText(
                            context,
                            "Post status updated.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPostedDialog = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}private fun savePosterToGallery(
    context: Context,
    posterPath: String
): Uri? {

    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        return null
    }

    val file = File(posterPath)

    if (!file.isFile) return null

    val resolver = context.contentResolver
    var savedUri: Uri? = null

    return try {
        val values = ContentValues().apply {
            put(
                MediaStore.Images.Media.DISPLAY_NAME,
                "Kindly_${System.currentTimeMillis()}.png"
            )
            put(
                MediaStore.Images.Media.MIME_TYPE,
                "image/png"
            )
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/Kindly"
            )
            put(
                MediaStore.Images.Media.IS_PENDING,
                1
            )
        }

        val uri = resolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            values
        ) ?: return null

        savedUri = uri

        resolver.openOutputStream(uri)?.use { output ->
            file.inputStream().use { input ->
                input.copyTo(output)
            }
        } ?: error("Unable to write image")

        val completedValues = ContentValues().apply {
            put(MediaStore.Images.Media.IS_PENDING, 0)
        }

        resolver.update(
            uri,
            completedValues,
            null,
            null
        )

        uri

    } catch (e: Exception) {
        savedUri?.let {
            runCatching {
                resolver.delete(it, null, null)
            }
        }

        Log.e("SOCIAL", "Gallery export failed", e)
        null
    }
}