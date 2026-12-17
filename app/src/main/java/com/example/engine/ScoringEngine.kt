package com.example.engine

import com.example.model.LeaderboardRow
import com.example.model.MatchRecord
import com.example.model.MatchStatus
import com.example.model.PlayerStatRow
import com.example.model.ScoringPreset
import com.example.model.SquadKillRow
import com.example.model.SquadMatchResult
import com.example.model.Stage
import com.example.model.Team
import com.example.model.TieBreakCriterion
import com.example.model.ValidationWarning

object ScoringEngine {

    fun placementPointsFor(placement: Int, placementTable: List<Int>): Int {
        if (placement <= 0) return 0
        val idx = placement - 1
        return if (idx in placementTable.indices) placementTable[idx] else 0
    }

    fun scoreSquadResult(
        raw: SquadMatchResult,
        placementTable: List<Int>,
        killPointValue: Int
    ): SquadMatchResult {
        val placePts = placementPointsFor(raw.placement, placementTable)
        val killPts = raw.teamKills * killPointValue
        val total = (placePts + killPts + raw.bonusPoints - raw.penaltyPoints).coerceAtLeast(0)
        return raw.copy(
            placementPoints = placePts,
            killPoints = killPts,
            totalPoints = total
        )
    }

    fun recalculateMatch(match: MatchRecord, stage: Stage): MatchRecord {
        val updatedResults = match.parsedResults().map { result ->
            scoreSquadResult(result, stage.placementPoints, stage.killPointValue).toMap()
        }
        return match.copy(results = updatedResults)
    }

    fun validateMatchResults(
        results: List<SquadMatchResult>,
        lobbyTeams: List<Team>,
        lobbySize: Int
    ): List<ValidationWarning> {
        val warnings = mutableListOf<ValidationWarning>()
        val seenPlacements = mutableMapOf<Int, Int>()

        results.forEach { res ->
            if (res.placement < 1 || res.placement > lobbySize) {
                warnings.add(
                    ValidationWarning(
                        code = "POS_OUT_OF_RANGE",
                        messageEn = "${res.teamName.ifBlank { "Squad" }} has position #${res.placement} outside lobby size ($lobbySize).",
                        messageBn = "${res.teamName.ifBlank { "স্কোয়াড" }}-এর অবস্থান #${res.placement} লবি সীমা ($lobbySize)-এর বাইরে।"
                    )
                )
            }
            seenPlacements[res.placement] = (seenPlacements[res.placement] ?: 0) + 1

            if (res.playerKills.isNotEmpty()) {
                val playerSum = res.playerKills.sumOf { it.kills }
                if (playerSum != res.teamKills) {
                    warnings.add(
                        ValidationWarning(
                            code = "KILL_MISMATCH",
                            messageEn = "${res.teamName}: Player kills ($playerSum) do not match squad kills (${res.teamKills}).",
                            messageBn = "${res.teamName}: প্লেয়ার কিল ($playerSum) এবং স্কোয়াড কিল (${res.teamKills}) মিলছে না।"
                        )
                    )
                }
            }
        }

        val duplicates = seenPlacements.filterValues { it > 1 }.keys
        if (duplicates.isNotEmpty()) {
            warnings.add(
                ValidationWarning(
                    code = "DUPLICATE_POS",
                    messageEn = "Duplicate placement position(s): ${duplicates.sorted().joinToString(", ") { "#$it" }}.",
                    messageBn = "ডুপ্লিকেট পজিশন পাওয়া গেছে: ${duplicates.sorted().joinToString(", ") { "#$it" }}।"
                )
            )
        }

        val activeTeams = lobbyTeams.filter { !it.disqualified }
        val enteredIds = results.map { it.teamId }.filter { it.isNotBlank() }.toSet()
        val missingCount = activeTeams.count { it.id !in enteredIds }
        if (missingCount > 0 && results.isNotEmpty()) {
            warnings.add(
                ValidationWarning(
                    code = "MISSING_SQUADS",
                    messageEn = "$missingCount active squad(s) in this lobby have no result entered yet.",
                    messageBn = "এই লবির ${missingCount}টি সক্রিয় স্কোয়াডের ফলাফল এখনো যোগ করা হয়নি।"
                )
            )
        }

        return warnings
    }

    fun resolveMatchMvp(
        results: List<SquadMatchResult>,
        extractedMvpName: String? = null,
        preferHighestDamage: Boolean = false
    ): Pair<String?, String?> {
        if (!extractedMvpName.isNullOrBlank()) {
            val matchingTeam = results.firstOrNull { sq ->
                sq.playerKills.any { it.playerName.equals(extractedMvpName.trim(), ignoreCase = true) }
            }
            return extractedMvpName.trim() to matchingTeam?.teamId
        }
        val allPlayers = results.flatMap { sq ->
            sq.playerKills.map { player -> Triple(player.playerName, sq.teamId, player) }
        }.filter { it.first.isNotBlank() }
        if (allPlayers.isEmpty()) return null to null

        val best = if (preferHighestDamage) {
            allPlayers.maxWithOrNull(compareBy<Triple<String, String, com.example.model.PlayerKillEntry>> { it.third.damage }.thenBy { it.third.kills })
        } else {
            allPlayers.maxWithOrNull(compareBy<Triple<String, String, com.example.model.PlayerKillEntry>> { it.third.kills }.thenBy { it.third.damage })
        }
        return best?.first to best?.second
    }

    fun computeLeaderboard(
        teams: List<Team>,
        matches: List<MatchRecord>,
        stage: Stage?,
        groupFilter: String? = null,
        carryForwardMap: Map<String, Int> = emptyMap()
    ): List<LeaderboardRow> {
        val placementTable = stage?.placementPoints ?: ScoringPreset.DEFAULT_PLACEMENT
        val killValue = stage?.killPointValue ?: 1
        val qualifyingCount = stage?.qualifyingCount ?: 0
        val matchPointEnabled = stage?.matchPointEnabled ?: false
        val matchPointThreshold = stage?.matchPointThreshold ?: 80
        val tieOrder = (stage?.tieBreakOrder ?: TieBreakCriterion.DEFAULT_ORDER.map { it.name })
            .map { TieBreakCriterion.safeValueOf(it) }

        val filteredTeams = if (groupFilter.isNullOrBlank() || groupFilter == "ALL") {
            teams
        } else {
            teams.filter { it.groupId == groupFilter }
        }

        val completedMatches = matches
            .filter { it.status == MatchStatus.COMPLETED.name }
            .filter { stage == null || it.stageId == stage.id }
            .filter { groupFilter.isNullOrBlank() || groupFilter == "ALL" || it.groupId == groupFilter }
            .sortedBy { it.matchNumber }

        // Compute previous ranks (excluding latest match) for rank delta
        val previousRankMap: Map<String, Int> = if (completedMatches.size >= 2) {
            val prevMatches = completedMatches.dropLast(1)
            buildUnsortedRows(
                filteredTeams, prevMatches, placementTable, killValue,
                carryForwardMap, matchPointEnabled, matchPointThreshold
            ).let { sortRows(it, tieOrder) }
                .mapIndexed { index, row -> row.team.id to (index + 1) }
                .toMap()
        } else {
            emptyMap()
        }

        val rawRows = buildUnsortedRows(
            filteredTeams, completedMatches, placementTable, killValue,
            carryForwardMap, matchPointEnabled, matchPointThreshold
        )
        val sorted = sortRows(rawRows, tieOrder)

        return sorted.mapIndexed { index, row ->
            val rank = index + 1
            val prev = if (index > 0) sorted[index - 1] else null
            val next = if (index < sorted.lastIndex) sorted[index + 1] else null
            val isTied = !row.team.disqualified && (
                (prev != null && !prev.team.disqualified && sameScoreTuple(row, prev, tieOrder)) ||
                    (next != null && !next.team.disqualified && sameScoreTuple(row, next, tieOrder))
                )
            val prevRank = previousRankMap[row.team.id]
            val delta = if (prevRank != null) prevRank - rank else 0
            row.copy(
                rank = rank,
                qualified = !row.team.disqualified && qualifyingCount > 0 && rank <= qualifyingCount,
                tied = isTied,
                rankDelta = delta
            )
        }
    }

    private fun buildUnsortedRows(
        teams: List<Team>,
        matches: List<MatchRecord>,
        placementTable: List<Int>,
        killValue: Int,
        carryForwardMap: Map<String, Int>,
        matchPointEnabled: Boolean,
        matchPointThreshold: Int
    ): List<LeaderboardRow> {
        val acc = teams.associate { it.id to MutableTeamAcc(it) }

        matches.forEach { match ->
            match.parsedResults().forEach { raw ->
                val target = acc[raw.teamId] ?: return@forEach
                val scored = scoreSquadResult(raw, placementTable, killValue)
                target.matchesPlayed += 1
                if (scored.placement == 1) target.booyahCount += 1
                target.placementPoints += scored.placementPoints
                target.totalKills += scored.teamKills
                target.killPoints += scored.killPoints
                target.bonusPoints += scored.bonusPoints
                target.penaltyPoints += scored.penaltyPoints
                target.matchTotalPoints += scored.totalPoints
            }
        }

        // Track Match Point Champion if a squad reached threshold BEFORE a match and then won Booyah in a subsequent match
        val mpChampionTeamId = if (matchPointEnabled) {
            findMatchPointChampion(teams, matches, placementTable, killValue, carryForwardMap, matchPointThreshold)
        } else null

        return acc.values.map { m ->
            val carry = carryForwardMap[m.team.id] ?: 0
            val grandTotal = (m.matchTotalPoints + carry).coerceAtLeast(0)
            val mpEligible = matchPointEnabled && grandTotal >= matchPointThreshold && !m.team.disqualified
            LeaderboardRow(
                rank = 0,
                team = m.team,
                matchesPlayed = m.matchesPlayed,
                booyahCount = m.booyahCount,
                placementPoints = m.placementPoints,
                totalKills = m.totalKills,
                killPoints = m.killPoints,
                bonusPoints = m.bonusPoints,
                penaltyPoints = m.penaltyPoints,
                carryForwardPoints = carry,
                totalPoints = grandTotal,
                qualified = false,
                matchPointEligible = mpEligible,
                matchPointChampion = m.team.id == mpChampionTeamId,
                tied = false,
                rankDelta = 0
            )
        }
    }

    private fun findMatchPointChampion(
        teams: List<Team>,
        orderedMatches: List<MatchRecord>,
        placementTable: List<Int>,
        killValue: Int,
        carryForwardMap: Map<String, Int>,
        threshold: Int
    ): String? {
        val runningTotals = teams.associate { it.id to (carryForwardMap[it.id] ?: 0) }.toMutableMap()
        val dqSet = teams.filter { it.disqualified }.map { it.id }.toSet()

        orderedMatches.forEach { match ->
            val eligibleBeforeMatch = runningTotals.filterValues { it >= threshold }.keys - dqSet
            val results = match.parsedResults()
            val winner = results.firstOrNull { it.placement == 1 }?.teamId
            if (winner != null && winner in eligibleBeforeMatch) {
                return winner
            }
            results.forEach { raw ->
                val scored = scoreSquadResult(raw, placementTable, killValue)
                runningTotals[raw.teamId] = ((runningTotals[raw.teamId] ?: 0) + scored.totalPoints).coerceAtLeast(0)
            }
        }
        return null
    }

    private fun sortRows(
        rows: List<LeaderboardRow>,
        tieOrder: List<TieBreakCriterion>
    ): List<LeaderboardRow> {
        val comparator = Comparator<LeaderboardRow> { a, b ->
            // DQ teams always go to bottom
            if (a.team.disqualified != b.team.disqualified) {
                return@Comparator if (a.team.disqualified) 1 else -1
            }
            // Match Point Champion sits at #1
            if (a.matchPointChampion != b.matchPointChampion) {
                return@Comparator if (a.matchPointChampion) -1 else 1
            }
            for (criterion in tieOrder) {
                val cmp = when (criterion) {
                    TieBreakCriterion.TOTAL_POINTS -> b.totalPoints.compareTo(a.totalPoints)
                    TieBreakCriterion.BOOYAH -> b.booyahCount.compareTo(a.booyahCount)
                    TieBreakCriterion.KILLS -> b.totalKills.compareTo(a.totalKills)
                    TieBreakCriterion.PLACEMENT -> b.placementPoints.compareTo(a.placementPoints)
                }
                if (cmp != 0) return@Comparator cmp
            }
            a.team.name.compareTo(b.team.name, ignoreCase = true)
        }
        return rows.sortedWith(comparator)
    }

    private fun sameScoreTuple(
        a: LeaderboardRow,
        b: LeaderboardRow,
        tieOrder: List<TieBreakCriterion>
    ): Boolean = tieOrder.all { criterion ->
        when (criterion) {
            TieBreakCriterion.TOTAL_POINTS -> a.totalPoints == b.totalPoints
            TieBreakCriterion.BOOYAH -> a.booyahCount == b.booyahCount
            TieBreakCriterion.KILLS -> a.totalKills == b.totalKills
            TieBreakCriterion.PLACEMENT -> a.placementPoints == b.placementPoints
        }
    }

    fun computePlayerLeaderboard(
        teams: List<Team>,
        matches: List<MatchRecord>
    ): List<PlayerStatRow> {
        val teamMap = teams.associateBy { it.id }
        val stats = mutableMapOf<String, MutablePlayerAcc>()

        matches.filter { it.status == MatchStatus.COMPLETED.name }.forEach { match ->
            val mvpName = match.mvpPlayerName?.trim()?.lowercase()
            match.parsedResults().forEach { res ->
                val team = teamMap[res.teamId]
                val tName = team?.name ?: res.teamName
                val tTag = team?.tag ?: res.teamTag
                res.playerKills.forEach { pk ->
                    val cleanName = pk.playerName.trim()
                    if (cleanName.isNotEmpty()) {
                        val key = "${res.teamId}:${cleanName.lowercase()}"
                        val entry = stats.getOrPut(key) {
                            MutablePlayerAcc(
                                playerName = cleanName,
                                teamId = res.teamId,
                                teamName = tName,
                                teamTag = tTag
                            )
                        }
                        entry.totalKills += pk.kills
                        entry.matchesPlayed += 1
                        if (mvpName != null && cleanName.lowercase() == mvpName) {
                            entry.potmCount += 1
                        }
                    }
                }
            }
            // If MVP wasn't in playerKills list, still count POTM if present
            val rawMvp = match.mvpPlayerName?.trim()
            if (!rawMvp.isNullOrBlank()) {
                val matchedExisting = stats.values.any { it.playerName.equals(rawMvp, ignoreCase = true) }
                if (!matchedExisting) {
                    val mTeam = match.mvpTeamId?.let { teamMap[it] }
                    val key = "${match.mvpTeamId.orEmpty()}:${rawMvp.lowercase()}"
                    val entry = stats.getOrPut(key) {
                        MutablePlayerAcc(
                            playerName = rawMvp,
                            teamId = match.mvpTeamId.orEmpty(),
                            teamName = mTeam?.name ?: "",
                            teamTag = mTeam?.tag ?: ""
                        )
                    }
                    entry.potmCount += 1
                }
            }
        }

        val sorted = stats.values.sortedWith(
            compareByDescending<MutablePlayerAcc> { it.totalKills }
                .thenByDescending { it.potmCount }
                .thenBy { it.playerName.lowercase() }
        )

        return sorted.mapIndexed { idx, acc ->
            val prev = if (idx > 0) sorted[idx - 1] else null
            val next = if (idx < sorted.lastIndex) sorted[idx + 1] else null
            val isTied = (prev != null && prev.totalKills == acc.totalKills) ||
                (next != null && next.totalKills == acc.totalKills)
            PlayerStatRow(
                rank = idx + 1,
                playerName = acc.playerName,
                teamId = acc.teamId,
                teamName = acc.teamName,
                teamTag = acc.teamTag,
                totalKills = acc.totalKills,
                potmCount = acc.potmCount,
                matchesPlayed = acc.matchesPlayed,
                tied = isTied
            )
        }
    }

    fun computeSquadKillsLeaderboard(
        teams: List<Team>,
        matches: List<MatchRecord>
    ): List<SquadKillRow> {
        val killTotals = mutableMapOf<String, Int>()
        val matchCounts = mutableMapOf<String, Int>()

        matches.filter { it.status == MatchStatus.COMPLETED.name }.forEach { match ->
            match.parsedResults().forEach { res ->
                killTotals[res.teamId] = (killTotals[res.teamId] ?: 0) + res.teamKills
                matchCounts[res.teamId] = (matchCounts[res.teamId] ?: 0) + 1
            }
        }

        val sorted = teams.sortedWith(
            compareByDescending<Team> { killTotals[it.id] ?: 0 }
                .thenBy { it.name.lowercase() }
        )

        return sorted.mapIndexed { idx, team ->
            val kills = killTotals[team.id] ?: 0
            val played = matchCounts[team.id] ?: 0
            val avg = if (played > 0) kills.toDouble() / played else 0.0
            val prevKills = if (idx > 0) (killTotals[sorted[idx - 1].id] ?: 0) else -1
            val nextKills = if (idx < sorted.lastIndex) (killTotals[sorted[idx + 1].id] ?: 0) else -1
            SquadKillRow(
                rank = idx + 1,
                team = team,
                totalKills = kills,
                avgKillsPerMatch = avg,
                tied = kills == prevKills || kills == nextKills
            )
        }
    }

    private data class MutableTeamAcc(
        val team: Team,
        var matchesPlayed: Int = 0,
        var booyahCount: Int = 0,
        var placementPoints: Int = 0,
        var totalKills: Int = 0,
        var killPoints: Int = 0,
        var bonusPoints: Int = 0,
        var penaltyPoints: Int = 0,
        var matchTotalPoints: Int = 0
    )

    private data class MutablePlayerAcc(
        val playerName: String,
        val teamId: String,
        val teamName: String,
        val teamTag: String,
        var totalKills: Int = 0,
        var potmCount: Int = 0,
        var matchesPlayed: Int = 0
    )
}
