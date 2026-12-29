package com.example.ui.updates

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.TeamRole
import com.example.data.TeamUpdate
import com.example.data.UiState
import com.example.data.UpdateCategory
import com.example.ui.components.GetroCard
import com.example.ui.components.RoleBadge
import com.example.ui.components.TechEmptyState
import com.example.ui.components.TechHeaderBar
import com.example.ui.theme.GetroAmber
import com.example.ui.theme.GetroAmberDim
import com.example.ui.theme.GetroBorder
import com.example.ui.theme.GetroCyan
import com.example.ui.theme.GetroCyanDim
import com.example.ui.theme.GetroObsidian
import com.example.ui.theme.GetroPureBlack
import com.example.ui.theme.GetroSurfaceElevated
import com.example.ui.theme.GetroTextMuted
import com.example.ui.theme.GetroTextSecondary
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun UpdatesScreen(
    updatesState: UiState<List<TeamUpdate>>,
    currentRole: TeamRole,
    currentUserId: String,
    onPostUpdate: (String, String, UpdateCategory, Boolean, String?, Long?) -> Unit,
    onTogglePin: (String, Boolean) -> Unit,
    onDeleteUpdate: (String) -> Unit
) {
    val isLeader = currentRole == TeamRole.OWNER || currentRole == TeamRole.CO_LEADER
    var selectedFilter by remember { mutableStateOf<UpdateCategory?>(null) }
    var showComposer by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TechHeaderBar(
                title = "Updates",
                subtitle = "Notice Board • Announcements & PDF Specs",
                role = currentRole
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Hero Inner-Architecture Banner
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 6.2f)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, GetroCyan.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    ) {
                        val preview = if (LocalInspectionMode.current) {
                            painterResource(R.drawable.img_inner_arch_banner_1798557077409)
                        } else null
                        AsyncImage(
                            model = R.drawable.img_inner_arch_banner_1798557077409,
                            contentDescription = "Getro Tech engineering notice board",
                            placeholder = preview,
                            error = preview,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(GetroObsidian.copy(alpha = 0.92f), GetroObsidian.copy(alpha = 0.25f))
                                    )
                                )
                                .padding(16.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Column(modifier = Modifier.fillMaxWidth(0.68f)) {
                                Text("LAB BULLETIN", style = MaterialTheme.typography.labelSmall, color = GetroCyan)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Official Specs & Team Briefs",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "Owner notices, CAD PDF drops & milestones.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GetroTextSecondary
                                )
                            }
                        }
                    }
                }

                // Category Filter Chips
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedFilter == null,
                            onClick = { selectedFilter = null },
                            label = { Text("All") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GetroCyanDim,
                                selectedLabelColor = GetroCyan
                            )
                        )
                        UpdateCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedFilter == cat,
                                onClick = { selectedFilter = if (selectedFilter == cat) null else cat },
                                label = { Text(cat.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GetroCyanDim,
                                    selectedLabelColor = GetroCyan
                                )
                            )
                        }
                    }
                }

                when (updatesState) {
                    UiState.Loading -> item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) {
                            CircularProgressIndicator(color = GetroCyan)
                        }
                    }
                    is UiState.Error -> item {
                        Text(updatesState.message, color = MaterialTheme.colorScheme.error)
                    }
                    is UiState.Success -> {
                        val list = updatesState.data.filter { selectedFilter == null || it.parsedCategory == selectedFilter }
                        if (list.isEmpty()) {
                            item {
                                TechEmptyState(
                                    icon = Icons.Filled.Campaign,
                                    title = "No Updates Yet",
                                    body = if (isLeader) "Tap + to post an announcement or attach a PDF spec sheet."
                                    else "Owner announcements and PDF specs will appear here."
                                )
                            }
                        } else {
                            items(list, key = { it.id }) { item ->
                                UpdateNoticeCard(
                                    update = item,
                                    canPin = currentRole == TeamRole.OWNER,
                                    canDelete = currentRole == TeamRole.OWNER || (isLeader && item.userId == currentUserId),
                                    onTogglePin = { onTogglePin(item.id, !item.pinned) },
                                    onDelete = { onDeleteUpdate(item.id) }
                                )
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(84.dp)) }
            }
        }

        if (isLeader) {
            FloatingActionButton(
                onClick = { showComposer = true },
                containerColor = GetroCyan,
                contentColor = GetroPureBlack,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("updates_post_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Post Update")
            }
        }
    }

    if (showComposer) {
        PostUpdateDialog(
            isOwner = currentRole == TeamRole.OWNER,
            onDismiss = { showComposer = false },
            onSubmit = { title, body, category, pinned, pdfName, pdfSizeKb ->
                onPostUpdate(title, body, category, pinned, pdfName, pdfSizeKb)
                showComposer = false
            }
        )
    }
}

@Composable
private fun UpdateNoticeCard(
    update: TeamUpdate,
    canPin: Boolean,
    canDelete: Boolean,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()) }
    val dateLabel = update.createdAt?.toDate()?.let { fmt.format(it) } ?: "just now"
    val borderColor = if (update.pinned) GetroCyan.copy(alpha = 0.65f) else GetroBorder

    GetroCard(modifier = Modifier.fillMaxWidth(), borderColor = borderColor) {
        Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (update.pinned) {
                        Icon(Icons.Filled.PushPin, contentDescription = "Pinned", tint = GetroCyan, modifier = Modifier.size(16.dp))
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (update.parsedCategory == UpdateCategory.PDF_SPEC) GetroAmberDim else GetroCyanDim)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            update.parsedCategory.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (update.parsedCategory == UpdateCategory.PDF_SPEC) GetroAmber else GetroCyan
                        )
                    }
                    RoleBadge(role = update.parsedRole)
                }
                Row {
                    if (canPin) {
                        IconButton(onClick = onTogglePin) {
                            Icon(
                                imageVector = if (update.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                contentDescription = "Pin notice",
                                tint = if (update.pinned) GetroCyan else GetroTextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (canDelete) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Delete notice",
                                tint = GetroTextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Text(update.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
            Text(update.body, style = MaterialTheme.typography.bodyMedium, color = GetroTextSecondary)

            if (!update.pdfName.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GetroSurfaceElevated)
                        .border(1.dp, GetroAmber.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = GetroAmber, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(update.pdfName, style = MaterialTheme.typography.titleMedium, color = GetroAmber)
                        Text("PDF Spec • ${update.pdfSizeKb ?: 0} KB", style = MaterialTheme.typography.labelSmall, color = GetroTextMuted)
                    }
                }
            }

            Text("Posted by ${update.authorName} • $dateLabel", style = MaterialTheme.typography.labelSmall, color = GetroTextMuted)
        }
    }
}

@Composable
private fun PostUpdateDialog(
    isOwner: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String, UpdateCategory, Boolean, String?, Long?) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(if (isOwner) UpdateCategory.OFFICIAL else UpdateCategory.TASK) }
    var pinned by remember { mutableStateOf(isOwner) }
    var pdfName by remember { mutableStateOf<String?>(null) }
    var pdfSizeKb by remember { mutableStateOf<Long?>(null) }

    val pdfPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            var name = "spec_sheet.pdf"
            var sizeBytes = 0L
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    c.getString(0)?.let { name = it }
                    sizeBytes = c.getLong(1)
                }
            }
            pdfName = name
            pdfSizeKb = (sizeBytes / 1024L).coerceAtLeast(1L)
            category = UpdateCategory.PDF_SPEC
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GetroSurfaceElevated,
        title = { Text("Post Notice", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it.take(3000) },
                    label = { Text("Announcement text") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val allowedCats = if (isOwner) UpdateCategory.entries else listOf(UpdateCategory.TASK, UpdateCategory.PDF_SPEC)
                    allowedCats.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label, maxLines = 1) }
                        )
                    }
                }
                OutlinedButton(
                    onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                    border = BorderStroke(1.dp, GetroAmber),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = GetroAmber),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(pdfName ?: "Attach PDF Spec (optional)")
                }
                if (isOwner) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Pin to top", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = pinned, onCheckedChange = { pinned = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(title, body, category, pinned, pdfName, pdfSizeKb) },
                enabled = title.isNotBlank() && body.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = GetroCyan, contentColor = GetroPureBlack)
            ) { Text("Publish") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
