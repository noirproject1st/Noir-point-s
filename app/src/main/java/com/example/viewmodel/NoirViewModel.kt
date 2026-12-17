package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiScreenshotExtractor
import com.example.data.OfflinePreferencesStore
import com.example.data.TournamentRepository
import com.example.engine.ScoringEngine
import com.example.model.AppLanguage
import com.example.model.AuditLog
import com.example.model.ExtractedMatchReport
import com.example.model.Invite
import com.example.model.LeaderboardRow
import com.example.model.MatchRecord
import com.example.model.MemberRole
import com.example.model.PendingSyncAction
import com.example.model.PlayerKillEntry
import com.example.model.PlayerStatRow
import com.example.model.PrivatePlayer
import com.example.model.PrivateScreenshot
import com.example.model.ScoringPreset
import com.example.model.SquadKillRow
import com.example.model.SquadMatchResult
import com.example.model.Stage
import com.example.model.StageType
import com.example.model.Team
import com.example.model.ThemeMode
import com.example.model.Tournament
import com.example.model.TournamentStatus
import com.example.model.UiState
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

@OptIn(ExperimentalCoroutinesApi::class)
class NoirViewModel(
    private val repository: TournamentRepository,
    private val aiExtractor: AiScreenshotExtractor,
    private val offlineStore: OfflinePreferencesStore,
    val currentUserId: String
) : ViewModel() {

    private companion object {
        const val TAG = "NoirViewModel"
        const val STOP_MS = 5000L
    }

    val themeMode: StateFlow<ThemeMode> = offlineStore.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), ThemeMode.DARK)

    val language: StateFlow<AppLanguage> = offlineStore.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), AppLanguage.EN)

    val onboardingDone: StateFlow<Boolean> = offlineStore.onboardingDoneFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), true)

    val isOnline: StateFlow<Boolean> = offlineStore.observeNetworkConnected()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), true)

    private val _pendingQueue = MutableStateFlow(offlineStore.readPendingQueue())
    val pendingQueue: StateFlow<List<PendingSyncAction>> = _pendingQueue.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _aiState = MutableStateFlow<UiState<ExtractedMatchReport>?>(null)
    val aiState: StateFlow<UiState<ExtractedMatchReport>?> = _aiState.asStateFlow()

    private val _selectedTournamentId = MutableStateFlow<String?>(null)
    val selectedTournamentId: StateFlow<String?> = _selectedTournamentId.asStateFlow()

    private val _selectedStageId = MutableStateFlow<String?>(null)
    val selectedStageId: StateFlow<String?> = _selectedStageId.asStateFlow()

    private val _selectedGroup = MutableStateFlow("ALL")
    val selectedGroup: StateFlow<String> = _selectedGroup.asStateFlow()

    private val _publicTournamentId = MutableStateFlow<String?>(null)

    private val undoMatchBackup = mutableMapOf<String, MatchRecord>()

    private fun <T> Flow<T>.toSafeUiState(label: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Error observing $label", root)
                emit(UiState.Error(root.message ?: "Failed to load $label"))
            }

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing userProfile", error)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null)

    val tournamentsState: StateFlow<UiState<List<Tournament>>> =
        repository.observeMyTournaments(currentUserId)
            .toSafeUiState("tournaments")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), UiState.Loading)

    val activeTournament: StateFlow<Tournament?> = combine(
        tournamentsState,
        _selectedTournamentId
    ) { state, selectedId ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == selectedId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null)

    val stages: StateFlow<List<Stage>> = activeTournament
        .flatMapLatest { t ->
            if (t == null) flowOf(emptyList())
            else repository.observeStages(t.id, publicOnly = false).catch { if (it is CancellationException) throw it; emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val activeStage: StateFlow<Stage?> = combine(stages, _selectedStageId, activeTournament) { list, selId, tourney ->
        list.firstOrNull { it.id == selId }
            ?: list.firstOrNull { it.id == tourney?.activeStageId }
            ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null)

    val teams: StateFlow<List<Team>> = activeTournament
        .flatMapLatest { t ->
            if (t == null) flowOf(emptyList())
            else repository.observeTeams(t.id, publicOnly = false).catch { if (it is CancellationException) throw it; emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val matches: StateFlow<List<MatchRecord>> = activeTournament
        .flatMapLatest { t ->
            if (t == null) flowOf(emptyList())
            else repository.observeMatches(t.id, publicOnly = false).catch { if (it is CancellationException) throw it; emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val privatePlayers: StateFlow<List<PrivatePlayer>> = activeTournament
        .flatMapLatest { t ->
            if (t == null || !t.canEditMatches(currentUserId)) flowOf(emptyList())
            else repository.observePrivatePlayers(t.id, isOwner = t.isOwner(currentUserId))
                .catch { if (it is CancellationException) throw it; emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val privateScreenshots: StateFlow<List<PrivateScreenshot>> = activeTournament
        .flatMapLatest { t ->
            if (t == null || !t.canEditMatches(currentUserId)) flowOf(emptyList())
            else repository.observePrivateScreenshots(t.id, isOwner = t.isOwner(currentUserId))
                .catch { if (it is CancellationException) throw it; emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val auditLogs: StateFlow<List<AuditLog>> = activeTournament
        .flatMapLatest { t ->
            if (t == null || !t.canEditMatches(currentUserId)) flowOf(emptyList())
            else repository.observeAuditLogs(t.id, isOwner = t.isOwner(currentUserId))
                .catch { if (it is CancellationException) throw it; emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val invites: StateFlow<List<Invite>> = activeTournament
        .flatMapLatest { t ->
            if (t == null || !t.isOwner(currentUserId)) flowOf(emptyList())
            else repository.observeInvites(currentUserId)
                .catch { if (it is CancellationException) throw it; emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    // Live computed leaderboards
    val leaderboard: StateFlow<List<LeaderboardRow>> = combine(
        teams,
        matches,
        activeStage,
        _selectedGroup,
        stages
    ) { teamList, matchList, stage, group, allStages ->
        val carryMap = if (stage != null && stage.carryForwardPoints && stage.orderIndex > 0) {
            val prevStage = allStages.firstOrNull { it.orderIndex == stage.orderIndex - 1 }
            if (prevStage != null) {
                ScoringEngine.computeLeaderboard(teamList, matchList, prevStage, "ALL")
                    .associate { it.team.id to it.totalPoints }
            } else emptyMap()
        } else emptyMap()
        ScoringEngine.computeLeaderboard(teamList, matchList, stage, group, carryMap)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val overallLeaderboard: StateFlow<List<LeaderboardRow>> = combine(
        teams,
        matches,
        activeStage
    ) { teamList, matchList, stage ->
        ScoringEngine.computeLeaderboard(teamList, matchList, stage, "ALL")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val playerLeaderboard: StateFlow<List<PlayerStatRow>> = combine(teams, matches) { teamList, matchList ->
        ScoringEngine.computePlayerLeaderboard(teamList, matchList)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val squadKillsLeaderboard: StateFlow<List<SquadKillRow>> = combine(teams, matches) { teamList, matchList ->
        ScoringEngine.computeSquadKillsLeaderboard(teamList, matchList)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    // Public Tournament View (strictly public-safe collections)
    val publicTournament: StateFlow<Tournament?> = _publicTournamentId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(null)
            else repository.observeTournament(id).catch { if (it is CancellationException) throw it; emit(null) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null)

    val publicStages: StateFlow<List<Stage>> = _publicTournamentId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else repository.observeStages(id, publicOnly = true).catch { if (it is CancellationException) throw it; emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val publicTeams: StateFlow<List<Team>> = _publicTournamentId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else repository.observeTeams(id, publicOnly = true).catch { if (it is CancellationException) throw it; emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val publicMatches: StateFlow<List<MatchRecord>> = _publicTournamentId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMatches(id, publicOnly = true).catch { if (it is CancellationException) throw it; emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(language.value, themeMode.value)
            repository.ensureDemoTournamentIfEmpty()
        }
        viewModelScope.launch {
            isOnline.collect { online ->
                if (online && _pendingQueue.value.isNotEmpty()) {
                    syncPendingQueue()
                }
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun selectTournament(id: String) {
        _selectedTournamentId.value = id
        _selectedStageId.value = null
        _selectedGroup.value = "ALL"
    }

    fun selectStage(stageId: String) {
        _selectedStageId.value = stageId
        _selectedGroup.value = "ALL"
    }

    fun selectGroup(group: String) {
        _selectedGroup.value = group
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            offlineStore.setThemeMode(mode)
            repository.updateUserPreferences(language.value, mode)
        }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch {
            offlineStore.setLanguage(lang)
            repository.updateUserPreferences(lang, themeMode.value)
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            offlineStore.setOnboardingDone(true)
        }
    }

    fun startFreshClearDemo() {
        val currentList = (tournamentsState.value as? UiState.Success)?.data.orEmpty()
        val demoList = currentList.filter { it.demo && it.isOwner(currentUserId) }
        viewModelScope.launch {
            var removed = 0
            demoList.forEach { d ->
                if (repository.deleteTournament(d.id).isSuccess) removed++
            }
            _statusMessage.value = "Cleared $removed demo tournament(s). Ready to start fresh."
        }
    }

    fun createTournament(
        name: String,
        organizer: String,
        dateStr: String,
        prizePool: String,
        sponsor: String,
        description: String,
        accentHex: String,
        publicVisible: Boolean,
        stageType: StageType,
        lobbySize: Int,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.createTournament(
                name, organizer, dateStr, prizePool, sponsor,
                description, accentHex, publicVisible, stageType, lobbySize
            )
            res.onSuccess { id ->
                _selectedTournamentId.value = id
                _statusMessage.value = "Tournament created"
                onCreated(id)
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to create tournament"
            }
        }
    }

    fun updateTournament(
        tournament: Tournament,
        name: String,
        organizer: String,
        dateStr: String?,
        prizePool: String?,
        sponsor: String?,
        description: String?,
        status: TournamentStatus,
        publicVisible: Boolean
    ) {
        viewModelScope.launch {
            repository.updateTournamentDetails(
                tournament, name, organizer, dateStr, prizePool, sponsor,
                description, status, publicVisible, activeStage.value?.id
            ).onSuccess {
                _statusMessage.value = "Tournament updated"
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Update failed"
            }
        }
    }

    fun duplicateActiveTournament() {
        val t = activeTournament.value ?: return
        viewModelScope.launch {
            repository.duplicateTournament(t, stages.value, teams.value)
                .onSuccess { newId ->
                    _selectedTournamentId.value = newId
                    _statusMessage.value = "Tournament duplicated"
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Duplicate failed" }
        }
    }

    fun deleteTournament(tournamentId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteTournament(tournamentId)
                .onSuccess {
                    _selectedTournamentId.value = null
                    _statusMessage.value = "Tournament deleted"
                    onDeleted()
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun saveStage(stage: Stage, isNew: Boolean) {
        val t = activeTournament.value ?: return
        viewModelScope.launch {
            repository.saveStage(t, stage, isNew)
                .onSuccess { id ->
                    _selectedStageId.value = id
                    _statusMessage.value = "Stage & scoring saved"
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to save stage" }
        }
    }

    fun saveCustomScoringPreset(name: String, placementPoints: List<Int>, killPointValue: Int, lobbySize: Int) {
        val currentPresets = userProfile.value?.scoringPresets?.map { ScoringPreset.fromMap(it) }.orEmpty()
        val newPreset = ScoringPreset(
            id = "preset_${System.currentTimeMillis()}",
            name = name.trim().ifBlank { "Custom Preset" },
            placementPoints = placementPoints,
            killPointValue = killPointValue,
            lobbySize = lobbySize
        )
        viewModelScope.launch {
            repository.saveScoringPresets(currentPresets + newPreset)
                .onSuccess { _statusMessage.value = "Scoring preset saved" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to save preset" }
        }
    }

    fun promoteQualifiedToNextStage(targetStage: Stage) {
        val t = activeTournament.value ?: return
        val qualifiedIds = leaderboard.value.filter { it.qualified }.map { it.team.id }
        if (qualifiedIds.isEmpty()) {
            _statusMessage.value = "No qualified squads to promote."
            return
        }
        viewModelScope.launch {
            repository.promoteQualifiedTeams(t, targetStage, qualifiedIds)
                .onSuccess {
                    _selectedStageId.value = targetStage.id
                    _statusMessage.value = "Promoted ${qualifiedIds.size} qualified squads to ${targetStage.name}"
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Promotion failed" }
        }
    }

    fun saveTeam(team: Team, isNew: Boolean) {
        val t = activeTournament.value ?: return
        viewModelScope.launch {
            repository.saveTeam(t, team, isNew)
                .onSuccess { _statusMessage.value = if (isNew) "Squad added" else "Squad updated" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to save squad" }
        }
    }

    fun bulkImportTeams(rawText: String, groupId: String) {
        val t = activeTournament.value ?: return
        val stageId = activeStage.value?.id ?: t.activeStageId ?: "stage_1"
        val parsed = rawText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.lowercase().startsWith("team,") && !it.lowercase().startsWith("name,") }
            .map { line ->
                val parts = line.split(",", "|", "\t").map { it.trim() }
                val name = parts.getOrNull(0).orEmpty()
                val tag = parts.getOrNull(1).orEmpty()
                name to tag
            }
        viewModelScope.launch {
            repository.bulkAddTeams(t, parsed, groupId, stageId)
                .onSuccess { count -> _statusMessage.value = "Imported $count squad(s)" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Import failed" }
        }
    }

    fun deleteTeam(teamId: String) {
        val t = activeTournament.value ?: return
        viewModelScope.launch {
            repository.deleteTeam(t, teamId)
                .onSuccess { _statusMessage.value = "Squad removed" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Remove failed" }
        }
    }

    fun savePrivatePlayer(team: Team, name: String, inGameId: String, roleLabel: String, existingId: String? = null) {
        val t = activeTournament.value ?: return
        viewModelScope.launch {
            repository.savePrivatePlayer(t, team, name, inGameId, roleLabel, existingId)
                .onSuccess { _statusMessage.value = "Player saved" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to save player" }
        }
    }

    fun deletePrivatePlayer(player: PrivatePlayer) {
        val t = activeTournament.value ?: return
        val team = teams.value.firstOrNull { it.id == player.teamId }
        viewModelScope.launch {
            repository.deletePrivatePlayer(t, player, team)
                .onSuccess { _statusMessage.value = "Player deleted" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun createOrUpdateMatch(
        name: String,
        mapName: String,
        matchNumber: Int,
        groupId: String,
        scheduledTime: String?,
        existingMatchId: String? = null,
        onDone: (String) -> Unit = {}
    ) {
        val t = activeTournament.value ?: return
        val stageId = activeStage.value?.id ?: t.activeStageId ?: "stage_1"
        viewModelScope.launch {
            repository.createOrUpdateMatchMeta(t, stageId, groupId, matchNumber, name, mapName, scheduledTime, existingMatchId)
                .onSuccess { id ->
                    _statusMessage.value = "Match saved"
                    onDone(id)
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to save match" }
        }
    }

    fun deleteMatch(matchId: String) {
        val t = activeTournament.value ?: return
        viewModelScope.launch {
            repository.deleteMatch(t, matchId)
                .onSuccess { _statusMessage.value = "Match deleted" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to delete match" }
        }
    }

    fun deleteScreenshot(screenshotId: String) {
        val t = activeTournament.value ?: return
        viewModelScope.launch {
            repository.deleteScreenshot(t, screenshotId)
                .onSuccess { _statusMessage.value = "Screenshot removed" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Remove failed" }
        }
    }

    fun analyzeScreenshots(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) {
            _aiState.value = UiState.Error("Please select at least one match screenshot.")
            return
        }
        val lobbySize = activeStage.value?.lobbySize ?: 12
        val aliases = userProfile.value?.learnedAliases ?: emptyMap()
        val currentTeams = teams.value
        viewModelScope.launch {
            _aiState.value = UiState.Loading
            val res = aiExtractor.extractFromUris(context, uris, currentTeams, aliases, lobbySize)
            res.onSuccess { report ->
                _aiState.value = UiState.Success(report)
            }.onFailure { err ->
                _aiState.value = UiState.Error(err.localizedMessage ?: "Screenshot analysis failed.")
            }
        }
    }

    fun clearAiState() {
        _aiState.value = null
    }

    fun rememberNameCorrection(rawName: String, confirmedName: String) {
        if (rawName.isBlank() || confirmedName.isBlank() || rawName.equals(confirmedName, ignoreCase = true)) return
        viewModelScope.launch {
            repository.saveLearnedAlias(rawName, confirmedName)
        }
    }

    fun saveMatchResults(
        match: MatchRecord,
        results: List<SquadMatchResult>,
        mvpName: String?,
        mvpTeamId: String?,
        mvpReason: String?,
        screenshotUris: List<String> = emptyList(),
        onSaved: () -> Unit = {}
    ) {
        val t = activeTournament.value ?: return
        val stage = activeStage.value ?: Stage(id = match.stageId)
        undoMatchBackup[match.id] = match

        if (!isOnline.value) {
            val payload = JSONObject().apply {
                put("mvpName", mvpName ?: "")
                put("mvpTeamId", mvpTeamId ?: "")
                put("mvpReason", mvpReason ?: "")
                put("results", JSONArray(results.map { JSONObject(it.toMap()) }))
            }
            val action = PendingSyncAction(
                id = "${t.id}_${match.id}",
                tournamentId = t.id,
                matchId = match.id,
                payloadJson = payload.toString(),
                summary = "${match.name} (${results.size} squads)",
                timestampMillis = System.currentTimeMillis()
            )
            _pendingQueue.value = offlineStore.enqueuePendingAction(action)
            _statusMessage.value = "Saved offline to queue — will sync when online"
            onSaved()
            return
        }

        viewModelScope.launch {
            repository.saveMatchResults(t, match, stage, results, mvpName, mvpTeamId, mvpReason, screenshotUris)
                .onSuccess {
                    _statusMessage.value = "Match results confirmed & leaderboard updated"
                    onSaved()
                }
                .onFailure {
                    _statusMessage.value = it.localizedMessage ?: "Failed to save match results"
                }
        }
    }

    fun syncPendingQueue() {
        val items = _pendingQueue.value
        val t = activeTournament.value ?: return
        val stage = activeStage.value ?: Stage()
        if (items.isEmpty()) return

        viewModelScope.launch {
            var synced = 0
            items.forEach { action ->
                if (action.tournamentId == t.id) {
                    val match = matches.value.firstOrNull { it.id == action.matchId }
                    if (match != null) {
                        val obj = JSONObject(action.payloadJson)
                        val arr = obj.optJSONArray("results") ?: JSONArray()
                        val list = (0 until arr.length()).map { idx ->
                            val r = arr.getJSONObject(idx)
                            val pArr = r.optJSONArray("playerKills") ?: JSONArray()
                            val pKills = (0 until pArr.length()).map { pIdx ->
                                val p = pArr.getJSONObject(pIdx)
                                PlayerKillEntry(
                                    playerName = p.optString("playerName"),
                                    kills = p.optInt("kills"),
                                    damage = p.optInt("damage")
                                )
                            }
                            SquadMatchResult(
                                teamId = r.optString("teamId"),
                                teamName = r.optString("teamName"),
                                teamTag = r.optString("teamTag"),
                                placement = r.optInt("placement"),
                                teamKills = r.optInt("teamKills"),
                                bonusPoints = r.optInt("bonusPoints"),
                                penaltyPoints = r.optInt("penaltyPoints"),
                                playerKills = pKills
                            )
                        }
                        val res = repository.saveMatchResults(
                            t, match, stage, list,
                            obj.optString("mvpName").ifBlank { null },
                            obj.optString("mvpTeamId").ifBlank { null },
                            obj.optString("mvpReason").ifBlank { null }
                        )
                        if (res.isSuccess) {
                            _pendingQueue.value = offlineStore.removePendingAction(action.id)
                            synced++
                        }
                    }
                }
            }
            if (synced > 0) {
                _statusMessage.value = "Synced $synced offline match update(s) to cloud"
            }
        }
    }

    fun undoRecentMatchEdit(matchId: String) {
        val prev = undoMatchBackup.remove(matchId) ?: run {
            _statusMessage.value = "No recent local snapshot available to undo for this match."
            return
        }
        val t = activeTournament.value ?: return
        val stage = activeStage.value ?: Stage(id = prev.stageId)
        viewModelScope.launch {
            repository.saveMatchResults(
                t, prev, stage, prev.parsedResults(),
                prev.mvpPlayerName, prev.mvpTeamId, prev.mvpReason
            ).onSuccess {
                _statusMessage.value = "Reverted ${prev.name} to previous state"
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Undo failed"
            }
        }
    }

    fun createCoHostInvite(role: MemberRole, onCode: (String) -> Unit) {
        val t = activeTournament.value ?: return
        viewModelScope.launch {
            repository.createInvite(t, role)
                .onSuccess { code ->
                    _statusMessage.value = "Invite code generated: $code"
                    onCode(code)
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to create invite" }
        }
    }

    fun redeemInviteCode(code: String, onJoined: (String) -> Unit) {
        viewModelScope.launch {
            repository.redeemInvite(code)
                .onSuccess { tId ->
                    _selectedTournamentId.value = tId
                    _statusMessage.value = "Joined tournament successfully"
                    onJoined(tId)
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Could not join invite" }
        }
    }

    fun revokeInvite(code: String) {
        viewModelScope.launch {
            repository.revokeInvite(code)
                .onSuccess { _statusMessage.value = "Invite revoked" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Revoke failed" }
        }
    }

    fun openPublicTournamentByCode(code: String, onFound: (String) -> Unit) {
        viewModelScope.launch {
            repository.findPublicTournamentByCode(code)
                .onSuccess { found ->
                    if (found != null) {
                        _publicTournamentId.value = found.id
                        onFound(found.id)
                    } else {
                        _statusMessage.value = "No public tournament found for code '$code'"
                    }
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Lookup failed" }
        }
    }

    fun openPublicTournamentById(tournamentId: String) {
        _publicTournamentId.value = tournamentId
    }

    fun exportBackupJson(): String? {
        val t = activeTournament.value ?: return null
        return repository.exportTournamentBackupJson(t, stages.value, teams.value, matches.value)
    }

    fun restoreFromBackupJson(jsonText: String, onRestored: (String) -> Unit) {
        viewModelScope.launch {
            repository.restoreTournamentFromJson(jsonText)
                .onSuccess { id ->
                    _selectedTournamentId.value = id
                    _statusMessage.value = "Tournament restored from backup"
                    onRestored(id)
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Restore failed — check JSON format" }
        }
    }
}
