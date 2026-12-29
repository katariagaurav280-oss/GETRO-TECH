package com.example.ui.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AiChatBubble
import com.example.data.AiMode
import com.example.data.TeamRole
import com.example.ui.components.TechHeaderBar
import com.example.ui.theme.GetroBorder
import com.example.ui.theme.GetroCobalt
import com.example.ui.theme.GetroCrimson
import com.example.ui.theme.GetroCrimsonDim
import com.example.ui.theme.GetroCyan
import com.example.ui.theme.GetroCyanDim
import com.example.ui.theme.GetroEmerald
import com.example.ui.theme.GetroPureBlack
import com.example.ui.theme.GetroSurface
import com.example.ui.theme.GetroSurfaceElevated
import com.example.ui.theme.GetroTextMuted
import com.example.ui.theme.GetroTextSecondary

@Composable
fun GetroAiScreen(
    mode: AiMode,
    messages: List<AiChatBubble>,
    isLoading: Boolean,
    currentRole: TeamRole,
    onModeChange: (AiMode) -> Unit,
    onSendPrompt: (String) -> Unit,
    onClearMode: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val filteredMessages = remember(messages, mode) { messages.filter { it.mode == mode } }
    val listState = rememberLazyListState()

    LaunchedEffect(filteredMessages.size, filteredMessages.lastOrNull()?.text?.length) {
        if (filteredMessages.isNotEmpty()) {
            listState.animateScrollToItem(filteredMessages.lastIndex)
        }
    }

    val quickPrompts = remember(mode) {
        if (mode == AiMode.TECH_GUIDE) {
            listOf(
                "Compare vapor chamber vs copper heatpipes",
                "Best battery + SoC combo under $600 BOM",
                "4-layer vs HDI motherboard tradeoffs",
                "Explain LTPO 1-120Hz display wiring"
            )
        } else {
            listOf(
                "Give us 5 cool names for our phone",
                "Hype pitch line for school judges",
                "Fun team slogan for Getro Tech",
                "Quick quiz on phone hardware!"
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TechHeaderBar(
            title = "Getro AI",
            subtitle = if (mode == AiMode.TECH_GUIDE) "Engineering & Specs Assistant" else "Casual Team Chatbot",
            role = currentRole,
            trailing = {
                IconButton(
                    onClick = onClearMode,
                    modifier = Modifier.testTag("ai_clear_button")
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = "Reset AI thread", tint = GetroTextMuted)
                }
            }
        )

        // Mode Switcher: Tech Guide | Team Chat
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(GetroSurface)
                .border(1.dp, GetroBorder, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AiMode.entries.forEach { m ->
                val selected = m == mode
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) GetroCyan else GetroSurface)
                        .clickable { onModeChange(m) }
                        .padding(vertical = 11.dp)
                        .testTag("ai_mode_${m.name.lowercase()}"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (m == AiMode.TECH_GUIDE) Icons.Filled.Engineering else Icons.Filled.Forum,
                        contentDescription = null,
                        tint = if (selected) GetroPureBlack else GetroTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = m.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) GetroPureBlack else GetroTextSecondary
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Quick Prompt Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickPrompts.forEach { prompt ->
                SuggestionChip(
                    onClick = { onSendPrompt(prompt) },
                    label = { Text(prompt, style = MaterialTheme.typography.bodySmall, maxLines = 1) },
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        containerColor = GetroSurfaceElevated,
                        labelColor = GetroCyan
                    ),
                    border = SuggestionChipDefaults.suggestionChipBorder(
                        enabled = true,
                        borderColor = GetroBorder
                    )
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Messages List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filteredMessages, key = { it.id }) { bubble ->
                AiMessageRow(bubble = bubble)
            }
            item { Spacer(Modifier.height(8.dp)) }
        }

        // Input Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GetroSurface)
                .border(1.dp, GetroBorder)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        if (mode == AiMode.TECH_GUIDE) "Ask about PCB, thermals, BOM…" else "Chat with Getro AI…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = GetroTextMuted
                    )
                },
                maxLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GetroCyan,
                    unfocusedBorderColor = GetroBorder,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_prompt_input")
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (isLoading || inputText.isBlank()) GetroSurfaceElevated else GetroCyan)
                    .clickable(enabled = !isLoading && inputText.isNotBlank()) {
                        val toSend = inputText
                        inputText = ""
                        onSendPrompt(toSend)
                    }
                    .testTag("ai_send_button"),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = GetroCyan,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send to Getro AI",
                        tint = if (inputText.isBlank()) GetroTextMuted else GetroPureBlack,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AiMessageRow(bubble: AiChatBubble) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (bubble.fromUser) Arrangement.End else Arrangement.Start
    ) {
        if (!bubble.fromUser) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (bubble.mode == AiMode.TECH_GUIDE) GetroCyanDim else GetroCobalt.copy(alpha = 0.6f))
                    .border(1.dp, GetroCyan.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = if (bubble.mode == AiMode.TECH_GUIDE) GetroCyan else GetroEmerald,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
        }

        val bg = when {
            bubble.errorText != null -> GetroCrimsonDim
            bubble.fromUser -> GetroCobalt
            else -> GetroSurfaceElevated
        }
        val border = when {
            bubble.errorText != null -> GetroCrimson.copy(alpha = 0.6f)
            bubble.fromUser -> GetroCyan.copy(alpha = 0.5f)
            else -> GetroBorder
        }
        Column(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = if (bubble.fromUser) 14.dp else 4.dp,
                        topEnd = if (bubble.fromUser) 4.dp else 14.dp,
                        bottomStart = 14.dp,
                        bottomEnd = 14.dp
                    )
                )
                .background(bg)
                .border(
                    1.dp,
                    border,
                    RoundedCornerShape(
                        topStart = if (bubble.fromUser) 14.dp else 4.dp,
                        topEnd = if (bubble.fromUser) 4.dp else 14.dp,
                        bottomStart = 14.dp,
                        bottomEnd = 14.dp
                    )
                )
                .padding(12.dp)
        ) {
            if (bubble.errorText != null) {
                Text(
                    text = bubble.errorText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = GetroCrimson
                )
            } else if (bubble.text.isEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(14.dp), color = GetroCyan, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Thinking…", style = MaterialTheme.typography.bodySmall, color = GetroTextMuted)
                }
            } else {
                Text(
                    text = bubble.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
