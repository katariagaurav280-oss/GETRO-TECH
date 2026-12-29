package com.example.ui.team

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.verifyOwnerCode
import com.example.data.MemberStatus
import com.example.data.TeamConfig
import com.example.data.TeamMember
import com.example.data.TeamRole
import com.example.data.UiState
import com.example.ui.components.GetroCard
import com.example.ui.components.RoleBadge
import com.example.ui.components.TechHeaderBar
import com.example.ui.theme.GetroAmber
import com.example.ui.theme.GetroBorder
import com.example.ui.theme.GetroCrimson
import com.example.ui.theme.GetroCrimsonDim
import com.example.ui.theme.GetroCyan
import com.example.ui.theme.GetroCyanDim
import com.example.ui.theme.GetroEmerald
import com.example.ui.theme.GetroPureBlack
import com.example.ui.theme.GetroSurfaceElevated
import com.example.ui.theme.GetroTextMuted
import com.example.ui.theme.GetroTextSecondary

@Composable
fun TeamAdminScreen(
    membersState: UiState<List<TeamMember>>,
    teamConfig: TeamConfig,
    currentRole: TeamRole,
    currentUserId: String,
    currentDisplayName: String,
    onSetRole: (String, TeamRole) -> Unit,
    onSetStatus: (String, MemberStatus) -> Unit,
    onSetShutdown: (Boolean, String) -> Unit,
    onUnlockOwner: () -> Unit,
    onSignOut: () -> Unit
) {
    val isOwner = currentRole == TeamRole.OWNER
    val isCoLeader = currentRole == TeamRole.CO_LEADER
    var showShutdownDialog by remember { mutableStateOf(false) }
    var showOwnerCodeDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TechHeaderBar(
            title = "Team & Access",
            subtitle = "Role Hierarchy & Shutdown Lockout",
            role = currentRole
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Current User Status Card
            item {
                GetroCard(modifier = Modifier.fillMaxWidth(), borderColor = GetroCyan.copy(alpha = 0.4f)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ACTIVE PROFILE", style = MaterialTheme.typography.labelSmall, color = GetroTextMuted)
                            Text(currentDisplayName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(4.dp))
                            RoleBadge(role = currentRole)
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            border = BorderStroke(1.dp, GetroBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = GetroTextSecondary),
                            modifier = Modifier.height(48.dp).testTag("team_sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Switch")
                        }
                    }
                }
            }

            // Owner Code unlock card for Members
            if (!isOwner) {
                item {
                    GetroCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = GetroAmber.copy(alpha = 0.5f),
                        containerColor = GetroSurfaceElevated
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "OWNER CONTROLS LOCKED",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = GetroAmber
                                )
                                Text(
                                    "Enter the Owner Code to unlock full admin controls.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GetroTextSecondary
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = { showOwnerCodeDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = GetroAmber, contentColor = GetroPureBlack),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp).testTag("team_owner_code_button")
                            ) {
                                Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Owner Code")
                            }
                        }
                    }
                }
            }

            // Owner-Only Remote Shutdown Killswitch
            if (isOwner) {
                item {
                    GetroCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = if (teamConfig.shutdownActive) GetroCrimson else GetroBorder,
                        containerColor = if (teamConfig.shutdownActive) GetroCrimsonDim.copy(alpha = 0.55f) else GetroSurfaceElevated
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.PowerSettingsNew,
                                    contentDescription = null,
                                    tint = if (teamConfig.shutdownActive) GetroCrimson else GetroAmber,
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "REMOTE SHUTDOWN LOCKOUT",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (teamConfig.shutdownActive) GetroCrimson else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (teamConfig.shutdownActive) "ACTIVE — All non-Owner users see the removal lockout screen."
                                        else "Lock all Co-Leaders & Members out instantly.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GetroTextSecondary
                                    )
                                }
                            }
                            Switch(
                                checked = teamConfig.shutdownActive,
                                onCheckedChange = { enable ->
                                    if (enable) showShutdownDialog = true
                                    else onSetShutdown(false, "")
                                },
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = GetroCrimson,
                                    checkedThumbColor = GetroPureBlack
                                ),
                                modifier = Modifier.testTag("owner_shutdown_switch")
                            )
                        }
                    }
                }
            }

            // Role Permission Legend
            item {
                GetroCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = GetroCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ACCESS RULES", style = MaterialTheme.typography.labelMedium, color = GetroCyan)
                        }
                        Text("• Owner: Unlimited uploads, files, updates, roles & shutdown.", style = MaterialTheme.typography.bodySmall, color = GetroTextSecondary)
                        Text("• Co-Leader: Tasks, updates, roll & Member status. Cannot touch Owner.", style = MaterialTheme.typography.bodySmall, color = GetroTextSecondary)
                        Text("• Member: 5 uploads/week max, AI-verified phone photos, self-attendance.", style = MaterialTheme.typography.bodySmall, color = GetroTextSecondary)
                    }
                }
            }

            item {
                Text("TEAM ROSTER", style = MaterialTheme.typography.labelMedium, color = GetroTextMuted)
            }

            when (membersState) {
                UiState.Loading -> item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) {
                        CircularProgressIndicator(color = GetroCyan)
                    }
                }
                is UiState.Error -> item {
                    Text(membersState.message, color = GetroCrimson)
                }
                is UiState.Success -> {
                    items(membersState.data, key = { it.userId }) { member ->
                        val isTargetOwner = member.parsedRole == TeamRole.OWNER
                        val isSelf = member.userId == currentUserId
                        val canChangeRole = isOwner && !isSelf && !isTargetOwner
                        val canToggleStatus = (isOwner && !isSelf && !isTargetOwner) ||
                            (isCoLeader && member.parsedRole == TeamRole.MEMBER)

                        GetroCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = if (member.parsedStatus == MemberStatus.REMOVED) GetroCrimson.copy(alpha = 0.55f) else GetroBorder
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = member.displayName + if (isSelf) " (You)" else "",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (member.parsedStatus == MemberStatus.REMOVED) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(GetroCrimsonDim)
                                                    .border(1.dp, GetroCrimson.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                                            ) {
                                                Text("REMOVED", style = MaterialTheme.typography.labelSmall, color = GetroCrimson)
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    RoleBadge(role = member.parsedRole)
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (canChangeRole) {
                                        val nextRole = if (member.parsedRole == TeamRole.CO_LEADER) TeamRole.MEMBER else TeamRole.CO_LEADER
                                        IconButton(onClick = { onSetRole(member.userId, nextRole) }) {
                                            Icon(
                                                imageVector = if (nextRole == TeamRole.CO_LEADER) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                                                contentDescription = if (nextRole == TeamRole.CO_LEADER) "Promote to Co-Leader" else "Demote to Member",
                                                tint = if (nextRole == TeamRole.CO_LEADER) GetroAmber else GetroTextSecondary
                                            )
                                        }
                                    }
                                    if (canToggleStatus) {
                                        val isRemoved = member.parsedStatus == MemberStatus.REMOVED
                                        IconButton(
                                            onClick = {
                                                onSetStatus(
                                                    member.userId,
                                                    if (isRemoved) MemberStatus.ACTIVE else MemberStatus.REMOVED
                                                )
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (isRemoved) Icons.Filled.Restore else Icons.Filled.Block,
                                                contentDescription = if (isRemoved) "Restore Access" else "Remove & Lock Out",
                                                tint = if (isRemoved) GetroEmerald else GetroCrimson
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showShutdownDialog) {
        var reason by remember { mutableStateOf("Scheduled maintenance by Owner.") }
        AlertDialog(
            onDismissRequest = { showShutdownDialog = false },
            containerColor = GetroSurfaceElevated,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = GetroCrimson)
                    Spacer(Modifier.width(8.dp))
                    Text("Activate Shutdown?", color = GetroCrimson)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Every non-Owner member will immediately see the lockout screen until you switch Shutdown back off.")
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(300) },
                        label = { Text("Reason note") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetShutdown(true, reason)
                        showShutdownDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GetroCrimson, contentColor = GetroPureBlack)
                ) { Text("Shut Down") }
            },
            dismissButton = {
                TextButton(onClick = { showShutdownDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showOwnerCodeDialog) {
        var codeInput by remember { mutableStateOf("") }
        var showCode by remember { mutableStateOf(false) }
        var codeErr by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showOwnerCodeDialog = false },
            containerColor = GetroSurfaceElevated,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Key, contentDescription = null, tint = GetroAmber)
                    Spacer(Modifier.width(8.dp))
                    Text("Enter Owner Code", color = GetroAmber)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Unlock Owner controls, unlimited uploads, role management, and shutdown.")
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = {
                            codeInput = it.take(40)
                            if (codeErr != null) codeErr = null
                        },
                        label = { Text("Owner Code") },
                        singleLine = true,
                        isError = codeErr != null,
                        supportingText = if (codeErr != null) {
                            { Text(codeErr ?: "", color = GetroCrimson) }
                        } else null,
                        visualTransformation = if (showCode) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showCode = !showCode }) {
                                Icon(
                                    imageVector = if (showCode) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showCode) "Hide code" else "Show code"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("team_owner_code_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (verifyOwnerCode(codeInput)) {
                            showOwnerCodeDialog = false
                            onUnlockOwner()
                        } else {
                            codeErr = "Incorrect Owner Code. Try again."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GetroAmber, contentColor = GetroPureBlack)
                ) { Text("Unlock") }
            },
            dismissButton = {
                TextButton(onClick = { showOwnerCodeDialog = false }) { Text("Cancel") }
            }
        )
    }
}
