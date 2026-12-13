package com.example.screens

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.style.TextOverflow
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

    var savedTab by remember(vm.selectedNgo.id) { mutableStateOf(false) }
    var postFilter by remember(vm.selectedNgo.id, vm.loggedInEmail) { mutableStateOf("All") }

    var showCreateDialog by remember {
        mutableStateOf(false)
    }

    var previewPoster by remember {
        mutableStateOf<Bitmap?>(null)
    }

    var previewPlatform by remember {
        mutableStateOf("")
    }

    var previewCaption by remember {
        mutableStateOf("")
    }

    var previewNgoId by remember {
        mutableStateOf("")
    }

    var previewNgoName by remember {
        mutableStateOf("")
    }


    // Retrieve saved posts for the selected NGO
    val campaignPosts = vm.socialDrafts
        .filter { it.ngoId == vm.selectedNgo.id }
        .sortedByDescending { it.createdAt }
    val visiblePosts = when (postFilter) {
        "Drafts" -> campaignPosts.filter { !it.isPosted }
        "Posted" -> campaignPosts.filter { it.isPosted }
        else -> campaignPosts
    }


    // ==========================================
    // DEFAULT POST MESSAGE
    // ==========================================
    val defaultPostText =
        "Support ${vm.selectedNgo.name} in our TARUMT partnership! " +
                "We are raising funds to support our NGO partnership under SDG 17: " +
                "Partnerships for the Goals. Donate today with Kindly!"

    if (showCreateDialog) {

        AlertDialog(
            onDismissRequest = {
                showCreateDialog = false
                previewPoster = null
            },

            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp),

            title = {
                Column {
                    Text(
                        text = "Preview post",
                        fontFamily = GoogleSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = KindlyInk
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = "Review your poster before saving.",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }
            },

            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState())
                ) {

                    val platformLogo = when (previewPlatform) {
                        "INSTAGRAM" -> R.drawable.instagram_logo
                        "FACEBOOK" -> R.drawable.facebook_logo
                        "REDNOTE (小紅書)" -> R.drawable.rednote_logo
                        "TIKTOK" -> R.drawable.tiktok_logo
                        else -> R.drawable.instagram_logo
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(platformLogo),
                            contentDescription = previewPlatform,
                            modifier = Modifier.size(28.dp)
                        )

                        Spacer(Modifier.width(10.dp))

                        Text(
                            text = previewPlatform,
                            fontFamily = GoogleSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = KindlyInk
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = KindlyBackground
                        ),
                        border = BorderStroke(1.dp, KindlyMist)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            previewPoster?.let { bitmap ->
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = "Poster preview",
                                    modifier = Modifier
                                        .height(240.dp)
                                        .aspectRatio(1080f / 1350f)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Text(
                        text = "Caption",
                        fontFamily = GoogleSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = KindlyInk
                    )

                    Spacer(Modifier.height(8.dp))

                    OutlinedTextField(
                        value = previewCaption,
                        onValueChange = {
                            previewCaption = it
                        },
                        placeholder = {
                            Text("Enter your caption")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontFamily = GoogleSans,
                            fontSize = 14.sp
                        ),
                        minLines = 3,
                        maxLines = 4,
                        isError = previewCaption.isBlank(),

                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = KindlyInk,
                            unfocusedTextColor = KindlyInk,
                            cursorColor = KindlyCoral,
                            focusedBorderColor = KindlyCoral,
                            unfocusedBorderColor = KindlyMist,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            errorTextColor = KindlyInk
                        ),

                        supportingText = {
                            if (previewCaption.isBlank()) {
                                Text(
                                    text = "Caption cannot be empty.",
                                    color = Color(0xFFBA1A1A)
                                )
                            }
                        }
                    )
                }
            },

            confirmButton = {
                Button(
                    enabled = previewCaption.isNotBlank() &&
                            previewPoster != null,

                    shape = RoundedCornerShape(10.dp),

                    colors = ButtonDefaults.buttonColors(
                        containerColor = KindlyCoral,
                        contentColor = Color.White,
                        disabledContainerColor = Color(0xFFE5E7EB),
                        disabledContentColor = Color.Gray
                    ),

                    onClick = {

                        val posterPath = previewPoster?.let {
                            vm.saveSocialPoster(it)
                        }

                        if (posterPath != null) {

                            vm.createSocialDraft(
                                platform = previewPlatform,
                                text = previewCaption.trim(),
                                ngoId = previewNgoId,
                                ngoName = previewNgoName,
                                posterPath = posterPath
                            )

                            postFilter = "All"
                            savedTab = true
                            showCreateDialog = false
                            previewPoster = null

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
                    Text(
                        text = "Save draft",
                        fontFamily = GoogleSans,
                        fontWeight = FontWeight.Medium
                    )
                }
            },

            dismissButton = {
                OutlinedButton(
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, KindlyMist),

                    onClick = {
                        showCreateDialog = false
                        previewPoster = null
                    }
                ) {
                    Text(
                        text = "Cancel",
                        fontFamily = GoogleSans,
                        color = KindlyInk
                    )
                }
            }
        )
    }


    val platforms = listOf("INSTAGRAM", "FACEBOOK", "REDNOTE (小紅書)", "TIKTOK")

    Column(
        modifier = modifier.fillMaxSize().background(KindlyBackground)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.navigateBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = KindlyInk)
            }
            Text(
                "SOCIAL MEDIA", modifier = Modifier.weight(1f),
                fontFamily = GoogleSans, fontWeight = FontWeight.Bold,
                fontSize = 20.sp, color = KindlyInk, textAlign = TextAlign.Center
            )
            Spacer(Modifier.width(48.dp))
        }
        HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = KindlyInk)
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
            Text(vm.selectedNgo.name, fontFamily = GoogleSans, fontWeight = FontWeight.Bold,
                fontSize = 16.sp, color = KindlyInk)
            Text("Manage your fundraising content", fontSize = 12.sp, color = Color(0xFF596763))
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().background(Color(0xFFE5EDEB), RoundedCornerShape(12.dp)).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("Create Post", "Saved Posts (${campaignPosts.size})").forEachIndexed { index, label ->
                    val selected = savedTab == (index == 1)
                    Box(
                        Modifier.weight(1f).background(if (selected) KindlyInk else Color.Transparent,
                            RoundedCornerShape(9.dp)).clickable { savedTab = index == 1 }.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = if (selected) Color.White else KindlyInk,
                            fontFamily = GoogleSans, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    }
                }
            }
        }
        if (!savedTab) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 4.dp)
            ) {
                Text("Choose a platform", fontFamily = GoogleSans, fontWeight = FontWeight.Bold,
                    fontSize = 17.sp, color = KindlyInk)
                Text("Create a poster and customize your caption.", fontSize = 13.sp, color = Color(0xFF596763))
                Spacer(Modifier.height(14.dp))
                platforms.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { platform ->
                            val installed = getInstalledPlatformPackage(context, platform) != null
                            Card(
                                modifier = Modifier.weight(1f).clickable {
                                    if (qrBitmap == null) {
                                        Toast.makeText(context, "QR code not available.", Toast.LENGTH_SHORT).show()
                                        return@clickable
                                    }
                                    previewPoster = generateFundraisingPoster(context, vm.selectedNgo.name,
                                        qrBitmap, vm.qrRaisedAmount, vm.qrGoalAmount)
                                    previewPlatform = platform
                                    previewCaption = defaultPostText
                                    previewNgoId = vm.selectedNgo.id
                                    previewNgoName = vm.selectedNgo.name
                                    showCreateDialog = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, KindlyMist)
                            ) {
                                Column(Modifier.fillMaxWidth().padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally) {
                                    Image(painterResource(platformLogo(platform)), platform, Modifier.size(44.dp))
                                    Spacer(Modifier.height(10.dp))
                                    Text(platformDisplayName(platform), fontFamily = GoogleSans, fontWeight = FontWeight.Bold,
                                        color = KindlyInk, fontSize = 15.sp)
                                    Text(if (installed) "Installed" else "Not installed", fontSize = 12.sp,
                                        color = if (installed) Color(0xFF16803C) else Color(0xFF596763))
                                    Spacer(Modifier.height(8.dp))
                                    Text("Create post", color = KindlyCoral, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                Box(Modifier.fillMaxWidth().background(Color(0xFFE5EDEB), RoundedCornerShape(12.dp)).padding(14.dp)) {
                    Text("Your fundraising poster and donation QR code are generated automatically. Review the poster before saving.",
                        color = KindlyInk, fontSize = 12.sp)
                }
                Spacer(Modifier.height(12.dp))
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Your saved posts", fontFamily = GoogleSans, fontWeight = FontWeight.Bold,
                            fontSize = 16.sp, color = KindlyInk, modifier = Modifier.weight(1f))
                        Text("Newest first", fontSize = 11.sp, color = Color(0xFF596763))
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "All" to campaignPosts.size,
                            "Drafts" to campaignPosts.count { !it.isPosted },
                            "Posted" to campaignPosts.count { it.isPosted }
                        ).forEach { (filter, count) ->
                            val selected = postFilter == filter
                            OutlinedButton(
                                onClick = { postFilter = filter },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                border = BorderStroke(1.dp, if (selected) KindlyInk else KindlyMist),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (selected) KindlyInk else Color.White,
                                    contentColor = if (selected) Color.White else KindlyInk
                                )
                            ) {
                                Text("$filter ($count)", fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }
                }
                if (visiblePosts.isEmpty()) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, KindlyMist), shape = RoundedCornerShape(14.dp)) {
                            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (campaignPosts.isEmpty()) "No saved posts yet" else "No ${postFilter.lowercase()} posts", fontWeight = FontWeight.Bold, color = KindlyInk)
                                Text(if (campaignPosts.isEmpty()) "Create your first fundraising post." else "Try another filter.", fontSize = 13.sp, color = Color(0xFF596763))
                                TextButton(onClick = {
                                    if (campaignPosts.isEmpty()) savedTab = false else postFilter = "All"
                                }) { Text(if (campaignPosts.isEmpty()) "Create post" else "Show all posts", color = KindlyCoral) }
                            }
                        }
                    }
                }
                items(visiblePosts, key = { it.id }) { draft ->
                    SocialDraftCard(vm, draft, platforms)
                }
            }
        }
    }
}

private fun platformLogo(platform: String): Int = when (platform) {
    "FACEBOOK" -> R.drawable.facebook_logo
    "REDNOTE (小紅書)" -> R.drawable.rednote_logo
    "TIKTOK" -> R.drawable.tiktok_logo
    else -> R.drawable.instagram_logo
}

private fun platformDisplayName(platform: String): String = when (platform) {
    "INSTAGRAM" -> "Instagram"
    "FACEBOOK" -> "Facebook"
    "REDNOTE (小紅書)" -> "REDnote"
    "TIKTOK" -> "TikTok"
    else -> platform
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
// Check whether the selected social media application is installed
private fun getInstalledPlatformPackage(
    context: Context,
    platform: String
): String? {

    val packages = when (platform) {
        "INSTAGRAM" -> listOf("com.instagram.android")
        "FACEBOOK" -> listOf("com.facebook.katana")
        "REDNOTE (小紅書)" -> listOf("com.xingin.xhs")
        "TIKTOK" -> listOf(
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill"
        )
        else -> emptyList()
    }

    return packages.firstOrNull { packageName ->
        try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (e: android.content.pm.PackageManager.NameNotFoundException) {
            false
        }
    }
}

// Redirect users when the selected application is unavailable
private fun openPlatformStore(
    context: Context,
    platform: String
) {
    val packageName = when (platform) {
        "INSTAGRAM" -> "com.instagram.android"
        "FACEBOOK" -> "com.facebook.katana"
        "REDNOTE (小紅書)" -> "com.xingin.xhs"
        "TIKTOK" -> "com.zhiliaoapp.musically"
        else -> return
    }

    Toast.makeText(
        context,
        "$platform is not installed.",
        Toast.LENGTH_SHORT
    ).show()

    try {
        context.startActivity(
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("market://details?id=$packageName")
            )
        )
    } catch (e: Exception) {
        try {
            context.startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(
                        "https://play.google.com/store/apps/details?id=$packageName"
                    )
                )
            )
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Unable to open application store.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}


private fun shareFundraisingPoster(
    context: Context,
    platform: String,
    imageUri: Uri,
    postText: String
) {
    val installedPackage =
        getInstalledPlatformPackage(context, platform)

    if (installedPackage == null) {
        openPlatformStore(context, platform)
        return
    }

    try {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {

            type = if (platform == "TIKTOK") {
                "image/*"
            } else {
                "image/png"
            }

            putExtra(Intent.EXTRA_STREAM, imageUri)

            if (platform != "REDNOTE (小紅書)") {
                putExtra(Intent.EXTRA_TEXT, postText)
            }

            clipData = android.content.ClipData.newUri(
                context.contentResolver,
                "Kindly Fundraising Poster",
                imageUri
            )

            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )

            setPackage(installedPackage)
        }

        context.startActivity(shareIntent)

    } catch (e: Exception) {
        Log.e("SOCIAL", "Unable to share poster", e)

        Toast.makeText(
            context,
            "$platform is installed but cannot receive the poster.",
            Toast.LENGTH_LONG
        ).show()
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

    var showPosterDialog by remember { mutableStateOf(false) }
    val formattedDate = remember(draft.createdAt) {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date(draft.createdAt))
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, KindlyMist)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(platformLogo(draft.platform)), draft.platform, Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                Text(platformDisplayName(draft.platform), fontFamily = GoogleSans, fontWeight = FontWeight.Bold,
                    fontSize = 15.sp, color = KindlyInk, modifier = Modifier.weight(1f))
                Text(if (draft.isPosted) "POSTED" else "DRAFT", fontWeight = FontWeight.Bold,
                    fontSize = 11.sp, color = if (draft.isPosted) Color(0xFF16803C) else KindlyCoral)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                if (poster != null) {
                    Image(poster.asImageBitmap(), "View full fundraising poster",
                        Modifier.width(76.dp).aspectRatio(1080f / 1350f)
                            .border(1.dp, KindlyMist, RoundedCornerShape(6.dp)).clickable { showPosterDialog = true })
                } else {
                    Box(Modifier.width(76.dp).height(95.dp).background(KindlyBackground, RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center) {
                        Text("Poster unavailable", fontSize = 10.sp, color = Color.DarkGray, textAlign = TextAlign.Center)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(draft.ngoName, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = KindlyInk)
                    Text(formattedDate, fontSize = 11.sp, color = Color(0xFF596763))
                    Spacer(Modifier.height(5.dp))
                    Text(draft.text, fontSize = 12.sp, color = KindlyInk, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (poster != null) {
                        TextButton(onClick = { showPosterDialog = true }, contentPadding = PaddingValues(0.dp)) {
                            Text("View full poster", fontSize = 12.sp, color = KindlyCoral)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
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
                        if (
                            getInstalledPlatformPackage(
                                context,
                                draft.platform
                            ) == null
                        ) {
                            openPlatformStore(context, draft.platform)
                            return@TextButton
                        }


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
                    Text("Mark as posted", color = Color.White)
                }
            }
        }
    }

    if (showPosterDialog && poster != null) {
        AlertDialog(
            onDismissRequest = { showPosterDialog = false },
            containerColor = Color.White,
            title = { Text("Fundraising post", color = KindlyInk, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                    Image(poster.asImageBitmap(), "Full fundraising poster", Modifier.fillMaxWidth().aspectRatio(1080f / 1350f))
                    Spacer(Modifier.height(12.dp))
                    Text(draft.text, color = KindlyInk, fontSize = 14.sp)
                }
            },
            confirmButton = { TextButton(onClick = { showPosterDialog = false }) { Text("Close", color = KindlyCoral) } }
        )
    }

    // Edit draft dialog
    if (showEditDialog) {
        AlertDialog(
            containerColor = Color.White,
            titleContentColor = KindlyInk,
            textContentColor = KindlyInk,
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
                        label = { Text("Caption", color = KindlyInk) },
                        isError = editedText.isBlank(),
                        supportingText = {
                            if (editedText.isBlank()) {
                                Text(
                                    text = "Caption cannot be left blank.",
                                    color = Color(0xFFBA1A1A)
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = KindlyInk, unfocusedTextColor = KindlyInk,
                            focusedBorderColor = KindlyCoral, unfocusedBorderColor = KindlyMist,
                            cursorColor = KindlyCoral
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 5
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (editedText.isBlank()) {
                            return@TextButton
                        }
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
                    Text("Save", color = KindlyCoral)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showEditDialog = false
                    }
                ) {
                    Text("Cancel", color = KindlyInk)
                }
            }
        )
    }

    // Delete confirmation dialog
    if (showDeleteDialog) {
        AlertDialog(
            containerColor = Color.White,
            titleContentColor = KindlyInk,
            textContentColor = KindlyInk,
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
                    Text("Cancel", color = KindlyInk)
                }
            }
        )
    }

    // Publication confirmation dialog
    if (showPostedDialog) {
        AlertDialog(
            containerColor = Color.White,
            titleContentColor = KindlyInk,
            textContentColor = KindlyInk,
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
                    Text("Confirm", color = KindlyCoral)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPostedDialog = false
                    }
                ) {
                    Text("Cancel", color = KindlyInk)
                }
            }
        )
    }
}

private fun savePosterToGallery(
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
