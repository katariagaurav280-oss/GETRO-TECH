package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val GETRO_TEAM_ID = "getro_tech"
const val GETRO_OWNER_EMAIL = "katariagaurav280@gmail.com"
const val TEAM_CONFIG_DOC_ID = "settings"

enum class TeamRole(val label: String) {
    OWNER("OWNER"),
    CO_LEADER("CO-LEADER"),
    MEMBER("MEMBER");

    companion object {
        fun safeParse(raw: String?): TeamRole =
            entries.firstOrNull { it.name == raw } ?: MEMBER
    }
}

enum class MemberStatus {
    ACTIVE,
    REMOVED;

    companion object {
        fun safeParse(raw: String?): MemberStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class MessageType {
    TEXT,
    PHOTO,
    FILE,
    VOICE,
    TASK;

    companion object {
        fun safeParse(raw: String?): MessageType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class UpdateCategory(val label: String) {
    OFFICIAL("Official"),
    PDF_SPEC("PDF Spec"),
    TASK("Task Brief");

    companion object {
        fun safeParse(raw: String?): UpdateCategory =
            entries.firstOrNull { it.name == raw } ?: OFFICIAL
    }
}

enum class AttendanceStatus {
    PRESENT,
    ABSENT;

    companion object {
        fun safeParse(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: PRESENT
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TeamMember(
    @DocumentId val id: String = "",
    val teamId: String = GETRO_TEAM_ID,
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val role: String = TeamRole.MEMBER.name,
    val status: String = MemberStatus.ACTIVE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: TeamRole get() = TeamRole.safeParse(role)
    val parsedStatus: MemberStatus get() = MemberStatus.safeParse(status)
}

@Keep
@IgnoreExtraProperties
data class TeamConfig(
    @DocumentId val id: String = TEAM_CONFIG_DOC_ID,
    val teamId: String = GETRO_TEAM_ID,
    val shutdownActive: Boolean = false,
    val shutdownReason: String = "",
    val voiceChannelActive: Boolean = false,
    val voiceTopic: String = "Hardware Sync Room",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PhoneDesign(
    @DocumentId val id: String = "",
    val teamId: String = GETRO_TEAM_ID,
    val userId: String = "",
    val authorName: String = "",
    val name: String = "Getro One Prototype",
    // Hardware side
    val chassisMaterial: String = "Titanium Grade 5",
    val frameEdge: String = "Flat Machined",
    val colorway: String = "Obsidian Cyan",
    val glyphPattern: String = "Tri-Segment Pulse",
    // Display side
    val displayPanel: String = "LTPO AMOLED",
    val displaySize: String = "6.7 in",
    val refreshRate: String = "120 Hz",
    val bezelStyle: String = "Ultra-Slim 1.1mm",
    val cutoutStyle: String = "Punch-Hole",
    // Inner-ware (10 customizable components)
    val motherboard: String = "Cobalt Dual-Layer PCB",
    val ram: String = "16GB LPDDR5X",
    val battery: String = "5500mAh Si-Carbon",
    val storage: String = "512GB UFS 4.0",
    val cameras: String = "Triple 50MP Ring",
    val processor: String = "Getro Neural X1",
    val cooling: String = "Vapor Chamber Pro",
    val speakers: String = "Dual Stereo Cavity",
    val sensors: String = "LiDAR + Thermal IR",
    val connectors: String = "USB-C 3.2 + MagDock",
    // Computed engineering metrics
    val estimatedWeightG: Long = 194L,
    val estimatedCostUsd: Long = 615L,
    val thermalScore: Long = 91L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val teamId: String = GETRO_TEAM_ID,
    val userId: String = "",
    val senderName: String = "",
    val senderRole: String = TeamRole.MEMBER.name,
    val messageType: String = MessageType.TEXT.name,
    val text: String = "",
    val mediaBase64: String? = null,
    val mediaLabel: String? = null,
    val mediaMime: String? = null,
    val mediaSizeKb: Long? = null,
    val voiceDurationSec: Long? = null,
    val aiVerifiedPhone: Boolean? = null,
    val taskCompleted: Boolean? = null,
    val taskAssignee: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: TeamRole get() = TeamRole.safeParse(senderRole)
    val parsedType: MessageType get() = MessageType.safeParse(messageType)
}

@Keep
@IgnoreExtraProperties
data class TeamUpdate(
    @DocumentId val id: String = "",
    val teamId: String = GETRO_TEAM_ID,
    val userId: String = "",
    val authorName: String = "",
    val authorRole: String = TeamRole.OWNER.name,
    val title: String = "",
    val body: String = "",
    val category: String = UpdateCategory.OFFICIAL.name,
    val pinned: Boolean = false,
    val pdfName: String? = null,
    val pdfSizeKb: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: TeamRole get() = TeamRole.safeParse(authorRole)
    val parsedCategory: UpdateCategory get() = UpdateCategory.safeParse(category)
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val teamId: String = GETRO_TEAM_ID,
    val dateKey: String = "",
    val memberUid: String = "",
    val memberName: String = "",
    val status: String = AttendanceStatus.PRESENT.name,
    val markedByUid: String = "",
    val markedByName: String = "",
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: AttendanceStatus get() = AttendanceStatus.safeParse(status)
}

@Keep
@IgnoreExtraProperties
data class VoiceParticipant(
    @DocumentId val id: String = "",
    val teamId: String = GETRO_TEAM_ID,
    val userId: String = "",
    val displayName: String = "",
    val role: String = TeamRole.MEMBER.name,
    val muted: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: TeamRole get() = TeamRole.safeParse(role)
}

enum class AiMode(val label: String, val subtitle: String) {
    TECH_GUIDE("Tech Guide", "Hardware, PCB & specs"),
    TEAM_CHAT("Team Chat", "Casual Getro bot")
}

data class AiChatBubble(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val mode: AiMode,
    val errorText: String? = null
)

data class PhonePhotoCheckResult(
    val approved: Boolean,
    val subject: String,
    val reason: String
)
