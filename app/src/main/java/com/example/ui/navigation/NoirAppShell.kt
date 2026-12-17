package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.authStateFlow
import com.example.data.AiScreenshotExtractor
import com.example.data.OfflinePreferencesStore
import com.example.data.TournamentRepository
import com.example.i18n.AppStrings
import com.example.model.AppLanguage
import com.example.model.ScoringPreset
import com.example.model.ThemeMode
import com.example.ui.screens.AiScreenshotFlowScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BackupRestoreScreen
import com.example.ui.screens.CoHostManagementScreen
import com.example.ui.screens.CreateTournamentScreen
import com.example.ui.screens.EditHistoryScreen
import com.example.ui.screens.ExportCenterScreen
import com.example.ui.screens.HighlightsHubScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LivePointTableScreen
import com.example.ui.screens.ManualResultEntryScreen
import com.example.ui.screens.MatchDetailScreen
import com.example.ui.screens.MatchManagementScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PlayerRosterScreen
import com.example.ui.screens.PublicTournamentScreen
import com.example.ui.screens.ScoringSettingsScreen
import com.example.ui.screens.SettingsHubScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StageGroupManagementScreen
import com.example.ui.screens.TeamBreakdownScreen
import com.example.ui.screens.TeamManagementScreen
import com.example.ui.screens.TournamentListScreen
import com.example.ui.screens.TournamentOverviewScreen
import com.example.ui.theme.NoirPointsTheme
import com.example.viewmodel.NoirViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

object NoirRoutes {
    const val HOME = "home"
    const val TOURNAMENTS = "tournaments"
    const val TABLE = "table"
    const val HIGHLIGHTS = "highlights"
    const val SETTINGS = "settings"

    const val CREATE_TOURNAMENT = "create_tournament"
    const val TOURNAMENT_OVERVIEW = "tournament_overview"
    const val STAGES = "stages"
    const val TEAMS = "teams"
    const val ROSTER = "roster/{teamId}"
    const val MATCHES = "matches"
    const val AI_SCAN = "ai_scan/{matchId}"
    const val MANUAL_ENTRY = "manual_entry/{matchId}"
    const val MATCH_DETAIL = "match_detail/{matchId}"
    const val TEAM_BREAKDOWN = "team_breakdown/{teamId}"
    const val EXPORT_CENTER = "export_center"
    const val PUBLIC_VIEW = "public_view"
    const val SCORING_SETTINGS = "scoring_settings"
    const val COHOSTS = "cohosts"
    const val EDIT_HISTORY = "edit_history"
    const val BACKUP_RESTORE = "backup_restore"

    fun roster(teamId: String) = "roster/$teamId"
    fun aiScan(matchId: String) = "ai_scan/$matchId"
    fun manualEntry(matchId: String) = "manual_entry/$matchId"
    fun matchDetail(matchId: String) = "match_detail/$matchId"
    fun teamBreakdown(teamId: String) = "team_breakdown/$teamId"
}

private data class TopNavItem(
    val route: String,
    val labelKey: String,
    val icon: ImageVector,
    val tag: String
)

private val TOP_NAV_ITEMS = listOf(
    TopNavItem(NoirRoutes.HOME, "nav_home", Icons.Default.Home, "nav_home_tab"),
    TopNavItem(NoirRoutes.TOURNAMENTS, "nav_tournaments", Icons.Default.EmojiEvents, "nav_tournaments_tab"),
    TopNavItem(NoirRoutes.TABLE, "nav_table", Icons.Default.Leaderboard, "nav_table_tab"),
    TopNavItem(NoirRoutes.HIGHLIGHTS, "nav_highlights", Icons.Default.Whatshot, "nav_highlights_tab"),
    TopNavItem(NoirRoutes.SETTINGS, "nav_settings", Icons.Default.Settings, "nav_settings_tab")
)

@Composable
fun NoirAppRoot() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val offlineStore = remember(appContext) { OfflinePreferencesStore(appContext) }
    val scope = rememberCoroutineScope()

    val themeMode by offlineStore.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.DARK)
    val language by offlineStore.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.EN)
    val onboardingDone by offlineStore.onboardingDoneFlow.collectAsStateWithLifecycle(initialValue = null)
    val currentUser by Firebase.auth.authStateFlow().collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var splashDone by remember { mutableStateOf(false) }

    NoirPointsTheme(themeMode = themeMode) {
        when {
            !splashDone || onboardingDone == null -> {
                SplashScreen(onFinished = { splashDone = true })
            }

            onboardingDone == false -> {
                OnboardingScreen(
                    language = language,
                    onLanguageChange = { lang -> scope.launch { offlineStore.setLanguage(lang) } },
                    onComplete = { scope.launch { offlineStore.setOnboardingDone(true) } }
                )
            }

            currentUser == null -> {
                AuthScreen(
                    language = language,
                    onLanguageChange = { lang -> scope.launch { offlineStore.setLanguage(lang) } },
                    onAuthSuccess = { /* authStateFlow updates currentUser automatically */ }
                )
            }

            else -> {
                val uid = currentUser!!.uid
                key(uid) {
                    val vm: NoirViewModel = viewModel(
                        key = uid,
                        factory = viewModelFactory {
                            initializer {
                                NoirViewModel(
                                    repository = TournamentRepository(appContext),
                                    aiExtractor = AiScreenshotExtractor(),
                                    offlineStore = offlineStore,
                                    currentUserId = uid
                                )
                            }
                        }
                    )
                    AuthenticatedShell(viewModel = vm)
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedShell(viewModel: NoirViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val pendingQueue by viewModel.pendingQueue.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()

    val tournamentsState by viewModel.tournamentsState.collectAsStateWithLifecycle()
    val activeTournament by viewModel.activeTournament.collectAsStateWithLifecycle()
    val stages by viewModel.stages.collectAsStateWithLifecycle()
    val activeStage by viewModel.activeStage.collectAsStateWithLifecycle()
    val selectedGroup by viewModel.selectedGroup.collectAsStateWithLifecycle()
    val teams by viewModel.teams.collectAsStateWithLifecycle()
    val matches by viewModel.matches.collectAsStateWithLifecycle()
    val privatePlayers by viewModel.privatePlayers.collectAsStateWithLifecycle()
    val privateScreenshots by viewModel.privateScreenshots.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val invites by viewModel.invites.collectAsStateWithLifecycle()

    val leaderboard by viewModel.leaderboard.collectAsStateWithLifecycle()
    val playerLeaderboard by viewModel.playerLeaderboard.collectAsStateWithLifecycle()
    val squadKillsLeaderboard by viewModel.squadKillsLeaderboard.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()

    val publicTournament by viewModel.publicTournament.collectAsStateWithLifecycle()
    val publicStages by viewModel.publicStages.collectAsStateWithLifecycle()
    val publicTeams by viewModel.publicTeams.collectAsStateWithLifecycle()
    val publicMatches by viewModel.publicMatches.collectAsStateWithLifecycle()

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showPrimaryNav = currentRoute in TOP_NAV_ITEMS.map { it.route }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = ScaffoldDefaults.contentWindowInsets,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showPrimaryNav && !isWide) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        TOP_NAV_ITEMS.forEach { item ->
                            NavigationBarItem(
                                selected = currentRoute == item.route,
                                onClick = { navigateTopTab(item.route) },
                                icon = { Icon(item.icon, contentDescription = AppStrings.t(item.labelKey, language)) },
                                label = { Text(AppStrings.t(item.labelKey, language), maxLines = 1) },
                                modifier = Modifier.testTag(item.tag)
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
                if (showPrimaryNav && isWide) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        TOP_NAV_ITEMS.forEach { item ->
                            NavigationRailItem(
                                selected = currentRoute == item.route,
                                onClick = { navigateTopTab(item.route) },
                                icon = { Icon(item.icon, contentDescription = AppStrings.t(item.labelKey, language)) },
                                label = { Text(AppStrings.t(item.labelKey, language), maxLines = 1) },
                                modifier = Modifier.testTag(item.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = NoirRoutes.HOME
                    ) {
                        composable(NoirRoutes.HOME) {
                            HomeDashboardScreen(
                                language = language,
                                tournamentsState = tournamentsState,
                                activeTournament = activeTournament,
                                leaderboard = leaderboard,
                                matches = matches,
                                isOnline = isOnline,
                                pendingQueue = pendingQueue,
                                currentUserId = viewModel.currentUserId,
                                onCreateTournament = { navController.navigate(NoirRoutes.CREATE_TOURNAMENT) },
                                onSelectTournament = { id ->
                                    viewModel.selectTournament(id)
                                    navController.navigate(NoirRoutes.TOURNAMENT_OVERVIEW)
                                },
                                onOpenPointTable = { navigateTopTab(NoirRoutes.TABLE) },
                                onOpenAiScan = {
                                    val targetMatch = matches.firstOrNull()
                                    if (targetMatch != null) {
                                        navController.navigate(NoirRoutes.aiScan(targetMatch.id))
                                    } else {
                                        navController.navigate(NoirRoutes.MATCHES)
                                    }
                                },
                                onOpenHighlights = { navigateTopTab(NoirRoutes.HIGHLIGHTS) },
                                onStartFreshDemo = { viewModel.startFreshClearDemo() },
                                onOpenPublicByCode = { code ->
                                    viewModel.openPublicTournamentByCode(code) {
                                        navController.navigate(NoirRoutes.PUBLIC_VIEW)
                                    }
                                },
                                onJoinInviteCode = { code ->
                                    viewModel.redeemInviteCode(code) {
                                        navController.navigate(NoirRoutes.TOURNAMENT_OVERVIEW)
                                    }
                                },
                                onSyncNow = { viewModel.syncPendingQueue() }
                            )
                        }

                        composable(NoirRoutes.TOURNAMENTS) {
                            TournamentListScreen(
                                language = language,
                                tournamentsState = tournamentsState,
                                currentUserId = viewModel.currentUserId,
                                onCreateClick = { navController.navigate(NoirRoutes.CREATE_TOURNAMENT) },
                                onOpenTournament = { id ->
                                    viewModel.selectTournament(id)
                                    navController.navigate(NoirRoutes.TOURNAMENT_OVERVIEW)
                                }
                            )
                        }

                        composable(NoirRoutes.TABLE) {
                            LivePointTableScreen(
                                language = language,
                                tournament = activeTournament,
                                stages = stages,
                                activeStage = activeStage,
                                selectedGroup = selectedGroup,
                                teams = teams,
                                matches = matches,
                                leaderboard = leaderboard,
                                onSelectStage = viewModel::selectStage,
                                onSelectGroup = viewModel::selectGroup,
                                onOpenTeamBreakdown = { teamId -> navController.navigate(NoirRoutes.teamBreakdown(teamId)) },
                                onOpenExport = { navController.navigate(NoirRoutes.EXPORT_CENTER) }
                            )
                        }

                        composable(NoirRoutes.HIGHLIGHTS) {
                            HighlightsHubScreen(
                                language = language,
                                tournament = activeTournament,
                                matches = matches,
                                playerLeaderboard = playerLeaderboard,
                                squadKillsLeaderboard = squadKillsLeaderboard,
                                onOpenMatchDetail = { matchId -> navController.navigate(NoirRoutes.matchDetail(matchId)) }
                            )
                        }

                        composable(NoirRoutes.SETTINGS) {
                            val tList = (tournamentsState as? com.example.model.UiState.Success)?.data.orEmpty()
                            val hasDemo = tList.any { it.demo && it.isOwner(viewModel.currentUserId) }
                            SettingsHubScreen(
                                language = language,
                                themeMode = themeMode,
                                userProfile = userProfile,
                                isOnline = isOnline,
                                pendingCount = pendingQueue.size,
                                hasDemoData = hasDemo,
                                onLanguageChange = viewModel::setLanguage,
                                onThemeChange = viewModel::setThemeMode,
                                onOpenBackup = { navController.navigate(NoirRoutes.BACKUP_RESTORE) },
                                onOpenPublicLookup = { navController.navigate(NoirRoutes.PUBLIC_VIEW) },
                                onStartFreshDemo = viewModel::startFreshClearDemo,
                                onSignedOut = { /* authStateFlow returns to AuthScreen */ }
                            )
                        }

                        composable(NoirRoutes.CREATE_TOURNAMENT) {
                            CreateTournamentScreen(
                                language = language,
                                onBack = { navController.popBackStack() },
                                onCreate = { name, org, dateStr, prize, sponsor, desc, color, pub, stType, lobby ->
                                    viewModel.createTournament(name, org, dateStr, prize, sponsor, desc, color, pub, stType, lobby) {
                                        navController.navigate(NoirRoutes.TOURNAMENT_OVERVIEW) {
                                            popUpTo(NoirRoutes.CREATE_TOURNAMENT) { inclusive = true }
                                        }
                                    }
                                }
                            )
                        }

                        composable(NoirRoutes.TOURNAMENT_OVERVIEW) {
                            TournamentOverviewScreen(
                                language = language,
                                tournament = activeTournament,
                                stages = stages,
                                activeStage = activeStage,
                                teams = teams,
                                matches = matches,
                                currentUserId = viewModel.currentUserId,
                                onBack = { navController.popBackStack() },
                                onSelectStage = viewModel::selectStage,
                                onEditTournament = { name, org, dateStr, prize, sponsor, desc, st, pub ->
                                    activeTournament?.let { t ->
                                        viewModel.updateTournament(t, name, org, dateStr, prize, sponsor, desc, st, pub)
                                    }
                                },
                                onDuplicate = viewModel::duplicateActiveTournament,
                                onDelete = {
                                    activeTournament?.let { t ->
                                        viewModel.deleteTournament(t.id) {
                                            navController.popBackStack()
                                        }
                                    }
                                },
                                onOpenStages = { navController.navigate(NoirRoutes.STAGES) },
                                onOpenTeams = { navController.navigate(NoirRoutes.TEAMS) },
                                onOpenMatches = { navController.navigate(NoirRoutes.MATCHES) },
                                onOpenPointTable = { navigateTopTab(NoirRoutes.TABLE) },
                                onOpenScoring = { navController.navigate(NoirRoutes.SCORING_SETTINGS) },
                                onOpenExport = { navController.navigate(NoirRoutes.EXPORT_CENTER) },
                                onOpenPublicView = {
                                    activeTournament?.let { viewModel.openPublicTournamentById(it.id) }
                                    navController.navigate(NoirRoutes.PUBLIC_VIEW)
                                },
                                onOpenCoHosts = { navController.navigate(NoirRoutes.COHOSTS) },
                                onOpenHistory = { navController.navigate(NoirRoutes.EDIT_HISTORY) },
                                onOpenBackup = { navController.navigate(NoirRoutes.BACKUP_RESTORE) }
                            )
                        }

                        composable(NoirRoutes.STAGES) {
                            StageGroupManagementScreen(
                                language = language,
                                tournament = activeTournament,
                                stages = stages,
                                activeStage = activeStage,
                                currentUserId = viewModel.currentUserId,
                                onBack = { navController.popBackStack() },
                                onSelectStage = viewModel::selectStage,
                                onSaveStage = viewModel::saveStage,
                                onPromoteQualified = viewModel::promoteQualifiedToNextStage
                            )
                        }

                        composable(NoirRoutes.TEAMS) {
                            TeamManagementScreen(
                                language = language,
                                tournament = activeTournament,
                                activeStage = activeStage,
                                teams = teams,
                                matches = matches,
                                currentUserId = viewModel.currentUserId,
                                onBack = { navController.popBackStack() },
                                onSaveTeam = viewModel::saveTeam,
                                onBulkImport = viewModel::bulkImportTeams,
                                onDeleteTeam = viewModel::deleteTeam,
                                onOpenRoster = { teamId -> navController.navigate(NoirRoutes.roster(teamId)) }
                            )
                        }

                        composable(
                            route = NoirRoutes.ROSTER,
                            arguments = listOf(navArgument("teamId") { type = NavType.StringType })
                        ) { backEntry ->
                            val teamId = backEntry.arguments?.getString("teamId").orEmpty()
                            val team = teams.firstOrNull { it.id == teamId }
                            PlayerRosterScreen(
                                language = language,
                                tournament = activeTournament,
                                team = team,
                                privatePlayers = privatePlayers,
                                currentUserId = viewModel.currentUserId,
                                onBack = { navController.popBackStack() },
                                onSavePlayer = viewModel::savePrivatePlayer,
                                onDeletePlayer = viewModel::deletePrivatePlayer
                            )
                        }

                        composable(NoirRoutes.MATCHES) {
                            MatchManagementScreen(
                                language = language,
                                tournament = activeTournament,
                                activeStage = activeStage,
                                matches = matches,
                                currentUserId = viewModel.currentUserId,
                                onBack = { navController.popBackStack() },
                                onCreateOrUpdateMatch = { name, map, num, grp, time, id ->
                                    viewModel.createOrUpdateMatch(name, map, num, grp, time, id)
                                },
                                onDeleteMatch = viewModel::deleteMatch,
                                onOpenAiScan = { matchId -> navController.navigate(NoirRoutes.aiScan(matchId)) },
                                onOpenManualEntry = { matchId -> navController.navigate(NoirRoutes.manualEntry(matchId)) },
                                onOpenMatchDetail = { matchId -> navController.navigate(NoirRoutes.matchDetail(matchId)) }
                            )
                        }

                        composable(
                            route = NoirRoutes.AI_SCAN,
                            arguments = listOf(navArgument("matchId") { type = NavType.StringType })
                        ) { backEntry ->
                            val matchId = backEntry.arguments?.getString("matchId").orEmpty()
                            val match = matches.firstOrNull { it.id == matchId }
                            AiScreenshotFlowScreen(
                                language = language,
                                match = match,
                                stage = activeStage,
                                teams = teams,
                                aiState = aiState,
                                onBack = { navController.popBackStack() },
                                onAnalyzeUris = { uris -> viewModel.analyzeScreenshots(context, uris) },
                                onClearAi = viewModel::clearAiState,
                                onFallbackToManual = {
                                    viewModel.clearAiState()
                                    navController.navigate(NoirRoutes.manualEntry(matchId)) {
                                        popUpTo(NoirRoutes.AI_SCAN) { inclusive = true }
                                    }
                                },
                                onRememberAlias = viewModel::rememberNameCorrection,
                                onApplyConfirmedResults = { res, mvpName, mvpTeamId, mvpReason, uris ->
                                    if (match != null) {
                                        viewModel.saveMatchResults(match, res, mvpName, mvpTeamId, mvpReason, uris) {
                                            viewModel.clearAiState()
                                            navController.popBackStack()
                                        }
                                    }
                                }
                            )
                        }

                        composable(
                            route = NoirRoutes.MANUAL_ENTRY,
                            arguments = listOf(navArgument("matchId") { type = NavType.StringType })
                        ) { backEntry ->
                            val matchId = backEntry.arguments?.getString("matchId").orEmpty()
                            val match = matches.firstOrNull { it.id == matchId }
                            ManualResultEntryScreen(
                                language = language,
                                match = match,
                                stage = activeStage,
                                teams = teams,
                                onBack = { navController.popBackStack() },
                                onSaveResults = { res, mvpName, mvpTeamId, mvpReason ->
                                    if (match != null) {
                                        viewModel.saveMatchResults(match, res, mvpName, mvpTeamId, mvpReason) {
                                            navController.popBackStack()
                                        }
                                    }
                                }
                            )
                        }

                        composable(
                            route = NoirRoutes.MATCH_DETAIL,
                            arguments = listOf(navArgument("matchId") { type = NavType.StringType })
                        ) { backEntry ->
                            val matchId = backEntry.arguments?.getString("matchId").orEmpty()
                            val match = matches.firstOrNull { it.id == matchId }
                            MatchDetailScreen(
                                language = language,
                                tournament = activeTournament,
                                match = match,
                                screenshots = privateScreenshots,
                                currentUserId = viewModel.currentUserId,
                                onBack = { navController.popBackStack() },
                                onOpenAiScan = { navController.navigate(NoirRoutes.aiScan(matchId)) },
                                onOpenManualEntry = { navController.navigate(NoirRoutes.manualEntry(matchId)) },
                                onDeleteScreenshot = viewModel::deleteScreenshot
                            )
                        }

                        composable(
                            route = NoirRoutes.TEAM_BREAKDOWN,
                            arguments = listOf(navArgument("teamId") { type = NavType.StringType })
                        ) { backEntry ->
                            val teamId = backEntry.arguments?.getString("teamId").orEmpty()
                            val team = teams.firstOrNull { it.id == teamId }
                            val row = leaderboard.firstOrNull { it.team.id == teamId }
                            TeamBreakdownScreen(
                                language = language,
                                tournament = activeTournament,
                                team = team,
                                row = row,
                                matches = matches,
                                privatePlayers = privatePlayers,
                                currentUserId = viewModel.currentUserId,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(NoirRoutes.EXPORT_CENTER) {
                            ExportCenterScreen(
                                language = language,
                                tournament = activeTournament,
                                activeStage = activeStage,
                                leaderboard = leaderboard,
                                playerLeaderboard = playerLeaderboard,
                                matches = matches,
                                onBack = { navController.popBackStack() },
                                onMessage = viewModel::showMessage
                            )
                        }

                        composable(NoirRoutes.PUBLIC_VIEW) {
                            PublicTournamentScreen(
                                language = language,
                                publicTournament = publicTournament,
                                publicStages = publicStages,
                                publicTeams = publicTeams,
                                publicMatches = publicMatches,
                                onBack = { navController.popBackStack() },
                                onLookupCode = { code -> viewModel.openPublicTournamentByCode(code) {} }
                            )
                        }

                        composable(NoirRoutes.SCORING_SETTINGS) {
                            val savedPresets = remember(userProfile) {
                                userProfile?.scoringPresets?.map { ScoringPreset.fromMap(it) }.orEmpty()
                            }
                            ScoringSettingsScreen(
                                language = language,
                                activeStage = activeStage,
                                savedPresets = savedPresets,
                                onBack = { navController.popBackStack() },
                                onSaveStageScoring = { updated ->
                                    viewModel.saveStage(updated, isNew = false)
                                    navController.popBackStack()
                                },
                                onSaveCustomPreset = viewModel::saveCustomScoringPreset
                            )
                        }

                        composable(NoirRoutes.COHOSTS) {
                            CoHostManagementScreen(
                                language = language,
                                tournament = activeTournament,
                                invites = invites,
                                onBack = { navController.popBackStack() },
                                onCreateInvite = { role -> viewModel.createCoHostInvite(role) {} },
                                onRevokeInvite = viewModel::revokeInvite,
                                onJoinByCode = { code ->
                                    viewModel.redeemInviteCode(code) {
                                        navController.navigate(NoirRoutes.TOURNAMENT_OVERVIEW)
                                    }
                                }
                            )
                        }

                        composable(NoirRoutes.EDIT_HISTORY) {
                            EditHistoryScreen(
                                language = language,
                                tournament = activeTournament,
                                auditLogs = auditLogs,
                                onBack = { navController.popBackStack() },
                                onUndoMatch = viewModel::undoRecentMatchEdit
                            )
                        }

                        composable(NoirRoutes.BACKUP_RESTORE) {
                            BackupRestoreScreen(
                                language = language,
                                tournament = activeTournament,
                                isOnline = isOnline,
                                pendingQueue = pendingQueue,
                                onBack = { navController.popBackStack() },
                                onSyncNow = viewModel::syncPendingQueue,
                                onGenerateBackupJson = viewModel::exportBackupJson,
                                onRestoreBackupJson = { json ->
                                    viewModel.restoreFromBackupJson(json) {
                                        navController.navigate(NoirRoutes.TOURNAMENT_OVERVIEW)
                                    }
                                },
                                onMessage = viewModel::showMessage
                            )
                        }
                    }
                }
            }
        }
    }
}
