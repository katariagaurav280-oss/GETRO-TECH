package com.example.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.dp
import com.example.data.InnerComponent
import com.example.data.PhoneCatalog
import com.example.data.PhoneDesign
import com.example.data.StudioSection
import com.example.data.TeamRole
import com.example.data.UiState
import com.example.ui.components.GetroCard
import com.example.ui.components.MetricPill
import com.example.ui.components.TechHeaderBar
import com.example.ui.theme.GetroAmber
import com.example.ui.theme.GetroBorder
import com.example.ui.theme.GetroCyan
import com.example.ui.theme.GetroCyanDim
import com.example.ui.theme.GetroEmerald
import com.example.ui.theme.GetroPureBlack
import com.example.ui.theme.GetroSurface
import com.example.ui.theme.GetroSurfaceElevated
import com.example.ui.theme.GetroTextMuted
import com.example.ui.theme.GetroTextSecondary

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PhoneDesignStudioScreen(
    design: PhoneDesign,
    savedDesignsState: UiState<List<PhoneDesign>>,
    isSaving: Boolean,
    currentRole: TeamRole,
    currentUserId: String,
    weeklyUploadsUsed: Int,
    weeklyUploadLimit: Int,
    onUpdateDesign: ((PhoneDesign) -> PhoneDesign) -> Unit,
    onSaveDesign: () -> Unit,
    onLoadDesign: (PhoneDesign) -> Unit,
    onDeleteDesign: (String) -> Unit,
    onAskAiReview: (PhoneDesign) -> Unit
) {
    val isMember = currentRole == TeamRole.MEMBER
    val uploadsRemaining = (weeklyUploadLimit - weeklyUploadsUsed).coerceAtLeast(0)
    var activeSection by remember { mutableStateOf(StudioSection.HARDWARE) }
    var selectedComponent by remember { mutableStateOf(InnerComponent.PROCESSOR) }
    var showSavedSheet by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TechHeaderBar(
            title = "Design Studio",
            subtitle = "Hardware • Display • Inner-ware Schematic",
            role = currentRole,
            trailing = {
                IconButton(
                    onClick = { showSavedSheet = true },
                    modifier = Modifier.testTag("studio_saved_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bookmark,
                        contentDescription = "Saved Team Builds",
                        tint = GetroCyan
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live Engineering Telemetry Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricPill("Weight", "${design.estimatedWeightG}g", GetroCyan, Modifier.weight(1f))
                MetricPill("Thermal", "${design.thermalScore}/100", GetroEmerald, Modifier.weight(1f))
                MetricPill("Est. BOM", "$${design.estimatedCostUsd}", GetroAmber, Modifier.weight(1f))
            }

            // 3-Section Switcher (Hardware | Display Side | Inner-ware)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GetroSurface)
                    .border(1.dp, GetroBorder, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StudioSection.entries.forEach { section ->
                    val selected = section == activeSection
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) GetroCyan else GetroSurface)
                            .clickable { activeSection = section }
                            .padding(vertical = 12.dp)
                            .testTag("studio_tab_${section.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = section.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) GetroPureBlack else GetroTextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            // Interactive Schematic Canvas Card
            GetroCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp),
                borderColor = GetroCyan.copy(alpha = 0.4f)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    PhoneSchematicCanvas(
                        design = design,
                        section = activeSection,
                        selectedComponent = selectedComponent,
                        onSelectComponent = { selectedComponent = it },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 12.dp)
                    )
                    // Corner Blueprint Label
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(GetroPureBlack.copy(alpha = 0.72f))
                            .border(1.dp, GetroBorder, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = when (activeSection) {
                                StudioSection.HARDWARE -> "VIEW: REAR CHASSIS"
                                StudioSection.DISPLAY -> "VIEW: ${design.displaySize} ${design.refreshRate}"
                                StudioSection.INNERWARE -> "TAP MODULE: ${selectedComponent.code}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = GetroCyan
                        )
                    }
                }
            }

            // Prototype Name Input
            OutlinedTextField(
                value = design.name,
                onValueChange = { text -> onUpdateDesign { it.copy(name = text.take(60)) } },
                label = { Text("Prototype Name", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GetroCyan,
                    unfocusedBorderColor = GetroBorder,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    focusedLabelColor = GetroCyan,
                    unfocusedLabelColor = GetroTextMuted
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_name_input")
            )

            // Section-specific Customization Controls
            when (activeSection) {
                StudioSection.HARDWARE -> {
                    OptionGroup(
                        title = "Chassis Material",
                        options = PhoneCatalog.chassisMaterials,
                        selected = design.chassisMaterial,
                        onSelect = { v -> onUpdateDesign { it.copy(chassisMaterial = v) } }
                    )
                    OptionGroup(
                        title = "Frame Edge",
                        options = PhoneCatalog.frameEdges,
                        selected = design.frameEdge,
                        onSelect = { v -> onUpdateDesign { it.copy(frameEdge = v) } }
                    )
                    OptionGroup(
                        title = "Colorway Finish",
                        options = PhoneCatalog.colorways,
                        selected = design.colorway,
                        onSelect = { v -> onUpdateDesign { it.copy(colorway = v) } }
                    )
                    OptionGroup(
                        title = "Rear Glyph LED Strip",
                        options = PhoneCatalog.glyphPatterns,
                        selected = design.glyphPattern,
                        onSelect = { v -> onUpdateDesign { it.copy(glyphPattern = v) } }
                    )
                }

                StudioSection.DISPLAY -> {
                    OptionGroup(
                        title = "Display Panel",
                        options = PhoneCatalog.displayPanels,
                        selected = design.displayPanel,
                        onSelect = { v -> onUpdateDesign { it.copy(displayPanel = v) } }
                    )
                    OptionGroup(
                        title = "Screen Size",
                        options = PhoneCatalog.displaySizes,
                        selected = design.displaySize,
                        onSelect = { v -> onUpdateDesign { it.copy(displaySize = v) } }
                    )
                    OptionGroup(
                        title = "Refresh Rate",
                        options = PhoneCatalog.refreshRates,
                        selected = design.refreshRate,
                        onSelect = { v -> onUpdateDesign { it.copy(refreshRate = v) } }
                    )
                    OptionGroup(
                        title = "Bezel Profile",
                        options = PhoneCatalog.bezelStyles,
                        selected = design.bezelStyle,
                        onSelect = { v -> onUpdateDesign { it.copy(bezelStyle = v) } }
                    )
                    OptionGroup(
                        title = "Front Camera Cutout",
                        options = PhoneCatalog.cutoutStyles,
                        selected = design.cutoutStyle,
                        onSelect = { v -> onUpdateDesign { it.copy(cutoutStyle = v) } }
                    )
                }

                StudioSection.INNERWARE -> {
                    Text(
                        text = "INTERNAL ARCHITECTURE (10 MODULES)",
                        style = MaterialTheme.typography.labelMedium,
                        color = GetroCyan
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InnerComponent.entries.forEach { comp ->
                            FilterChip(
                                selected = comp == selectedComponent,
                                onClick = { selectedComponent = comp },
                                label = { Text("${comp.code} • ${comp.label}", maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GetroCyanDim,
                                    selectedLabelColor = GetroCyan,
                                    containerColor = GetroSurfaceElevated,
                                    labelColor = GetroTextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = comp == selectedComponent,
                                    borderColor = GetroBorder,
                                    selectedBorderColor = GetroCyan
                                ),
                                modifier = Modifier.testTag("inner_chip_${comp.name.lowercase()}")
                            )
                        }
                    }

                    GetroCard(modifier = Modifier.fillMaxWidth(), borderColor = GetroCyan.copy(alpha = 0.45f)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = selectedComponent.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = selectedComponent.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GetroTextMuted
                                    )
                                }
                                Text(
                                    text = selectedComponent.code,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = GetroCyan
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val currentVal = PhoneCatalog.selectedValue(design, selectedComponent)
                                PhoneCatalog.optionsFor(selectedComponent).forEach { opt ->
                                    val isChosen = opt == currentVal
                                    FilterChip(
                                        selected = isChosen,
                                        onClick = {
                                            onUpdateDesign { PhoneCatalog.withComponent(it, selectedComponent, opt) }
                                        },
                                        label = { Text(opt, maxLines = 1) },
                                        leadingIcon = if (isChosen) {
                                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = GetroCyan,
                                            selectedLabelColor = GetroPureBlack,
                                            selectedLeadingIconColor = GetroPureBlack,
                                            containerColor = GetroSurfaceElevated,
                                            labelColor = MaterialTheme.colorScheme.onSurface
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Full 10-Module Summary Table
                    GetroCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "SPEC SHEET SNAPSHOT",
                                style = MaterialTheme.typography.labelMedium,
                                color = GetroTextMuted
                            )
                            InnerComponent.entries.forEach { comp ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedComponent = comp }
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(comp.label, style = MaterialTheme.typography.bodySmall, color = GetroTextSecondary)
                                    Text(
                                        PhoneCatalog.selectedValue(design, comp),
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (comp == selectedComponent) GetroCyan else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Action Buttons: Save to Cloud & AI Engineering Review
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onSaveDesign,
                    enabled = !isSaving && !(isMember && uploadsRemaining == 0),
                    colors = ButtonDefaults.buttonColors(containerColor = GetroCyan, contentColor = GetroPureBlack),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("studio_save_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = GetroPureBlack, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (isMember) "Save ($uploadsRemaining/$weeklyUploadLimit)" else "Save Build",
                            maxLines = 1
                        )
                    }
                }

                OutlinedButton(
                    onClick = { onAskAiReview(design) },
                    border = BorderStroke(1.dp, GetroCyan),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = GetroCyan),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("studio_ai_review_button")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("AI Review")
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showSavedSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSavedSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = GetroSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text("TEAM PROTOTYPES", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(4.dp))
                Text("Tap a saved build to load it into the studio.", style = MaterialTheme.typography.bodySmall, color = GetroTextMuted)
                Spacer(Modifier.height(12.dp))
                when (savedDesignsState) {
                    UiState.Loading -> Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) {
                        CircularProgressIndicator(color = GetroCyan)
                    }
                    is UiState.Error -> Text(savedDesignsState.message, color = MaterialTheme.colorScheme.error)
                    is UiState.Success -> {
                        if (savedDesignsState.data.isEmpty()) {
                            Text("No team prototypes saved yet. Save your first build above!", color = GetroTextSecondary)
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.height(340.dp)
                            ) {
                                items(savedDesignsState.data, key = { it.id }) { item ->
                                    GetroCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onLoadDesign(item)
                                                showSavedSheet = false
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(item.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                                Text(
                                                    "by ${item.authorName} • ${item.displaySize} • ${item.ram} • $${item.estimatedCostUsd}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = GetroTextMuted
                                                )
                                            }
                                            if (item.userId == currentUserId || currentRole != TeamRole.MEMBER) {
                                                IconButton(onClick = { onDeleteDesign(item.id) }) {
                                                    Icon(Icons.Filled.Delete, contentDescription = "Delete build", tint = GetroTextMuted)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionGroup(
    title: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    GetroCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = GetroTextMuted
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { opt ->
                    val isSelected = opt == selected
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelect(opt) },
                        label = { Text(opt, maxLines = 1) },
                        leadingIcon = if (isSelected) {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GetroCyanDim,
                            selectedLabelColor = GetroCyan,
                            selectedLeadingIconColor = GetroCyan,
                            containerColor = GetroSurfaceElevated,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = GetroBorder,
                            selectedBorderColor = GetroCyan
                        )
                    )
                }
            }
        }
    }
}
