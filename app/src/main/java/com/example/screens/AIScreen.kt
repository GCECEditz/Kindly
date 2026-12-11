package com.example.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainViewModel
import com.example.R
import com.example.data.Statuses
import com.example.model.ChatMessage
import com.example.ui.theme.KindlyBackground
import com.example.ui.theme.KindlyCoral
import com.example.ui.theme.KindlyInk
import com.example.ui.theme.KindlyMist
import com.example.ui.theme.KindlySage
import com.example.ui.theme.KindlyTeal
import kotlinx.coroutines.launch

@Composable
fun AskAiScreen(
    vm: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val chatText by vm.aiChatText.collectAsStateWithLifecycle()
    val aiChatMessages by vm.aiChatMessages.collectAsStateWithLifecycle()
    val isAiLoading by vm.isAiLoading.collectAsStateWithLifecycle()
    val aiSnackbarEvent by vm.aiSnackbar.collectAsStateWithLifecycle()

    LaunchedEffect(vm.currentAiContextType) {
        vm.loadAiContext(vm.currentAiContextType)
    }

    LaunchedEffect(aiSnackbarEvent) {
        val message = aiSnackbarEvent ?: return@LaunchedEffect
        scope.launch { snackbarHostState.showSnackbar(message) }
        vm.consumeAiSnackbar()
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KindlyBackground)
        ) {
            // Header (Distinct, no back, no status bar)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { vm.navigateBack() }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.content_desc_back),
                        tint = KindlyInk
                    )
                }
                Text(
                    text = stringResource(R.string.ai_screen_title),
                    fontFamily = GoogleSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = KindlyInk
                )
            }

            HorizontalDivider(color = KindlyMist, thickness = 1.dp)

            Text(
                text = "Suggestions only — nothing is saved or approved unless you act on it.",
                fontFamily = GoogleSans,
                fontSize = 12.sp,
                color = KindlySage,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )

            val contextLabel = when (vm.currentAiContextType) {
                Statuses.Ai.CONTEXT_GENERAL -> "GENERAL CHAT"
                Statuses.Ai.CONTEXT_PROPOSAL -> "PROPOSAL HELP"
                Statuses.Ai.CONTEXT_BUDGET -> "BUDGET HELP"
                else -> vm.currentAiContextType
            }

            Box(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(KindlyCoral.copy(alpha = 0.15f))
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Text(
                    text = contextLabel,
                    fontFamily = GoogleSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = KindlyInk
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = vm.currentAiContextType == Statuses.Ai.CONTEXT_GENERAL,
                    onClick = { vm.loadAiContext(Statuses.Ai.CONTEXT_GENERAL) },
                    label = { Text("GENERAL CHAT", fontFamily = GoogleSans, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = KindlyTeal,
                        selectedLabelColor = Color.White,
                        labelColor = KindlyInk,
                        containerColor = Color.White
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = vm.currentAiContextType == Statuses.Ai.CONTEXT_GENERAL,
                        borderColor = KindlyMist,
                        selectedBorderColor = KindlyTeal
                    )
                )

                FilterChip(
                    selected = vm.currentAiContextType == Statuses.Ai.CONTEXT_PROPOSAL,
                    onClick = { vm.loadAiContext(Statuses.Ai.CONTEXT_PROPOSAL) },
                    label = { Text("PROPOSAL HELP", fontFamily = GoogleSans, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = KindlyTeal,
                        selectedLabelColor = Color.White,
                        labelColor = KindlyInk,
                        containerColor = Color.White
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = vm.currentAiContextType == Statuses.Ai.CONTEXT_PROPOSAL,
                        borderColor = KindlyMist,
                        selectedBorderColor = KindlyTeal
                    )
                )

                FilterChip(
                    selected = vm.currentAiContextType == Statuses.Ai.CONTEXT_BUDGET,
                    onClick = { vm.loadAiContext(Statuses.Ai.CONTEXT_BUDGET) },
                    label = { Text("BUDGET HELP", fontFamily = GoogleSans, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = KindlyTeal,
                        selectedLabelColor = Color.White,
                        labelColor = KindlyInk,
                        containerColor = Color.White
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = vm.currentAiContextType == Statuses.Ai.CONTEXT_BUDGET,
                        borderColor = KindlyMist,
                        selectedBorderColor = KindlyTeal
                    )
                )
            }

            // Chat Message Feed
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!isAiLoading && aiChatMessages.isEmpty()) {
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 48.dp)
                        ) {
                            Text(
                                text = "No messages yet — ask Kindly AI anything about proposals, donations or budgets.",
                                textAlign = TextAlign.Center,
                                fontFamily = GoogleSans,
                                fontSize = 13.sp,
                                color = KindlySage
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = { vm.onChatTextChange("Draft a proposal outline") },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, KindlyMist),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White)
                            ) {
                                Text("Draft a proposal outline", fontFamily = GoogleSans, fontSize = 12.sp, color = KindlyInk)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { vm.onChatTextChange("How do donations reach the NGO?") },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, KindlyMist),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White)
                            ) {
                                Text("How do donations reach the NGO?", fontFamily = GoogleSans, fontSize = 12.sp, color = KindlyInk)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { vm.onChatTextChange("Review my budget plan") },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, KindlyMist),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White)
                            ) {
                                Text("Review my budget plan", fontFamily = GoogleSans, fontSize = 12.sp, color = KindlyInk)
                            }
                        }
                    }
                }

                items(aiChatMessages) { msg ->
                    ChatBubble(
                        msg = msg,
                        reaction = vm.aiReactions[msg.id],
                        onReact = { vm.setAiReaction(msg.id, it) }
                    )
                }
                if (isAiLoading) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(color = KindlyInk, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(stringResource(R.string.ai_screen_gemini_answering), fontSize = 13.sp, color = KindlyMist)
                        }
                    }
                }
            }

            val hasAiMessage = aiChatMessages.any { !it.isUser }
            if (vm.currentAiContextType == Statuses.Ai.CONTEXT_PROPOSAL && hasAiMessage) {
                Surface(
                    color = KindlyTeal.copy(alpha = 0.1f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Advisory suggestion available",
                            fontFamily = GoogleSans,
                            fontSize = 11.sp,
                            color = KindlyInk
                        )
                        TextButton(
                            onClick = { vm.applyAiSuggestion() },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                text = "APPLY TO PROPOSAL (nothing changes until you accept and save)",
                                fontFamily = GoogleSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = KindlyTeal
                            )
                        }
                    }
                }
            }

            // Bottom Input Bar
            Surface(
                tonalElevation = 4.dp,
                color = Color.White,
                border = BorderStroke(1.dp, KindlyMist)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = chatText,
                        onValueChange = vm::onChatTextChange,
                        placeholder = { Text(stringResource(R.string.ai_screen_prompt_examples), color = KindlyMist) },
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = KindlyInk,
                            unfocusedBorderColor = KindlyMist
                        ),
                        modifier = Modifier
                            .weight(1f)
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    val isBlank = chatText.isBlank()
                    val sendButtonColor = if (isBlank || isAiLoading) KindlyMist else KindlyInk

                    // Send button
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(sendButtonColor)
                            .clickable(enabled = !isAiLoading) {
                                if (isBlank) {
                                    Toast.makeText(context, "Type a message first", Toast.LENGTH_SHORT).show()
                                } else {
                                    vm.sendChatMessage()
                                }
                            }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(R.string.content_desc_send),
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 96.dp)
        )
    }
}

@Composable
fun ChatBubble(
    msg: ChatMessage,
    reaction: String? = null,
    onReact: (String) -> Unit = {}
) {
    val isUser = msg.isUser
    val alignment = if (isUser) Alignment.End else Alignment.Start
    val bubbleColor = if (isUser) KindlyInk else Color.White
    val textColor = if (isUser) Color.White else KindlyInk
    val border = if (isUser) null else BorderStroke(1.dp, KindlyMist)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
        ) {
            if (!isUser) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(KindlyCoral)
                ) {
                    Text(text = msg.initials, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.width(6.dp))
            }

            Text(
                text = msg.senderName,
                fontSize = 11.sp,
                fontFamily = GoogleSans,
                color = KindlySage
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = bubbleColor),
            border = border,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = msg.text,
                    fontFamily = GoogleSans,
                    fontSize = 14.sp,
                    color = textColor
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = msg.timestamp,
                    fontFamily = GoogleSans,
                    fontSize = 9.sp,
                    color = if (isUser) Color.White.copy(alpha = 0.7f) else KindlySage,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }

        if (!isUser) {
            Spacer(modifier = Modifier.height(4.dp))
            if (reaction == null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { onReact("HELPFUL") },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(
                            text = "HELPFUL",
                            fontFamily = GoogleSans,
                            fontSize = 10.sp,
                            color = KindlyTeal,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    TextButton(
                        onClick = { onReact("NOT HELPFUL") },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(
                            text = "NOT HELPFUL",
                            fontFamily = GoogleSans,
                            fontSize = 10.sp,
                            color = KindlyCoral,
                            fontWeight = FontWeight.Bold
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
        }
    }
}
