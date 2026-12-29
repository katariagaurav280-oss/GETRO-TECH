package com.example.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.verifyOwnerCode
import com.example.data.TeamRole
import com.example.ui.components.GetroCard
import com.example.ui.components.innerArchitectureGrid
import com.example.ui.theme.GetroAmber
import com.example.ui.theme.GetroBorder
import com.example.ui.theme.GetroCobalt
import com.example.ui.theme.GetroCrimson
import com.example.ui.theme.GetroCyan
import com.example.ui.theme.GetroObsidian
import com.example.ui.theme.GetroPureBlack
import com.example.ui.theme.GetroSurface
import com.example.ui.theme.GetroTextMuted
import com.example.ui.theme.GetroTextPrimary
import com.example.ui.theme.GetroTextSecondary

@Composable
fun AuthScreen(
    initialName: String = "",
    initialRole: TeamRole = TeamRole.MEMBER,
    onContinue: (name: String, role: TeamRole) -> Unit
) {
    val focusManager = LocalFocusManager.current
    var selectedRole by remember {
        mutableStateOf(if (initialRole == TeamRole.OWNER) TeamRole.OWNER else TeamRole.MEMBER)
    }
    var displayName by remember { mutableStateOf(initialName) }
    var ownerCode by remember { mutableStateOf("") }
    var showOwnerCode by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var codeError by remember { mutableStateOf<String?>(null) }

    val missingNameMsg = stringResource(R.string.entry_name_error)
    val badCodeMsg = stringResource(R.string.entry_owner_code_error)
    val isOwnerMode = selectedRole == TeamRole.OWNER

    val submitEntry: () -> Unit = {
        val cleanedName = displayName.trim().take(80)
        if (cleanedName.isEmpty()) {
            nameError = missingNameMsg
        } else if (isOwnerMode && !verifyOwnerCode(ownerCode)) {
            nameError = null
            codeError = badCodeMsg
        } else {
            focusManager.clearFocus()
            nameError = null
            codeError = null
            onContinue(cleanedName, selectedRole)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .innerArchitectureGrid()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Custom Getro Tech Logo Card
            Box(
                modifier = Modifier
                    .size(124.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(GetroPureBlack)
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(
                            if (isOwnerMode) listOf(GetroAmber, GetroCyan)
                            else listOf(GetroCyan, GetroCobalt)
                        ),
                        shape = RoundedCornerShape(24.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_getro_logo)
                } else null
                AsyncImage(
                    model = R.drawable.img_getro_logo,
                    contentDescription = "Getro Tech Logo",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(112.dp)
                        .clip(RoundedCornerShape(20.dp))
                )
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = if (isOwnerMode) "OWNER COMMAND ACCESS" else "HARDWARE LAB ACCESS",
                style = MaterialTheme.typography.labelMedium,
                color = if (isOwnerMode) GetroAmber else GetroCyan
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "GETRO TECH",
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isOwnerMode) {
                    stringResource(R.string.entry_owner_note)
                } else {
                    "Choose Member or Owner, enter your name, and step inside."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = GetroTextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(20.dp))

            // Dual Interface Selector: Member | Owner Code
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GetroSurface)
                    .border(1.dp, GetroBorder, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val memberSelected = !isOwnerMode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (memberSelected) GetroCyan else GetroSurface)
                        .clickable {
                            selectedRole = TeamRole.MEMBER
                            codeError = null
                        }
                        .testTag("role_tab_member"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = if (memberSelected) GetroPureBlack else GetroTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.entry_member_tab),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (memberSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (memberSelected) GetroPureBlack else GetroTextSecondary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (isOwnerMode) GetroAmber else GetroSurface)
                        .clickable {
                            selectedRole = TeamRole.OWNER
                            codeError = null
                        }
                        .testTag("role_tab_owner"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = if (isOwnerMode) GetroPureBlack else GetroTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.entry_owner_code_button),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isOwnerMode) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isOwnerMode) GetroPureBlack else GetroTextSecondary
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Name & optional Owner Code Card
            GetroCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = when {
                    nameError != null || codeError != null -> GetroCrimson
                    isOwnerMode -> GetroAmber.copy(alpha = 0.6f)
                    else -> GetroBorder
                }
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = stringResource(R.string.entry_name_label).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isOwnerMode) GetroAmber else GetroCyan
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { updated ->
                            displayName = updated.take(80)
                            if (nameError != null && updated.isNotBlank()) nameError = null
                        },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.entry_name_placeholder),
                                color = GetroTextMuted
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = stringResource(R.string.entry_name_label),
                                tint = if (isOwnerMode) GetroAmber else GetroCyan
                            )
                        },
                        singleLine = true,
                        isError = nameError != null,
                        supportingText = if (nameError != null) {
                            { Text(text = nameError ?: "", color = GetroCrimson) }
                        } else null,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = if (isOwnerMode) ImeAction.Next else ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { if (!isOwnerMode) submitEntry() }
                        ),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = if (isOwnerMode) GetroAmber else GetroCyan,
                            unfocusedBorderColor = GetroBorder,
                            errorBorderColor = GetroCrimson,
                            focusedTextColor = GetroTextPrimary,
                            unfocusedTextColor = GetroTextPrimary,
                            focusedContainerColor = GetroObsidian,
                            unfocusedContainerColor = GetroObsidian,
                            cursorColor = if (isOwnerMode) GetroAmber else GetroCyan
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("display_name_input")
                    )

                    AnimatedVisibility(visible = isOwnerMode) {
                        Column {
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.entry_owner_code_label).uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = GetroAmber
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = ownerCode,
                                onValueChange = { updated ->
                                    ownerCode = updated.take(40)
                                    if (codeError != null) codeError = null
                                },
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.entry_owner_code_placeholder),
                                        color = GetroTextMuted
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Key,
                                        contentDescription = stringResource(R.string.entry_owner_code_label),
                                        tint = GetroAmber
                                    )
                                },
                                trailingIcon = {
                                    IconButton(onClick = { showOwnerCode = !showOwnerCode }) {
                                        Icon(
                                            imageVector = if (showOwnerCode) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showOwnerCode) "Hide code" else "Show code",
                                            tint = GetroTextSecondary
                                        )
                                    }
                                },
                                visualTransformation = if (showOwnerCode) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                isError = codeError != null,
                                supportingText = if (codeError != null) {
                                    { Text(text = codeError ?: "", color = GetroCrimson) }
                                } else null,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Characters,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { submitEntry() }),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GetroAmber,
                                    unfocusedBorderColor = GetroBorder,
                                    errorBorderColor = GetroCrimson,
                                    focusedTextColor = GetroTextPrimary,
                                    unfocusedTextColor = GetroTextPrimary,
                                    focusedContainerColor = GetroObsidian,
                                    unfocusedContainerColor = GetroObsidian,
                                    cursorColor = GetroAmber
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("owner_code_input")
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Primary Continue / Unlock Owner Button
            Button(
                onClick = submitEntry,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isOwnerMode) GetroAmber else GetroCyan,
                    contentColor = GetroPureBlack
                ),
                border = BorderStroke(
                    1.dp,
                    if (isOwnerMode) GetroAmber.copy(alpha = 0.5f) else GetroCyan.copy(alpha = 0.5f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag(if (isOwnerMode) "owner_verify_button" else "continue_button")
            ) {
                Text(
                    text = if (isOwnerMode) {
                        stringResource(R.string.entry_owner_continue)
                    } else {
                        stringResource(R.string.entry_continue_button)
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = if (isOwnerMode) {
                    "Owner unlocks unlimited uploads, file sharing, updates, role control, and shutdown."
                } else {
                    stringResource(R.string.entry_local_note)
                },
                style = MaterialTheme.typography.bodySmall,
                color = GetroTextMuted,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 5.5f)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, GetroBorder, RoundedCornerShape(12.dp))
            ) {
                val bannerPreview = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_inner_arch_banner_1798557077409)
                } else null
                AsyncImage(
                    model = R.drawable.img_inner_arch_banner_1798557077409,
                    contentDescription = "Inner architecture blueprint",
                    placeholder = bannerPreview,
                    error = bannerPreview,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
