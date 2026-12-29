package com.example.ui.chat

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.ChatMessage
import com.example.data.MessageType
import com.example.data.PhonePhotoCheckResult
import com.example.data.TeamConfig
import com.example.data.TeamRole
import com.example.data.UiState
import com.example.data.VoiceParticipant
import com.example.ui.components.GetroCard
import com.example.ui.components.RoleBadge
import com.example.ui.components.TechEmptyState
import com.example.ui.components.TechHeaderBar
import com.example.ui.theme.GetroAmber
import com.example.ui.theme.GetroBorder
import com.example.ui.theme.GetroCobalt
import com.example.ui.theme.GetroCrimson
import com.example.ui.theme.GetroCrimsonDim
import com.example.ui.theme.GetroCyan
import com.example.ui.theme.GetroCyanDim
import com.example.ui.theme.GetroEmerald
import com.example.ui.theme.GetroEmeraldDim
import com.example.ui.theme.GetroPureBlack
import com.example.ui.theme.GetroSurface
import com.example.ui.theme.GetroSurfaceElevated
import com.example.ui.theme.GetroTextMuted
import com.example.ui.theme.GetroTextSecondary
import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun TeamChatScreen(
    messagesState: UiState<List<ChatMessage>>,
    voiceParticipantsState: UiState<List<VoiceParticipant>>,
    teamConfig: TeamConfig,
    currentRole: TeamRole,
    currentUserId: String,
    weeklyUploadsUsed: Int,
    weeklyUploadLimit: Int,
    photoCheckBusy: Boolean,
    blockedPhotoAlert: PhonePhotoCheckResult?,
    onDismissBlockedPhoto: () -> Unit,
    onSendText: (String) -> Unit,
    onSendTask: (String, String) -> Unit,
    onSendFile: (String, String, Long, String) -> Unit,
    onSendVoiceNote: (Long, String?, String) -> Unit,
    onVerifyAndSendPhoto: (Bitmap, String, String, String) -> Unit,
    onToggleTask: (String, Boolean) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onJoinVoice: (Boolean) -> Unit,
    onLeaveVoice: () -> Unit,
    onToggleVoiceChannel: (Boolean, String) -> Unit
) {
    val context = LocalContext.current
    val isLeader = currentRole == TeamRole.OWNER || currentRole == TeamRole.CO_LEADER
    val isMember = currentRole == TeamRole.MEMBER
    val uploadsRemaining = (weeklyUploadLimit - weeklyUploadsUsed).coerceAtLeast(0)
    val uploadLimitReached = isMember && uploadsRemaining == 0

    var draftText by remember { mutableStateOf("") }
    var showVoicePanel by remember { mutableStateOf(false) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var showLimitDialog by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableLongStateOf(0L) }
    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var zoomBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var micMuted by remember { mutableStateOf(false) }

    val voiceHelper = remember(context) { VoiceNoteHelper(context) }
    DisposableEffect(Unit) {
        onDispose { voiceHelper.release() }
    }

    LaunchedEffect(isRecording) {
        recordSeconds = 0L
        while (isRecording) {
            delay(1000L)
            recordSeconds += 1L
            if (recordSeconds >= 30L) {
                val note = voiceHelper.stopRecording()
                isRecording = false
                if (note != null) onSendVoiceNote(note.durationSec, note.base64Data, note.fileName)
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            isRecording = voiceHelper.startRecording()
        }
    }

    // Zero-permission Android Photo Picker (Members verified via Gemini AI!)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val loaded = decodeAndCompressPhoto(context, uri)
            if (loaded != null) {
                onVerifyAndSendPhoto(loaded.first, loaded.second, loaded.third, draftText)
                draftText = ""
            }
        }
    }

    // Zero-permission SAF Document Picker for Owner & Co-Leaders (PDFs, Docs, Videos)
    val filePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val meta = readDocumentMeta(context, uri)
            onSendFile(meta.first, meta.second, meta.third, draftText)
            draftText = ""
        }
    }

    val participants = (voiceParticipantsState as? UiState.Success)?.data.orEmpty()
    val inVoiceRoom = participants.any { it.userId == currentUserId }

    Column(modifier = Modifier.fillMaxSize()) {
        TechHeaderBar(
            title = "Team Chat",
            subtitle = if (isMember) {
                "Member uploads: $uploadsRemaining/$weeklyUploadLimit left this week"
            } else {
                "Owner Unlimited Media, Files & Voice Access"
            },
            role = currentRole,
            trailing = {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (inVoiceRoom || teamConfig.voiceChannelActive) GetroEmeraldDim else GetroSurfaceElevated)
                        .border(
                            1.dp,
                            if (inVoiceRoom || teamConfig.voiceChannelActive) GetroEmerald else GetroBorder,
                            CircleShape
                        )
                        .clickable { showVoicePanel = !showVoicePanel }
                        .testTag("chat_voice_room_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = "Voice Lounge",
                        tint = if (inVoiceRoom || teamConfig.voiceChannelActive) GetroEmerald else GetroCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        )

        // Collapsible Live Voice Lounge Panel
        AnimatedVisibility(visible = showVoicePanel) {
            GetroCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                borderColor = if (participants.isNotEmpty() || teamConfig.voiceChannelActive) GetroEmerald.copy(alpha = 0.6f) else GetroBorder
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("VOICE LOUNGE", style = MaterialTheme.typography.labelMedium, color = GetroEmerald)
                            Text(
                                text = "${teamConfig.voiceTopic} • ${participants.size} active",
                                style = MaterialTheme.typography.bodySmall,
                                color = GetroTextSecondary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (inVoiceRoom) {
                                IconButton(onClick = {
                                    micMuted = !micMuted
                                    onJoinVoice(micMuted)
                                }) {
                                    Icon(
                                        imageVector = if (micMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                        contentDescription = "Mute toggle",
                                        tint = if (micMuted) GetroAmber else GetroEmerald
                                    )
                                }
                                IconButton(onClick = onLeaveVoice) {
                                    Icon(Icons.Filled.CallEnd, contentDescription = "Leave voice", tint = GetroCrimson)
                                }
                            } else {
                                Button(
                                    onClick = {
                                        micMuted = false
                                        onJoinVoice(false)
                                        if (isLeader && !teamConfig.voiceChannelActive) {
                                            onToggleVoiceChannel(true, teamConfig.voiceTopic)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = GetroEmerald, contentColor = GetroPureBlack),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Join Voice")
                                }
                            }
                        }
                    }
                    if (participants.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            participants.take(4).forEach { p ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(GetroSurfaceElevated)
                                        .border(1.dp, GetroBorder, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        if (p.muted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                        contentDescription = null,
                                        tint = if (p.muted) GetroTextMuted else GetroEmerald,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(p.displayName, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Member weekly upload quota indicator bar
        if (isMember) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (uploadLimitReached) GetroCrimsonDim else GetroSurfaceElevated)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (uploadLimitReached) {
                        "Weekly upload limit reached ($weeklyUploadLimit/$weeklyUploadLimit)"
                    } else {
                        "Member Upload Limit: $weeklyUploadsUsed/$weeklyUploadLimit used this week"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (uploadLimitReached) GetroCrimson else GetroAmber
                )
                Text(
                    text = "$uploadsRemaining left",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (uploadLimitReached) GetroCrimson else GetroCyan
                )
            }
        }

        // Photo verification in-progress banner
        AnimatedVisibility(visible = photoCheckBusy) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GetroCyanDim)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(Modifier.size(16.dp), color = GetroCyan, strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    "Getro AI is verifying your photo is phone hardware related…",
                    style = MaterialTheme.typography.bodySmall,
                    color = GetroCyan
                )
            }
        }

        // Chat Message Feed
        val listState = rememberLazyListState()
        when (messagesState) {
            UiState.Loading -> Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                CircularProgressIndicator(color = GetroCyan)
            }
            is UiState.Error -> Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), Alignment.Center) {
                Text(messagesState.message, color = GetroCrimson)
            }
            is UiState.Success -> {
                val msgs = messagesState.data
                LaunchedEffect(msgs.size) {
                    if (msgs.isNotEmpty()) listState.animateScrollToItem(msgs.lastIndex)
                }
                if (msgs.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                        TechEmptyState(
                            icon = Icons.Filled.Shield,
                            title = "Getro Tech Comms Ready",
                            body = "Start chatting, drop a voice note, or share verified phone prototype photos."
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item { Spacer(Modifier.height(4.dp)) }
                        items(msgs, key = { it.id }) { msg ->
                            ChatBubbleItem(
                                msg = msg,
                                isMine = msg.userId == currentUserId,
                                canDelete = msg.userId == currentUserId ||
                                    currentRole == TeamRole.OWNER ||
                                    (currentRole == TeamRole.CO_LEADER && msg.parsedRole != TeamRole.OWNER),
                                isPlaying = playingMessageId == msg.id,
                                onPlayVoice = {
                                    val b64 = msg.mediaBase64
                                    if (!b64.isNullOrBlank()) {
                                        if (playingMessageId == msg.id) {
                                            voiceHelper.stopPlayback()
                                            playingMessageId = null
                                        } else {
                                            playingMessageId = msg.id
                                            voiceHelper.playBase64Audio(b64) {
                                                playingMessageId = null
                                            }
                                        }
                                    }
                                },
                                onToggleTask = { done -> onToggleTask(msg.id, done) },
                                onDelete = { onDeleteMessage(msg.id) },
                                onTapImage = { bmp -> zoomBitmap = bmp }
                            )
                        }
                        item { Spacer(Modifier.height(8.dp)) }
                    }
                }
            }
        }

        // Composer Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(GetroSurface)
                .border(1.dp, GetroBorder)
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            if (isRecording) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(GetroCrimson))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Recording voice note… ${recordSeconds}s / 30s",
                            style = MaterialTheme.typography.bodySmall,
                            color = GetroCrimson
                        )
                    }
                    Button(
                        onClick = {
                            val note = voiceHelper.stopRecording()
                            isRecording = false
                            if (note != null) onSendVoiceNote(note.durationSec, note.base64Data, note.fileName)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GetroCyan, contentColor = GetroPureBlack),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Send")
                    }
                }
            } else {
                // Quick Attachment Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (uploadLimitReached) {
                                showLimitDialog = true
                            } else {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        },
                        modifier = Modifier.testTag("chat_photo_button")
                    ) {
                        Icon(
                            Icons.Filled.PhotoCamera,
                            contentDescription = "Upload Phone Photo",
                            tint = if (uploadLimitReached) GetroTextMuted else GetroCyan
                        )
                    }
                    if (isLeader) {
                        IconButton(
                            onClick = {
                                filePickerLauncher.launch(arrayOf("application/pdf", "application/msword", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "video/*"))
                            },
                            modifier = Modifier.testTag("chat_file_button")
                        ) {
                            Icon(Icons.Filled.AttachFile, contentDescription = "Share PDF/Doc/Video", tint = GetroAmber)
                        }
                        IconButton(
                            onClick = { showTaskDialog = true },
                            modifier = Modifier.testTag("chat_task_button")
                        ) {
                            Icon(Icons.Filled.TaskAlt, contentDescription = "Assign Task", tint = GetroEmerald)
                        }
                    }
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { draftText = it },
                        placeholder = { Text("Message team…", style = MaterialTheme.typography.bodyMedium, color = GetroTextMuted) },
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
                            .testTag("chat_message_input")
                    )
                    Spacer(Modifier.width(6.dp))
                    if (draftText.isBlank()) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(GetroCobalt)
                                .border(1.dp, GetroCyan.copy(alpha = 0.5f), CircleShape)
                                .clickable {
                                    if (uploadLimitReached) {
                                        showLimitDialog = true
                                    } else {
                                        val hasPerm = ContextCompat.checkSelfPermission(
                                            context, Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasPerm) {
                                            isRecording = voiceHelper.startRecording()
                                        } else {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                }
                                .testTag("chat_record_voice_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Mic,
                                contentDescription = "Record Voice Note",
                                tint = if (uploadLimitReached) GetroTextMuted else GetroCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(GetroCyan)
                                .clickable {
                                    val text = draftText
                                    draftText = ""
                                    onSendText(text)
                                }
                                .testTag("chat_send_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send Message", tint = GetroPureBlack, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }

    // Weekly Upload Limit Dialog for Members
    if (showLimitDialog) {
        AlertDialog(
            onDismissRequest = { showLimitDialog = false },
            containerColor = GetroSurfaceElevated,
            title = {
                Text("Weekly Upload Limit Reached", color = GetroCrimson, style = MaterialTheme.typography.titleLarge)
            },
            text = {
                Text(
                    "Members can upload a maximum of $weeklyUploadLimit items per week (photos, voice notes, and saved builds). You can still send text messages and mark your attendance.",
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            confirmButton = {
                Button(
                    onClick = { showLimitDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = GetroCyan, contentColor = GetroPureBlack)
                ) { Text("OK") }
            }
        )
    }

    // Blocked non-phone photo dialog for Members
    if (blockedPhotoAlert != null) {
        AlertDialog(
            onDismissRequest = onDismissBlockedPhoto,
            containerColor = GetroSurfaceElevated,
            title = {
                Text("Photo Blocked by Getro AI", color = GetroCrimson, style = MaterialTheme.typography.titleLarge)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Members may ONLY upload smartphone, PCB, schematic, or hardware-related photos.",
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "Detected: ${blockedPhotoAlert.subject}",
                        style = MaterialTheme.typography.bodySmall,
                        color = GetroAmber
                    )
                    Text(
                        blockedPhotoAlert.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = GetroTextSecondary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onDismissBlockedPhoto,
                    colors = ButtonDefaults.buttonColors(containerColor = GetroCrimson, contentColor = GetroPureBlack)
                ) { Text("Understood") }
            }
        )
    }

    // Task Compose Dialog (Owner / Co-Leader)
    if (showTaskDialog) {
        var taskTitle by remember { mutableStateOf("") }
        var taskAssignee by remember { mutableStateOf("All Team") }
        AlertDialog(
            onDismissRequest = { showTaskDialog = false },
            containerColor = GetroSurfaceElevated,
            title = { Text("Assign Team Task", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = taskTitle,
                        onValueChange = { taskTitle = it },
                        label = { Text("Task details") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = taskAssignee,
                        onValueChange = { taskAssignee = it },
                        label = { Text("Assignee") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSendTask(taskTitle, taskAssignee)
                        showTaskDialog = false
                    },
                    enabled = taskTitle.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = GetroEmerald, contentColor = GetroPureBlack)
                ) { Text("Assign") }
            },
            dismissButton = {
                TextButton(onClick = { showTaskDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Full-screen Image Zoom Dialog
    if (zoomBitmap != null) {
        AlertDialog(
            onDismissRequest = { zoomBitmap = null },
            containerColor = GetroPureBlack,
            confirmButton = {
                TextButton(onClick = { zoomBitmap = null }) { Text("Close", color = GetroCyan) }
            },
            text = {
                androidx.compose.foundation.Image(
                    bitmap = zoomBitmap!!.asImageBitmap(),
                    contentDescription = "Zoomed phone photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            }
        )
    }
}

@Composable
private fun ChatBubbleItem(
    msg: ChatMessage,
    isMine: Boolean,
    canDelete: Boolean,
    isPlaying: Boolean,
    onPlayVoice: () -> Unit,
    onToggleTask: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onTapImage: (Bitmap) -> Unit
) {
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val timeLabel = msg.createdAt?.toDate()?.let { timeFmt.format(it) } ?: "now"

    val bg = when {
        msg.parsedType == MessageType.TASK -> GetroEmeraldDim.copy(alpha = 0.7f)
        isMine -> GetroCobalt.copy(alpha = 0.75f)
        else -> GetroSurfaceElevated
    }
    val border = when {
        msg.parsedType == MessageType.TASK -> GetroEmerald.copy(alpha = 0.55f)
        isMine -> GetroCyan.copy(alpha = 0.45f)
        else -> GetroBorder
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(bg)
                .border(1.dp, border, RoundedCornerShape(14.dp))
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Header row: sender + role badge + delete
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = msg.senderName,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isMine) GetroCyan else MaterialTheme.colorScheme.onSurface
                )
                RoleBadge(role = msg.parsedRole)
                Spacer(Modifier.weight(1f, fill = false))
                if (canDelete) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Delete message",
                            tint = GetroTextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            when (msg.parsedType) {
                MessageType.PHOTO -> {
                    val bitmap = remember(msg.mediaBase64) {
                        msg.mediaBase64?.let { b64 ->
                            try {
                                val bytes = Base64.decode(b64, Base64.NO_WRAP)
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            } catch (_: Exception) { null }
                        }
                    }
                    if (bitmap != null) {
                        androidx.compose.foundation.Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = msg.mediaLabel ?: "Phone photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onTapImage(bitmap) }
                        )
                    }
                    if (msg.aiVerifiedPhone == true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = GetroEmerald, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("AI Verified Hardware", style = MaterialTheme.typography.labelSmall, color = GetroEmerald)
                        }
                    }
                    Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }

                MessageType.FILE -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(GetroPureBlack.copy(alpha = 0.45f))
                            .border(1.dp, GetroAmber.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Description, contentDescription = null, tint = GetroAmber, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(msg.mediaLabel ?: "Attachment", style = MaterialTheme.typography.titleMedium, color = GetroAmber)
                            Text(
                                "${msg.mediaMime ?: "file"} • ${msg.mediaSizeKb ?: 0} KB",
                                style = MaterialTheme.typography.labelSmall,
                                color = GetroTextMuted
                            )
                        }
                    }
                    Text(msg.text, style = MaterialTheme.typography.bodySmall, color = GetroTextSecondary)
                }

                MessageType.VOICE -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(GetroPureBlack.copy(alpha = 0.4f))
                            .clickable(enabled = !msg.mediaBase64.isNullOrBlank()) { onPlayVoice() }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                            contentDescription = "Play voice note",
                            tint = GetroCyan,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = GetroEmerald, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (msg.mediaBase64.isNullOrBlank()) "${msg.voiceDurationSec ?: 0}s note" else "${msg.voiceDurationSec ?: 0}s • ${if (isPlaying) "Playing" else "Tap to play"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                MessageType.TASK -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = msg.taskCompleted == true,
                            onCheckedChange = onToggleTask,
                            colors = CheckboxDefaults.colors(checkedColor = GetroEmerald, uncheckedColor = GetroEmerald)
                        )
                        Column {
                            Text("TASK • ${msg.taskAssignee ?: "Team"}", style = MaterialTheme.typography.labelSmall, color = GetroEmerald)
                            Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }

                MessageType.TEXT -> {
                    Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(timeLabel, style = MaterialTheme.typography.labelSmall, color = GetroTextMuted)
                if (isMine) {
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = GetroCyan, modifier = Modifier.size(12.dp))
                }
            }
        }
    }
}

private fun decodeAndCompressPhoto(context: Context, uri: Uri): Triple<Bitmap, String, String>? {
    return try {
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return null
        val maxDim = 480
        val scale = (maxDim.toFloat() / maxOf(raw.width, raw.height)).coerceAtMost(1f)
        val scaled = Bitmap.createScaledBitmap(
            raw,
            (raw.width * scale).toInt().coerceAtLeast(1),
            (raw.height * scale).toInt().coerceAtLeast(1),
            true
        )
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 72, baos)
        val base64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        val label = queryDisplayName(context, uri) ?: "phone_photo.jpg"
        Triple(scaled, base64, label)
    } catch (_: Exception) {
        null
    }
}

private fun readDocumentMeta(context: Context, uri: Uri): Triple<String, String, Long> {
    val name = queryDisplayName(context, uri) ?: "document.pdf"
    val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
    var sizeBytes = 0L
    context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
        if (c.moveToFirst()) sizeBytes = c.getLong(0)
    }
    return Triple(name, mime, (sizeBytes / 1024L).coerceAtLeast(1L))
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
    var result: String? = null
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) result = c.getString(0)
    }
    return result
}
