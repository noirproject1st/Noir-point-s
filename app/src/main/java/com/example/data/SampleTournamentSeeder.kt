package com.example.data

import com.example.engine.ScoringEngine
import com.example.model.MatchStatus
import com.example.model.PlayerKillEntry
import com.example.model.ScoringPreset
import com.example.model.SquadMatchResult
import com.example.model.StageType
import com.example.model.TieBreakCriterion
import com.example.model.TournamentStatus
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.UUID

object SampleTournamentSeeder {

    data class DemoSquadSeed(
        val id: String,
        val name: String,
        val tag: String,
        val colorHex: String,
        val players: List<Pair<String, String>> // name to private inGameId
    )

    private val demoSquads = listOf(
        DemoSquadSeed("demo_sq_1", "Phantom Apex", "PHX", "#8B5CF6", listOf("PHX_Blaze" to "2049182731", "PHX_Vex" to "2049182732", "PHX_Kiro" to "2049182733", "PHX_Zed" to "2049182734")),
        DemoSquadSeed("demo_sq_2", "Obsidian Reapers", "OBR", "#38BDF8", listOf("OBR_Raze" to "3159283741", "OBR_Nyx" to "3159283742", "OBR_Soren" to "3159283743", "OBR_Draco" to "3159283744")),
        DemoSquadSeed("demo_sq_3", "Bengal Titans", "BGT", "#10B981", listOf("BGT_Rafiq" to "4291029381", "BGT_Siam" to "4291029382", "BGT_Nabil" to "4291029383", "BGT_Tarek" to "4291029384")),
        DemoSquadSeed("demo_sq_4", "Vortex Syndicate", "VTX", "#F59E0B", listOf("VTX_Nova" to "5192038471", "VTX_Echo" to "5192038472", "VTX_Jinx" to "5192038473", "VTX_Axel" to "5192038474")),
        DemoSquadSeed("demo_sq_5", "Crimson Fang", "CRF", "#EF4444", listOf("CRF_Kira" to "6182930471", "CRF_Venom" to "6182930472", "CRF_Dante" to "6182930473", "CRF_Rex" to "6182930474")),
        DemoSquadSeed("demo_sq_6", "Dhaka Strikers", "DHK", "#A78BFA", listOf("DHK_Tanvir" to "7192830461", "DHK_Farhan" to "7192830462", "DHK_Mehedi" to "7192830463", "DHK_Rohan" to "7192830464")),
        DemoSquadSeed("demo_sq_7", "Eclipse Nine", "EC9", "#06B6D4", listOf("EC9_Zero" to "8192039451", "EC9_Orion" to "8192039452", "EC9_Frost" to "8192039453", "EC9_Kai" to "8192039454")),
        DemoSquadSeed("demo_sq_8", "Shadow Protocol", "SHP", "#EC4899", listOf("SHP_Ghost" to "9102938441", "SHP_Viper" to "9102938442", "SHP_Ace" to "9102938443", "SHP_Lynx" to "9102938444")),
        DemoSquadSeed("demo_sq_9", "Solaris Esports", "SLR", "#F97316", listOf("SLR_Leo" to "1293847561", "SLR_Milo" to "1293847562", "SLR_Ash" to "1293847563", "SLR_Ray" to "1293847564")),
        DemoSquadSeed("demo_sq_10", "Nova Dominators", "NVD", "#6366F1", listOf("NVD_Titan" to "2394857611", "NVD_Bolt" to "2394857612", "NVD_Cruz" to "2394857613", "NVD_Kane" to "2394857614")),
        DemoSquadSeed("demo_sq_11", "Nightfall Elite", "NFE", "#14B8A6", listOf("NFE_Shade" to "3495867121", "NFE_Fury" to "3495867122", "NFE_Storm" to "3495867123", "NFE_Wolf" to "3495867124")),
        DemoSquadSeed("demo_sq_12", "Apex Wardens", "APW", "#84CC16", listOf("APW_Hawk" to "4596871231", "APW_Blitz" to "4596871232", "APW_Cobra" to "4596871233", "APW_Pyro" to "4596871234"))
    )

    suspend fun seedDemoTournament(db: FirebaseFirestore, ownerUid: String): String {
        val tourneyId = "demo_${UUID.randomUUID().toString().take(8)}"
        val stageId = "stage_gf"
        val shareCode = "DEMO${tourneyId.takeLast(4).uppercase()}"

        val batch = db.batch()
        val tourneyRef = db.collection("tournaments").document(tourneyId)
        batch.set(
            tourneyRef,
            mapOf(
                "ownerId" to ownerUid,
                "memberUids" to listOf(ownerUid),
                "scorerUids" to emptyList<String>(),
                "roles" to mapOf(ownerUid to "OWNER"),
                "name" to "NOIR PREMIER CUP S1 (DEMO DATA)",
                "organizerName" to "Noir Esports Arena",
                "tournamentDate" to "Season 1 • Grand Final",
                "prizePool" to "50,000 BDT",
                "sponsorInfo" to "Noir Gear & Storm Fiber",
                "description" to "DEMO DATA — Preloaded 12-squad Free Fire tournament with live point table, kill leaders, and AI-ready scoring.",
                "logoColorHex" to "#8B5CF6",
                "status" to TournamentStatus.LIVE.name,
                "publicVisible" to true,
                "shareCode" to shareCode,
                "demo" to true,
                "activeStageId" to stageId,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        val stageRef = tourneyRef.collection("stages").document(stageId)
        batch.set(
            stageRef,
            mapOf(
                "ownerId" to ownerUid,
                "memberUids" to listOf(ownerUid),
                "scorerUids" to emptyList<String>(),
                "publicVisible" to true,
                "name" to "Grand Final",
                "stageType" to StageType.GRAND_FINAL.name,
                "orderIndex" to 0,
                "groups" to listOf("Group A"),
                "qualifyingCount" to 4,
                "carryForwardPoints" to false,
                "matchPointEnabled" to false,
                "matchPointThreshold" to 80,
                "placementPoints" to ScoringPreset.DEFAULT_PLACEMENT,
                "killPointValue" to 1,
                "tieBreakOrder" to TieBreakCriterion.DEFAULT_ORDER.map { it.name },
                "lobbySize" to 12,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        demoSquads.forEach { sq ->
            val teamRef = tourneyRef.collection("teams").document(sq.id)
            batch.set(
                teamRef,
                mapOf(
                    "ownerId" to ownerUid,
                    "memberUids" to listOf(ownerUid),
                    "scorerUids" to emptyList<String>(),
                    "publicVisible" to true,
                    "name" to sq.name,
                    "tag" to sq.tag,
                    "logoColorHex" to sq.colorHex,
                    "groupId" to "Group A",
                    "stageIds" to listOf(stageId),
                    "disqualified" to false,
                    "playerNames" to sq.players.map { it.first },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            sq.players.forEachIndexed { idx, (pName, pUid) ->
                val pRef = tourneyRef.collection("private_players").document("${sq.id}_p$idx")
                batch.set(
                    pRef,
                    mapOf(
                        "ownerId" to ownerUid,
                        "scorerUids" to emptyList<String>(),
                        "teamId" to sq.id,
                        "teamName" to sq.name,
                        "playerName" to pName,
                        "inGameId" to pUid,
                        "roleLabel" to when (idx) {
                            0 -> "IGL"
                            1 -> "Rusher"
                            2 -> "Sniper"
                            else -> "Support"
                        },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }

        // 3 completed realistic matches
        val matchConfigs = listOf(
            Triple(1, "Bermuda", listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11)),
            Triple(2, "Purgatory", listOf(2, 0, 3, 1, 5, 4, 7, 6, 9, 8, 11, 10)),
            Triple(3, "Kalahari", listOf(1, 2, 0, 5, 3, 6, 4, 8, 7, 10, 9, 11))
        )

        matchConfigs.forEach { (num, mapName, order) ->
            val results = order.mapIndexed { posIdx, sqIndex ->
                val sq = demoSquads[sqIndex]
                val placement = posIdx + 1
                val pKills = sq.players.mapIndexed { pIdx, (pName, _) ->
                    val k = when {
                        placement == 1 && pIdx == 0 -> 5
                        placement <= 3 && pIdx <= 1 -> 3
                        placement <= 6 && pIdx == 1 -> 2
                        pIdx == 0 -> 1
                        else -> 0
                    }
                    PlayerKillEntry(playerName = pName, kills = k, damage = k * 420 + 180)
                }
                val totalKills = pKills.sumOf { it.kills }
                ScoringEngine.scoreSquadResult(
                    SquadMatchResult(
                        teamId = sq.id,
                        teamName = sq.name,
                        teamTag = sq.tag,
                        placement = placement,
                        teamKills = totalKills,
                        playerKills = pKills
                    ),
                    ScoringPreset.DEFAULT_PLACEMENT,
                    1
                ).toMap()
            }

            val topSq = demoSquads[order.first()]
            val mvpName = topSq.players.first().first

            val matchRef = tourneyRef.collection("matches").document("demo_match_$num")
            batch.set(
                matchRef,
                mapOf(
                    "ownerId" to ownerUid,
                    "memberUids" to listOf(ownerUid),
                    "scorerUids" to emptyList<String>(),
                    "publicVisible" to true,
                    "stageId" to stageId,
                    "groupId" to "Group A",
                    "matchNumber" to num,
                    "name" to "Match $num",
                    "mapName" to mapName,
                    "scheduledTime" to "Day 1 • 20:${num}0",
                    "matchDay" to "Day 1",
                    "status" to MatchStatus.COMPLETED.name,
                    "mvpPlayerName" to mvpName,
                    "mvpTeamId" to topSq.id,
                    "mvpReason" to "Top Killer & Booyah",
                    "screenshotCount" to 0,
                    "results" to results,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        batch.commit().await()
        return tourneyId
    }
}
