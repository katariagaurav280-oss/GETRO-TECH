package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class GetroRepository(private val db: FirebaseFirestore) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google first.")

    private fun isOwnerEmail(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(GETRO_OWNER_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String, uid: String): Flow<T> =
        catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val toLog = fsError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- BOOTSTRAP CURRENT USER PROFILE & TEAM MEMBERSHIP ---
    suspend fun ensureSessionDocuments(preferredDisplayName: String? = null): Result<TeamMember> = try {
        val user = auth.currentUser ?: error("User not authenticated.")
        val uid = user.uid
        val sanitizedPreferred = preferredDisplayName?.trim()?.takeIf { it.isNotBlank() }?.take(80)
        val displayName = (sanitizedPreferred
            ?: user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: "Builder").take(80)
        val email = (user.email ?: "unknown@getrotech.local").take(160)
        val photoUrl = user.photoUrl?.toString()?.take(500)

        // 1. Private email profile (PII isolated under /users/{uid})
        val userDoc = db.collection("users").document(uid)
        val userSnap = userDoc.get().await()
        if (!userSnap.exists()) {
            userDoc.set(
                mapOf(
                    "userId" to uid,
                    "email" to email,
                    "displayName" to displayName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else if (sanitizedPreferred != null && userSnap.getString("displayName") != sanitizedPreferred) {
            userDoc.update(
                mapOf(
                    "displayName" to sanitizedPreferred,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // 2. Non-PII team member doc
        val memberDoc = db.collection("members").document(uid)
        val memberSnap = memberDoc.get().await()
        val isOwner = isOwnerEmail()
        val resolvedMember: TeamMember = if (!memberSnap.exists()) {
            val role = if (isOwner) TeamRole.OWNER.name else TeamRole.MEMBER.name
            val payload = mutableMapOf<String, Any?>(
                "teamId" to GETRO_TEAM_ID,
                "userId" to uid,
                "displayName" to displayName,
                "photoUrl" to photoUrl,
                "role" to role,
                "status" to MemberStatus.ACTIVE.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            memberDoc.set(payload).await()
            TeamMember(
                id = uid,
                teamId = GETRO_TEAM_ID,
                userId = uid,
                displayName = displayName,
                photoUrl = photoUrl,
                role = role,
                status = MemberStatus.ACTIVE.name
            )
        } else {
            val existing = memberSnap.toObject(
                TeamMember::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: TeamMember(id = uid, userId = uid, displayName = displayName)
            val targetName = sanitizedPreferred ?: existing.displayName.ifBlank { displayName }
            if (isOwner && (existing.role != TeamRole.OWNER.name || existing.status != MemberStatus.ACTIVE.name || (sanitizedPreferred != null && existing.displayName != sanitizedPreferred))) {
                memberDoc.update(
                    mapOf(
                        "role" to TeamRole.OWNER.name,
                        "status" to MemberStatus.ACTIVE.name,
                        "displayName" to targetName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                existing.copy(
                    role = TeamRole.OWNER.name,
                    status = MemberStatus.ACTIVE.name,
                    displayName = targetName
                )
            } else if (!isOwner && existing.status == MemberStatus.ACTIVE.name && sanitizedPreferred != null && existing.displayName != sanitizedPreferred) {
                memberDoc.update(
                    mapOf(
                        "displayName" to sanitizedPreferred,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                existing.copy(displayName = sanitizedPreferred)
            } else {
                existing
            }
        }

        // 3. Ensure default team config doc exists if Owner logs in
        if (isOwner) {
            val configDoc = db.collection("teamConfig").document(TEAM_CONFIG_DOC_ID)
            if (!configDoc.get().await().exists()) {
                configDoc.set(
                    mapOf(
                        "teamId" to GETRO_TEAM_ID,
                        "shutdownActive" to false,
                        "shutdownReason" to "",
                        "voiceChannelActive" to false,
                        "voiceTopic" to "Hardware Sync Room",
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }

        Result.success(resolvedMember)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "members/${auth.currentUser?.uid}")
        Result.failure(e)
    }

    // --- OBSERVE STREAMS ---
    fun observeMyMember(uid: String): Flow<TeamMember?> = flow {
        val docPath = "members/$uid"
        emitAll(
            db.collection("members").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(TeamMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.GET, docPath, uid)
        )
    }

    fun observeTeamConfig(uid: String): Flow<TeamConfig> = flow {
        val docPath = "teamConfig/$TEAM_CONFIG_DOC_ID"
        emitAll(
            db.collection("teamConfig").document(TEAM_CONFIG_DOC_ID)
                .snapshots()
                .map { snap ->
                    snap.toObject(TeamConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: TeamConfig()
                }
                .logFirestoreErrors(OperationType.GET, docPath, uid)
        )
    }

    fun observeMembers(uid: String): Flow<List<TeamMember>> = flow {
        emitAll(
            db.collection("members")
                .whereEqualTo("teamId", GETRO_TEAM_ID)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TeamMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<TeamMember>(
                                {
                                    when (it.parsedRole) {
                                        TeamRole.OWNER -> 0
                                        TeamRole.CO_LEADER -> 1
                                        TeamRole.MEMBER -> 2
                                    }
                                },
                                { if (it.parsedStatus == MemberStatus.ACTIVE) 0 else 1 },
                                { it.displayName.lowercase() }
                            )
                        )
                }
                .logFirestoreErrors(OperationType.LIST, "members", uid)
        )
    }

    fun observeDesigns(uid: String): Flow<List<PhoneDesign>> = flow {
        emitAll(
            db.collection("designs")
                .whereEqualTo("teamId", GETRO_TEAM_ID)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PhoneDesign::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "designs", uid)
        )
    }

    fun observeMessages(uid: String): Flow<List<ChatMessage>> = flow {
        emitAll(
            db.collection("messages")
                .whereEqualTo("teamId", GETRO_TEAM_ID)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "messages", uid)
        )
    }

    fun observeUpdates(uid: String): Flow<List<TeamUpdate>> = flow {
        emitAll(
            db.collection("updates")
                .whereEqualTo("teamId", GETRO_TEAM_ID)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TeamUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<TeamUpdate> { it.pinned }
                                .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .logFirestoreErrors(OperationType.LIST, "updates", uid)
        )
    }

    fun observeAttendance(uid: String): Flow<List<AttendanceRecord>> = flow {
        emitAll(
            db.collection("attendance")
                .whereEqualTo("teamId", GETRO_TEAM_ID)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.LIST, "attendance", uid)
        )
    }

    fun observeVoiceParticipants(uid: String): Flow<List<VoiceParticipant>> = flow {
        emitAll(
            db.collection("voiceParticipants")
                .whereEqualTo("teamId", GETRO_TEAM_ID)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VoiceParticipant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .logFirestoreErrors(OperationType.LIST, "voiceParticipants", uid)
        )
    }

    // --- DESIGN STUDIO MUTATIONS ---
    suspend fun saveDesign(design: PhoneDesign, authorName: String): Result<Unit> {
        var path = "designs"
        return try {
            val uid = requireUserId()
            val calc = PhoneCatalog.recalculateMetrics(design)
            val safeName = calc.name.trim().ifBlank { "Getro Prototype" }.take(60)
            val docRef = db.collection("designs").document()
            path = docRef.path
            val payload = mapOf(
                "teamId" to GETRO_TEAM_ID,
                "userId" to uid,
                "authorName" to authorName.take(80),
                "name" to safeName,
                "chassisMaterial" to calc.chassisMaterial.take(80),
                "frameEdge" to calc.frameEdge.take(80),
                "colorway" to calc.colorway.take(80),
                "glyphPattern" to calc.glyphPattern.take(80),
                "displayPanel" to calc.displayPanel.take(80),
                "displaySize" to calc.displaySize.take(80),
                "refreshRate" to calc.refreshRate.take(80),
                "bezelStyle" to calc.bezelStyle.take(80),
                "cutoutStyle" to calc.cutoutStyle.take(80),
                "motherboard" to calc.motherboard.take(80),
                "ram" to calc.ram.take(80),
                "battery" to calc.battery.take(80),
                "storage" to calc.storage.take(80),
                "cameras" to calc.cameras.take(80),
                "processor" to calc.processor.take(80),
                "cooling" to calc.cooling.take(80),
                "speakers" to calc.speakers.take(80),
                "sensors" to calc.sensors.take(80),
                "connectors" to calc.connectors.take(80),
                "estimatedWeightG" to calc.estimatedWeightG.coerceIn(100L, 450L),
                "estimatedCostUsd" to calc.estimatedCostUsd.coerceIn(100L, 4000L),
                "thermalScore" to calc.thermalScore.coerceIn(0L, 100L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDesign(designId: String): Result<Unit> = try {
        require(designId.isNotBlank())
        db.collection("designs").document(designId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "designs/$designId")
        Result.failure(e)
    }

    // --- TEAM CHAT MUTATIONS ---
    suspend fun sendMessage(
        senderName: String,
        senderRole: TeamRole,
        messageType: MessageType,
        text: String,
        mediaBase64: String? = null,
        mediaLabel: String? = null,
        mediaMime: String? = null,
        mediaSizeKb: Long? = null,
        voiceDurationSec: Long? = null,
        aiVerifiedPhone: Boolean? = null,
        taskAssignee: String? = null
    ): Result<Unit> {
        var path = "messages"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("messages").document()
            path = docRef.path
            val safeText = text.trim().take(2000)
            val payload = mutableMapOf<String, Any?>(
                "teamId" to GETRO_TEAM_ID,
                "userId" to uid,
                "senderName" to senderName.take(80),
                "senderRole" to senderRole.name,
                "messageType" to messageType.name,
                "text" to safeText,
                "mediaBase64" to mediaBase64?.take(290000),
                "mediaLabel" to mediaLabel?.take(160),
                "mediaMime" to mediaMime?.take(80),
                "mediaSizeKb" to mediaSizeKb?.coerceIn(0L, 500000L),
                "voiceDurationSec" to voiceDurationSec?.coerceIn(0L, 300L),
                "aiVerifiedPhone" to aiVerifiedPhone,
                "taskCompleted" to if (messageType == MessageType.TASK) false else null,
                "taskAssignee" to taskAssignee?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompleted(messageId: String, completed: Boolean): Result<Unit> = try {
        requireUserId()
        db.collection("messages").document(messageId).update(
            mapOf(
                "taskCompleted" to completed,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "messages/$messageId")
        Result.failure(e)
    }

    suspend fun deleteMessage(messageId: String): Result<Unit> = try {
        requireUserId()
        db.collection("messages").document(messageId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "messages/$messageId")
        Result.failure(e)
    }

    // --- VOICE ROOM PRESENCE ---
    suspend fun joinVoiceRoom(displayName: String, role: TeamRole, muted: Boolean): Result<Unit> = try {
        val uid = requireUserId()
        val ref = db.collection("voiceParticipants").document(uid)
        val snap = ref.get().await()
        if (snap.exists()) {
            ref.update(
                mapOf(
                    "displayName" to displayName.take(80),
                    "muted" to muted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            ref.set(
                mapOf(
                    "teamId" to GETRO_TEAM_ID,
                    "userId" to uid,
                    "displayName" to displayName.take(80),
                    "role" to role.name,
                    "muted" to muted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "voiceParticipants/${auth.currentUser?.uid}")
        Result.failure(e)
    }

    suspend fun leaveVoiceRoom(): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("voiceParticipants").document(uid).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "voiceParticipants/${auth.currentUser?.uid}")
        Result.failure(e)
    }

    // --- UPDATES / NOTICE BOARD ---
    suspend fun postUpdate(
        authorName: String,
        authorRole: TeamRole,
        title: String,
        body: String,
        category: UpdateCategory,
        pinned: Boolean,
        pdfName: String? = null,
        pdfSizeKb: Long? = null
    ): Result<Unit> {
        var path = "updates"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("updates").document()
            path = docRef.path
            val effectivePin = if (authorRole == TeamRole.OWNER) pinned else false
            val effectiveCategory = if (authorRole == TeamRole.OWNER) category else {
                if (category == UpdateCategory.OFFICIAL) UpdateCategory.TASK else category
            }
            val payload = mutableMapOf<String, Any?>(
                "teamId" to GETRO_TEAM_ID,
                "userId" to uid,
                "authorName" to authorName.take(80),
                "authorRole" to authorRole.name,
                "title" to title.trim().take(120),
                "body" to body.trim().take(3000),
                "category" to effectiveCategory.name,
                "pinned" to effectivePin,
                "pdfName" to pdfName?.take(160),
                "pdfSizeKb" to pdfSizeKb?.coerceIn(0L, 500000L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleUpdatePin(updateId: String, pinned: Boolean): Result<Unit> = try {
        requireUserId()
        db.collection("updates").document(updateId).update(
            mapOf("pinned" to pinned, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "updates/$updateId")
        Result.failure(e)
    }

    suspend fun deleteUpdate(updateId: String): Result<Unit> = try {
        requireUserId()
        db.collection("updates").document(updateId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "updates/$updateId")
        Result.failure(e)
    }

    // --- ATTENDANCE ---
    suspend fun markAttendance(
        dateKey: String,
        memberUid: String,
        memberName: String,
        status: AttendanceStatus,
        markedByName: String,
        note: String? = null
    ): Result<Unit> {
        val docId = "${dateKey}_${memberUid}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "attendance/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("attendance").document(docId)
            val snap = ref.get().await()
            if (snap.exists()) {
                val updates = mutableMapOf<String, Any?>(
                    "status" to status.name,
                    "memberName" to memberName.take(80),
                    "markedByUid" to uid,
                    "markedByName" to markedByName.take(80),
                    "note" to note?.trim()?.takeIf { it.isNotBlank() }?.take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "teamId" to GETRO_TEAM_ID,
                    "dateKey" to dateKey,
                    "memberUid" to memberUid.take(128),
                    "memberName" to memberName.take(80),
                    "status" to status.name,
                    "markedByUid" to uid,
                    "markedByName" to markedByName.take(80),
                    "note" to note?.trim()?.takeIf { it.isNotBlank() }?.take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- OWNER / CO-LEADER TEAM RBAC & SHUTDOWN ---
    suspend fun updateMemberRole(targetUid: String, newRole: TeamRole): Result<Unit> = try {
        requireUserId()
        db.collection("members").document(targetUid).update(
            mapOf(
                "role" to newRole.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "members/$targetUid")
        Result.failure(e)
    }

    suspend fun updateMemberStatus(targetUid: String, newStatus: MemberStatus): Result<Unit> = try {
        requireUserId()
        db.collection("members").document(targetUid).update(
            mapOf(
                "status" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "members/$targetUid")
        Result.failure(e)
    }

    suspend fun addRosterStudent(name: String, role: TeamRole = TeamRole.MEMBER): Result<Unit> = try {
        requireUserId()
        val safeName = name.trim().take(80)
        require(safeName.isNotBlank()) { "Student name cannot be empty." }
        val docRef = db.collection("members").document("roster_${System.currentTimeMillis()}")
        docRef.set(
            mapOf(
                "teamId" to GETRO_TEAM_ID,
                "userId" to docRef.id,
                "displayName" to safeName,
                "role" to role.name,
                "status" to MemberStatus.ACTIVE.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "members")
        Result.failure(e)
    }

    suspend fun setShutdownState(active: Boolean, reason: String): Result<Unit> = try {
        val uid = requireUserId()
        val ref = db.collection("teamConfig").document(TEAM_CONFIG_DOC_ID)
        val snap = ref.get().await()
        if (snap.exists()) {
            ref.update(
                mapOf(
                    "shutdownActive" to active,
                    "shutdownReason" to reason.trim().take(300),
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            ref.set(
                mapOf(
                    "teamId" to GETRO_TEAM_ID,
                    "shutdownActive" to active,
                    "shutdownReason" to reason.trim().take(300),
                    "voiceChannelActive" to false,
                    "voiceTopic" to "Hardware Sync Room",
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "teamConfig/$TEAM_CONFIG_DOC_ID")
        Result.failure(e)
    }

    suspend fun setVoiceChannelState(active: Boolean, topic: String): Result<Unit> = try {
        val uid = requireUserId()
        val ref = db.collection("teamConfig").document(TEAM_CONFIG_DOC_ID)
        val snap = ref.get().await()
        if (snap.exists()) {
            ref.update(
                mapOf(
                    "voiceChannelActive" to active,
                    "voiceTopic" to topic.trim().ifBlank { "Hardware Sync Room" }.take(120),
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            ref.set(
                mapOf(
                    "teamId" to GETRO_TEAM_ID,
                    "shutdownActive" to false,
                    "shutdownReason" to "",
                    "voiceChannelActive" to active,
                    "voiceTopic" to topic.trim().ifBlank { "Hardware Sync Room" }.take(120),
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "teamConfig/$TEAM_CONFIG_DOC_ID")
        Result.failure(e)
    }
}
