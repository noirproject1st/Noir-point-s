package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.ScoringEngine
import com.example.i18n.AppStrings
import com.example.model.AppLanguage
import com.example.model.LeaderboardRow
import com.example.model.MatchRecord
import com.example.model.MatchStatus
import com.example.model.PlayerStatRow
import com.example.model.PrivatePlayer
import com.example.model.SquadKillRow
import com.example.model.Stage
import com.example.model.Team
import com.example.model.Tournament
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.NoirCard
import com.example.ui.components.NoirTopBar
import com.example.ui.components.SquadCrest
import com.example.ui.components.StatusPill
import com.example.ui.theme.BooyahGold
import com.example.ui.theme.BronzeRank
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.QualifiedGreen
import com.example.ui.theme.SilverRank
import com.example.ui.theme.WarningAmber

@Composable
fun LivePointTableScreen(
    language: AppLanguage,
    tournament: Tournament?,
    stages: List<Stage>,
    activeStage: Stage?,
    selectedGroup: String,
    teams: List<Team>,
    matches: List<MatchRecord>,
    leaderboard: List<LeaderboardRow>,
    onSelectStage: (String) -> Unit,
    onSelectGroup: (String) -> Unit,
    onOpenTeamBreakdown: (String) -> Unit,
    onOpenExport: () -> Unit
) {
    if (tournament == null) {
        EmptyStatePanel(
            title = if (language == AppLanguage.BN) "কোনো টুর্নামেন্ট নির্বাচিত নয়" else "No Tournament Selected",
            description = if (language == AppLanguage.BN) "পয়েন্ট টেবিল দেখতে একটি টুর্নামেন্ট নির্বাচন করুন।" else "Select or create a tournament to inspect its live point table."
        )
        return
    }

    var selectedMatchId by remember(activeStage?.id, selectedGroup) { mutableStateOf<String?>(null) }
    var qualifiedOnly by remember { mutableStateOf(false) }

    val stageMatches = remember(matches, activeStage?.id, selectedGroup) {
        matches.filter { it.status == MatchStatus.COMPLETED.name }
            .filter { activeStage == null || it.stageId == activeStage.id }
            .filter { selectedGroup == "ALL" || it.groupId == selectedGroup }
            .sortedBy { it.matchNumber }
    }

    val displayRows = remember(leaderboard, selectedMatchId, teams, stageMatches, activeStage, selectedGroup, qualifiedOnly) {
        val base = if (selectedMatchId == null) {
            leaderboard
        } else {
            val singleMatch = stageMatches.firstOrNull { it.id == selectedMatchId }
            if (singleMatch != null) {
                ScoringEngine.computeLeaderboard(teams, listOf(singleMatch), activeStage, selectedGroup)
            } else {
                leaderboard
            }
        }
        if (qualifiedOnly) base.filter { it.qualified } else base
    }

    val qualifyingCount = activeStage?.qualifyingCount ?: 0

    Column(modifier = Modifier.fillMaxSize()) {
        NoirTopBar(
            title = AppStrings.t("nav_table", language),
            subtitle = "${tournament.name} • ${activeStage?.name ?: "Overall"}",
            actions = {
                IconButton(onClick = onOpenExport, modifier = Modifier.testTag("point_table_export_btn")) {
                    Icon(Icons.Default.Share, contentDescription = AppStrings.t("export_center", language))
                }
            }
        )

        // Stage & Group Filter Bar
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (stages.isNotEmpty()) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    stages.forEach { st ->
                        FilterChip(
                            selected = activeStage?.id == st.id,
                            onClick = { onSelectStage(st.id) },
                            label = { Text(st.name) }
                        )
                    }
                }
            }

            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val groups = listOf("ALL") + (activeStage?.groups ?: emptyList())
                groups.forEach { grp ->
                    FilterChip(
                        selected = selectedGroup == grp,
                        onClick = { onSelectGroup(grp) },
                        label = { Text(if (grp == "ALL") (if (language == AppLanguage.BN) "সব গ্রুপ" else "Overall") else grp) }
                    )
                }
                if (qualifyingCount > 0) {
                    FilterChip(
                        selected = qualifiedOnly,
                        onClick = { qualifiedOnly = !qualifiedOnly },
                        label = { Text(AppStrings.t("qualified", language)) }
                    )
                }
            }

            if (stageMatches.isNotEmpty()) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedMatchId == null,
                        onClick = { selectedMatchId = null },
                        label = { Text(if (language == AppLanguage.BN) "সকল ম্যাচ" else "All Matches") }
                    )
                    stageMatches.forEach { m ->
                        FilterChip(
                            selected = selectedMatchId == m.id,
                            onClick = { selectedMatchId = m.id },
                            label = { Text("M${AppStrings.digits(m.matchNumber, language)}") }
                        )
                    }
                }
            }
        }

        if (displayRows.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                EmptyStatePanel(
                    title = if (language == AppLanguage.BN) "কোনো ফলাফল নেই" else "No Standings Data Yet",
                    description = if (language == AppLanguage.BN) "স্কোয়াড যোগ করুন অথবা ম্যাচের ফলাফল এন্ট্রি করুন।" else "Add squads or submit match results to populate the live point table."
                )
            }
        } else {
            val hScroll = rememberScrollState()
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    PointTableHeaderRow(language = language, hScroll = hScroll)
                }

                itemsIndexed(displayRows, key = { _, r -> r.team.id }) { idx, row ->
                    PointTableDataRow(
                        row = row,
                        language = language,
                        hScroll = hScroll,
                        onClick = { onOpenTeamBreakdown(row.team.id) }
                    )
                    // Visible Qualification Cut Line
                    if (selectedMatchId == null && !qualifiedOnly && qualifyingCount > 0 && row.rank == qualifyingCount && idx < displayRows.lastIndex) {
                        QualificationCutLine(qualifyingCount = qualifyingCount, language = language)
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
fun PointTableHeaderRow(
    language: AppLanguage,
    hScroll: androidx.compose.foundation.ScrollState
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = AppStrings.t("rank", language),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(34.dp)
            )
            Text(
                text = AppStrings.t("team", language),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(126.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(hScroll),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatColHeader(AppStrings.t("played", language), 38.dp)
                StatColHeader(AppStrings.t("booyah", language), 46.dp)
                StatColHeader(AppStrings.t("place_pts", language), 42.dp)
                StatColHeader(AppStrings.t("kills", language), 46.dp)
                StatColHeader(AppStrings.t("kill_pts", language), 38.dp)
                StatColHeader(AppStrings.t("bonus", language), 40.dp)
                StatColHeader(AppStrings.t("penalty", language), 40.dp)
                StatColHeader(AppStrings.t("total", language), 52.dp, highlight = true)
            }
        }
    }
}

@Composable
private fun StatColHeader(text: String, width: androidx.compose.ui.unit.Dp, highlight: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimaryContainer,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = Modifier.width(width)
    )
}

@Composable
fun PointTableDataRow(
    row: LeaderboardRow,
    language: AppLanguage,
    hScroll: androidx.compose.foundation.ScrollState,
    onClick: (() -> Unit)?
) {
    val rankColor = when {
        row.team.disqualified -> DangerCrimson
        row.rank == 1 -> BooyahGold
        row.rank == 2 -> SilverRank
        row.rank == 3 -> BronzeRank
        row.qualified -> QualifiedGreen
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = when {
            row.matchPointChampion -> BooyahGold.copy(alpha = 0.14f)
            row.rank == 1 -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick).testTag("pt_row_${row.team.id}")
                else Modifier
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Rank + Delta
            Column(modifier = Modifier.width(34.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (row.team.disqualified) "DQ" else AppStrings.digits(row.rank, language),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = rankColor
                )
                if (row.rankDelta != 0 && !row.team.disqualified) {
                    Text(
                        text = if (row.rankDelta > 0) "▲${row.rankDelta}" else "▼${-row.rankDelta}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (row.rankDelta > 0) QualifiedGreen else DangerCrimson
                    )
                }
            }

            // Squad Name + Crest + Flags
            Row(
                modifier = Modifier.width(126.dp).padding(end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SquadCrest(row.team.tag, row.team.logoColorHex, size = 28.dp)
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.team.name,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (row.matchPointChampion) {
                            Text("CHAMP", style = MaterialTheme.typography.labelSmall, color = BooyahGold, fontWeight = FontWeight.Bold)
                        } else if (row.matchPointEligible) {
                            Text("MP", style = MaterialTheme.typography.labelSmall, color = WarningAmber, fontWeight = FontWeight.Bold)
                        } else if (row.qualified) {
                            Text("Q", style = MaterialTheme.typography.labelSmall, color = QualifiedGreen, fontWeight = FontWeight.Bold)
                        }
                        if (row.tied) {
                            Text(AppStrings.t("tied", language), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }

            // 8 numeric stat columns horizontally scrollable (total 10 columns with # & SQUAD)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(hScroll),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatCell(AppStrings.digits(row.matchesPlayed, language), 38.dp)
                StatCell(AppStrings.digits(row.booyahCount, language), 46.dp, color = if (row.booyahCount > 0) BooyahGold else null)
                StatCell(AppStrings.digits(row.placementPoints, language), 42.dp)
                StatCell(AppStrings.digits(row.totalKills, language), 46.dp)
                StatCell(AppStrings.digits(row.killPoints, language), 38.dp)
                StatCell(AppStrings.digits(row.bonusPoints, language), 40.dp, color = if (row.bonusPoints > 0) QualifiedGreen else null)
                StatCell(AppStrings.digits(row.penaltyPoints, language), 40.dp, color = if (row.penaltyPoints > 0) DangerCrimson else null)
                StatCell(
                    text = AppStrings.digits(row.totalPoints, language),
                    width = 52.dp,
                    bold = true,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun StatCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    bold: Boolean = false,
    color: Color? = null
) {
    Text(
        text = text,
        style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        color = color ?: MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = Modifier.width(width)
    )
}

@Composable
fun QualificationCutLine(qualifyingCount: Int, language: AppLanguage) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), thickness = 1.5.dp, color = QualifiedGreen)
        Surface(
            shape = RoundedCornerShape(50),
            color = QualifiedGreen.copy(alpha = 0.2f),
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Text(
                text = if (language == AppLanguage.BN) {
                    "কোয়ালিফিকেশন লাইন • শীর্ষ ${AppStrings.digits(qualifyingCount, language)}"
                } else {
                    "QUALIFYING LINE • TOP $qualifyingCount"
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = QualifiedGreen,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
        HorizontalDivider(modifier = Modifier.weight(1f), thickness = 1.5.dp, color = QualifiedGreen)
    }
}

@Composable
fun TeamBreakdownScreen(
    language: AppLanguage,
    tournament: Tournament?,
    team: Team?,
    row: LeaderboardRow?,
    matches: List<MatchRecord>,
    privatePlayers: List<PrivatePlayer>,
    currentUserId: String,
    onBack: () -> Unit
) {
    if (team == null) {
        EmptyStatePanel("Squad Not Found", "Return to Point Table.")
        return
    }
    val canEdit = tournament?.canEditMatches(currentUserId) == true
    val squadPlayers = privatePlayers.filter { it.teamId == team.id }
    val matchEntries = matches
        .filter { it.status == MatchStatus.COMPLETED.name }
        .sortedBy { it.matchNumber }
        .mapNotNull { m ->
            val res = m.parsedResults().firstOrNull { it.teamId == team.id }
            if (res != null) m to res else null
        }

    Column(modifier = Modifier.fillMaxSize()) {
        NoirTopBar(
            title = team.name,
            subtitle = "${team.tag} • ${team.groupId}",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NoirCard(highlightBorder = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SquadCrest(team.tag, team.logoColorHex, size = 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(team.name, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "Rank #${AppStrings.digits(row?.rank ?: 0, language)} • ${AppStrings.digits(row?.totalPoints ?: 0, language)} PTS",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (row?.qualified == true) {
                            StatusPill(AppStrings.t("qualified", language), QualifiedGreen.copy(alpha = 0.2f), QualifiedGreen)
                        }
                    }
                    if (row != null) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Matches: ${row.matchesPlayed} • Booyah: ${row.booyahCount} • Kills: ${row.totalKills} • Placement Pts: ${row.placementPoints} • Bonus: ${row.bonusPoints} • Penalty: ${row.penaltyPoints}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Text("Match-by-Match Breakdown", style = MaterialTheme.typography.titleMedium)
            }
            if (matchEntries.isEmpty()) {
                item {
                    NoirCard {
                        Text("No completed match scores recorded for this squad yet.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                items(matchEntries) { (m, res) ->
                    NoirCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${m.name} (${m.mapName})", style = MaterialTheme.typography.titleSmall)
                            Text("+${res.totalPoints} PTS", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Placement #${res.placement} (${res.placementPoints} pts) • Kills: ${res.teamKills} (${res.killPoints} pts)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Text("Roster", style = MaterialTheme.typography.titleMedium)
            }
            if (canEdit && squadPlayers.isNotEmpty()) {
                items(squadPlayers, key = { it.id }) { p ->
                    NoirCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${p.playerName} (${p.roleLabel})", style = MaterialTheme.typography.titleSmall)
                            Text("UID: ${p.inGameId.ifBlank { "—" }}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            } else {
                if (!canEdit) {
                    item {
                        NoirCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Player UIDs are restricted to Owners and Scorers.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                items(team.playerNames) { pName ->
                    NoirCard { Text(pName, style = MaterialTheme.typography.titleSmall) }
                }
            }
        }
    }
}

@Composable
fun HighlightsHubScreen(
    language: AppLanguage,
    tournament: Tournament?,
    matches: List<MatchRecord>,
    playerLeaderboard: List<PlayerStatRow>,
    squadKillsLeaderboard: List<SquadKillRow>,
    onOpenMatchDetail: (String) -> Unit
) {
    if (tournament == null) {
        EmptyStatePanel("No Tournament Selected", "Select a tournament to view highlights.")
        return
    }

    val maxKills = playerLeaderboard.maxOfOrNull { it.totalKills } ?: 0
    val topKillersTied = if (maxKills > 0) playerLeaderboard.filter { it.totalKills == maxKills } else emptyList()
    val mvpPlayer = playerLeaderboard
        .filter { it.potmCount > 0 || it.totalKills > 0 }
        .maxWithOrNull(compareBy<PlayerStatRow> { it.potmCount }.thenBy { it.totalKills })

    val completedMatches = matches.filter { it.status == MatchStatus.COMPLETED.name }.sortedByDescending { it.matchNumber }

    Column(modifier = Modifier.fillMaxSize()) {
        NoirTopBar(
            title = AppStrings.t("nav_highlights", language),
            subtitle = tournament.name
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Killer Spotlight (Supports Ties!)
            item {
                NoirCard(highlightBorder = true, accentColor = DangerCrimson) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Whatshot, contentDescription = null, tint = DangerCrimson)
                        Text(AppStrings.t("top_killer", language).uppercase(), style = MaterialTheme.typography.labelLarge, color = DangerCrimson)
                        if (topKillersTied.size > 1) {
                            StatusPill("${topKillersTied.size}-WAY TIE", WarningAmber.copy(alpha = 0.2f), WarningAmber)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (topKillersTied.isEmpty()) {
                        Text("No player kills logged yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        topKillersTied.forEach { tk ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(tk.playerName, style = MaterialTheme.typography.titleLarge)
                                    Text("[${tk.teamTag}] ${tk.teamName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(
                                    text = "${AppStrings.digits(tk.totalKills, language)} KILLS",
                                    containerColor = DangerCrimson.copy(alpha = 0.2f),
                                    contentColor = DangerCrimson
                                )
                            }
                        }
                    }
                }
            }

            // Tournament MVP Spotlight
            item {
                NoirCard(highlightBorder = true, accentColor = BooyahGold) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = BooyahGold)
                        Text(AppStrings.t("tournament_mvp", language).uppercase(), style = MaterialTheme.typography.labelLarge, color = BooyahGold)
                    }
                    Spacer(Modifier.height(8.dp))
                    if (mvpPlayer == null) {
                        Text("No MVP awards assigned yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(mvpPlayer.playerName, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = "[${mvpPlayer.teamTag}] ${mvpPlayer.teamName} • ${AppStrings.digits(mvpPlayer.totalKills, language)} Kills",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = "${AppStrings.digits(mvpPlayer.potmCount, language)} POTM",
                                containerColor = BooyahGold.copy(alpha = 0.22f),
                                contentColor = BooyahGold
                            )
                        }
                    }
                }
            }

            // Match Summaries
            if (completedMatches.isNotEmpty()) {
                item {
                    Text(if (language == AppLanguage.BN) "ম্যাচ সারসংক্ষেপ" else "Match Summaries", style = MaterialTheme.typography.titleMedium)
                }
                items(completedMatches, key = { it.id }) { m ->
                    val winner = m.parsedResults().firstOrNull { it.placement == 1 }
                    NoirCard(modifier = Modifier.clickable { onOpenMatchDetail(m.id) }) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${m.name} • ${m.mapName}", style = MaterialTheme.typography.titleSmall)
                            StatusPill("BOOYAH: ${winner?.teamTag ?: "—"}", BooyahGold.copy(alpha = 0.2f), BooyahGold)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "POTM: ${m.mvpPlayerName ?: "Auto"} • Total Kills: ${m.parsedResults().sumOf { it.teamKills }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Top 10 Killers Leaderboard
            item {
                Text(AppStrings.t("top_10_killers", language), style = MaterialTheme.typography.titleMedium)
            }
            if (playerLeaderboard.isEmpty()) {
                item { NoirCard { Text("No player kill records yet.", style = MaterialTheme.typography.bodySmall) } }
            } else {
                items(playerLeaderboard.take(10), key = { "${it.teamId}_${it.playerName}" }) { p ->
                    NoirCard {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("#${AppStrings.digits(p.rank, language)}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(34.dp), color = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.playerName, style = MaterialTheme.typography.titleSmall)
                                Text("[${p.teamTag}] ${p.teamName} • ${p.potmCount} POTM", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (p.tied) {
                                StatusPill(AppStrings.t("tied", language), MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                                Spacer(Modifier.width(6.dp))
                            }
                            Text("${AppStrings.digits(p.totalKills, language)} K", style = MaterialTheme.typography.titleMedium, color = DangerCrimson)
                        }
                    }
                }
            }

            // Squad Kills Leaderboard
            item {
                Text(AppStrings.t("squad_kills", language), style = MaterialTheme.typography.titleMedium)
            }
            items(squadKillsLeaderboard.take(12), key = { it.team.id }) { sq ->
                NoirCard {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("#${AppStrings.digits(sq.rank, language)}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(34.dp))
                        SquadCrest(sq.team.tag, sq.team.logoColorHex, size = 30.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sq.team.name, style = MaterialTheme.typography.titleSmall)
                            Text("Avg ${String.format("%.1f", sq.avgKillsPerMatch)} kills/match", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${AppStrings.digits(sq.totalKills, language)} Kills", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }
}
