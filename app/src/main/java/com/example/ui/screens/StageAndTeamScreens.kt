package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.AppStrings
import com.example.model.AppLanguage
import com.example.model.MatchRecord
import com.example.model.PrivatePlayer
import com.example.model.Stage
import com.example.model.StageType
import com.example.model.Team
import com.example.model.Tournament
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.NoirCard
import com.example.ui.components.NoirTopBar
import com.example.ui.components.SquadCrest
import com.example.ui.components.StatusPill
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.QualifiedGreen

@Composable
fun StageGroupManagementScreen(
    language: AppLanguage,
    tournament: Tournament?,
    stages: List<Stage>,
    activeStage: Stage?,
    currentUserId: String,
    onBack: () -> Unit,
    onSelectStage: (String) -> Unit,
    onSaveStage: (Stage, Boolean) -> Unit,
    onPromoteQualified: (Stage) -> Unit
) {
    val isOwner = tournament?.isOwner(currentUserId) == true
    var showStageDialog by remember { mutableStateOf(false) }
    var editingStage by remember { mutableStateOf<Stage?>(null) }
    var newGroupInput by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        NoirTopBar(
            title = AppStrings.t("stages", language),
            subtitle = tournament?.name,
            onBack = onBack,
            actions = {
                if (isOwner) {
                    IconButton(onClick = {
                        editingStage = null
                        showStageDialog = true
                    }, modifier = Modifier.testTag("add_stage_btn")) {
                        Icon(Icons.Default.Add, contentDescription = "Add Stage")
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(stages, key = { it.id }) { st ->
                val isSelected = activeStage?.id == st.id
                NoirCard(
                    highlightBorder = isSelected,
                    modifier = Modifier.clickable { onSelectStage(st.id) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(
                                    text = st.stageType.replace("_", " "),
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                if (isSelected) {
                                    StatusPill(
                                        text = "ACTIVE",
                                        containerColor = QualifiedGreen.copy(alpha = 0.2f),
                                        contentColor = QualifiedGreen
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(st.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Groups: ${st.groups.joinToString(", ")} • Qualify Top ${st.qualifyingCount} • Lobby ${st.lobbySize}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (st.matchPointEnabled) {
                                Text(
                                    text = "Match Point Enabled (${st.matchPointThreshold} PTS)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                        if (isOwner) {
                            IconButton(onClick = {
                                editingStage = st
                                showStageDialog = true
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Stage")
                            }
                        }
                    }

                    if (isOwner && isSelected) {
                        Spacer(Modifier.height(10.dp))
                        // Group Management inline for active stage
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newGroupInput,
                                onValueChange = { newGroupInput = it },
                                label = { Text("Add Group (e.g. Group B)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = {
                                val g = newGroupInput.trim()
                                if (g.isNotBlank() && g !in st.groups) {
                                    onSaveStage(st.copy(groups = st.groups + g), false)
                                    newGroupInput = ""
                                }
                            }) {
                                Text("Add")
                            }
                        }

                        if (stages.size > 1) {
                            val nextStage = stages.firstOrNull { it.orderIndex > st.orderIndex }
                            if (nextStage != null) {
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = { onPromoteQualified(nextStage) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Promote Top ${st.qualifyingCount} Qualified Squads → ${nextStage.name}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStageDialog) {
        val base = editingStage ?: Stage(orderIndex = stages.size)
        var sName by remember { mutableStateOf(base.name) }
        var sType by remember { mutableStateOf(StageType.safeValueOf(base.stageType)) }
        var sQualify by remember { mutableStateOf(base.qualifyingCount.toString()) }
        var sCarry by remember { mutableStateOf(base.carryForwardPoints) }
        var sMpEnabled by remember { mutableStateOf(base.matchPointEnabled) }
        var sMpThreshold by remember { mutableStateOf(base.matchPointThreshold.toString()) }
        var sLobby by remember { mutableIntStateOf(base.lobbySize) }

        AlertDialog(
            onDismissRequest = { showStageDialog = false },
            title = { Text(if (editingStage == null) "Create Stage" else "Edit Stage") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = sName, onValueChange = { sName = it }, label = { Text("Stage Name") }, singleLine = true)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StageType.entries.forEach { t ->
                            FilterChip(selected = sType == t, onClick = { sType = t }, label = { Text(t.name.replace("_", " ")) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sQualify,
                            onValueChange = { sQualify = it.filter(Char::isDigit) },
                            label = { Text("Qualifying Squads") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = sMpThreshold,
                            onValueChange = { sMpThreshold = it.filter(Char::isDigit) },
                            label = { Text("Match Point PTS") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Carry Forward Previous Points")
                        Switch(checked = sCarry, onCheckedChange = { sCarry = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Match Point Championship Mode")
                        Switch(checked = sMpEnabled, onCheckedChange = { sMpEnabled = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(12, 16, 20, 24).forEach { sz ->
                            FilterChip(selected = sLobby == sz, onClick = { sLobby = sz }, label = { Text("$sz Lobby") })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showStageDialog = false
                    onSaveStage(
                        base.copy(
                            name = sName.ifBlank { "Stage" },
                            stageType = sType.name,
                            qualifyingCount = sQualify.toIntOrNull() ?: 4,
                            carryForwardPoints = sCarry,
                            matchPointEnabled = sMpEnabled,
                            matchPointThreshold = sMpThreshold.toIntOrNull() ?: 80,
                            lobbySize = sLobby
                        ),
                        editingStage == null
                    )
                }) { Text(AppStrings.t("save", language)) }
            },
            dismissButton = {
                TextButton(onClick = { showStageDialog = false }) { Text(AppStrings.t("cancel", language)) }
            }
        )
    }
}

@Composable
fun TeamManagementScreen(
    language: AppLanguage,
    tournament: Tournament?,
    activeStage: Stage?,
    teams: List<Team>,
    matches: List<MatchRecord>,
    currentUserId: String,
    onBack: () -> Unit,
    onSaveTeam: (Team, Boolean) -> Unit,
    onBulkImport: (String, String) -> Unit,
    onDeleteTeam: (String) -> Unit,
    onOpenRoster: (String) -> Unit
) {
    val canEdit = tournament?.canEditMatches(currentUserId) == true
    val isOwner = tournament?.isOwner(currentUserId) == true
    val groups = activeStage?.groups ?: listOf("Group A")

    var showTeamDialog by remember { mutableStateOf(false) }
    var editingTeam by remember { mutableStateOf<Team?>(null) }
    var showBulkDialog by remember { mutableStateOf(false) }
    var teamToDelete by remember { mutableStateOf<Team?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        NoirTopBar(
            title = AppStrings.t("teams", language),
            subtitle = "${teams.size} Squads",
            onBack = onBack,
            actions = {
                if (canEdit) {
                    IconButton(onClick = { showBulkDialog = true }, modifier = Modifier.testTag("bulk_import_teams_btn")) {
                        Icon(Icons.Default.UploadFile, contentDescription = "Paste / CSV Import")
                    }
                    IconButton(onClick = {
                        editingTeam = null
                        showTeamDialog = true
                    }, modifier = Modifier.testTag("add_team_btn")) {
                        Icon(Icons.Default.GroupAdd, contentDescription = "Add Squad")
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (teams.isEmpty()) {
                item {
                    EmptyStatePanel(
                        title = "No Squads Registered",
                        description = "Add squads individually, paste a list, or import via CSV.",
                        actionLabel = if (canEdit) "Add Squad" else null,
                        onAction = if (canEdit) { { editingTeam = null; showTeamDialog = true } } else null
                    )
                }
            } else {
                val ordered = teams.sortedWith(compareBy<Team> { it.disqualified }.thenBy { it.name.lowercase() })
                items(ordered, key = { it.id }) { team ->
                    NoirCard(
                        modifier = Modifier
                            .clickable { onOpenRoster(team.id) }
                            .testTag("team_card_${team.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SquadCrest(team.tag, team.logoColorHex)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(team.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (team.disqualified) {
                                        StatusPill("DQ", DangerCrimson.copy(alpha = 0.22f), DangerCrimson)
                                    }
                                }
                                Text(
                                    text = "${team.groupId} • ${team.playerNames.size} Players",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (canEdit) {
                                IconButton(onClick = {
                                    onSaveTeam(team.copy(disqualified = !team.disqualified), false)
                                }) {
                                    Icon(
                                        imageVector = if (team.disqualified) Icons.Default.CheckCircle else Icons.Default.Block,
                                        contentDescription = if (team.disqualified) "Reinstate Squad" else "Disqualify Squad",
                                        tint = if (team.disqualified) QualifiedGreen else DangerCrimson
                                    )
                                }
                                IconButton(onClick = {
                                    editingTeam = team
                                    showTeamDialog = true
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Squad")
                                }
                            }
                            if (isOwner) {
                                IconButton(onClick = { teamToDelete = team }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Squad", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTeamDialog) {
        val base = editingTeam ?: Team(groupId = groups.firstOrNull() ?: "Group A")
        var tName by remember { mutableStateOf(base.name) }
        var tTag by remember { mutableStateOf(base.tag) }
        var tGroup by remember { mutableStateOf(base.groupId) }
        var tColor by remember { mutableStateOf(base.logoColorHex) }

        AlertDialog(
            onDismissRequest = { showTeamDialog = false },
            title = { Text(if (editingTeam == null) "Add Squad" else "Edit Squad") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = tName, onValueChange = { tName = it }, label = { Text("Squad Name *") }, singleLine = true)
                    OutlinedTextField(value = tTag, onValueChange = { tTag = it.uppercase().take(6) }, label = { Text("Short Tag (e.g. PHX)") }, singleLine = true)
                    Text("Group", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        groups.forEach { g ->
                            FilterChip(selected = tGroup == g, onClick = { tGroup = g }, label = { Text(g) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (tName.isNotBlank()) {
                        showTeamDialog = false
                        onSaveTeam(
                            base.copy(
                                name = tName.trim(),
                                tag = tTag.ifBlank { tName.take(3).uppercase() },
                                groupId = tGroup,
                                logoColorHex = tColor,
                                stageIds = base.stageIds.ifEmpty { listOfNotNull(activeStage?.id) }
                            ),
                            editingTeam == null
                        )
                    }
                }) { Text(AppStrings.t("save", language)) }
            },
            dismissButton = { TextButton(onClick = { showTeamDialog = false }) { Text(AppStrings.t("cancel", language)) } }
        )
    }

    if (showBulkDialog) {
        var bulkText by remember { mutableStateOf("") }
        var targetGroup by remember { mutableStateOf(groups.firstOrNull() ?: "Group A") }

        AlertDialog(
            onDismissRequest = { showBulkDialog = false },
            title = { Text("Bulk Paste / CSV Import") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Paste one squad per line, or CSV format: Team Name, TAG", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = bulkText,
                        onValueChange = { bulkText = it },
                        label = { Text("Squad List / CSV") },
                        minLines = 5,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        groups.forEach { g ->
                            FilterChip(selected = targetGroup == g, onClick = { targetGroup = g }, label = { Text(g) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showBulkDialog = false
                    if (bulkText.isNotBlank()) onBulkImport(bulkText, targetGroup)
                }) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { showBulkDialog = false }) { Text(AppStrings.t("cancel", language)) } }
        )
    }

    if (teamToDelete != null) {
        val target = teamToDelete!!
        val hasMatches = matches.any { m -> m.parsedResults().any { it.teamId == target.id } }
        ConfirmDialog(
            title = "Remove ${target.name}?",
            message = if (hasMatches) {
                "WARNING: ${target.name} has existing match results! Consider marking them DQ instead to preserve history. Permanently delete?"
            } else {
                "Remove ${target.name} from this tournament?"
            },
            confirmLabel = AppStrings.t("delete", language),
            cancelLabel = AppStrings.t("cancel", language),
            destructive = true,
            onConfirm = {
                teamToDelete = null
                onDeleteTeam(target.id)
            },
            onDismiss = { teamToDelete = null }
        )
    }
}

@Composable
fun PlayerRosterScreen(
    language: AppLanguage,
    tournament: Tournament?,
    team: Team?,
    privatePlayers: List<PrivatePlayer>,
    currentUserId: String,
    onBack: () -> Unit,
    onSavePlayer: (Team, String, String, String, String?) -> Unit,
    onDeletePlayer: (PrivatePlayer) -> Unit
) {
    if (team == null) {
        EmptyStatePanel("Squad Not Found", "Return and select a squad.")
        return
    }
    val canEdit = tournament?.canEditMatches(currentUserId) == true
    val squadPlayers = privatePlayers.filter { it.teamId == team.id }
    var showPlayerDialog by remember { mutableStateOf(false) }
    var editingPlayer by remember { mutableStateOf<PrivatePlayer?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        NoirTopBar(
            title = team.name,
            subtitle = "Player Roster (${team.tag})",
            onBack = onBack,
            actions = {
                if (canEdit) {
                    IconButton(onClick = {
                        editingPlayer = null
                        showPlayerDialog = true
                    }, modifier = Modifier.testTag("add_player_btn")) {
                        Icon(Icons.Default.PersonAdd, contentDescription = "Add Player")
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!canEdit) {
                item {
                    NoirCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                "In-game player UIDs are private and visible only to Tournament Owners and Scorers.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                items(team.playerNames) { pName ->
                    NoirCard {
                        Text(pName, style = MaterialTheme.typography.titleMedium)
                    }
                }
            } else if (squadPlayers.isEmpty()) {
                item {
                    EmptyStatePanel(
                        title = "No Players Added",
                        description = "Add players and their Free Fire in-game IDs (UID) — kept private from public viewers.",
                        actionLabel = "Add Player",
                        onAction = { editingPlayer = null; showPlayerDialog = true }
                    )
                }
            } else {
                items(squadPlayers, key = { it.id }) { p ->
                    NoirCard {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(p.playerName, style = MaterialTheme.typography.titleMedium)
                                    StatusPill(
                                        text = p.roleLabel,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Text(
                                    text = "UID: ${p.inGameId.ifBlank { "Not set" }}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            IconButton(onClick = {
                                editingPlayer = p
                                showPlayerDialog = true
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Player")
                            }
                            IconButton(onClick = { onDeletePlayer(p) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Player", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPlayerDialog) {
        var pName by remember { mutableStateOf(editingPlayer?.playerName.orEmpty()) }
        var pUid by remember { mutableStateOf(editingPlayer?.inGameId.orEmpty()) }
        var pRole by remember { mutableStateOf(editingPlayer?.roleLabel ?: "Rusher") }

        AlertDialog(
            onDismissRequest = { showPlayerDialog = false },
            title = { Text(if (editingPlayer == null) "Add Player" else "Edit Player") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = pName, onValueChange = { pName = it }, label = { Text("In-Game Name *") }, singleLine = true)
                    OutlinedTextField(
                        value = pUid,
                        onValueChange = { pUid = it },
                        label = { Text("Free Fire UID (Private)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("IGL", "Rusher", "Sniper", "Support", "Sub").forEach { r ->
                            FilterChip(selected = pRole == r, onClick = { pRole = r }, label = { Text(r) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (pName.isNotBlank()) {
                        showPlayerDialog = false
                        onSavePlayer(team, pName, pUid, pRole, editingPlayer?.id)
                    }
                }) { Text(AppStrings.t("save", language)) }
            },
            dismissButton = { TextButton(onClick = { showPlayerDialog = false }) { Text(AppStrings.t("cancel", language)) } }
        )
    }
}
