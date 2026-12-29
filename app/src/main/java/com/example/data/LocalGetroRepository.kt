package com.example.data

import com.example.core.MEMBER_WEEKLY_UPLOAD_LIMIT
import com.example.core.WEEK_MILLIS
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID

private const val COL_MEMBERS = "members"
private const val COL_CONFIG = "teamConfig"
private const val COL_DESIGNS = "designs"
private const val COL_MESSAGES = "messages"
private const val COL_UPDATES = "updates"
private const val COL_ATTENDANCE = "attendance"
private const val COL_VOICE = "voiceParticipants"
private const val COL_UPLOADS = "uploadLogs"

class LocalGetroRepository(private val dao: LocalRecordDao) {

    // --- SESSION BOOTSTRAP (MEMBER vs OWNER, NO ACCOUNT PICKER) ---
    suspend fun ensureLocalSession(
        userId: String,
        displayName: String,
        requestedRole: TeamRole
    ): Result<TeamMember> = try {
        val safeName = displayName.trim().ifBlank { "Builder" }.take(80)
        val now = System.currentTimeMillis()
        val existingMember = dao.getById(COL_MEMBERS, userId)?.let { parseMember(it) }
        val member = when {
            requestedRole == TeamRole.OWNER -> {
                TeamMember(
                    id = userId,
                    teamId = GETRO_TEAM_ID,
                    userId = userId,
                    displayName = safeName,
                    role = TeamRole.OWNER.name,
                    status = MemberStatus.ACTIVE.name,
                    createdAt = existingMember?.createdAt ?: Timestamp(Date(now)),
                    updatedAt = Timestamp(Date(now))
                )
            }
            existingMember == null -> {
                TeamMember(
                    id = userId,
                    teamId = GETRO_TEAM_ID,
                    userId = userId,
                    displayName = safeName,
                    role = TeamRole.MEMBER.name,
                    status = MemberStatus.ACTIVE.name,
                    createdAt = Timestamp(Date(now)),
                    updatedAt = Timestamp(Date(now))
                )
            }
            else -> {
                // Preserve Owner-assigned role (e.g., CO_LEADER) and REMOVED lockout status!
                existingMember.copy(
                    displayName = safeName,
                    updatedAt = Timestamp(Date(now))
                )
            }
        }
        dao.upsert(LocalRecordEntity(COL_MEMBERS, userId, memberToJson(member, now), now))

        if (dao.getById(COL_CONFIG, TEAM_CONFIG_DOC_ID) == null) {
            val defaultConfig = TeamConfig(
                id = TEAM_CONFIG_DOC_ID,
                teamId = GETRO_TEAM_ID,
                shutdownActive = false,
                shutdownReason = "",
                voiceChannelActive = false,
                voiceTopic = "Hardware Sync Room",
                updatedBy = userId,
                updatedAt = Timestamp(Date(now))
            )
            dao.upsert(LocalRecordEntity(COL_CONFIG, TEAM_CONFIG_DOC_ID, configToJson(defaultConfig, now), now))
        }
        Result.success(member)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- REACTIVE OBSERVERS ---
    fun observeMyMember(uid: String): Flow<TeamMember?> =
        dao.observeById(COL_MEMBERS, uid).map { entity -> entity?.let(::parseMember) }

    fun observeTeamConfig(): Flow<TeamConfig> =
        dao.observeById(COL_CONFIG, TEAM_CONFIG_DOC_ID).map { entity ->
            entity?.let(::parseConfig) ?: TeamConfig()
        }

    fun observeMembers(): Flow<List<TeamMember>> =
        dao.observeCollection(COL_MEMBERS).map { list ->
            list.mapNotNull(::parseMember).sortedWith(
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

    fun observeDesigns(): Flow<List<PhoneDesign>> =
        dao.observeCollection(COL_DESIGNS).map { list ->
            list.mapNotNull(::parseDesign)
                .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeMessages(): Flow<List<ChatMessage>> =
        dao.observeCollection(COL_MESSAGES).map { list ->
            list.mapNotNull(::parseMessage)
                .sortedBy { it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeUpdates(): Flow<List<TeamUpdate>> =
        dao.observeCollection(COL_UPDATES).map { list ->
            list.mapNotNull(::parseUpdate)
                .sortedWith(
                    compareByDescending<TeamUpdate> { it.pinned }
                        .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                )
        }

    fun observeAttendance(): Flow<List<AttendanceRecord>> =
        dao.observeCollection(COL_ATTENDANCE).map { list ->
            list.mapNotNull(::parseAttendance)
        }

    fun observeVoiceParticipants(): Flow<List<VoiceParticipant>> =
        dao.observeCollection(COL_VOICE).map { list ->
            list.mapNotNull(::parseVoiceParticipant).sortedBy { it.displayName.lowercase() }
        }

    fun observeWeeklyUploadCount(userId: String): Flow<Int> =
        dao.observeById(COL_UPLOADS, userId).map { entity ->
            if (entity == null) 0 else parseRecentUploadTimestamps(entity.payloadJson).size
        }

    suspend fun getWeeklyUploadCount(userId: String): Int {
        val entity = dao.getById(COL_UPLOADS, userId) ?: return 0
        return parseRecentUploadTimestamps(entity.payloadJson).size
    }

    suspend fun tryConsumeMemberUpload(userId: String, role: TeamRole): Boolean {
        if (role != TeamRole.MEMBER) return true
        val now = System.currentTimeMillis()
        val existing = dao.getById(COL_UPLOADS, userId)
        val recent = if (existing == null) mutableListOf() else parseRecentUploadTimestamps(existing.payloadJson, now).toMutableList()
        if (recent.size >= MEMBER_WEEKLY_UPLOAD_LIMIT) {
            return false
        }
        recent.add(now)
        val json = JSONObject().apply {
            put("timestamps", JSONArray(recent))
        }.toString()
        dao.upsert(LocalRecordEntity(COL_UPLOADS, userId, json, now))
        return true
    }

    private fun parseRecentUploadTimestamps(json: String, nowMs: Long = System.currentTimeMillis()): List<Long> =
        runCatching {
            val cutoff = nowMs - WEEK_MILLIS
            val arr = JSONObject(json).optJSONArray("timestamps") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val ts = arr.optLong(i, 0L)
                    if (ts >= cutoff) add(ts)
                }
            }
        }.getOrDefault(emptyList())

    // --- DESIGN STUDIO ---
    suspend fun saveDesign(userId: String, design: PhoneDesign, authorName: String): Result<Unit> = try {
        val calc = PhoneCatalog.recalculateMetrics(design)
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val saved = calc.copy(
            id = id,
            teamId = GETRO_TEAM_ID,
            userId = userId,
            authorName = authorName.take(80),
            name = calc.name.trim().ifBlank { "Getro Prototype" }.take(60),
            createdAt = Timestamp(Date(now)),
            updatedAt = Timestamp(Date(now))
        )
        dao.upsert(LocalRecordEntity(COL_DESIGNS, id, designToJson(saved, now, now), now))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteDesign(designId: String): Result<Unit> = try {
        dao.delete(COL_DESIGNS, designId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- TEAM CHAT ---
    suspend fun sendMessage(
        userId: String,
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
    ): Result<Unit> = try {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val msg = ChatMessage(
            id = id,
            teamId = GETRO_TEAM_ID,
            userId = userId,
            senderName = senderName.take(80),
            senderRole = senderRole.name,
            messageType = messageType.name,
            text = text.trim().take(2000),
            mediaBase64 = mediaBase64?.take(290000),
            mediaLabel = mediaLabel?.take(160),
            mediaMime = mediaMime?.take(80),
            mediaSizeKb = mediaSizeKb?.coerceIn(0L, 500000L),
            voiceDurationSec = voiceDurationSec?.coerceIn(0L, 300L),
            aiVerifiedPhone = aiVerifiedPhone,
            taskCompleted = if (messageType == MessageType.TASK) false else null,
            taskAssignee = taskAssignee?.trim()?.takeIf { it.isNotBlank() }?.take(80),
            createdAt = Timestamp(Date(now)),
            updatedAt = Timestamp(Date(now))
        )
        dao.upsert(LocalRecordEntity(COL_MESSAGES, id, messageToJson(msg, now, now), now))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun toggleTaskCompleted(messageId: String, completed: Boolean): Result<Unit> = try {
        val existing = dao.getById(COL_MESSAGES, messageId) ?: return Result.success(Unit)
        val parsed = parseMessage(existing) ?: return Result.success(Unit)
        val now = System.currentTimeMillis()
        val createdMs = JSONObject(existing.payloadJson).optLong("createdAtMs", now)
        val updated = parsed.copy(taskCompleted = completed, updatedAt = Timestamp(Date(now)))
        dao.upsert(LocalRecordEntity(COL_MESSAGES, messageId, messageToJson(updated, createdMs, now), now))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteMessage(messageId: String): Result<Unit> = try {
        dao.delete(COL_MESSAGES, messageId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- VOICE ROOM ---
    suspend fun joinVoiceRoom(userId: String, displayName: String, role: TeamRole, muted: Boolean): Result<Unit> = try {
        val now = System.currentTimeMillis()
        val participant = VoiceParticipant(
            id = userId,
            teamId = GETRO_TEAM_ID,
            userId = userId,
            displayName = displayName.take(80),
            role = role.name,
            muted = muted,
            updatedAt = Timestamp(Date(now))
        )
        dao.upsert(LocalRecordEntity(COL_VOICE, userId, voiceToJson(participant, now), now))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun leaveVoiceRoom(userId: String): Result<Unit> = try {
        dao.delete(COL_VOICE, userId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- UPDATES ---
    suspend fun postUpdate(
        userId: String,
        authorName: String,
        authorRole: TeamRole,
        title: String,
        body: String,
        category: UpdateCategory,
        pinned: Boolean,
        pdfName: String? = null,
        pdfSizeKb: Long? = null
    ): Result<Unit> = try {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val update = TeamUpdate(
            id = id,
            teamId = GETRO_TEAM_ID,
            userId = userId,
            authorName = authorName.take(80),
            authorRole = authorRole.name,
            title = title.trim().take(120),
            body = body.trim().take(3000),
            category = category.name,
            pinned = pinned,
            pdfName = pdfName?.take(160),
            pdfSizeKb = pdfSizeKb?.coerceIn(0L, 500000L),
            createdAt = Timestamp(Date(now)),
            updatedAt = Timestamp(Date(now))
        )
        dao.upsert(LocalRecordEntity(COL_UPDATES, id, updateToJson(update, now, now), now))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun toggleUpdatePin(updateId: String, pinned: Boolean): Result<Unit> = try {
        val existing = dao.getById(COL_UPDATES, updateId) ?: return Result.success(Unit)
        val parsed = parseUpdate(existing) ?: return Result.success(Unit)
        val now = System.currentTimeMillis()
        val createdMs = JSONObject(existing.payloadJson).optLong("createdAtMs", now)
        val updated = parsed.copy(pinned = pinned, updatedAt = Timestamp(Date(now)))
        dao.upsert(LocalRecordEntity(COL_UPDATES, updateId, updateToJson(updated, createdMs, now), now))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteUpdate(updateId: String): Result<Unit> = try {
        dao.delete(COL_UPDATES, updateId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- ATTENDANCE ---
    suspend fun markAttendance(
        markedByUid: String,
        dateKey: String,
        memberUid: String,
        memberName: String,
        status: AttendanceStatus,
        markedByName: String,
        note: String? = null
    ): Result<Unit> = try {
        val docId = "${dateKey}_${memberUid}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val now = System.currentTimeMillis()
        val record = AttendanceRecord(
            id = docId,
            teamId = GETRO_TEAM_ID,
            dateKey = dateKey,
            memberUid = memberUid.take(128),
            memberName = memberName.take(80),
            status = status.name,
            markedByUid = markedByUid,
            markedByName = markedByName.take(80),
            note = note?.trim()?.takeIf { it.isNotBlank() }?.take(200),
            createdAt = Timestamp(Date(now)),
            updatedAt = Timestamp(Date(now))
        )
        dao.upsert(LocalRecordEntity(COL_ATTENDANCE, docId, attendanceToJson(record, now, now), now))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- TEAM ROSTER & CONFIG ---
    suspend fun updateMemberRole(targetUid: String, newRole: TeamRole): Result<Unit> = try {
        val existing = dao.getById(COL_MEMBERS, targetUid) ?: return Result.success(Unit)
        val parsed = parseMember(existing) ?: return Result.success(Unit)
        val now = System.currentTimeMillis()
        val updated = parsed.copy(role = newRole.name, updatedAt = Timestamp(Date(now)))
        dao.upsert(LocalRecordEntity(COL_MEMBERS, targetUid, memberToJson(updated, now), now))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateMemberStatus(targetUid: String, newStatus: MemberStatus): Result<Unit> = try {
        val existing = dao.getById(COL_MEMBERS, targetUid) ?: return Result.success(Unit)
        val parsed = parseMember(existing) ?: return Result.success(Unit)
        val now = System.currentTimeMillis()
        val updated = parsed.copy(status = newStatus.name, updatedAt = Timestamp(Date(now)))
        dao.upsert(LocalRecordEntity(COL_MEMBERS, targetUid, memberToJson(updated, now), now))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun addRosterStudent(name: String, role: TeamRole = TeamRole.MEMBER): Result<Unit> = try {
        val safeName = name.trim().take(80)
        require(safeName.isNotBlank()) { "Student name cannot be empty." }
        val now = System.currentTimeMillis()
        val id = "roster_$now"
        val member = TeamMember(
            id = id,
            teamId = GETRO_TEAM_ID,
            userId = id,
            displayName = safeName,
            role = role.name,
            status = MemberStatus.ACTIVE.name,
            createdAt = Timestamp(Date(now)),
            updatedAt = Timestamp(Date(now))
        )
        dao.upsert(LocalRecordEntity(COL_MEMBERS, id, memberToJson(member, now), now))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun setShutdownState(userId: String, active: Boolean, reason: String): Result<Unit> = try {
        val current = dao.getById(COL_CONFIG, TEAM_CONFIG_DOC_ID)?.let(::parseConfig) ?: TeamConfig()
        val now = System.currentTimeMillis()
        val updated = current.copy(
            shutdownActive = active,
            shutdownReason = reason.trim().take(300),
            updatedBy = userId,
            updatedAt = Timestamp(Date(now))
        )
        dao.upsert(LocalRecordEntity(COL_CONFIG, TEAM_CONFIG_DOC_ID, configToJson(updated, now), now))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun setVoiceChannelState(userId: String, active: Boolean, topic: String): Result<Unit> = try {
        val current = dao.getById(COL_CONFIG, TEAM_CONFIG_DOC_ID)?.let(::parseConfig) ?: TeamConfig()
        val now = System.currentTimeMillis()
        val updated = current.copy(
            voiceChannelActive = active,
            voiceTopic = topic.trim().ifBlank { "Hardware Sync Room" }.take(120),
            updatedBy = userId,
            updatedAt = Timestamp(Date(now))
        )
        dao.upsert(LocalRecordEntity(COL_CONFIG, TEAM_CONFIG_DOC_ID, configToJson(updated, now), now))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- JSON SERIALIZATION HELPERS ---
    private fun JSONObject.optNullableString(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null

    private fun JSONObject.optNullableLong(key: String): Long? =
        if (has(key) && !isNull(key)) optLong(key) else null

    private fun JSONObject.optNullableBool(key: String): Boolean? =
        if (has(key) && !isNull(key)) optBoolean(key) else null

    private fun memberToJson(m: TeamMember, nowMs: Long): String = JSONObject().apply {
        put("id", m.id)
        put("teamId", m.teamId)
        put("userId", m.userId)
        put("displayName", m.displayName)
        m.photoUrl?.let { put("photoUrl", it) }
        put("role", m.role)
        put("status", m.status)
        put("updatedAtMs", nowMs)
    }.toString()

    private fun parseMember(entity: LocalRecordEntity): TeamMember? = runCatching {
        val o = JSONObject(entity.payloadJson)
        val ts = Timestamp(Date(o.optLong("updatedAtMs", entity.updatedAtMs)))
        TeamMember(
            id = o.optString("id", entity.id),
            teamId = o.optString("teamId", GETRO_TEAM_ID),
            userId = o.optString("userId", entity.id),
            displayName = o.optString("displayName", "Builder"),
            photoUrl = o.optNullableString("photoUrl"),
            role = o.optString("role", TeamRole.MEMBER.name),
            status = o.optString("status", MemberStatus.ACTIVE.name),
            createdAt = ts,
            updatedAt = ts
        )
    }.getOrNull()

    private fun configToJson(c: TeamConfig, nowMs: Long): String = JSONObject().apply {
        put("teamId", c.teamId)
        put("shutdownActive", c.shutdownActive)
        put("shutdownReason", c.shutdownReason)
        put("voiceChannelActive", c.voiceChannelActive)
        put("voiceTopic", c.voiceTopic)
        put("updatedBy", c.updatedBy)
        put("updatedAtMs", nowMs)
    }.toString()

    private fun parseConfig(entity: LocalRecordEntity): TeamConfig? = runCatching {
        val o = JSONObject(entity.payloadJson)
        TeamConfig(
            id = TEAM_CONFIG_DOC_ID,
            teamId = o.optString("teamId", GETRO_TEAM_ID),
            shutdownActive = o.optBoolean("shutdownActive", false),
            shutdownReason = o.optString("shutdownReason", ""),
            voiceChannelActive = o.optBoolean("voiceChannelActive", false),
            voiceTopic = o.optString("voiceTopic", "Hardware Sync Room"),
            updatedBy = o.optString("updatedBy", ""),
            updatedAt = Timestamp(Date(o.optLong("updatedAtMs", entity.updatedAtMs)))
        )
    }.getOrNull()

    private fun designToJson(d: PhoneDesign, createdMs: Long, updatedMs: Long): String = JSONObject().apply {
        put("id", d.id)
        put("teamId", d.teamId)
        put("userId", d.userId)
        put("authorName", d.authorName)
        put("name", d.name)
        put("chassisMaterial", d.chassisMaterial)
        put("frameEdge", d.frameEdge)
        put("colorway", d.colorway)
        put("glyphPattern", d.glyphPattern)
        put("displayPanel", d.displayPanel)
        put("displaySize", d.displaySize)
        put("refreshRate", d.refreshRate)
        put("bezelStyle", d.bezelStyle)
        put("cutoutStyle", d.cutoutStyle)
        put("motherboard", d.motherboard)
        put("ram", d.ram)
        put("battery", d.battery)
        put("storage", d.storage)
        put("cameras", d.cameras)
        put("processor", d.processor)
        put("cooling", d.cooling)
        put("speakers", d.speakers)
        put("sensors", d.sensors)
        put("connectors", d.connectors)
        put("estimatedWeightG", d.estimatedWeightG)
        put("estimatedCostUsd", d.estimatedCostUsd)
        put("thermalScore", d.thermalScore)
        put("createdAtMs", createdMs)
        put("updatedAtMs", updatedMs)
    }.toString()

    private fun parseDesign(entity: LocalRecordEntity): PhoneDesign? = runCatching {
        val o = JSONObject(entity.payloadJson)
        val created = Timestamp(Date(o.optLong("createdAtMs", entity.updatedAtMs)))
        val updated = Timestamp(Date(o.optLong("updatedAtMs", entity.updatedAtMs)))
        PhoneDesign(
            id = o.optString("id", entity.id),
            teamId = o.optString("teamId", GETRO_TEAM_ID),
            userId = o.optString("userId", ""),
            authorName = o.optString("authorName", "Builder"),
            name = o.optString("name", "Getro One Prototype"),
            chassisMaterial = o.optString("chassisMaterial", "Titanium Grade 5"),
            frameEdge = o.optString("frameEdge", "Flat Machined"),
            colorway = o.optString("colorway", "Obsidian Cyan"),
            glyphPattern = o.optString("glyphPattern", "Tri-Segment Pulse"),
            displayPanel = o.optString("displayPanel", "LTPO AMOLED"),
            displaySize = o.optString("displaySize", "6.7 in"),
            refreshRate = o.optString("refreshRate", "120 Hz"),
            bezelStyle = o.optString("bezelStyle", "Ultra-Slim 1.1mm"),
            cutoutStyle = o.optString("cutoutStyle", "Punch-Hole"),
            motherboard = o.optString("motherboard", "Cobalt Dual-Layer PCB"),
            ram = o.optString("ram", "16GB LPDDR5X"),
            battery = o.optString("battery", "5500mAh Si-Carbon"),
            storage = o.optString("storage", "512GB UFS 4.0"),
            cameras = o.optString("cameras", "Triple 50MP Ring"),
            processor = o.optString("processor", "Getro Neural X1"),
            cooling = o.optString("cooling", "Vapor Chamber Pro"),
            speakers = o.optString("speakers", "Dual Stereo Cavity"),
            sensors = o.optString("sensors", "LiDAR + Thermal IR"),
            connectors = o.optString("connectors", "USB-C 3.2 + MagDock"),
            estimatedWeightG = o.optLong("estimatedWeightG", 194L),
            estimatedCostUsd = o.optLong("estimatedCostUsd", 615L),
            thermalScore = o.optLong("thermalScore", 91L),
            createdAt = created,
            updatedAt = updated
        )
    }.getOrNull()

    private fun messageToJson(m: ChatMessage, createdMs: Long, updatedMs: Long): String = JSONObject().apply {
        put("id", m.id)
        put("teamId", m.teamId)
        put("userId", m.userId)
        put("senderName", m.senderName)
        put("senderRole", m.senderRole)
        put("messageType", m.messageType)
        put("text", m.text)
        m.mediaBase64?.let { put("mediaBase64", it) }
        m.mediaLabel?.let { put("mediaLabel", it) }
        m.mediaMime?.let { put("mediaMime", it) }
        m.mediaSizeKb?.let { put("mediaSizeKb", it) }
        m.voiceDurationSec?.let { put("voiceDurationSec", it) }
        m.aiVerifiedPhone?.let { put("aiVerifiedPhone", it) }
        m.taskCompleted?.let { put("taskCompleted", it) }
        m.taskAssignee?.let { put("taskAssignee", it) }
        put("createdAtMs", createdMs)
        put("updatedAtMs", updatedMs)
    }.toString()

    private fun parseMessage(entity: LocalRecordEntity): ChatMessage? = runCatching {
        val o = JSONObject(entity.payloadJson)
        val created = Timestamp(Date(o.optLong("createdAtMs", entity.updatedAtMs)))
        val updated = Timestamp(Date(o.optLong("updatedAtMs", entity.updatedAtMs)))
        ChatMessage(
            id = o.optString("id", entity.id),
            teamId = o.optString("teamId", GETRO_TEAM_ID),
            userId = o.optString("userId", ""),
            senderName = o.optString("senderName", "Builder"),
            senderRole = o.optString("senderRole", TeamRole.MEMBER.name),
            messageType = o.optString("messageType", MessageType.TEXT.name),
            text = o.optString("text", ""),
            mediaBase64 = o.optNullableString("mediaBase64"),
            mediaLabel = o.optNullableString("mediaLabel"),
            mediaMime = o.optNullableString("mediaMime"),
            mediaSizeKb = o.optNullableLong("mediaSizeKb"),
            voiceDurationSec = o.optNullableLong("voiceDurationSec"),
            aiVerifiedPhone = o.optNullableBool("aiVerifiedPhone"),
            taskCompleted = o.optNullableBool("taskCompleted"),
            taskAssignee = o.optNullableString("taskAssignee"),
            createdAt = created,
            updatedAt = updated
        )
    }.getOrNull()

    private fun updateToJson(u: TeamUpdate, createdMs: Long, updatedMs: Long): String = JSONObject().apply {
        put("id", u.id)
        put("teamId", u.teamId)
        put("userId", u.userId)
        put("authorName", u.authorName)
        put("authorRole", u.authorRole)
        put("title", u.title)
        put("body", u.body)
        put("category", u.category)
        put("pinned", u.pinned)
        u.pdfName?.let { put("pdfName", it) }
        u.pdfSizeKb?.let { put("pdfSizeKb", it) }
        put("createdAtMs", createdMs)
        put("updatedAtMs", updatedMs)
    }.toString()

    private fun parseUpdate(entity: LocalRecordEntity): TeamUpdate? = runCatching {
        val o = JSONObject(entity.payloadJson)
        val created = Timestamp(Date(o.optLong("createdAtMs", entity.updatedAtMs)))
        val updated = Timestamp(Date(o.optLong("updatedAtMs", entity.updatedAtMs)))
        TeamUpdate(
            id = o.optString("id", entity.id),
            teamId = o.optString("teamId", GETRO_TEAM_ID),
            userId = o.optString("userId", ""),
            authorName = o.optString("authorName", "Builder"),
            authorRole = o.optString("authorRole", TeamRole.OWNER.name),
            title = o.optString("title", ""),
            body = o.optString("body", ""),
            category = o.optString("category", UpdateCategory.OFFICIAL.name),
            pinned = o.optBoolean("pinned", false),
            pdfName = o.optNullableString("pdfName"),
            pdfSizeKb = o.optNullableLong("pdfSizeKb"),
            createdAt = created,
            updatedAt = updated
        )
    }.getOrNull()

    private fun attendanceToJson(a: AttendanceRecord, createdMs: Long, updatedMs: Long): String = JSONObject().apply {
        put("id", a.id)
        put("teamId", a.teamId)
        put("dateKey", a.dateKey)
        put("memberUid", a.memberUid)
        put("memberName", a.memberName)
        put("status", a.status)
        put("markedByUid", a.markedByUid)
        put("markedByName", a.markedByName)
        a.note?.let { put("note", it) }
        put("createdAtMs", createdMs)
        put("updatedAtMs", updatedMs)
    }.toString()

    private fun parseAttendance(entity: LocalRecordEntity): AttendanceRecord? = runCatching {
        val o = JSONObject(entity.payloadJson)
        val created = Timestamp(Date(o.optLong("createdAtMs", entity.updatedAtMs)))
        val updated = Timestamp(Date(o.optLong("updatedAtMs", entity.updatedAtMs)))
        AttendanceRecord(
            id = o.optString("id", entity.id),
            teamId = o.optString("teamId", GETRO_TEAM_ID),
            dateKey = o.optString("dateKey", ""),
            memberUid = o.optString("memberUid", ""),
            memberName = o.optString("memberName", ""),
            status = o.optString("status", AttendanceStatus.PRESENT.name),
            markedByUid = o.optString("markedByUid", ""),
            markedByName = o.optString("markedByName", ""),
            note = o.optNullableString("note"),
            createdAt = created,
            updatedAt = updated
        )
    }.getOrNull()

    private fun voiceToJson(v: VoiceParticipant, updatedMs: Long): String = JSONObject().apply {
        put("id", v.id)
        put("teamId", v.teamId)
        put("userId", v.userId)
        put("displayName", v.displayName)
        put("role", v.role)
        put("muted", v.muted)
        put("updatedAtMs", updatedMs)
    }.toString()

    private fun parseVoiceParticipant(entity: LocalRecordEntity): VoiceParticipant? = runCatching {
        val o = JSONObject(entity.payloadJson)
        VoiceParticipant(
            id = o.optString("id", entity.id),
            teamId = o.optString("teamId", GETRO_TEAM_ID),
            userId = o.optString("userId", entity.id),
            displayName = o.optString("displayName", "Builder"),
            role = o.optString("role", TeamRole.MEMBER.name),
            muted = o.optBoolean("muted", false),
            updatedAt = Timestamp(Date(o.optLong("updatedAtMs", entity.updatedAtMs)))
        )
    }.getOrNull()
}
