package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.engine.ScoringEngine
import com.example.i18n.AppStrings
import com.example.model.AppLanguage
import com.example.model.ConfidenceLevel
import com.example.model.ExtractedMatchReport
import com.example.model.ExtractedPlayerDraft
import com.example.model.ExtractedSquadDraft
import com.example.model.MatchRecord
import com.example.model.MatchStatus
import com.example.model.PlayerKillEntry
import com.example.model.PrivateScreenshot
import com.example.model.SquadMatchResult
import com.example.model.Stage
import com.example.model.Team
import com.example.model.Tournament
import com.example.model.UiState
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.NoirCard
import com.example.ui.components.NoirTopBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.BooyahGold
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.QualifiedGreen
import com.example.ui.theme.WarningAmber
import java.util.UUID

private val FREE_FIRE_MAPS = listOf("Bermuda", "Purgatory", "Kalahari", "Alpine", "Nexterra")

@Composable
fun MatchManagementScreen(
    language: AppLanguage,
    tournament: Tournament?,
    activeStage: Stage?,
    matches: List<MatchRecord>,
    currentUserId: String,
    onBack: () -> Unit,
    onCreateOrUpdateMatch: (String, String, Int, String, String?, String?) -> Unit,
    onDeleteMatch: (String) -> Unit,
    onOpenAiScan: (String) -> Unit,
    onOpenManualEntry: (String) -> Unit,
    onOpenMatchDetail: (String) -> Unit
) {
    val canEdit = tournament?.canEditMatches(currentUserId) == true
    val isOwner = tournament?.isOwner(currentUserId) == true
    val stageMatches = matches.filter { activeStage == null || it.stageId == activeStage.id }.sortedBy { it.matchNumber }

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingMatch by remember { mutableStateOf<MatchRecord?>(null) }
    var matchToDelete by remember { mutableStateOf<MatchRecord?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        NoirTopBar(
            title = AppStrings.t("matches", language),
            subtitle = activeStage?.name ?: tournament?.name,
            onBack = onBack,
            actions = {
                if (canEdit) {
                    IconButton(onClick = {
                        editingMatch = null
                        showCreateDialog = true
                    }, modifier = Modifier.testTag("add_match_btn")) {
                        Icon(Icons.Default.Add, contentDescription = "Create Match")
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (stageMatches.isEmpty()) {
                item {
                    EmptyStatePanel(
                        title = "No Matches Created",
                        description = "Create a match to upload Free Fire screenshots for Gemini AI extraction or enter scores manually.",
                        actionLabel = if (canEdit) "Create Match" else null,
                        onAction = if (canEdit) { { editingMatch = null; showCreateDialog = true } } else null
                    )
                }
            } else {
                itemsIndexed(stageMatches, key = { _, m -> m.id }) { idx, match ->
                    NoirCard(
                        highlightBorder = match.status == MatchStatus.COMPLETED.name,
                        modifier = Modifier.clickable { onOpenMatchDetail(match.id) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(
                                        text = match.mapName.uppercase(),
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    StatusPill(
                                        text = match.status,
                                        containerColor = if (match.status == MatchStatus.COMPLETED.name) QualifiedGreen.copy(alpha = 0.2f) else WarningAmber.copy(alpha = 0.2f),
                                        contentColor = if (match.status == MatchStatus.COMPLETED.name) QualifiedGreen else WarningAmber
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("#${match.matchNumber} • ${match.name}", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = buildString {
                                        append(match.groupId)
                                        if (!match.scheduledTime.isNullOrBlank()) append(" • ${match.scheduledTime}")
                                        if (!match.mvpPlayerName.isNullOrBlank()) append(" • POTM: ${match.mvpPlayerName}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (canEdit) {
                                Row {
                                    if (idx > 0) {
                                        IconButton(onClick = {
                                            val prev = stageMatches[idx - 1]
                                            onCreateOrUpdateMatch(match.name, match.mapName, prev.matchNumber, match.groupId, match.scheduledTime, match.id)
                                            onCreateOrUpdateMatch(prev.name, prev.mapName, match.matchNumber, prev.groupId, prev.scheduledTime, prev.id)
                                        }) {
                                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up")
                                        }
                                    }
                                    IconButton(onClick = { editingMatch = match; showCreateDialog = true }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Rename / Edit Match")
                                    }
                                    if (isOwner) {
                                        IconButton(onClick = { matchToDelete = match }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete Match", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }

                        if (canEdit) {
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onOpenAiScan(match.id) },
                                    modifier = Modifier.weight(1f).testTag("match_ai_scan_${match.id}")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(AppStrings.t("ai_scan", language), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { onOpenManualEntry(match.id) },
                                    modifier = Modifier.weight(1f).testTag("match_manual_entry_${match.id}")
                                ) {
                                    Text(AppStrings.t("manual_entry", language), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        val nextNum = editingMatch?.matchNumber ?: ((stageMatches.maxOfOrNull { it.matchNumber } ?: 0) + 1)
        var mName by remember { mutableStateOf(editingMatch?.name ?: "Match $nextNum") }
        var mMap by remember { mutableStateOf(editingMatch?.mapName ?: FREE_FIRE_MAPS.first()) }
        var mGroup by remember { mutableStateOf(editingMatch?.groupId ?: activeStage?.groups?.firstOrNull() ?: "Group A") }
        var mTime by remember { mutableStateOf(editingMatch?.scheduledTime.orEmpty()) }
        val groups = activeStage?.groups ?: listOf("Group A")

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(if (editingMatch == null) "Create Match" else "Edit Match") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = mName, onValueChange = { mName = it }, label = { Text("Match Name") }, singleLine = true)
                    Text("Map", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FREE_FIRE_MAPS.forEach { mp ->
                            FilterChip(selected = mMap == mp, onClick = { mMap = mp }, label = { Text(mp) })
                        }
                    }
                    Text("Group", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        groups.forEach { gp ->
                            FilterChip(selected = mGroup == gp, onClick = { mGroup = gp }, label = { Text(gp) })
                        }
                    }
                    OutlinedTextField(value = mTime, onValueChange = { mTime = it }, label = { Text("Date / Time (Optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    showCreateDialog = false
                    onCreateOrUpdateMatch(mName.ifBlank { "Match $nextNum" }, mMap, nextNum, mGroup, mTime.ifBlank { null }, editingMatch?.id)
                }) { Text(AppStrings.t("save", language)) }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text(AppStrings.t("cancel", language)) } }
        )
    }

    if (matchToDelete != null) {
        ConfirmDialog(
            title = "Delete ${matchToDelete!!.name}?",
            message = "Deleting this match will remove its scores and recalculate the leaderboard.",
            confirmLabel = AppStrings.t("delete", language),
            cancelLabel = AppStrings.t("cancel", language),
            destructive = true,
            onConfirm = {
                val id = matchToDelete!!.id
                matchToDelete = null
                onDeleteMatch(id)
            },
            onDismiss = { matchToDelete = null }
        )
    }
}

@Composable
fun AiScreenshotFlowScreen(
    language: AppLanguage,
    match: MatchRecord?,
    stage: Stage?,
    teams: List<Team>,
    aiState: UiState<ExtractedMatchReport>?,
    onBack: () -> Unit,
    onAnalyzeUris: (List<Uri>) -> Unit,
    onClearAi: () -> Unit,
    onFallbackToManual: () -> Unit,
    onRememberAlias: (String, String) -> Unit,
    onApplyConfirmedResults: (
        results: List<SquadMatchResult>,
        mvpName: String?,
        mvpTeamId: String?,
        mvpReason: String?,
        screenshotUris: List<String>
    ) -> Unit
) {
    val context = LocalContext.current
    var selectedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) selectedUris = uris
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NoirTopBar(
            title = when (aiState) {
                is UiState.Loading -> "AI Processing"
                is UiState.Success -> AppStrings.t("review_ai", language)
                else -> AppStrings.t("ai_scan", language)
            },
            subtitle = match?.let { "${it.name} (${it.mapName})" },
            onBack = {
                onClearAi()
                onBack()
            }
        )

        when (aiState) {
            is UiState.Loading -> {
                // Screen 14: AI Processing Screen
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_onboarding_ai),
                        contentDescription = "Gemini AI Processing",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(20.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.height(24.dp))
                    CircularProgressIndicator(modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(16.dp))
                    Text("Analyzing Free Fire Result Screenshots...", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Extracting squad placements, kills, players, and MVP using Gemini Vision.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            is UiState.Success -> {
                // Screen 15: AI Result Review Interface
                AiReviewEditor(
                    language = language,
                    report = aiState.data,
                    match = match,
                    stage = stage,
                    teams = teams,
                    selectedUris = selectedUris,
                    onRememberAlias = onRememberAlias,
                    onReupload = { onClearAi() },
                    onApply = { results, mvpName, mvpTeamId, mvpReason ->
                        onApplyConfirmedResults(results, mvpName, mvpTeamId, mvpReason, selectedUris.map { it.toString() })
                    }
                )
            }

            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = DangerCrimson, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Screenshot Analysis Failed", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    Text(aiState.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = { onClearAi() }) { Text("Try Again") }
                        Button(onClick = onFallbackToManual) { Text(AppStrings.t("manual_entry", language)) }
                    }
                }
            }

            null -> {
                // Screen 13: Screenshot Upload Screen
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    NoirCard(highlightBorder = true) {
                        Image(
                            painter = painterResource(id = R.drawable.img_onboarding_ai),
                            contentDescription = "AI Scanner Preview",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("Upload Free Fire Match Screenshots", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Select one or multiple screenshots (Squad Ranking, Kill List, MVP screen). Results are ALWAYS reviewed by you before saving.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("pick_screenshots_button")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (selectedUris.isEmpty()) "Select Screenshots (Photo Picker)" else "Change Screenshots (${selectedUris.size})")
                        }
                    }

                    if (selectedUris.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            selectedUris.forEach { uri ->
                                AsyncImage(
                                    model = uri,
                                    contentDescription = "Selected Match Screenshot",
                                    modifier = Modifier
                                        .size(130.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }

                        Button(
                            onClick = { onAnalyzeUris(selectedUris) },
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("run_ai_analysis_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Extract Results with Gemini AI")
                        }
                    }

                    OutlinedButton(
                        onClick = onFallbackToManual,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Or Enter Results Manually")
                    }
                }
            }
        }
    }
}

@Composable
private fun AiReviewEditor(
    language: AppLanguage,
    report: ExtractedMatchReport,
    match: MatchRecord?,
    stage: Stage?,
    teams: List<Team>,
    selectedUris: List<Uri>,
    onRememberAlias: (String, String) -> Unit,
    onReupload: () -> Unit,
    onApply: (List<SquadMatchResult>, String?, String?, String?) -> Unit
) {
    val editableSquads = remember(report) { mutableStateListOf<ExtractedSquadDraft>().apply { addAll(report.squads) } }
    var selectedMvpName by remember(report) { mutableStateOf(report.extractedMvpName.orEmpty()) }
    var showReplaceConfirm by remember { mutableStateOf(false) }

    val placementTable = stage?.placementPoints ?: listOf(12, 9, 8, 7, 6, 5, 4, 3, 2, 1, 0, 0)
    val killVal = stage?.killPointValue ?: 1
    val lobbySize = stage?.lobbySize ?: 12

    val convertedResults = editableSquads.mapNotNull { sq ->
        val pos = sq.placement ?: return@mapNotNull null
        val kills = sq.squadKills ?: return@mapNotNull null
        val matched = teams.firstOrNull { it.id == sq.matchedTeamId }
        ScoringEngine.scoreSquadResult(
            SquadMatchResult(
                teamId = matched?.id ?: "",
                teamName = matched?.name ?: sq.resolvedSquadName,
                teamTag = matched?.tag ?: sq.resolvedSquadName.take(3).uppercase(),
                placement = pos,
                teamKills = kills,
                bonusPoints = sq.bonusPoints,
                penaltyPoints = sq.penaltyPoints,
                playerKills = sq.players.map {
                    PlayerKillEntry(it.resolvedName.ifBlank { it.rawName }, it.kills, it.damage, it.confidence)
                }
            ),
            placementTable,
            killVal
        )
    }

    val warnings = ScoringEngine.validateMatchResults(convertedResults, teams, lobbySize)
    val hasUnreadable = editableSquads.any { it.placement == null || it.squadKills == null }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (selectedUris.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        selectedUris.forEach { uri ->
                            AsyncImage(
                                model = uri,
                                contentDescription = "Original Screenshot",
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }
            }

            if (report.unreadableNotes.isNotEmpty() || warnings.isNotEmpty()) {
                item {
                    NoirCard(highlightBorder = true, accentColor = WarningAmber) {
                        Text("Review Notices", style = MaterialTheme.typography.titleSmall, color = WarningAmber)
                        report.unreadableNotes.forEach { n ->
                            Text("• $n", style = MaterialTheme.typography.bodySmall)
                        }
                        warnings.forEach { w ->
                            Text("• ${if (language == AppLanguage.BN) w.messageBn else w.messageEn}", style = MaterialTheme.typography.bodySmall, color = WarningAmber)
                        }
                    }
                }
            }

            item {
                NoirCard {
                    Text("MVP / Player of the Match", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = selectedMvpName,
                        onValueChange = { selectedMvpName = it },
                        label = { Text("MVP Name (Leave blank to auto-pick Top Killer)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            itemsIndexed(editableSquads, key = { _, item -> item.tempId }) { idx, sq ->
                val confColor = when (sq.confidence) {
                    ConfidenceLevel.HIGH -> QualifiedGreen
                    ConfidenceLevel.MEDIUM -> WarningAmber
                    ConfidenceLevel.LOW, ConfidenceLevel.UNREADABLE -> DangerCrimson
                }
                var teamMenuExpanded by remember { mutableStateOf(false) }

                NoirCard(
                    highlightBorder = sq.confidence != ConfidenceLevel.HIGH || sq.isAmbiguous,
                    accentColor = confColor
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = "${sq.confidence.name} CONFIDENCE",
                            containerColor = confColor.copy(alpha = 0.2f),
                            contentColor = confColor
                        )
                        Row {
                            if (idx > 0) {
                                TextButton(onClick = {
                                    // Merge into previous squad
                                    val prev = editableSquads[idx - 1]
                                    editableSquads[idx - 1] = prev.copy(
                                        players = prev.players + sq.players,
                                        squadKills = (prev.squadKills ?: 0) + (sq.squadKills ?: 0)
                                    )
                                    editableSquads.removeAt(idx)
                                }) { Text("Merge Up") }
                            }
                            IconButton(onClick = { editableSquads.removeAt(idx) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove Entry", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    if (sq.matchSuggestionNote.isNotBlank()) {
                        Text(sq.matchSuggestionNote, style = MaterialTheme.typography.labelSmall, color = confColor)
                    }
                    Spacer(Modifier.height(6.dp))

                    // Team selector + name editor
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sq.resolvedSquadName,
                            onValueChange = { newVal ->
                                editableSquads[idx] = sq.copy(resolvedSquadName = newVal)
                            },
                            label = { Text("Squad Name (OCR: ${sq.rawSquadName})") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Box {
                            OutlinedButton(onClick = { teamMenuExpanded = true }) {
                                Text(if (sq.matchedTeamId != null) "Linked" else "Link Team")
                            }
                            DropdownMenu(expanded = teamMenuExpanded, onDismissRequest = { teamMenuExpanded = false }) {
                                teams.forEach { t ->
                                    DropdownMenuItem(
                                        text = { Text("${t.name} [${t.tag}]") },
                                        onClick = {
                                            teamMenuExpanded = false
                                            editableSquads[idx] = sq.copy(
                                                matchedTeamId = t.id,
                                                resolvedSquadName = t.name,
                                                isAmbiguous = false,
                                                matchSuggestionNote = "Confirmed by host"
                                            )
                                            onRememberAlias(sq.rawSquadName, t.name)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sq.placement?.toString().orEmpty(),
                            onValueChange = { v ->
                                editableSquads[idx] = sq.copy(placement = v.filter(Char::isDigit).toIntOrNull())
                            },
                            label = { Text("Rank *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = sq.squadKills?.toString().orEmpty(),
                            onValueChange = { v ->
                                editableSquads[idx] = sq.copy(squadKills = v.filter(Char::isDigit).toIntOrNull())
                            },
                            label = { Text("Kills *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = sq.bonusPoints.toString(),
                            onValueChange = { v ->
                                editableSquads[idx] = sq.copy(bonusPoints = v.filter(Char::isDigit).toIntOrNull() ?: 0)
                            },
                            label = { Text("Bonus") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Individual players
                    if (sq.players.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text("Players", style = MaterialTheme.typography.labelLarge)
                        sq.players.forEachIndexed { pIdx, p ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = p.resolvedName,
                                    onValueChange = { n ->
                                        val nextPlayers = sq.players.toMutableList()
                                        nextPlayers[pIdx] = p.copy(resolvedName = n)
                                        editableSquads[idx] = sq.copy(players = nextPlayers)
                                    },
                                    label = { Text("Player") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.7f)
                                )
                                OutlinedTextField(
                                    value = p.kills.toString(),
                                    onValueChange = { k ->
                                        val nextPlayers = sq.players.toMutableList()
                                        nextPlayers[pIdx] = p.copy(kills = k.filter(Char::isDigit).toIntOrNull() ?: 0)
                                        editableSquads[idx] = sq.copy(players = nextPlayers)
                                    },
                                    label = { Text("Kills") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(0.8f)
                                )
                                IconButton(onClick = {
                                    val nextPlayers = sq.players.toMutableList().apply { removeAt(pIdx) }
                                    editableSquads[idx] = sq.copy(players = nextPlayers)
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove Player")
                                }
                            }
                        }
                    }

                    TextButton(onClick = {
                        val nextPlayers = sq.players + ExtractedPlayerDraft("", "Player", 0)
                        editableSquads[idx] = sq.copy(players = nextPlayers)
                    }) {
                        Text("+ Add Missing Player")
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = {
                        editableSquads.add(
                            ExtractedSquadDraft(
                                tempId = UUID.randomUUID().toString(),
                                rawSquadName = "Manual Entry",
                                matchedTeamId = null,
                                resolvedSquadName = "",
                                placement = null,
                                squadKills = null,
                                confidence = ConfidenceLevel.MEDIUM
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("+ Add Missing Squad Row")
                }
            }
        }

        // Bottom confirm bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(onClick = onReupload, modifier = Modifier.weight(0.8f)) {
                Text("Re-Scan")
            }
            Button(
                onClick = {
                    if (match != null && match.results.isNotEmpty()) {
                        showReplaceConfirm = true
                    } else {
                        val (mvpName, mvpTeamId) = ScoringEngine.resolveMatchMvp(convertedResults, selectedMvpName.ifBlank { null })
                        onApply(convertedResults, mvpName, mvpTeamId, if (selectedMvpName.isNotBlank()) "Confirmed MVP" else "Top Killer")
                    }
                },
                enabled = !hasUnreadable && convertedResults.isNotEmpty(),
                modifier = Modifier.weight(1.4f).testTag("confirm_apply_ai_results_button")
            ) {
                Text(AppStrings.t("apply_results", language))
            }
        }
    }

    if (showReplaceConfirm) {
        ConfirmDialog(
            title = "Replace Existing Results?",
            message = "This match already has saved results. Confirming will overwrite them (you can Undo from Edit History).",
            confirmLabel = AppStrings.t("confirm", language),
            cancelLabel = AppStrings.t("cancel", language),
            destructive = true,
            onConfirm = {
                showReplaceConfirm = false
                val (mvpName, mvpTeamId) = ScoringEngine.resolveMatchMvp(convertedResults, selectedMvpName.ifBlank { null })
                onApply(convertedResults, mvpName, mvpTeamId, if (selectedMvpName.isNotBlank()) "Confirmed MVP" else "Top Killer")
            },
            onDismiss = { showReplaceConfirm = false }
        )
    }
}

@Composable
fun ManualResultEntryScreen(
    language: AppLanguage,
    match: MatchRecord?,
    stage: Stage?,
    teams: List<Team>,
    onBack: () -> Unit,
    onSaveResults: (List<SquadMatchResult>, String?, String?, String?) -> Unit
) {
    if (match == null) {
        EmptyStatePanel("Match Not Found", "Select a match first.")
        return
    }
    val placementTable = stage?.placementPoints ?: listOf(12, 9, 8, 7, 6, 5, 4, 3, 2, 1, 0, 0)
    val killValue = stage?.killPointValue ?: 1
    val lobbySize = stage?.lobbySize ?: 12

    val existingMap = match.parsedResults().associateBy { it.teamId }
    val lobbyTeams = teams.filter { !it.disqualified && (it.groupId == match.groupId || match.groupId == "ALL") }
    val rows = remember(match.id, lobbyTeams) {
        mutableStateListOf<SquadMatchResult>().apply {
            lobbyTeams.forEachIndexed { idx, team ->
                val ex = existingMap[team.id]
                add(
                    ex ?: SquadMatchResult(
                        teamId = team.id,
                        teamName = team.name,
                        teamTag = team.tag,
                        placement = (idx + 1).coerceAtMost(lobbySize),
                        teamKills = 0
                    )
                )
            }
        }
    }

    var mvpOverride by remember { mutableStateOf(match.mvpPlayerName.orEmpty()) }
    var showOverwriteConfirm by remember { mutableStateOf(false) }

    val scoredRows = rows.map { ScoringEngine.scoreSquadResult(it, placementTable, killValue) }
    val warnings = ScoringEngine.validateMatchResults(scoredRows, lobbyTeams, lobbySize)

    Column(modifier = Modifier.fillMaxSize()) {
        NoirTopBar(
            title = AppStrings.t("manual_entry", language),
            subtitle = "${match.name} • ${match.mapName}",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (warnings.isNotEmpty()) {
                item {
                    NoirCard(highlightBorder = true, accentColor = WarningAmber) {
                        warnings.forEach { w ->
                            Text("• ${if (language == AppLanguage.BN) w.messageBn else w.messageEn}", style = MaterialTheme.typography.bodySmall, color = WarningAmber)
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = mvpOverride,
                    onValueChange = { mvpOverride = it },
                    label = { Text("Player of the Match (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            itemsIndexed(rows, key = { _, r -> r.teamId }) { idx, row ->
                val scored = scoredRows[idx]
                NoirCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("[${row.teamTag}] ${row.teamName}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        StatusPill(
                            text = "${scored.totalPoints} PTS",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = row.placement.toString(),
                            onValueChange = { v ->
                                rows[idx] = row.copy(placement = v.filter(Char::isDigit).toIntOrNull() ?: 0)
                            },
                            label = { Text("Pos") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = row.teamKills.toString(),
                            onValueChange = { v ->
                                rows[idx] = row.copy(teamKills = v.filter(Char::isDigit).toIntOrNull() ?: 0)
                            },
                            label = { Text("Kills") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = row.bonusPoints.toString(),
                            onValueChange = { v ->
                                rows[idx] = row.copy(bonusPoints = v.filter(Char::isDigit).toIntOrNull() ?: 0)
                            },
                            label = { Text("Bon") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = row.penaltyPoints.toString(),
                            onValueChange = { v ->
                                rows[idx] = row.copy(penaltyPoints = v.filter(Char::isDigit).toIntOrNull() ?: 0)
                            },
                            label = { Text("Pen") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Button(
            onClick = {
                if (match.results.isNotEmpty()) showOverwriteConfirm = true
                else {
                    val (mvpName, mvpTeamId) = ScoringEngine.resolveMatchMvp(scoredRows, mvpOverride.ifBlank { null })
                    onSaveResults(scoredRows, mvpName, mvpTeamId, if (mvpOverride.isNotBlank()) "Host Selection" else "Top Killer")
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .height(50.dp)
                .testTag("save_manual_results_btn")
        ) {
            Text(AppStrings.t("save", language))
        }
    }

    if (showOverwriteConfirm) {
        ConfirmDialog(
            title = "Update Existing Match Results?",
            message = "Confirm saving updated scores for ${match.name}.",
            confirmLabel = AppStrings.t("confirm", language),
            cancelLabel = AppStrings.t("cancel", language),
            onConfirm = {
                showOverwriteConfirm = false
                val (mvpName, mvpTeamId) = ScoringEngine.resolveMatchMvp(scoredRows, mvpOverride.ifBlank { null })
                onSaveResults(scoredRows, mvpName, mvpTeamId, if (mvpOverride.isNotBlank()) "Host Selection" else "Top Killer")
            },
            onDismiss = { showOverwriteConfirm = false }
        )
    }
}

@Composable
fun MatchDetailScreen(
    language: AppLanguage,
    tournament: Tournament?,
    match: MatchRecord?,
    screenshots: List<PrivateScreenshot>,
    currentUserId: String,
    onBack: () -> Unit,
    onOpenAiScan: () -> Unit,
    onOpenManualEntry: () -> Unit,
    onDeleteScreenshot: (String) -> Unit
) {
    if (match == null) {
        EmptyStatePanel("Match Not Found", "Select a match.")
        return
    }
    val canEdit = tournament?.canEditMatches(currentUserId) == true
    val parsed = match.parsedResults().sortedBy { it.placement }
    val matchShots = screenshots.filter { it.matchId == match.id }

    Column(modifier = Modifier.fillMaxSize()) {
        NoirTopBar(
            title = match.name,
            subtitle = "${match.mapName} • ${match.groupId}",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NoirCard(highlightBorder = true, accentColor = BooyahGold) {
                    val winner = parsed.firstOrNull { it.placement == 1 }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = BooyahGold)
                        Text(
                            text = "BOOYAH: ${winner?.teamName ?: "TBD"}",
                            style = MaterialTheme.typography.titleMedium,
                            color = BooyahGold
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${AppStrings.t("potm", language)}: ${match.mvpPlayerName ?: "Not assigned"} • Total Kills: ${parsed.sumOf { it.teamKills }}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (canEdit) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onOpenAiScan, modifier = Modifier.weight(1f)) { Text("AI Scan") }
                            OutlinedButton(onClick = onOpenManualEntry, modifier = Modifier.weight(1f)) { Text("Edit Scores") }
                        }
                    }
                }
            }

            if (canEdit && matchShots.isNotEmpty()) {
                item {
                    Text("Private Uploaded Screenshots (${matchShots.size})", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        matchShots.forEach { ss ->
                            Box {
                                AsyncImage(
                                    model = Uri.parse(ss.localUri),
                                    contentDescription = ss.summary,
                                    modifier = Modifier.size(100.dp).clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                IconButton(
                                    onClick = { onDeleteScreenshot(ss.id) },
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Screenshot", tint = DangerCrimson)
                                }
                            }
                        }
                    }
                }
            }

            items(parsed) { res ->
                NoirCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("#${res.placement}  [${res.teamTag}] ${res.teamName}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Text("${res.totalPoints} PTS", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(
                        text = "Placement: ${res.placementPoints} • Kills: ${res.teamKills} (${res.killPoints} pts) • Bonus: ${res.bonusPoints} • Pen: ${res.penaltyPoints}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (res.playerKills.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = res.playerKills.joinToString(" • ") { "${it.playerName}: ${it.kills}K" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
    }
}
