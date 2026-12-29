package com.example.ui.attendance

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.MemberStatus
import com.example.data.TeamMember
import com.example.data.TeamRole
import com.example.data.UiState
import com.example.ui.components.GetroCard
import com.example.ui.components.MetricPill
import com.example.ui.components.RoleBadge
import com.example.ui.components.TechEmptyState
import com.example.ui.components.TechHeaderBar
import com.example.ui.theme.GetroBorder
import com.example.ui.theme.GetroCrimson
import com.example.ui.theme.GetroCrimsonDim
import com.example.ui.theme.GetroCyan
import com.example.ui.theme.GetroEmerald
import com.example.ui.theme.GetroEmeraldDim
import com.example.ui.theme.GetroPureBlack
import com.example.ui.theme.GetroSurfaceElevated
import com.example.ui.theme.GetroTextMuted
import com.example.ui.theme.GetroTextSecondary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun AttendanceScreen(
    membersState: UiState<List<TeamMember>>,
    attendanceState: UiState<List<AttendanceRecord>>,
    currentRole: TeamRole,
    currentUserId: String,
    onMarkAttendance: (String, TeamMember, AttendanceStatus) -> Unit,
    onAddRosterStudent: (String) -> Unit
) {
    val isLeader = currentRole == TeamRole.OWNER || currentRole == TeamRole.CO_LEADER
    var dayOffset by remember { mutableIntStateOf(0) }
    var showAddStudent by remember { mutableStateOf(false) }

    val (dateKey, dateLabel) = remember(dayOffset) {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, dayOffset)
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val labelFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
        Pair(keyFmt.format(cal.time), labelFmt.format(cal.time))
    }

    val members = (membersState as? UiState.Success)?.data
        ?.filter { it.parsedStatus == MemberStatus.ACTIVE }.orEmpty()
    val records = (attendanceState as? UiState.Success)?.data
        ?.filter { it.dateKey == dateKey }
        ?.associateBy { it.memberUid }.orEmpty()

    val presentCount = records.values.count { it.parsedStatus == AttendanceStatus.PRESENT }
    val absentCount = records.values.count { it.parsedStatus == AttendanceStatus.ABSENT }
    val ratePct = if (members.isNotEmpty()) (presentCount * 100) / members.size else 0

    Column(modifier = Modifier.fillMaxSize()) {
        TechHeaderBar(
            title = "Attendance",
            subtitle = if (isLeader) "Tap P / A to log daily team roll" else "Mark your own Present / Absent roll",
            role = currentRole,
            trailing = if (currentRole == TeamRole.OWNER) {
                {
                    IconButton(
                        onClick = { showAddStudent = true },
                        modifier = Modifier.testTag("attendance_add_student_button")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = "Add Student to Roster", tint = GetroCyan)
                    }
                }
            } else null
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Date Stepper Card
            GetroCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { dayOffset -= 1 }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous day", tint = GetroCyan)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { dayOffset = 0 }.padding(8.dp)
                    ) {
                        Icon(Icons.Filled.Today, contentDescription = null, tint = GetroCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(dateLabel, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                if (dayOffset == 0) "TODAY • $dateKey" else dateKey,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (dayOffset == 0) GetroEmerald else GetroTextMuted
                            )
                        }
                    }
                    IconButton(onClick = { if (dayOffset < 0) dayOffset += 1 }) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next day",
                            tint = if (dayOffset < 0) GetroCyan else GetroBorder
                        )
                    }
                }
            }

            // Summary KPIs
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricPill("Present", "$presentCount", GetroEmerald, Modifier.weight(1f))
                MetricPill("Absent", "$absentCount", GetroCrimson, Modifier.weight(1f))
                MetricPill("Rate", "$ratePct%", GetroCyan, Modifier.weight(1f))
            }

            when (membersState) {
                UiState.Loading -> Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) {
                    CircularProgressIndicator(color = GetroCyan)
                }
                is UiState.Error -> Text(membersState.message, color = GetroCrimson)
                is UiState.Success -> {
                    if (members.isEmpty()) {
                        TechEmptyState(
                            icon = Icons.Filled.Today,
                            title = "No Active Roster",
                            body = "Members appear here as they sign in, or Owner can add students manually."
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(members, key = { it.userId }) { member ->
                                val status = records[member.userId]?.parsedStatus
                                val isSelf = member.userId == currentUserId
                                AttendanceRowCard(
                                    member = member,
                                    isSelf = isSelf,
                                    status = status,
                                    canEdit = isLeader || isSelf,
                                    onMark = { newStatus -> onMarkAttendance(dateKey, member, newStatus) }
                                )
                            }
                            item { Spacer(Modifier.height(16.dp)) }
                        }
                    }
                }
            }
        }
    }

    if (showAddStudent) {
        var studentName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddStudent = false },
            containerColor = GetroSurfaceElevated,
            title = { Text("Add Team Student", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = studentName,
                    onValueChange = { studentName = it.take(80) },
                    label = { Text("Student name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddRosterStudent(studentName)
                        showAddStudent = false
                    },
                    enabled = studentName.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = GetroCyan, contentColor = GetroPureBlack)
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddStudent = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AttendanceRowCard(
    member: TeamMember,
    isSelf: Boolean,
    status: AttendanceStatus?,
    canEdit: Boolean,
    onMark: (AttendanceStatus) -> Unit
) {
    GetroCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = when {
            status == AttendanceStatus.PRESENT -> GetroEmerald.copy(alpha = 0.45f)
            status == AttendanceStatus.ABSENT -> GetroCrimson.copy(alpha = 0.45f)
            isSelf -> GetroCyan.copy(alpha = 0.55f)
            else -> GetroBorder
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isSelf) "${member.displayName} (You)" else member.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isSelf) GetroCyan else MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                RoleBadge(role = member.parsedRole)
            }

            if (canEdit) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val isP = status == AttendanceStatus.PRESENT
                    val isA = status == AttendanceStatus.ABSENT
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isP) GetroEmerald else GetroEmeraldDim.copy(alpha = 0.6f))
                            .border(1.dp, GetroEmerald, RoundedCornerShape(10.dp))
                            .clickable { onMark(AttendanceStatus.PRESENT) }
                            .testTag("att_present_${member.userId}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = "Mark Present",
                            tint = if (isP) GetroPureBlack else GetroEmerald,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isA) GetroCrimson else GetroCrimsonDim.copy(alpha = 0.6f))
                            .border(1.dp, GetroCrimson, RoundedCornerShape(10.dp))
                            .clickable { onMark(AttendanceStatus.ABSENT) }
                            .testTag("att_absent_${member.userId}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Mark Absent",
                            tint = if (isA) GetroPureBlack else GetroCrimson,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            } else {
                Text(
                    text = status?.name ?: "UNMARKED",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = when (status) {
                        AttendanceStatus.PRESENT -> GetroEmerald
                        AttendanceStatus.ABSENT -> GetroCrimson
                        null -> GetroTextMuted
                    }
                )
            }
        }
    }
}
