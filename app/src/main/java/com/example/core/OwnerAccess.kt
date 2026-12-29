package com.example.core

import android.content.Context
import com.example.data.TeamRole
import java.security.MessageDigest

private const val SESSION_PREFS = "getro_prefs"
private const val KEY_DISPLAY_NAME = "pending_display_name"
private const val KEY_ROLE = "active_role"

// SHA-256 digest of the normalized Owner Code (uppercase, single-spaced).
private const val OWNER_CODE_SHA256 =
    "3c168e1c4f17a52f6dafd34ff5c8988d2f0ec7fd48d3fcb7eec81dc519a32b75"

const val MEMBER_WEEKLY_UPLOAD_LIMIT = 5
const val WEEK_MILLIS = 7L * 24L * 60L * 60L * 1000L

data class LocalSession(
    val displayName: String,
    val role: TeamRole
)

fun verifyOwnerCode(rawInput: String): Boolean {
    val normalized = rawInput.trim().uppercase().replace(Regex("\\s+"), " ")
    if (normalized.isEmpty()) return false
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(normalized.toByteArray(Charsets.UTF_8))
    val actualHex = digest.joinToString("") { "%02x".format(it) }
    return MessageDigest.isEqual(
        actualHex.toByteArray(Charsets.UTF_8),
        OWNER_CODE_SHA256.toByteArray(Charsets.UTF_8)
    )
}

fun localUserIdFor(displayName: String, role: TeamRole): String {
    if (role == TeamRole.OWNER) return "local_owner"
    val slug = displayName.trim().lowercase()
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .take(40)
        .ifBlank { "member" }
    return "member_$slug"
}

fun saveLocalSession(context: Context, rawName: String, role: TeamRole) {
    val cleanName = rawName.trim().take(80)
    if (cleanName.isBlank()) return
    context.applicationContext
        .getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_DISPLAY_NAME, cleanName)
        .putString(KEY_ROLE, role.name)
        .apply()
}

fun getLocalSession(context: Context): LocalSession? {
    val prefs = context.applicationContext
        .getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
    val name = prefs.getString(KEY_DISPLAY_NAME, null)
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?.take(80) ?: return null
    val role = TeamRole.safeParse(prefs.getString(KEY_ROLE, TeamRole.MEMBER.name))
    // Restrict saved session role strictly to MEMBER or OWNER
    val resolvedRole = if (role == TeamRole.OWNER) TeamRole.OWNER else TeamRole.MEMBER
    return LocalSession(displayName = name, role = resolvedRole)
}

fun clearLocalSession(context: Context) {
    context.applicationContext
        .getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
        .edit()
        .remove(KEY_DISPLAY_NAME)
        .remove(KEY_ROLE)
        .apply()
}
