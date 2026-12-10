package com.example.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.example.GeminiService
import com.example.MainViewModel
import com.example.data.KindlyUtils
import com.example.data.ProposalRepository
import com.example.data.Statuses
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun ProposalEditorScreen(
    vm: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val editingId = vm.editingProposalId
    val initialNgoId = vm.selectedNgoId

    var isLoading by remember { mutableStateOf(true) }
    var ngoId by remember { mutableStateOf(initialNgoId ?: vm.ngos.first().id) }
    var ngoName by remember { mutableStateOf("") }
    var ngoTemplateUrl by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var documentUrl by remember { mutableStateOf("") }
    var dropdownExpanded by remember { mutableStateOf(false) }

    var aiAssistText by remember { mutableStateOf<String?>(null) }
    var isAiAssistLoading by remember { mutableStateOf(false) }
    var isEditingSuggestion by remember { mutableStateOf(false) }
    var editableSuggestionText by remember { mutableStateOf("") }
    var aiSuggestionReaction by remember { mutableStateOf<String?>(null) }

    fun runAiAssist(prompt: String) {
        if (isAiAssistLoading) return
        isAiAssistLoading = true
        aiAssistText = null
        isEditingSuggestion = false
        aiSuggestionReaction = null
        scope.launch {
            try {
                val response = GeminiService.getResponse(emptyList(), prompt)
                aiAssistText = response
                editableSuggestionText = response
                if (response.startsWith("AI is unavailable right now")) {
                    Toast.makeText(context, "AI is offline — showing a saved suggestion instead", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                aiAssistText = "AI is unavailable right now — showing a general suggestion instead."
                editableSuggestionText = aiAssistText ?: ""
            } finally {
                isAiAssistLoading = false
            }
        }
    }

    val isEditMode = editingId != null

    LaunchedEffect(editingId, initialNgoId) {
        isLoading = true
        if (editingId != null) {
            val proposalWithNgo = ProposalRepository.getProposalById(editingId)
            if (proposalWithNgo != null) {
                ngoId = proposalWithNgo.proposal.ngoId
                ngoName = proposalWithNgo.ngoName
                ngoTemplateUrl = proposalWithNgo.ngoTemplateUrl
                title = proposalWithNgo.proposal.title
                body = proposalWithNgo.proposal.body
                documentUrl = proposalWithNgo.proposal.documentUrl ?: ""
            }
        } else {
            val targetNgoId = initialNgoId ?: vm.ngos.first().id
            ngoId = targetNgoId
            val ngoWithBlank = ProposalRepository.getNgoById(targetNgoId)
            if (ngoWithBlank != null) {
                ngoName = ngoWithBlank.ngoName
                ngoTemplateUrl = ngoWithBlank.ngoTemplateUrl
                title = "$ngoName — Partnership Proposal"
                body = "Kindly will run a donation campaign for $ngoName. Donors pay in RM and the NGO receives 95% of every confirmed donation."
                documentUrl = ngoWithBlank.ngoTemplateUrl
            } else {
                val foundNgo = vm.ngos.find { it.id == targetNgoId } ?: vm.ngos.first()
                ngoName = foundNgo.name
                ngoTemplateUrl = foundNgo.docTemplateUrl
                title = "$ngoName — Partnership Proposal"
                body = "Kindly will run a donation campaign for $ngoName. Donors pay in RM and the NGO receives 95% of every confirmed donation."
                documentUrl = foundNgo.docTemplateUrl
            }
        }
        isLoading = false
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
            IconButton(onClick = { vm.navigateBack() }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = KindlyInk
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (isEditMode) "EDIT PROPOSAL" else "NEW PROPOSAL",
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
                    .height(300.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = KindlyTeal)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                // NGO Section
                Text(
                    text = "NGO",
                    fontFamily = GoogleSans,
                    fontSize = 12.sp,
                    color = KindlySage
                )
                Spacer(modifier = Modifier.height(4.dp))

                if (isEditMode) {
                    Text(
                        text = ngoName,
                        fontFamily = GoogleSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = KindlyInk
                    )
                } else {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { dropdownExpanded = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, KindlyInk),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White)
                        ) {
                            Text(
                                text = ngoName.ifBlank { "Select NGO" },
                                fontFamily = GoogleSans,
                                color = KindlyInk,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Start
                            )
                            Text(text = "▼", color = KindlyInk, fontSize = 12.sp)
                        }

                        DropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false },
                            modifier = Modifier.background(Color.White)
                        ) {
                            vm.ngos.forEach { item ->
                                DropdownMenuItem(
                                    text = { Text(item.name, fontFamily = GoogleSans, color = KindlyInk) },
                                    onClick = {
                                        dropdownExpanded = false
                                        ngoId = item.id
                                        ngoName = item.name
                                        ngoTemplateUrl = item.docTemplateUrl
                                        title = "$ngoName — Partnership Proposal"
                                        body = "Kindly will run a donation campaign for $ngoName. Donors pay in RM and the NGO receives 95% of every confirmed donation."
                                        documentUrl = item.docTemplateUrl
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Document Template Button
                if (ngoTemplateUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, ngoTemplateUrl.toUri())
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                Toast.makeText(context, "No browser available", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, KindlyTeal)
                    ) {
                        Text(
                            text = "OPEN DOCUMENT TEMPLATE",
                            fontFamily = GoogleSans,
                            fontWeight = FontWeight.Bold,
                            color = KindlyTeal,
                            fontSize = 14.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Edit the proposal in Google Docs, then paste the link back here.",
                        fontFamily = GoogleSans,
                        fontSize = 11.sp,
                        color = KindlySage
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }

                // AI Assist Action Buttons
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            vm.askAiAboutProposal(ngoName, title, body, ngoTemplateUrl)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, KindlyInk)
                    ) {
                        Text("OPEN AI ASSISTANT", fontFamily = GoogleSans, fontWeight = FontWeight.Bold, color = KindlyInk, fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            runAiAssist("Draft a comprehensive fundraising proposal for NGO $ngoName. Current Title: $title. Notes/Body: $body. Template link: $ngoTemplateUrl")
                        },
                        enabled = !isAiAssistLoading,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, KindlyTeal)
                    ) {
                        Text("ASK AI FOR A DRAFT", fontFamily = GoogleSans, fontWeight = FontWeight.Bold, color = KindlyTeal, fontSize = 13.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            runAiAssist("Review my draft proposal for $ngoName. Current Title: $title. Current Body: $body. Provide concrete, actionable improvement suggestions.")
                        },
                        enabled = !isAiAssistLoading,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, KindlyTeal)
                    ) {
                        Text("REVIEW MY DRAFT", fontFamily = GoogleSans, fontWeight = FontWeight.Bold, color = KindlyTeal, fontSize = 13.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            // TODO: add criteria column to NGOS table in Supabase schema for dedicated criteria storage
                            val ngoDesc = vm.ngos.find { it.id == ngoId }?.description ?: ngoName
                            runAiAssist("Check approval criteria for $ngoName (Description: $ngoDesc). Current Title: $title. Current Body: $body. Provide a checklist of likely missing items for NGO approval.")
                        },
                        enabled = !isAiAssistLoading,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, KindlyTeal)
                    ) {
                        Text("CHECK APPROVAL CRITERIA", fontFamily = GoogleSans, fontWeight = FontWeight.Bold, color = KindlyTeal, fontSize = 13.sp)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // AI Assist Card
                if (isAiAssistLoading || aiAssistText != null) {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, KindlyTeal),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "AI ASSISTANT SUGGESTION",
                                fontFamily = GoogleSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = KindlyTeal
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            if (isAiAssistLoading) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    CircularProgressIndicator(color = KindlyTeal, modifier = Modifier.size(24.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("Generating suggestion...", fontFamily = GoogleSans, fontSize = 13.sp, color = KindlySage)
                                }
                            } else {
                                if (isEditingSuggestion) {
                                    OutlinedTextField(
                                        value = editableSuggestionText,
                                        onValueChange = { editableSuggestionText = it },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(150.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                } else {
                                    Text(
                                        text = aiAssistText ?: "",
                                        fontFamily = GoogleSans,
                                        fontSize = 13.sp,
                                        color = KindlyInk
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                if (aiSuggestionReaction == null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = { aiSuggestionReaction = "HELPFUL" },
                                            contentPadding = PaddingValues(0.dp)
                                        ) {
                                            Text(
                                                text = "HELPFUL",
                                                fontFamily = GoogleSans,
                                                fontSize = 11.sp,
                                                color = KindlyTeal
                                            )
                                        }
                                        TextButton(
                                            onClick = { aiSuggestionReaction = "NOT HELPFUL" },
                                            contentPadding = PaddingValues(0.dp)
                                        ) {
                                            Text(
                                                text = "NOT HELPFUL",
                                                fontFamily = GoogleSans,
                                                fontSize = 11.sp,
                                                color = KindlyCoral
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "Thanks for your feedback",
                                        fontFamily = GoogleSans,
                                        fontSize = 10.sp,
                                        color = KindlySage
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { isEditingSuggestion = !isEditingSuggestion },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, KindlyMist)
                                    ) {
                                        Text(if (isEditingSuggestion) "DONE EDITING" else "EDIT", fontFamily = GoogleSans, fontSize = 11.sp, color = KindlyInk)
                                    }

                                    Button(
                                        onClick = {
                                            body = editableSuggestionText
                                            aiAssistText = null
                                            isEditingSuggestion = false
                                            Toast.makeText(context, "Suggestion adopted into body notes", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = KindlyTeal),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("ADOPT", fontFamily = GoogleSans, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            aiAssistText = null
                                            isEditingSuggestion = false
                                            Toast.makeText(context, "Suggestion discarded", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, KindlyMist)
                                    ) {
                                        Text("DISCARD", fontFamily = GoogleSans, fontSize = 11.sp, color = KindlyCoral)
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "AI suggestions are advisory — adopt, edit, then save manually.",
                                    fontFamily = GoogleSans,
                                    fontSize = 10.sp,
                                    color = KindlySage
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                // Title Input
                Text(
                    text = "TITLE (max 200 chars)",
                    fontFamily = GoogleSans,
                    fontSize = 12.sp,
                    color = KindlySage
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 200) title = it },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = KindlyInk,
                        unfocusedBorderColor = KindlyMist,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Body Input
                Text(
                    text = "BODY / CONTENT",
                    fontFamily = GoogleSans,
                    fontSize = 12.sp,
                    color = KindlySage
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = KindlyInk,
                        unfocusedBorderColor = KindlyMist,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Document URL Input
                Text(
                    text = "DOCUMENT URL (Google Docs link)",
                    fontFamily = GoogleSans,
                    fontSize = 12.sp,
                    color = KindlySage
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = documentUrl,
                    onValueChange = { documentUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = KindlyInk,
                        unfocusedBorderColor = KindlyMist,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    )
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Save Button
                Button(
                    onClick = {
                        val trimmedTitle = title.trim()
                        val trimmedBody = body.trim()
                        val trimmedDocUrl = documentUrl.trim()

                        val isTitleValid = KindlyUtils.validateRequired(trimmedTitle) && trimmedTitle.length <= 200
                        val isBodyValid = KindlyUtils.validateRequired(trimmedBody)
                        val isUrlValid = KindlyUtils.validateUrl(trimmedDocUrl)
                        val isNgoValid = ngoId.isNotBlank()

                        if (!isNgoValid || !isTitleValid || !isBodyValid || !isUrlValid) {
                            val errors = mutableListOf<String>()
                            if (!isNgoValid) errors.add("NGO")
                            if (!isTitleValid) errors.add("Title (non-blank, max 200 chars)")
                            if (!isBodyValid) errors.add("Body (non-blank)")
                            if (!isUrlValid) errors.add("Document URL (must be blank or start with http:// or https://)")
                            Toast.makeText(context, "Please fix fields: ${errors.joinToString(", ")}", Toast.LENGTH_LONG).show()
                            return@Button
                        }

                        scope.launch {
                            val userId = KindlyUtils.currentUserUid()
                            if (isEditMode) {
                                val success = ProposalRepository.updateProposalContent(
                                    editingId,
                                    trimmedTitle,
                                    trimmedBody,
                                    trimmedDocUrl
                                )
                                if (success) {
                                    Toast.makeText(context, "Proposal saved as draft", Toast.LENGTH_SHORT).show()
                                    vm.addFeedNotification("PROPOSAL DRAFT SAVED: ${trimmedTitle}")
                                    vm.editingProposalId = null
                                    vm.selectedNgoId = null
                                    vm.navigateBack()
                                } else {
                                    Toast.makeText(context, "Failed to update proposal", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                val newId = ProposalRepository.insertProposal(
                                    userId,
                                    ngoId,
                                    trimmedTitle,
                                    trimmedBody,
                                    trimmedDocUrl
                                )
                                if (newId != null) {
                                    Toast.makeText(context, "Proposal saved as draft", Toast.LENGTH_SHORT).show()
                                    vm.addFeedNotification("PROPOSAL DRAFT SAVED: ${trimmedTitle}")
                                    vm.editingProposalId = null
                                    vm.selectedNgoId = null
                                    vm.navigateBack()
                                } else {
                                    Toast.makeText(context, "Failed to save proposal", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = KindlyTeal),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Text(
                        text = "SAVE PROPOSAL",
                        fontFamily = GoogleSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
