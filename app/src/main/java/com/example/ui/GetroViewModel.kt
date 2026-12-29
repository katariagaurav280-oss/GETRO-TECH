package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.MEMBER_WEEKLY_UPLOAD_LIMIT
import com.example.data.AiChatBubble
import com.example.data.AiMode
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.ChatMessage
import com.example.data.GetroAiRepository
import com.example.data.LocalGetroRepository
import com.example.data.MemberStatus
import com.example.data.MessageType
import com.example.data.PhoneCatalog
import com.example.data.PhoneDesign
import com.example.data.PhonePhotoCheckResult
import com.example.data.TeamConfig
import com.example.data.TeamMember
import com.example.data.TeamRole
import com.example.data.TeamUpdate
import com.example.data.UiState
import com.example.data.UpdateCategory
import com.example.data.VoiceParticipant
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "GetroViewModel"
private const val STOP_TIMEOUT_MS = 5_000L

class GetroViewModel(
    private val repository: LocalGetroRepository,
    private val aiRepository: GetroAiRepository,
    val currentUserId: String,
    initialDisplayName: String,
    private val requestedRole: TeamRole = TeamRole.MEMBER
) : ViewModel() {

    val fallbackDisplayName: String =
        initialDisplayName.trim().ifBlank { "Builder" }.take(80)

    val isBootstrappedOwner: Boolean = requestedRole == TeamRole.OWNER
    val weeklyUploadLimit: Int = MEMBER_WEEKLY_UPLOAD_LIMIT

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _activeDesign = MutableStateFlow(
        PhoneCatalog.recalculateMetrics(
            PhoneDesign(userId = currentUserId, authorName = fallbackDisplayName)
        )
    )
    val activeDesign: StateFlow<PhoneDesign> = _activeDesign.asStateFlow()

    private val _isSavingDesign = MutableStateFlow(false)
    val isSavingDesign: StateFlow<Boolean> = _isSavingDesign.asStateFlow()

    // AI Assistant state (live Gemini via Firebase AI Logic + App Check)
    private val _aiMode = MutableStateFlow(AiMode.TECH_GUIDE)
    val aiMode: StateFlow<AiMode> = _aiMode.asStateFlow()

    private val _aiMessages = MutableStateFlow(
        listOf(
            AiChatBubble(
                id = "welcome_tech",
                fromUser = false,
                text = "Getro AI online. Ask me about smartphone architecture, vapor chamber cooling, LTPO displays, PCB stacking, BOM pricing, or switch to Team Chat for casual brainstorming.",
                mode = AiMode.TECH_GUIDE
            )
        )
    )
    val aiMessages: StateFlow<List<AiChatBubble>> = _aiMessages.asStateFlow()

    private val _aiLoading = MutableStateFlow(false)
    val aiLoading: StateFlow<Boolean> = _aiLoading.asStateFlow()

    private val techHistory = mutableListOf<Content>()
    private val casualHistory = mutableListOf<Content>()

    // Photo verification dialog state
    private val _photoCheckBusy = MutableStateFlow(false)
    val photoCheckBusy: StateFlow<Boolean> = _photoCheckBusy.asStateFlow()

    private val _blockedPhotoAlert = MutableStateFlow<PhonePhotoCheckResult?>(null)
    val blockedPhotoAlert: StateFlow<PhonePhotoCheckResult?> = _blockedPhotoAlert.asStateFlow()

    private fun <T> Flow<T>.asUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing $label", error)
                emit(UiState.Error(error.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val myMemberState: StateFlow<UiState<TeamMember?>> =
        repository.observeMyMember(currentUserId).asUiState("member profile")

    val teamConfigState: StateFlow<UiState<TeamConfig>> =
        repository.observeTeamConfig().asUiState("team settings")

    val membersState: StateFlow<UiState<List<TeamMember>>> =
        repository.observeMembers().asUiState("team members")

    val designsState: StateFlow<UiState<List<PhoneDesign>>> =
        repository.observeDesigns().asUiState("designs")

    val messagesState: StateFlow<UiState<List<ChatMessage>>> =
        repository.observeMessages().asUiState("chat messages")

    val updatesState: StateFlow<UiState<List<TeamUpdate>>> =
        repository.observeUpdates().asUiState("updates")

    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
        repository.observeAttendance().asUiState("attendance")

    val voiceParticipantsState: StateFlow<UiState<List<VoiceParticipant>>> =
        repository.observeVoiceParticipants().asUiState("voice room")

    val weeklyUploadsUsed: StateFlow<Int> =
        repository.observeWeeklyUploadCount(currentUserId)
            .catch { emit(0) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = 0
            )

    init {
        viewModelScope.launch {
            repository.ensureLocalSession(currentUserId, fallbackDisplayName, requestedRole)
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "Failed to initialize workspace."
                }
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun dismissBlockedPhotoAlert() {
        _blockedPhotoAlert.value = null
    }

    fun currentRole(): TeamRole {
        if (requestedRole == TeamRole.OWNER) return TeamRole.OWNER
        val member = (myMemberState.value as? UiState.Success)?.data
        return member?.parsedRole ?: requestedRole
    }

    fun currentDisplayName(): String {
        val member = (myMemberState.value as? UiState.Success)?.data
        return member?.displayName?.takeIf { it.isNotBlank() } ?: fallbackDisplayName
    }

    // --- DESIGN STUDIO ACTIONS ---
    fun updateActiveDesign(transform: (PhoneDesign) -> PhoneDesign) {
        _activeDesign.value = PhoneCatalog.recalculateMetrics(transform(_activeDesign.value))
    }

    fun loadDesignIntoStudio(design: PhoneDesign) {
        _activeDesign.value = PhoneCatalog.recalculateMetrics(design)
        _statusBanner.value = "Loaded \"${design.name}\" into studio."
    }

    fun saveActiveDesign() {
        val role = currentRole()
        viewModelScope.launch {
            if (!repository.tryConsumeMemberUpload(currentUserId, role)) {
                _statusBanner.value = "Weekly upload limit reached ($weeklyUploadLimit/$weeklyUploadLimit). Members can upload 5 times per week."
                return@launch
            }
            _isSavingDesign.value = true
            repository.saveDesign(currentUserId, _activeDesign.value, currentDisplayName())
                .onSuccess {
                    val remaining = (weeklyUploadLimit - repository.getWeeklyUploadCount(currentUserId)).coerceAtLeast(0)
                    _statusBanner.value = if (role == TeamRole.MEMBER) {
                        "Saved \"${_activeDesign.value.name}\" ($remaining/$weeklyUploadLimit uploads left this week)."
                    } else {
                        "Saved \"${_activeDesign.value.name}\" on this device."
                    }
                }
                .onFailure {
                    _statusBanner.value = "Save failed: ${it.message}"
                }
            _isSavingDesign.value = false
        }
    }

    fun deleteDesign(designId: String) {
        viewModelScope.launch {
            repository.deleteDesign(designId)
                .onSuccess { _statusBanner.value = "Prototype deleted." }
                .onFailure { _statusBanner.value = "Delete failed: ${it.message}" }
        }
    }

    // --- AI ASSISTANT ACTIONS ---
    fun setAiMode(mode: AiMode) {
        _aiMode.value = mode
    }

    fun clearAiConversation() {
        val mode = _aiMode.value
        if (mode == AiMode.TECH_GUIDE) techHistory.clear() else casualHistory.clear()
        _aiMessages.value = _aiMessages.value.filterNot { it.mode == mode } + AiChatBubble(
            id = "reset_${System.currentTimeMillis()}",
            fromUser = false,
            text = if (mode == AiMode.TECH_GUIDE) {
                "Fresh bench session ready. Ask me about specs, thermals, or PCB design."
            } else {
                "Fresh chat ready! What are we cooking up for Getro Tech today?"
            },
            mode = mode
        )
    }

    fun sendAiPrompt(rawPrompt: String, overrideMode: AiMode? = null) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _aiLoading.value) return
        val mode = overrideMode ?: _aiMode.value
        if (overrideMode != null) _aiMode.value = overrideMode

        val userBubble = AiChatBubble(
            id = "u_${System.currentTimeMillis()}",
            fromUser = true,
            text = prompt,
            mode = mode
        )
        val pendingBotId = "m_${System.currentTimeMillis() + 1}"
        _aiMessages.value = _aiMessages.value + userBubble + AiChatBubble(
            id = pendingBotId,
            fromUser = false,
            text = "",
            mode = mode
        )
        _aiLoading.value = true

        viewModelScope.launch {
            val history = if (mode == AiMode.TECH_GUIDE) techHistory else casualHistory
            try {
                val reply = aiRepository.streamReply(
                    mode = mode,
                    history = history.toList(),
                    userPrompt = prompt,
                    onChunk = { accumulated ->
                        _aiMessages.value = _aiMessages.value.map {
                            if (it.id == pendingBotId) it.copy(text = accumulated) else it
                        }
                    }
                )
                if (reply.isNotBlank()) {
                    history.add(content("user") { text(prompt) })
                    history.add(content("model") { text(reply) })
                    _aiMessages.value = _aiMessages.value.map {
                        if (it.id == pendingBotId) it.copy(text = reply) else it
                    }
                } else {
                    _aiMessages.value = _aiMessages.value.map {
                        if (it.id == pendingBotId) it.copy(errorText = "AI returned an empty response.") else it
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI reply timed out", e)
                _aiMessages.value = _aiMessages.value.map {
                    if (it.id == pendingBotId) it.copy(errorText = "Request timed out. Please try again.") else it
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI reply failed", e)
                _aiMessages.value = _aiMessages.value.map {
                    if (it.id == pendingBotId) it.copy(
                        errorText = e.localizedMessage ?: "AI call failed. Verify network & App Check."
                    ) else it
                }
            } finally {
                _aiLoading.value = false
            }
        }
    }

    // --- TEAM CHAT, PHOTO AI VERIFICATION & VOICE ---
    fun sendTextMessage(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.sendMessage(
                userId = currentUserId,
                senderName = currentDisplayName(),
                senderRole = currentRole(),
                messageType = MessageType.TEXT,
                text = text
            ).onFailure { _statusBanner.value = "Send failed: ${it.message}" }
        }
    }

    fun sendTaskMessage(text: String, assignee: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.sendMessage(
                userId = currentUserId,
                senderName = currentDisplayName(),
                senderRole = currentRole(),
                messageType = MessageType.TASK,
                text = text,
                taskAssignee = assignee.ifBlank { "All Team" }
            ).onSuccess {
                _statusBanner.value = "Task assigned in team chat."
            }.onFailure {
                _statusBanner.value = "Task failed: ${it.message}"
            }
        }
    }

    fun sendFileMessage(fileName: String, mime: String, sizeKb: Long, note: String) {
        viewModelScope.launch {
            repository.sendMessage(
                userId = currentUserId,
                senderName = currentDisplayName(),
                senderRole = currentRole(),
                messageType = MessageType.FILE,
                text = note.ifBlank { "Shared file: $fileName" },
                mediaLabel = fileName,
                mediaMime = mime,
                mediaSizeKb = sizeKb
            ).onSuccess {
                _statusBanner.value = "File attached to chat."
            }.onFailure {
                _statusBanner.value = "File upload failed: ${it.message}"
            }
        }
    }

    fun sendVoiceNoteMessage(durationSec: Long, base64Audio: String?, label: String) {
        val role = currentRole()
        viewModelScope.launch {
            if (!repository.tryConsumeMemberUpload(currentUserId, role)) {
                _statusBanner.value = "Weekly upload limit reached ($weeklyUploadLimit/$weeklyUploadLimit). Members can upload 5 times per week."
                return@launch
            }
            repository.sendMessage(
                userId = currentUserId,
                senderName = currentDisplayName(),
                senderRole = role,
                messageType = MessageType.VOICE,
                text = "Voice note (${durationSec}s)",
                mediaBase64 = base64Audio,
                mediaLabel = label,
                mediaMime = "audio/mp4",
                voiceDurationSec = durationSec.coerceAtLeast(1L)
            ).onSuccess {
                _statusBanner.value = if (role == TeamRole.MEMBER) {
                    val left = (weeklyUploadLimit - repository.getWeeklyUploadCount(currentUserId)).coerceAtLeast(0)
                    "Voice note sent ($left/$weeklyUploadLimit uploads left this week)."
                } else {
                    "Voice note sent."
                }
            }.onFailure {
                _statusBanner.value = "Voice note failed: ${it.message}"
            }
        }
    }

    fun verifyAndSendPhoto(
        bitmap: Bitmap,
        thumbnailBase64: String,
        label: String,
        caption: String
    ) {
        val role = currentRole()
        viewModelScope.launch {
            if (role == TeamRole.MEMBER) {
                if (repository.getWeeklyUploadCount(currentUserId) >= weeklyUploadLimit) {
                    _statusBanner.value = "Weekly upload limit reached ($weeklyUploadLimit/$weeklyUploadLimit). Members can upload 5 times per week."
                    return@launch
                }
                _photoCheckBusy.value = true
                try {
                    val result = aiRepository.verifyPhonePhoto(bitmap)
                    if (!result.approved) {
                        _blockedPhotoAlert.value = result
                        return@launch
                    }
                    if (!repository.tryConsumeMemberUpload(currentUserId, role)) {
                        _statusBanner.value = "Weekly upload limit reached ($weeklyUploadLimit/$weeklyUploadLimit)."
                        return@launch
                    }
                    repository.sendMessage(
                        userId = currentUserId,
                        senderName = currentDisplayName(),
                        senderRole = role,
                        messageType = MessageType.PHOTO,
                        text = caption.ifBlank { "Verified phone photo: ${result.subject}" },
                        mediaBase64 = thumbnailBase64,
                        mediaLabel = label,
                        mediaMime = "image/jpeg",
                        aiVerifiedPhone = true
                    ).onSuccess {
                        val left = (weeklyUploadLimit - repository.getWeeklyUploadCount(currentUserId)).coerceAtLeast(0)
                        _statusBanner.value = "AI verified phone photo posted ($left/$weeklyUploadLimit uploads left)."
                    }.onFailure {
                        _statusBanner.value = "Photo upload failed: ${it.message}"
                    }
                } catch (e: TimeoutCancellationException) {
                    _statusBanner.value = "Photo verification timed out. Please retry."
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Photo verification failed", e)
                    _statusBanner.value = "Could not verify phone photo: ${e.localizedMessage ?: "AI error"}"
                } finally {
                    _photoCheckBusy.value = false
                }
            } else {
                repository.sendMessage(
                    userId = currentUserId,
                    senderName = currentDisplayName(),
                    senderRole = role,
                    messageType = MessageType.PHOTO,
                    text = caption.ifBlank { "Shared photo" },
                    mediaBase64 = thumbnailBase64,
                    mediaLabel = label,
                    mediaMime = "image/jpeg",
                    aiVerifiedPhone = true
                ).onFailure {
                    _statusBanner.value = "Photo send failed: ${it.message}"
                }
            }
        }
    }

    fun toggleTaskCompleted(messageId: String, completed: Boolean) {
        viewModelScope.launch {
            repository.toggleTaskCompleted(messageId, completed)
                .onFailure { _statusBanner.value = "Update failed: ${it.message}" }
        }
    }

    fun deleteMessage(messageId: String) {
        viewModelScope.launch {
            repository.deleteMessage(messageId)
                .onFailure { _statusBanner.value = "Delete failed: ${it.message}" }
        }
    }

    // --- LIVE VOICE LOUNGE ---
    fun joinVoice(muted: Boolean) {
        viewModelScope.launch {
            repository.joinVoiceRoom(currentUserId, currentDisplayName(), currentRole(), muted)
                .onFailure { _statusBanner.value = "Voice room error: ${it.message}" }
        }
    }

    fun leaveVoice() {
        viewModelScope.launch {
            repository.leaveVoiceRoom(currentUserId)
                .onFailure { _statusBanner.value = "Leave voice failed: ${it.message}" }
        }
    }

    fun toggleVoiceRoomActive(active: Boolean, topic: String) {
        viewModelScope.launch {
            repository.setVoiceChannelState(currentUserId, active, topic)
                .onFailure { _statusBanner.value = "Voice channel toggle failed: ${it.message}" }
        }
    }

    // --- UPDATES / NOTICE BOARD ---
    fun postUpdate(
        title: String,
        body: String,
        category: UpdateCategory,
        pinned: Boolean,
        pdfName: String?,
        pdfSizeKb: Long?
    ) {
        if (title.isBlank() || body.isBlank()) return
        viewModelScope.launch {
            repository.postUpdate(
                userId = currentUserId,
                authorName = currentDisplayName(),
                authorRole = currentRole(),
                title = title,
                body = body,
                category = category,
                pinned = pinned,
                pdfName = pdfName,
                pdfSizeKb = pdfSizeKb
            ).onSuccess {
                _statusBanner.value = "Update posted to notice board."
            }.onFailure {
                _statusBanner.value = "Post failed: ${it.message}"
            }
        }
    }

    fun toggleUpdatePin(updateId: String, pinned: Boolean) {
        viewModelScope.launch {
            repository.toggleUpdatePin(updateId, pinned)
                .onFailure { _statusBanner.value = "Pin failed: ${it.message}" }
        }
    }

    fun deleteUpdate(updateId: String) {
        viewModelScope.launch {
            repository.deleteUpdate(updateId)
                .onFailure { _statusBanner.value = "Delete failed: ${it.message}" }
        }
    }

    // --- ATTENDANCE ---
    fun markAttendance(dateKey: String, member: TeamMember, status: AttendanceStatus) {
        viewModelScope.launch {
            repository.markAttendance(
                markedByUid = currentUserId,
                dateKey = dateKey,
                memberUid = member.userId,
                memberName = member.displayName,
                status = status,
                markedByName = currentDisplayName()
            ).onFailure {
                _statusBanner.value = "Attendance update failed: ${it.message}"
            }
        }
    }

    // --- TEAM RBAC & SHUTDOWN ---
    fun setMemberRole(targetUid: String, newRole: TeamRole) {
        viewModelScope.launch {
            repository.updateMemberRole(targetUid, newRole)
                .onSuccess { _statusBanner.value = "Updated role to ${newRole.label}." }
                .onFailure { _statusBanner.value = "Role update failed: ${it.message}" }
        }
    }

    fun setMemberStatus(targetUid: String, newStatus: MemberStatus) {
        viewModelScope.launch {
            repository.updateMemberStatus(targetUid, newStatus)
                .onSuccess {
                    _statusBanner.value = if (newStatus == MemberStatus.REMOVED) {
                        "Member removed and locked out."
                    } else {
                        "Member access restored."
                    }
                }
                .onFailure { _statusBanner.value = "Status update failed: ${it.message}" }
        }
    }

    fun addRosterStudent(name: String) {
        viewModelScope.launch {
            repository.addRosterStudent(name)
                .onSuccess { _statusBanner.value = "Added $name to team roster." }
                .onFailure { _statusBanner.value = "Add failed: ${it.message}" }
        }
    }

    fun setShutdown(active: Boolean, reason: String) {
        viewModelScope.launch {
            repository.setShutdownState(currentUserId, active, reason)
                .onSuccess {
                    _statusBanner.value = if (active) {
                        "Workspace shutdown ENABLED."
                    } else {
                        "Workspace restored to ACTIVE."
                    }
                }
                .onFailure { _statusBanner.value = "Shutdown toggle failed: ${it.message}" }
        }
    }
}
