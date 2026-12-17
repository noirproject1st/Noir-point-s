package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ExportEngine
import com.example.data.PosterFormat
import com.example.data.PosterTheme
import com.example.engine.ScoringEngine
import com.example.i18n.AppStrings
import com.example.model.AppLanguage
import com.example.model.AuditLog
import com.example.model.Invite
import com.example.model.LeaderboardRow
import com.example.model.MatchRecord
import com.example.model.MatchStatus
import com.example.model.MemberRole
import com.example.model.PendingSyncAction
import com.example.model.PlayerStatRow
import com.example.model.ScoringPreset
import com.example.model.Stage
import com.example.model.Team
import com.example.model.TieBreakCriterion
import com.example.model.Tournament
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.NoirCard
import com.example.ui.components.NoirTopBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.BooyahGold
import com.example.ui.theme.QualifiedGreen
import com.example.ui.theme.WarningAmber
import java.io.File

@Composable
fun ExportCenterScreen(
    language: AppLanguage,
    tournament: Tournament?,
    activeStage: Stage?,
    leaderboard: List<LeaderboardRow>,
    playerLeaderboard: List<PlayerStatRow>,
    matches: List<MatchRecord>,
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    if (tournament == null) {
        EmptyStatePanel("No Tournament Selected", "Select a tournament first.")
        return
    }
    val context = LocalContext.current
    var shareLang by remember { mutableStateOf(language) }
    var posterFormat by remember { mutableStateOf(PosterFormat.LANDSCAPE) }
    var posterTheme by remember { mutableStateOf(PosterTheme.DARK) }
    var generatedPosterFile by remember { mutableStateOf<File?>(null) }

    val topKiller = playerLeaderboard.firstOrNull()
    val latestMatch = matches.filter { it.status == MatchStatus.COMPLETED.name }.maxByOrNull { it.matchNumber }
    val shareText = remember(tournament, activeStage, leaderboard, topKiller, latestMatch, shareLang) {
        ExportEngine.buildSocialShareText(
            tournament = tournament,
            stageName = activeStage?.name ?: "Overall",
            rows = leaderboard,
            topKiller = topKiller,
            latestMatch = latestMatch,
            lang = shareLang
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NoirTopBar(title = AppStrings.t("export_center", language), subtitle = tournament.name, onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // WhatsApp / Social Text Export
            NoirCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("WhatsApp / Messenger Text", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppLanguage.entries.forEach { l ->
                            FilterChip(
                                selected = shareLang == l,
                                onClick = { shareLang = l },
                                label = { Text(if (l == AppLanguage.EN) "EN" else "বাংলা") }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = shareText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            ExportEngine.copyToClipboard(context, "NOIR Point Table", shareText)
                            onMessage("Point table text copied to clipboard")
                        },
                        modifier = Modifier.weight(1f).testTag("copy_whatsapp_text_btn")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(AppStrings.t("copy_text", language))
                    }
                    Button(
                        onClick = { ExportEngine.shareText(context, shareText, tournament.name) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }

            // PNG Poster Generator
            NoirCard {
                Text(AppStrings.t("export_png", language), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text("Poster Format", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PosterFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = posterFormat == fmt,
                            onClick = { posterFormat = fmt },
                            label = { Text(fmt.label) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Poster Theme", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PosterTheme.entries.forEach { th ->
                        FilterChip(
                            selected = posterTheme == th,
                            onClick = { posterTheme = th },
                            label = { Text(th.label) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        generatedPosterFile = ExportEngine.generatePngPoster(
                            context = context,
                            tournament = tournament,
                            stage = activeStage,
                            rows = leaderboard,
                            topKiller = topKiller,
                            potmPlayer = latestMatch?.mvpPlayerName,
                            format = posterFormat,
                            theme = posterTheme
                        )
                        onMessage("PNG poster generated!")
                    },
                    modifier = Modifier.fillMaxWidth().testTag("generate_png_poster_btn")
                ) {
                    Icon(Icons.Default.Image, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Generate PNG Poster Preview")
                }

                generatedPosterFile?.let { file ->
                    Spacer(Modifier.height(12.dp))
                    AsyncImage(
                        model = Uri.fromFile(file),
                        contentDescription = "Generated Esports Standings Poster",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { ExportEngine.shareFile(context, file, "image/png", "${tournament.name} Standings") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Share PNG Poster")
                    }
                }
            }

            // Document Exports: PDF, CSV, Excel XLSX
            NoirCard {
                Text("Official Reports & Spreadsheets", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val pdf = ExportEngine.generatePdfReport(context, tournament, activeStage, leaderboard, playerLeaderboard)
                            ExportEngine.shareFile(context, pdf, "application/pdf", "${tournament.name} Report")
                        },
                        modifier = Modifier.weight(1f).testTag("export_pdf_btn")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PDF")
                    }
                    OutlinedButton(
                        onClick = {
                            val csv = ExportEngine.generateCsvExport(context, tournament, leaderboard, playerLeaderboard)
                            ExportEngine.shareFile(context, csv, "text/csv", "${tournament.name} Standings CSV")
                        },
                        modifier = Modifier.weight(1f).testTag("export_csv_btn")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("CSV")
                    }
                    OutlinedButton(
                        onClick = {
                            val xlsx = ExportEngine.generateXlsxExport(context, tournament, leaderboard, playerLeaderboard)
                            ExportEngine.shareFile(
                                context,
                                xlsx,
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "${tournament.name} Standings XLSX"
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("export_xlsx_btn")
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("XLSX")
                    }
                }
            }
        }
    }
}

@Composable
fun PublicTournamentScreen(
    language: AppLanguage,
    publicTournament: Tournament?,
    publicStages: List<Stage>,
    publicTeams: List<Team>,
    publicMatches: List<MatchRecord>,
    onBack: () -> Unit,
    onLookupCode: (String) -> Unit
) {
    var codeInput by remember { mutableStateOf("") }
    var selectedStageId by remember(publicStages) { mutableStateOf(publicStages.firstOrNull()?.id) }
    var selectedGroup by remember { mutableStateOf("ALL") }

    val activeStage = publicStages.firstOrNull { it.id == selectedStageId } ?: publicStages.firstOrNull()
    val rows = remember(publicTeams, publicMatches, activeStage, selectedGroup) {
        ScoringEngine.computeLeaderboard(publicTeams, publicMatches, activeStage, selectedGroup)
    }
    val topKillers = remember(publicTeams, publicMatches) {
        ScoringEngine.computePlayerLeaderboard(publicTeams, publicMatches).take(5)
    }
    val hScroll = rememberScrollState()

    Column(modifier = Modifier.fillMaxSize()) {
        NoirTopBar(
            title = AppStrings.t("public_view", language),
            subtitle = publicTournament?.let { "Code: ${it.shareCode} • Read-Only" } ?: "Enter Public Share Code",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it.uppercase() },
                        label = { Text("Enter Share Code") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { if (codeInput.isNotBlank()) onLookupCode(codeInput.trim()) },
                        modifier = Modifier.testTag("public_lookup_btn")
                    ) {
                        Text("Load")
                    }
                }
            }

            if (publicTournament == null) {
                item {
                    EmptyStatePanel(
                        title = "Public Spectator View",
                        description = "Enter any public NOIR POINT'S tournament share code above to view live standings without private player UIDs or edit controls."
                    )
                }
            } else {
                item {
                    NoirCard(highlightBorder = true) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            StatusPill("PUBLIC READ-ONLY", QualifiedGreen.copy(alpha = 0.2f), QualifiedGreen, icon = Icons.Default.Public)
                            StatusPill(publicTournament.status, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(publicTournament.name, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = buildString {
                                append(publicTournament.organizerName)
                                if (!publicTournament.prizePool.isNullOrBlank()) append(" • Prize: ${publicTournament.prizePool}")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (publicStages.isNotEmpty()) {
                    item {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            publicStages.forEach { st ->
                                FilterChip(
                                    selected = activeStage?.id == st.id,
                                    onClick = { selectedStageId = st.id; selectedGroup = "ALL" },
                                    label = { Text(st.name) }
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (listOf("ALL") + (activeStage?.groups ?: emptyList())).forEach { grp ->
                                FilterChip(
                                    selected = selectedGroup == grp,
                                    onClick = { selectedGroup = grp },
                                    label = { Text(if (grp == "ALL") "Overall" else grp) }
                                )
                            }
                        }
                    }
                }

                item {
                    PointTableHeaderRow(language = language, hScroll = hScroll)
                }

                items(rows, key = { it.team.id }) { row ->
                    PointTableDataRow(row = row, language = language, hScroll = hScroll, onClick = null)
                }

                if (topKillers.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(8.dp))
                        Text(AppStrings.t("top_10_killers", language), style = MaterialTheme.typography.titleMedium)
                    }
                    items(topKillers) { p ->
                        NoirCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("#${p.rank} ${p.playerName} (${p.teamTag})", style = MaterialTheme.typography.titleSmall)
                                Text("${p.totalKills} Kills", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ScoringSettingsScreen(
    language: AppLanguage,
    activeStage: Stage?,
    savedPresets: List<ScoringPreset>,
    onBack: () -> Unit,
    onSaveStageScoring: (Stage) -> Unit,
    onSaveCustomPreset: (String, List<Int>, Int, Int) -> Unit
) {
    if (activeStage == null) {
        EmptyStatePanel("No Active Stage", "Create a stage first.")
        return
    }
    var killValue by remember(activeStage.id) { mutableIntStateOf(activeStage.killPointValue) }
    val placements = remember(activeStage.id, activeStage.lobbySize) {
        mutableStateListOf<Int>().apply {
            for (i in 0 until activeStage.lobbySize) {
                add(activeStage.placementPoints.getOrElse(i) { 0 })
            }
        }
    }
    val tieOrder = remember(activeStage.id) {
        mutableStateListOf<TieBreakCriterion>().apply {
            addAll(activeStage.tieBreakOrder.map { TieBreakCriterion.safeValueOf(it) })
        }
    }
    var presetNameInput by remember { mutableStateOf("") }

    val builtInPresets = listOf(
        ScoringPreset("official_12", "FF Official (12-1)", ScoringPreset.DEFAULT_PLACEMENT, 1, activeStage.lobbySize),
        ScoringPreset("rush_2", "High-Kill Rush (10-1, 2/kill)", listOf(10, 7, 5, 4, 3, 2, 1, 0, 0, 0, 0, 0), 2, activeStage.lobbySize)
    )

    Column(modifier = Modifier.fillMaxSize()) {
        NoirTopBar(title = AppStrings.t("scoring", language), subtitle = activeStage.name, onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NoirCard {
                Text("Scoring Presets", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (builtInPresets + savedPresets).forEach { preset ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                killValue = preset.killPointValue
                                placements.clear()
                                for (i in 0 until activeStage.lobbySize) {
                                    placements.add(preset.placementPoints.getOrElse(i) { 0 })
                                }
                            },
                            label = { Text(preset.name) }
                        )
                    }
                }
            }

            NoirCard {
                Text("Kill Points", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Points per Kill:", modifier = Modifier.weight(1f))
                    listOf(1, 2, 3).forEach { kv ->
                        FilterChip(selected = killValue == kv, onClick = { killValue = kv }, label = { Text("$kv PT") })
                    }
                }
            }

            NoirCard {
                Text("Placement Points (#1 – #${placements.size})", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                placements.chunked(3).forEachIndexed { rowIdx, chunk ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                        chunk.forEachIndexed { colIdx, value ->
                            val rankIdx = rowIdx * 3 + colIdx
                            OutlinedTextField(
                                value = value.toString(),
                                onValueChange = { raw ->
                                    placements[rankIdx] = raw.filter(Char::isDigit).toIntOrNull() ?: 0
                                },
                                label = { Text("#${rankIdx + 1}") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            NoirCard {
                Text("Tie-Breaker Priority Order", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                tieOrder.forEachIndexed { idx, crit ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${idx + 1}. ${crit.name.replace("_", " ")}", style = MaterialTheme.typography.bodyMedium)
                        Row {
                            IconButton(
                                onClick = {
                                    if (idx > 0) {
                                        val tmp = tieOrder[idx - 1]
                                        tieOrder[idx - 1] = tieOrder[idx]
                                        tieOrder[idx] = tmp
                                    }
                                },
                                enabled = idx > 0
                            ) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Move Priority Up")
                            }
                            IconButton(
                                onClick = {
                                    if (idx < tieOrder.lastIndex) {
                                        val tmp = tieOrder[idx + 1]
                                        tieOrder[idx + 1] = tieOrder[idx]
                                        tieOrder[idx] = tmp
                                    }
                                },
                                enabled = idx < tieOrder.lastIndex
                            ) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Move Priority Down")
                            }
                        }
                    }
                }
            }

            NoirCard {
                Text("Save As Reusable Preset", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = presetNameInput,
                        onValueChange = { presetNameInput = it },
                        label = { Text("Preset Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = {
                        if (presetNameInput.isNotBlank()) {
                            onSaveCustomPreset(presetNameInput, placements.toList(), killValue, activeStage.lobbySize)
                            presetNameInput = ""
                        }
                    }) { Text("Save Preset") }
                }
            }
        }

        Button(
            onClick = {
                onSaveStageScoring(
                    activeStage.copy(
                        placementPoints = placements.toList(),
                        killPointValue = killValue,
                        tieBreakOrder = tieOrder.map { it.name }
                    )
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .height(50.dp)
                .testTag("apply_scoring_rules_btn")
        ) {
            Text("Apply Scoring & Recalculate Table")
        }
    }
}

@Composable
fun CoHostManagementScreen(
    language: AppLanguage,
    tournament: Tournament?,
    invites: List<Invite>,
    onBack: () -> Unit,
    onCreateInvite: (MemberRole) -> Unit,
    onRevokeInvite: (String) -> Unit,
    onJoinByCode: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedRole by remember { mutableStateOf(MemberRole.SCORER) }
    var joinInput by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        NoirTopBar(title = AppStrings.t("cohosts", language), subtitle = tournament?.name, onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (tournament != null) {
                item {
                    NoirCard(highlightBorder = true) {
                        Text("Create Co-Host Invite Code", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "SCORER can add matches, run AI screenshot scans, and edit scores. VIEWER has read-only member access.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(MemberRole.SCORER, MemberRole.VIEWER).forEach { r ->
                                FilterChip(selected = selectedRole == r, onClick = { selectedRole = r }, label = { Text(r.name) })
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { onCreateInvite(selectedRole) },
                            modifier = Modifier.fillMaxWidth().testTag("generate_invite_btn")
                        ) {
                            Text("Generate ${selectedRole.name} Invite Code")
                        }
                    }
                }

                item {
                    Text("Active Invite Codes (${invites.count { it.tournamentId == tournament.id && it.active }})", style = MaterialTheme.typography.titleMedium)
                }
                val tourneyInvites = invites.filter { it.tournamentId == tournament.id && it.active }
                items(tourneyInvites, key = { it.code }) { inv ->
                    NoirCard {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(inv.code, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                                Text("Role: ${inv.role}", style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { ExportEngine.copyToClipboard(context, "Co-Host Code", inv.code) }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy Invite Code")
                            }
                            IconButton(onClick = { onRevokeInvite(inv.code) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Revoke Invite", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                item {
                    Text("Current Members (${tournament.memberUids.size})", style = MaterialTheme.typography.titleMedium)
                }
                items(tournament.memberUids) { uid ->
                    val role = tournament.roleFor(uid)
                    NoirCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(if (uid == tournament.ownerId) "Host ($uid)" else "Member ($uid)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            StatusPill(role.name, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }

            item {
                NoirCard {
                    Text("Join Another Tournament as Co-Host", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = joinInput,
                            onValueChange = { joinInput = it.uppercase() },
                            label = { Text("Invite Code") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = { if (joinInput.isNotBlank()) onJoinByCode(joinInput.trim()) }) {
                            Text("Join")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EditHistoryScreen(
    language: AppLanguage,
    tournament: Tournament?,
    auditLogs: List<AuditLog>,
    onBack: () -> Unit,
    onUndoMatch: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        NoirTopBar(title = AppStrings.t("history", language), subtitle = tournament?.name, onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (auditLogs.isEmpty()) {
                item {
                    EmptyStatePanel("No Audit History Yet", "Edits to tournaments, scoring, teams, and matches are recorded here.")
                }
            } else {
                items(auditLogs, key = { it.id }) { log ->
                    NoirCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(log.action, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                            if (log.targetType == "match" && log.targetId.isNotBlank()) {
                                OutlinedButton(onClick = { onUndoMatch(log.targetId) }) {
                                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Undo")
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("${log.targetName} (${log.targetType})", style = MaterialTheme.typography.titleSmall)
                        Text("By ${log.actorName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (log.previousValue.isNotBlank() || log.newValue.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${log.previousValue.ifBlank { "—" }} → ${log.newValue.ifBlank { "—" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BackupRestoreScreen(
    language: AppLanguage,
    tournament: Tournament?,
    isOnline: Boolean,
    pendingQueue: List<PendingSyncAction>,
    onBack: () -> Unit,
    onSyncNow: () -> Unit,
    onGenerateBackupJson: () -> String?,
    onRestoreBackupJson: (String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var backupPreview by remember { mutableStateOf("") }
    var restoreInput by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        NoirTopBar(title = AppStrings.t("backup", language), subtitle = tournament?.name, onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            NoirCard(highlightBorder = pendingQueue.isNotEmpty(), accentColor = WarningAmber) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(AppStrings.t("offline_mode", language), style = MaterialTheme.typography.titleMedium)
                    StatusPill(
                        text = if (isOnline) "ONLINE" else "OFFLINE",
                        containerColor = if (isOnline) QualifiedGreen.copy(alpha = 0.2f) else WarningAmber.copy(alpha = 0.2f),
                        contentColor = if (isOnline) QualifiedGreen else WarningAmber
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text("${pendingQueue.size} pending offline update(s) queued locally.", style = MaterialTheme.typography.bodySmall)
                pendingQueue.forEach { act ->
                    Text("• ${act.summary}", style = MaterialTheme.typography.labelSmall, color = WarningAmber)
                }
                if (pendingQueue.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onSyncNow, enabled = isOnline, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Sync Now")
                    }
                }
            }

            NoirCard {
                Text("Export JSON Backup", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Create a full JSON backup of this tournament, its stages, squads, and match results.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        val json = onGenerateBackupJson()
                        if (json != null) {
                            backupPreview = json
                            ExportEngine.copyToClipboard(context, "NOIR Backup JSON", json)
                            onMessage("Backup JSON generated & copied to clipboard")
                        }
                    },
                    enabled = tournament != null,
                    modifier = Modifier.fillMaxWidth().testTag("export_backup_json_btn")
                ) {
                    Text("Generate & Copy Backup JSON")
                }
                if (backupPreview.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { ExportEngine.shareText(context, backupPreview, "${tournament?.name} Backup JSON") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Share Backup JSON")
                    }
                }
            }

            NoirCard {
                Text("Restore From Backup JSON", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = restoreInput,
                    onValueChange = { restoreInput = it },
                    label = { Text("Paste Backup JSON Here") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (restoreInput.isNotBlank()) onRestoreBackupJson(restoreInput)
                    },
                    enabled = restoreInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().testTag("restore_backup_json_btn")
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Restore Tournament")
                }
            }
        }
    }
}
