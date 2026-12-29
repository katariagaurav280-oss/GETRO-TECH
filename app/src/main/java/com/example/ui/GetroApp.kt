package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.LocalSession
import com.example.core.clearLocalSession
import com.example.core.getLocalSession
import com.example.core.localUserIdFor
import com.example.core.saveLocalSession
import com.example.data.AiMode
import com.example.data.GetroAiRepository
import com.example.data.LocalGetroDatabase
import com.example.data.LocalGetroRepository
import com.example.data.MemberStatus
import com.example.data.PhoneCatalog
import com.example.data.TeamConfig
import com.example.data.TeamRole
import com.example.data.UiState
import com.example.ui.ai.GetroAiScreen
import com.example.ui.attendance.AttendanceScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.LockoutScreen
import com.example.ui.chat.TeamChatScreen
import com.example.ui.components.innerArchitectureGrid
import com.example.ui.studio.PhoneDesignStudioScreen
import com.example.ui.team.TeamAdminScreen
import com.example.ui.theme.GetroCyan
import com.example.ui.theme.GetroCyanDim
import com.example.ui.theme.GetroObsidian
import com.example.ui.theme.GetroSurface
import com.example.ui.theme.GetroSurfaceElevated
import com.example.ui.theme.GetroTextMuted
import com.example.ui.updates.UpdatesScreen

private enum class GetroTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    STUDIO(R.string.tab_studio, Icons.Filled.Build, Icons.Outlined.Build, "nav_studio"),
    CHAT(R.string.tab_chat, Icons.Filled.Forum, Icons.Outlined.Forum, "nav_chat"),
    AI(R.string.tab_ai, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_ai"),
    UPDATES(R.string.tab_updates, Icons.Filled.Campaign, Icons.Outlined.Campaign, "nav_updates"),
    ATTENDANCE(R.string.tab_attendance, Icons.Filled.FactCheck, Icons.Outlined.FactCheck, "nav_attendance"),
    TEAM(R.string.tab_team, Icons.Filled.Shield, Icons.Outlined.Shield, "nav_team")
}

@Composable
fun GetroApp() {
    val context = LocalContext.current
    var session by remember { mutableStateOf(getLocalSession(context)) }

    val currentSession = session
    if (currentSession == null) {
        AuthScreen(
            onContinue = { chosenName, chosenRole ->
                saveLocalSession(context, chosenName, chosenRole)
                session = LocalSession(displayName = chosenName, role = chosenRole)
            }
        )
    } else {
        val userId = localUserIdFor(currentSession.displayName, currentSession.role)
        key("${userId}_${currentSession.role.name}") {
            GetroWorkspace(
                currentUserId = userId,
                displayName = currentSession.displayName,
                requestedRole = currentSession.role,
                onSwitchToOwner = {
                    saveLocalSession(context, currentSession.displayName, TeamRole.OWNER)
                    session = LocalSession(displayName = currentSession.displayName, role = TeamRole.OWNER)
                },
                onExitSession = {
                    clearLocalSession(context)
                    session = null
                }
            )
        }
    }
}

@Composable
private fun GetroWorkspace(
    currentUserId: String,
    displayName: String,
    requestedRole: TeamRole,
    onSwitchToOwner: () -> Unit,
    onExitSession: () -> Unit
) {
    val viewModel: GetroViewModel = viewModel(
        key = "${currentUserId}_${requestedRole.name}_$displayName",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dao = LocalGetroDatabase.getInstance(app).recordDao()
                GetroViewModel(
                    repository = LocalGetroRepository(dao),
                    aiRepository = GetroAiRepository(),
                    currentUserId = currentUserId,
                    initialDisplayName = displayName,
                    requestedRole = requestedRole
                )
            }
        }
    )

    val myMemberState by viewModel.myMemberState.collectAsStateWithLifecycle()
    val teamConfigState by viewModel.teamConfigState.collectAsStateWithLifecycle()
    val membersState by viewModel.membersState.collectAsStateWithLifecycle()
    val designsState by viewModel.designsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val updatesState by viewModel.updatesState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceParticipantsState.collectAsStateWithLifecycle()
    val weeklyUploadsUsed by viewModel.weeklyUploadsUsed.collectAsStateWithLifecycle()

    val activeDesign by viewModel.activeDesign.collectAsStateWithLifecycle()
    val isSavingDesign by viewModel.isSavingDesign.collectAsStateWithLifecycle()
    val aiMode by viewModel.aiMode.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val aiLoading by viewModel.aiLoading.collectAsStateWithLifecycle()
    val photoCheckBusy by viewModel.photoCheckBusy.collectAsStateWithLifecycle()
    val blockedPhotoAlert by viewModel.blockedPhotoAlert.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val myMember = (myMemberState as? UiState.Success)?.data
    val teamConfig = (teamConfigState as? UiState.Success)?.data ?: TeamConfig()
    val effectiveRole = if (requestedRole == TeamRole.OWNER) TeamRole.OWNER else (myMember?.parsedRole ?: TeamRole.MEMBER)
    val effectiveName = myMember?.displayName?.takeIf { it.isNotBlank() } ?: displayName

    // Instant Lockout Gate (Owner can NEVER be locked out)
    val isRemoved = effectiveRole != TeamRole.OWNER && myMember?.parsedStatus == MemberStatus.REMOVED
    val isShutdownLocked = effectiveRole != TeamRole.OWNER && teamConfig.shutdownActive
    if (isRemoved || isShutdownLocked) {
        LockoutScreen(
            isGlobalShutdown = isShutdownLocked && !isRemoved,
            shutdownReason = teamConfig.shutdownReason,
            onSignOut = onExitSession
        )
        return
    }

    var currentTab by remember { mutableStateOf(GetroTab.STUDIO) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    if (currentTab != GetroTab.STUDIO) {
        BackHandler { currentTab = GetroTab.STUDIO }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .innerArchitectureGrid()
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = GetroObsidian.copy(alpha = 0f),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = GetroSurfaceElevated,
                        contentColor = GetroCyan
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = GetroSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        GetroTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = GetroCyan,
                                    selectedTextColor = GetroCyan,
                                    indicatorColor = GetroCyanDim,
                                    unselectedIconColor = GetroTextMuted,
                                    unselectedTextColor = GetroTextMuted
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = GetroSurface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        GetroTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = GetroCyan,
                                    selectedTextColor = GetroCyan,
                                    indicatorColor = GetroCyanDim,
                                    unselectedIconColor = GetroTextMuted,
                                    unselectedTextColor = GetroTextMuted
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentTab) {
                        GetroTab.STUDIO -> PhoneDesignStudioScreen(
                            design = activeDesign,
                            savedDesignsState = designsState,
                            isSaving = isSavingDesign,
                            currentRole = effectiveRole,
                            currentUserId = currentUserId,
                            weeklyUploadsUsed = weeklyUploadsUsed,
                            weeklyUploadLimit = viewModel.weeklyUploadLimit,
                            onUpdateDesign = viewModel::updateActiveDesign,
                            onSaveDesign = viewModel::saveActiveDesign,
                            onLoadDesign = viewModel::loadDesignIntoStudio,
                            onDeleteDesign = viewModel::deleteDesign,
                            onAskAiReview = { d ->
                                currentTab = GetroTab.AI
                                viewModel.sendAiPrompt(
                                    "Review this Getro Tech phone build for thermals, balance, BOM efficiency, and improvements:\n${PhoneCatalog.toAiSummary(d)}",
                                    overrideMode = AiMode.TECH_GUIDE
                                )
                            }
                        )

                        GetroTab.CHAT -> TeamChatScreen(
                            messagesState = messagesState,
                            voiceParticipantsState = voiceState,
                            teamConfig = teamConfig,
                            currentRole = effectiveRole,
                            currentUserId = currentUserId,
                            weeklyUploadsUsed = weeklyUploadsUsed,
                            weeklyUploadLimit = viewModel.weeklyUploadLimit,
                            photoCheckBusy = photoCheckBusy,
                            blockedPhotoAlert = blockedPhotoAlert,
                            onDismissBlockedPhoto = viewModel::dismissBlockedPhotoAlert,
                            onSendText = viewModel::sendTextMessage,
                            onSendTask = viewModel::sendTaskMessage,
                            onSendFile = viewModel::sendFileMessage,
                            onSendVoiceNote = viewModel::sendVoiceNoteMessage,
                            onVerifyAndSendPhoto = viewModel::verifyAndSendPhoto,
                            onToggleTask = viewModel::toggleTaskCompleted,
                            onDeleteMessage = viewModel::deleteMessage,
                            onJoinVoice = viewModel::joinVoice,
                            onLeaveVoice = viewModel::leaveVoice,
                            onToggleVoiceChannel = viewModel::toggleVoiceRoomActive
                        )

                        GetroTab.AI -> GetroAiScreen(
                            mode = aiMode,
                            messages = aiMessages,
                            isLoading = aiLoading,
                            currentRole = effectiveRole,
                            onModeChange = viewModel::setAiMode,
                            onSendPrompt = { prompt -> viewModel.sendAiPrompt(prompt) },
                            onClearMode = viewModel::clearAiConversation
                        )

                        GetroTab.UPDATES -> UpdatesScreen(
                            updatesState = updatesState,
                            currentRole = effectiveRole,
                            currentUserId = currentUserId,
                            onPostUpdate = viewModel::postUpdate,
                            onTogglePin = viewModel::toggleUpdatePin,
                            onDeleteUpdate = viewModel::deleteUpdate
                        )

                        GetroTab.ATTENDANCE -> AttendanceScreen(
                            membersState = membersState,
                            attendanceState = attendanceState,
                            currentRole = effectiveRole,
                            currentUserId = currentUserId,
                            onMarkAttendance = viewModel::markAttendance,
                            onAddRosterStudent = viewModel::addRosterStudent
                        )

                        GetroTab.TEAM -> TeamAdminScreen(
                            membersState = membersState,
                            teamConfig = teamConfig,
                            currentRole = effectiveRole,
                            currentUserId = currentUserId,
                            currentDisplayName = effectiveName,
                            onSetRole = viewModel::setMemberRole,
                            onSetStatus = viewModel::setMemberStatus,
                            onSetShutdown = viewModel::setShutdown,
                            onUnlockOwner = onSwitchToOwner,
                            onSignOut = onExitSession
                        )
                    }
                }
            }
        }
    }
}
