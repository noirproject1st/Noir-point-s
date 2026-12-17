package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.i18n.AppStrings
import com.example.model.AppLanguage
import com.example.model.LeaderboardRow
import com.example.model.MatchRecord
import com.example.model.PendingSyncAction
import com.example.model.Stage
import com.example.model.StageType
import com.example.model.Team
import com.example.model.Tournament
import com.example.model.TournamentStatus
import com.example.model.UiState
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.NoirCard
import com.example.ui.components.NoirTopBar
import com.example.ui.components.SquadCrest
import com.example.ui.components.StatusPill
import com.example.ui.components.parseColorSafe
import com.example.ui.theme.BooyahGold
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.QualifiedGreen
import com.example.ui.theme.WarningAmber

@Composable
fun HomeDashboardScreen(
    language: AppLanguage,
    tournamentsState: UiState<List<Tournament>>,
    activeTournament: Tournament?,
    leaderboard: List<LeaderboardRow>,
    matches: List<MatchRecord>,
    isOnline: Boolean,
    pendingQueue: List<PendingSyncAction>,
    currentUserId: String,
    onCreateTournament: () -> Unit,
    onSelectTournament: (String) -> Unit,
    onOpenPointTable: () -> Unit,
    onOpenAiScan: () -> Unit,
    onOpenHighlights: () -> Unit,
    onStartFreshDemo: () -> Unit,
    onOpenPublicByCode: (String) -> Unit,
    onJoinInviteCode: (String) -> Unit,
    onSyncNow: () -> Unit
) {
    var showPublicDialog by remember { mutableStateOf(false) }
    var showInviteDialog by remember { mutableStateOf(false) }
    var showStartFreshConfirm by remember { mutableStateOf(false) }
    var codeInput by remember { mutableStateOf("") }

    val tournaments = (tournamentsState as? UiState.Success)?.data.orEmpty()
    val hasDemo = tournaments.any { it.demo && it.isOwner(currentUserId) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            // Hero Esports Command Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_esports),
                    contentDescription = "NOIR POINT'S Command Hub",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.25f), Color(0xFF090912).copy(alpha = 0.92f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = "NOIR POINT'S",
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                            contentColor = Color.White
                        )
                        StatusPill(
                            text = when {
                                pendingQueue.isNotEmpty() -> "${AppStrings.t("offline_mode", language)} (${pendingQueue.size})"
                                isOnline -> AppStrings.t("synced", language)
                                else -> "OFFLINE"
                            },
                            containerColor = when {
                                pendingQueue.isNotEmpty() -> WarningAmber.copy(alpha = 0.25f)
                                isOnline -> QualifiedGreen.copy(alpha = 0.22f)
                                else -> DangerCrimson.copy(alpha = 0.25f)
                            },
                            contentColor = when {
                                pendingQueue.isNotEmpty() -> WarningAmber
                                isOnline -> QualifiedGreen
                                else -> DangerCrimson
                            },
                            icon = if (isOnline) Icons.Default.CloudDone else Icons.Default.CloudOff,
                            modifier = Modifier.clickable(enabled = pendingQueue.isNotEmpty()) { onSyncNow() }
                        )
                    }
                    Column {
                        Text(
                            text = activeTournament?.name ?: AppStrings.t("app_name", language),
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (activeTournament != null) {
                                "${AppStrings.digits(leaderboard.size, language)} Squads • ${AppStrings.digits(matches.size, language)} Matches"
                            } else {
                                AppStrings.t("tagline", language)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }

        if (hasDemo) {
            item {
                NoirCard(highlightBorder = true, accentColor = WarningAmber) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            StatusPill(
                                text = AppStrings.t("demo_badge", language),
                                containerColor = WarningAmber.copy(alpha = 0.22f),
                                contentColor = WarningAmber
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (language == AppLanguage.BN) "নমুনা টুর্নামেন্ট লোড করা হয়েছে"
                                else "Sample Tournament Preloaded",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (language == AppLanguage.BN) "নিজের টুর্নামেন্ট শুরু করতে চাইলে ডেমো ডেটা মুছে ফেলুন।"
                                else "Explore live tables & AI tools, or clear sample data to start fresh.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { showStartFreshConfirm = true },
                            modifier = Modifier.testTag("start_fresh_button")
                        ) {
                            Text(AppStrings.t("start_fresh", language))
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = AppStrings.t("quick_actions", language),
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Default.Add,
                    label = AppStrings.t("create_tournament", language),
                    tag = "home_create_tournament_btn",
                    onClick = onCreateTournament
                )
                QuickActionTile(
                    icon = Icons.Default.AutoAwesome,
                    label = AppStrings.t("ai_scan", language),
                    tag = "home_ai_scan_btn",
                    onClick = onOpenAiScan
                )
                QuickActionTile(
                    icon = Icons.Default.Leaderboard,
                    label = AppStrings.t("nav_table", language),
                    tag = "home_point_table_btn",
                    onClick = onOpenPointTable
                )
                QuickActionTile(
                    icon = Icons.Default.Public,
                    label = AppStrings.t("join_public", language),
                    tag = "home_join_public_btn",
                    onClick = { codeInput = ""; showPublicDialog = true }
                )
                QuickActionTile(
                    icon = Icons.Default.GroupAdd,
                    label = AppStrings.t("join_invite", language),
                    tag = "home_join_invite_btn",
                    onClick = { codeInput = ""; showInviteDialog = true }
                )
            }
        }

        // Top 3 Standings Snapshot
        if (leaderboard.isNotEmpty() && activeTournament != null) {
            item {
                NoirCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (language == AppLanguage.BN) "শীর্ষ ৩ স্কোয়াড" else "Top 3 Standings",
                            style = MaterialTheme.typography.titleMedium
                        )
                        TextButton(onClick = onOpenPointTable) {
                            Text(if (language == AppLanguage.BN) "সব দেখুন" else "Full Table")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    leaderboard.take(3).forEach { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "#${AppStrings.digits(row.rank, language)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (row.rank == 1) BooyahGold else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(34.dp)
                            )
                            SquadCrest(row.team.tag, row.team.logoColorHex, size = 30.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(row.team.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${AppStrings.digits(row.booyahCount, language)} WWCD • ${AppStrings.digits(row.totalKills, language)} Kills",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${AppStrings.digits(row.totalPoints, language)} PTS",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = AppStrings.t("active_tournaments", language),
                style = MaterialTheme.typography.titleMedium
            )
        }

        when (tournamentsState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> item {
                NoirCard {
                    Text(tournamentsState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                if (tournamentsState.data.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            title = if (language == AppLanguage.BN) "কোনো টুর্নামেন্ট নেই" else "No Tournaments Yet",
                            description = if (language == AppLanguage.BN) "আপনার প্রথম ফ্রি ফায়ার টুর্নামেন্ট তৈরি করুন।" else "Create your first Free Fire tournament or open a public share code.",
                            actionLabel = AppStrings.t("create_tournament", language),
                            onAction = onCreateTournament
                        )
                    }
                } else {
                    items(tournamentsState.data, key = { it.id }) { t ->
                        TournamentSummaryCard(
                            tournament = t,
                            currentUserId = currentUserId,
                            language = language,
                            onClick = { onSelectTournament(t.id) }
                        )
                    }
                }
            }
        }
    }

    if (showStartFreshConfirm) {
        ConfirmDialog(
            title = AppStrings.t("start_fresh", language),
            message = if (language == AppLanguage.BN) {
                "আপনি কি নিশ্চিত যে সমস্ত ডেমো টুর্নামেন্ট মুছে ফেলতে চান?"
            } else {
                "This will permanently remove all preloaded DEMO DATA tournaments so you can start fresh."
            },
            confirmLabel = AppStrings.t("confirm", language),
            cancelLabel = AppStrings.t("cancel", language),
            destructive = true,
            onConfirm = {
                showStartFreshConfirm = false
                onStartFreshDemo()
            },
            onDismiss = { showStartFreshConfirm = false }
        )
    }

    if (showPublicDialog) {
        AlertDialog(
            onDismissRequest = { showPublicDialog = false },
            title = { Text(AppStrings.t("join_public", language)) },
            text = {
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it.uppercase() },
                    label = { Text("Share Code (e.g. DEMO1234)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val c = codeInput.trim()
                    showPublicDialog = false
                    if (c.isNotBlank()) onOpenPublicByCode(c)
                }) { Text("Open") }
            },
            dismissButton = {
                TextButton(onClick = { showPublicDialog = false }) { Text(AppStrings.t("cancel", language)) }
            }
        )
    }

    if (showInviteDialog) {
        AlertDialog(
            onDismissRequest = { showInviteDialog = false },
            title = { Text(AppStrings.t("join_invite", language)) },
            text = {
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it.uppercase() },
                    label = { Text("Co-Host Invite Code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val c = codeInput.trim()
                    showInviteDialog = false
                    if (c.isNotBlank()) onJoinInviteCode(c)
                }) { Text("Join") }
            },
            dismissButton = {
                TextButton(onClick = { showInviteDialog = false }) { Text(AppStrings.t("cancel", language)) }
            }
        )
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    tag: String,
    onClick: () -> Unit
) {
    NoirCard(
        modifier = Modifier
            .width(126.dp)
            .testTag(tag)
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TournamentSummaryCard(
    tournament: Tournament,
    currentUserId: String,
    language: AppLanguage,
    onClick: () -> Unit
) {
    val accent = parseColorSafe(tournament.logoColorHex, MaterialTheme.colorScheme.primary)
    val role = tournament.roleFor(currentUserId)
    NoirCard(
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("tournament_card_${tournament.id}"),
        highlightBorder = tournament.status == TournamentStatus.LIVE.name,
        accentColor = accent
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(
                    text = tournament.status,
                    containerColor = accent.copy(alpha = 0.2f),
                    contentColor = accent
                )
                if (tournament.demo) {
                    StatusPill(
                        text = AppStrings.t("demo_badge", language),
                        containerColor = WarningAmber.copy(alpha = 0.22f),
                        contentColor = WarningAmber
                    )
                }
            }
            StatusPill(
                text = role.name,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = tournament.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = buildString {
                append(tournament.organizerName.ifBlank { "Organizer" })
                if (!tournament.prizePool.isNullOrBlank()) append(" • ${tournament.prizePool}")
                append(" • Code: ${tournament.shareCode}")
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun TournamentListScreen(
    language: AppLanguage,
    tournamentsState: UiState<List<Tournament>>,
    currentUserId: String,
    onCreateClick: () -> Unit,
    onOpenTournament: (String) -> Unit
) {
    var filterStatus by remember { mutableStateOf<String?>("ALL") }
    val allList = (tournamentsState as? UiState.Success)?.data.orEmpty()
    val filtered = if (filterStatus == "ALL" || filterStatus == null) allList else allList.filter { it.status == filterStatus }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            NoirTopBar(title = AppStrings.t("nav_tournaments", language))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("ALL", "LIVE", "UPCOMING", "COMPLETED", "ARCHIVED").forEach { st ->
                    FilterChip(
                        selected = filterStatus == st,
                        onClick = { filterStatus = st },
                        label = { Text(st) }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            title = if (language == AppLanguage.BN) "কোনো টুর্নামেন্ট পাওয়া যায়নি" else "No Tournaments Found",
                            description = if (language == AppLanguage.BN) "নতুন টুর্নামেন্ট তৈরি করতে + বাটনে ট্যাপ করুন।" else "Tap + to launch a new Free Fire tournament.",
                            actionLabel = AppStrings.t("create_tournament", language),
                            onAction = onCreateClick
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { t ->
                        TournamentSummaryCard(
                            tournament = t,
                            currentUserId = currentUserId,
                            language = language,
                            onClick = { onOpenTournament(t.id) }
                        )
                    }
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }

        FloatingActionButton(
            onClick = onCreateClick,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("fab_create_tournament"),
            containerColor = MaterialTheme.colorScheme.primary
        ) {
            Icon(Icons.Default.Add, contentDescription = AppStrings.t("create_tournament", language))
        }
    }
}

@Composable
fun CreateTournamentScreen(
    language: AppLanguage,
    onBack: () -> Unit,
    onCreate: (
        name: String,
        organizer: String,
        dateStr: String,
        prizePool: String,
        sponsor: String,
        description: String,
        accentHex: String,
        publicVisible: Boolean,
        stageType: StageType,
        lobbySize: Int
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var organizer by remember { mutableStateOf("") }
    var dateStr by remember { mutableStateOf("") }
    var prizePool by remember { mutableStateOf("") }
    var sponsor by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedColor by remember { mutableStateOf("#8B5CF6") }
    var publicVisible by remember { mutableStateOf(true) }
    var stageType by remember { mutableStateOf(StageType.QUALIFIER) }
    var lobbySize by remember { mutableIntStateOf(12) }

    val colorChoices = listOf("#8B5CF6", "#38BDF8", "#10B981", "#F59E0B", "#EF4444", "#EC4899")

    Column(modifier = Modifier.fillMaxSize()) {
        NoirTopBar(title = AppStrings.t("create_tournament", language), onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Tournament Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("create_tourney_name_input")
            )
            OutlinedTextField(
                value = organizer,
                onValueChange = { organizer = it },
                label = { Text("Organizer Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = dateStr,
                    onValueChange = { dateStr = it },
                    label = { Text("Date / Schedule") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = prizePool,
                    onValueChange = { prizePool = it },
                    label = { Text("Prize Pool") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = sponsor,
                onValueChange = { sponsor = it },
                label = { Text("Sponsor Info") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description / Rules") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Initial Stage Type", style = MaterialTheme.typography.titleSmall)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StageType.entries.forEach { st ->
                    FilterChip(
                        selected = stageType == st,
                        onClick = { stageType = st },
                        label = { Text(st.name.replace("_", " ")) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Lobby Size: $lobbySize Squads", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(12, 16, 20, 24).forEach { sz ->
                        FilterChip(
                            selected = lobbySize == sz,
                            onClick = { lobbySize = sz },
                            label = { Text("$sz") }
                        )
                    }
                }
            }

            Text("Brand Accent Color", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                colorChoices.forEach { hex ->
                    FilterChip(
                        selected = selectedColor == hex,
                        onClick = { selectedColor = hex },
                        label = {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(parseColorSafe(hex, MaterialTheme.colorScheme.primary))
                            )
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Public Live Link", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Allow view-only spectators via share code (hides player UIDs).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = publicVisible, onCheckedChange = { publicVisible = it })
            }

            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onCreate(name, organizer, dateStr, prizePool, sponsor, description, selectedColor, publicVisible, stageType, lobbySize)
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("submit_create_tournament_btn")
            ) {
                Text(AppStrings.t("create_tournament", language))
            }
        }
    }
}

@Composable
fun TournamentOverviewScreen(
    language: AppLanguage,
    tournament: Tournament?,
    stages: List<Stage>,
    activeStage: Stage?,
    teams: List<Team>,
    matches: List<MatchRecord>,
    currentUserId: String,
    onBack: () -> Unit,
    onSelectStage: (String) -> Unit,
    onEditTournament: (String, String, String?, String?, String?, String?, TournamentStatus, Boolean) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onOpenStages: () -> Unit,
    onOpenTeams: () -> Unit,
    onOpenMatches: () -> Unit,
    onOpenPointTable: () -> Unit,
    onOpenScoring: () -> Unit,
    onOpenExport: () -> Unit,
    onOpenPublicView: () -> Unit,
    onOpenCoHosts: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenBackup: () -> Unit
) {
    if (tournament == null) {
        EmptyStatePanel("No Tournament Selected", "Select or create a tournament.")
        return
    }
    val isOwner = tournament.isOwner(currentUserId)
    val canEdit = tournament.canEditMatches(currentUserId)
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        NoirTopBar(
            title = tournament.name,
            subtitle = "Share Code: ${tournament.shareCode} • Role: ${tournament.roleFor(currentUserId).name}",
            onBack = onBack,
            actions = {
                if (isOwner) {
                    IconButton(onClick = { showEditDialog = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Tournament")
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Tournament", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NoirCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = tournament.status,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (tournament.publicVisible) {
                        StatusPill(
                            text = "PUBLIC LIVE",
                            containerColor = QualifiedGreen.copy(alpha = 0.2f),
                            contentColor = QualifiedGreen,
                            icon = Icons.Default.Public
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(tournament.description?.ifBlank { "No description provided." } ?: "No description provided.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatBadge("${teams.size}", "Squads", Modifier.weight(1f))
                    StatBadge("${stages.size}", "Stages", Modifier.weight(1f))
                    StatBadge("${matches.size}", "Matches", Modifier.weight(1f))
                }
            }

            if (stages.isNotEmpty()) {
                Text("Active Stage", style = MaterialTheme.typography.titleSmall)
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

            // Navigation Command Grid
            OverviewNavRow(Icons.Default.Leaderboard, AppStrings.t("nav_table", language), "Live standings & qualification line", "nav_card_table", onOpenPointTable)
            OverviewNavRow(Icons.Default.SportsEsports, AppStrings.t("matches", language), "Create matches, AI screenshot scan & manual entry", "nav_card_matches", onOpenMatches)
            OverviewNavRow(Icons.Default.Groups, AppStrings.t("teams", language), "Squads, CSV/paste import, DQ & private UIDs", "nav_card_teams", onOpenTeams)
            OverviewNavRow(Icons.Default.Layers, AppStrings.t("stages", language), "Qualifiers, groups, Match Point & promotion", "nav_card_stages", onOpenStages)
            if (canEdit) {
                OverviewNavRow(Icons.Default.Tune, AppStrings.t("scoring", language), "Placement points, kill value, presets & tie-breaks", "nav_card_scoring", onOpenScoring)
            }
            OverviewNavRow(Icons.Default.Share, AppStrings.t("export_center", language), "PNG posters, WhatsApp copy, PDF, CSV & Excel XLSX", "nav_card_export", onOpenExport)
            OverviewNavRow(Icons.Default.Public, AppStrings.t("public_view", language), "Preview public view-only tournament page", "nav_card_public", onOpenPublicView)

            if (isOwner) {
                OverviewNavRow(Icons.Default.GroupAdd, AppStrings.t("cohosts", language), "Invite SCORER / VIEWER co-hosts securely", "nav_card_cohosts", onOpenCoHosts)
            }
            if (canEdit) {
                OverviewNavRow(Icons.Default.History, AppStrings.t("history", language), "Audit log & undo recent match changes", "nav_card_history", onOpenHistory)
                OverviewNavRow(Icons.Default.EmojiEvents, AppStrings.t("backup", language), "Offline sync queue, JSON backup & restore", "nav_card_backup", onOpenBackup)
            }

            if (isOwner) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onDuplicate, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Duplicate")
                    }
                    OutlinedButton(
                        onClick = {
                            val nextStatus = if (tournament.status == TournamentStatus.ARCHIVED.name) TournamentStatus.LIVE else TournamentStatus.ARCHIVED
                            onEditTournament(
                                tournament.name, tournament.organizerName,
                                tournament.tournamentDate, tournament.prizePool,
                                tournament.sponsorInfo, tournament.description,
                                nextStatus, tournament.publicVisible
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (tournament.status == TournamentStatus.ARCHIVED.name) "Unarchive" else "Archive")
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        var eName by remember { mutableStateOf(tournament.name) }
        var eOrg by remember { mutableStateOf(tournament.organizerName) }
        var eDate by remember { mutableStateOf(tournament.tournamentDate.orEmpty()) }
        var ePrize by remember { mutableStateOf(tournament.prizePool.orEmpty()) }
        var eSponsor by remember { mutableStateOf(tournament.sponsorInfo.orEmpty()) }
        var eDesc by remember { mutableStateOf(tournament.description.orEmpty()) }
        var eStatus by remember { mutableStateOf(TournamentStatus.safeValueOf(tournament.status)) }
        var ePublic by remember { mutableStateOf(tournament.publicVisible) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Tournament") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = eName, onValueChange = { eName = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = eOrg, onValueChange = { eOrg = it }, label = { Text("Organizer") }, singleLine = true)
                    OutlinedTextField(value = eDate, onValueChange = { eDate = it }, label = { Text("Date") }, singleLine = true)
                    OutlinedTextField(value = ePrize, onValueChange = { ePrize = it }, label = { Text("Prize Pool") }, singleLine = true)
                    OutlinedTextField(value = eSponsor, onValueChange = { eSponsor = it }, label = { Text("Sponsor") }, singleLine = true)
                    OutlinedTextField(value = eDesc, onValueChange = { eDesc = it }, label = { Text("Description") }, minLines = 2)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TournamentStatus.entries.forEach { st ->
                            FilterChip(selected = eStatus == st, onClick = { eStatus = st }, label = { Text(st.name) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Public Live Link")
                        Switch(checked = ePublic, onCheckedChange = { ePublic = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showEditDialog = false
                    onEditTournament(eName, eOrg, eDate, ePrize, eSponsor, eDesc, eStatus, ePublic)
                }) { Text(AppStrings.t("save", language)) }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text(AppStrings.t("cancel", language)) }
            }
        )
    }

    if (showDeleteConfirm) {
        ConfirmDialog(
            title = "Delete Tournament?",
            message = "This will permanently delete '${tournament.name}' and all its stages, teams, matches, and logs.",
            confirmLabel = AppStrings.t("delete", language),
            cancelLabel = AppStrings.t("cancel", language),
            destructive = true,
            onConfirm = {
                showDeleteConfirm = false
                onDelete()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun StatBadge(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun OverviewNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    NoirCard(modifier = Modifier.clickable(onClick = onClick).testTag(tag)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
