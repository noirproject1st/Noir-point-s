package com.example

import com.example.engine.MatchConfidence
import com.example.engine.NameMatcher
import com.example.engine.ScoringEngine
import com.example.i18n.AppStrings
import com.example.model.AppLanguage
import com.example.model.MatchRecord
import com.example.model.MatchStatus
import com.example.model.PlayerKillEntry
import com.example.model.SquadMatchResult
import com.example.model.Stage
import com.example.model.Team
import com.example.model.TieBreakCriterion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoringAndNameMatcherTest {

    private val teamA = Team(id = "tA", name = "Phantom Vipers", tag = "PHX", groupId = "Group A")
    private val teamB = Team(id = "tB", name = "Noir Titans", tag = "NTN", groupId = "Group A")
    private val teamC = Team(id = "tC", name = "Crimson Wolves", tag = "CWV", groupId = "Group A", disqualified = true)
    private val teamD = Team(id = "tD", name = "Cyber Falcons", tag = "CFN", groupId = "Group A")

    @Test
    fun `placement kill bonus penalty scoring calculates exact totals`() {
        val table = listOf(12, 9, 8, 7, 6)
        val raw = SquadMatchResult(
            teamId = "tA",
            teamName = "Phantom Vipers",
            teamTag = "PHX",
            placement = 2,
            teamKills = 7,
            bonusPoints = 2,
            penaltyPoints = 1
        )
        val scored = ScoringEngine.scoreSquadResult(raw, table, killPointValue = 2)
        assertEquals(9, scored.placementPoints)
        assertEquals(14, scored.killPoints)
        assertEquals(24, scored.totalPoints)
    }

    @Test
    fun `leaderboard tie breaker respects booyah over kills and places DQ at bottom`() {
        val stage = Stage(
            id = "s1",
            qualifyingCount = 2,
            placementPoints = listOf(12, 9, 8, 7),
            killPointValue = 1,
            tieBreakOrder = listOf(
                TieBreakCriterion.TOTAL_POINTS.name,
                TieBreakCriterion.BOOYAH.name,
                TieBreakCriterion.KILLS.name,
                TieBreakCriterion.PLACEMENT.name
            )
        )
        // teamA: 12 placement + 4 kills = 16 pts, 1 Booyah
        // teamB: 9 placement + 7 kills = 16 pts, 0 Booyah
        // teamC (DQ): 20 pts -> still ranked last because DQ
        val match1 = MatchRecord(
            id = "m1",
            stageId = "s1",
            groupId = "Group A",
            matchNumber = 1,
            status = MatchStatus.COMPLETED.name,
            results = listOf(
                SquadMatchResult(teamId = "tA", teamName = teamA.name, teamTag = teamA.tag, placement = 1, teamKills = 4).toMap(),
                SquadMatchResult(teamId = "tB", teamName = teamB.name, teamTag = teamB.tag, placement = 2, teamKills = 7).toMap(),
                SquadMatchResult(teamId = "tC", teamName = teamC.name, teamTag = teamC.tag, placement = 1, teamKills = 8).toMap(),
                SquadMatchResult(teamId = "tD", teamName = teamD.name, teamTag = teamD.tag, placement = 4, teamKills = 1).toMap()
            )
        )

        val rows = ScoringEngine.computeLeaderboard(listOf(teamA, teamB, teamC, teamD), listOf(match1), stage, "ALL")
        assertEquals("tA", rows[0].team.id)
        assertTrue(rows[0].qualified)
        assertEquals("tB", rows[1].team.id)
        assertTrue(rows[1].qualified)
        assertEquals("tD", rows[2].team.id)
        assertFalse(rows[2].qualified)
        assertEquals("tC", rows[3].team.id)
        assertFalse(rows[3].qualified)
    }

    @Test
    fun `match point mode detects champion on subsequent booyah after reaching threshold`() {
        val stage = Stage(
            id = "gf",
            matchPointEnabled = true,
            matchPointThreshold = 20,
            placementPoints = listOf(12, 9, 8, 7),
            killPointValue = 1
        )
        val m1 = MatchRecord(
            id = "m1",
            stageId = "gf",
            matchNumber = 1,
            status = MatchStatus.COMPLETED.name,
            results = listOf(
                SquadMatchResult(teamId = "tA", placement = 1, teamKills = 10).toMap(), // 22 pts >= 20 threshold
                SquadMatchResult(teamId = "tB", placement = 2, teamKills = 3).toMap()
            )
        )
        val m2 = MatchRecord(
            id = "m2",
            stageId = "gf",
            matchNumber = 2,
            status = MatchStatus.COMPLETED.name,
            results = listOf(
                SquadMatchResult(teamId = "tA", placement = 1, teamKills = 5).toMap(), // Wins Booyah while MP-eligible!
                SquadMatchResult(teamId = "tB", placement = 2, teamKills = 15).toMap() // Even if total higher later
            )
        )

        val rows = ScoringEngine.computeLeaderboard(listOf(teamA, teamB), listOf(m1, m2), stage, "ALL")
        assertTrue(rows.first().matchPointChampion)
        assertEquals("tA", rows.first().team.id)
    }

    @Test
    fun `player leaderboard detects tied top killers and validation catches duplicate ranks`() {
        val m1 = MatchRecord(
            id = "m1",
            stageId = "s1",
            matchNumber = 1,
            status = MatchStatus.COMPLETED.name,
            mvpPlayerName = "ViperX",
            mvpTeamId = "tA",
            results = listOf(
                SquadMatchResult(
                    teamId = "tA", teamName = teamA.name, teamTag = teamA.tag, placement = 1, teamKills = 5,
                    playerKills = listOf(PlayerKillEntry("ViperX", 5))
                ).toMap(),
                SquadMatchResult(
                    teamId = "tB", teamName = teamB.name, teamTag = teamB.tag, placement = 1, teamKills = 6,
                    playerKills = listOf(PlayerKillEntry("TitanPro", 5))
                ).toMap()
            )
        )
        val players = ScoringEngine.computePlayerLeaderboard(listOf(teamA, teamB), listOf(m1))
        assertEquals(2, players.size)
        assertTrue(players[0].tied && players[1].tied)

        val warnings = ScoringEngine.validateMatchResults(m1.parsedResults(), listOf(teamA, teamB), lobbySize = 12)
        assertTrue(warnings.any { it.code == "DUPLICATE_POS" })
        assertTrue(warnings.any { it.code == "KILL_MISMATCH" })
    }

    @Test
    fun `name matcher handles unicode normalization and learned alias memory`() {
        val teams = listOf(teamA, teamB)
        val unicodeMatch = NameMatcher.matchTeam("★𝐏𝐡𝐚𝐧𝐭𝐨𝐦 𝐕𝐢𝐩𝐞𝐫𝐬★", teams)
        assertEquals(teamA.id, unicodeMatch.matchedTeam?.id)

        val aliasMatch = NameMatcher.matchTeam("PV_SQUAD_99", teams, mapOf("pv squad 99" to "Phantom Vipers"))
        assertEquals(MatchConfidence.ALIAS, aliasMatch.confidence)
        assertEquals(teamA.id, aliasMatch.matchedTeam?.id)
    }

    @Test
    fun `bangla localization converts numbers to bengali digits`() {
        assertEquals("১২৩", AppStrings.digits(123, AppLanguage.BN))
        assertEquals("123", AppStrings.digits(123, AppLanguage.EN))
    }
}
