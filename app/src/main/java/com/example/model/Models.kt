package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class ThemeMode(val wireValue: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromWire(value: String?): ThemeMode =
            entries.firstOrNull { it.wireValue == value } ?: DARK
    }
}

enum class AppLanguage(val code: String, val labelEn: String, val labelBn: String) {
    EN("en", "English", "ইংরেজি"),
    BN("bn", "Bangla (বাংলা)", "বাংলা");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: EN
    }
}

enum class TournamentStatus {
    UPCOMING, LIVE, COMPLETED, ARCHIVED;

    companion object {
        fun safeValueOf(raw: String?): TournamentStatus =
            entries.firstOrNull { it.name == raw } ?: LIVE
    }
}

enum class StageType {
    QUALIFIER, SEMI_FINAL, GRAND_FINAL, CUSTOM;

    companion object {
        fun safeValueOf(raw: String?): StageType =
            entries.firstOrNull { it.name == raw } ?: QUALIFIER
    }
}

enum class MemberRole {
    OWNER, SCORER, VIEWER;

    companion object {
        fun safeValueOf(raw: String?): MemberRole =
            entries.firstOrNull { it.name == raw } ?: VIEWER
    }
}

enum class MatchStatus {
    SCHEDULED, COMPLETED;

    companion object {
        fun safeValueOf(raw: String?): MatchStatus =
            entries.firstOrNull { it.name == raw } ?: COMPLETED
    }
}

enum class TieBreakCriterion {
    TOTAL_POINTS, BOOYAH, KILLS, PLACEMENT;

    companion object {
        val DEFAULT_ORDER = listOf(TOTAL_POINTS, BOOYAH, KILLS, PLACEMENT)
        fun safeValueOf(raw: String?): TieBreakCriterion =
            entries.firstOrNull { it.name == raw } ?: TOTAL_POINTS
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class ScoringPreset(
    val id: String = "",
    val name: String = "FF Official (12-1)",
    val placementPoints: List<Int> = listOf(12, 9, 8, 7, 6, 5, 4, 3, 2, 1, 0, 0),
    val killPointValue: Int = 1,
    val lobbySize: Int = 12
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "name" to name,
        "placementPoints" to placementPoints,
        "killPointValue" to killPointValue,
        "lobbySize" to lobbySize
    )

    companion object {
        val DEFAULT_PLACEMENT = listOf(12, 9, 8, 7, 6, 5, 4, 3, 2, 1, 0, 0)

        fun fromMap(map: Map<String, Any?>): ScoringPreset {
            val rawPoints = (map["placementPoints"] as? List<*>)
                ?.mapNotNull { (it as? Number)?.toInt() }
                ?.takeIf { it.isNotEmpty() }
                ?: DEFAULT_PLACEMENT
            return ScoringPreset(
                id = map["id"] as? String ?: "",
                name = map["name"] as? String ?: "Custom Preset",
                placementPoints = rawPoints,
                killPointValue = (map["killPointValue"] as? Number)?.toInt() ?: 1,
                lobbySize = (map["lobbySize"] as? Number)?.toInt() ?: 12
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val languageCode: String = "en",
    val themeMode: String = "dark",
    val learnedAliases: Map<String, String> = emptyMap(),
    val scoringPresets: List<Map<String, Any>> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Tournament(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val scorerUids: List<String> = emptyList(),
    val roles: Map<String, String> = emptyMap(),
    val name: String = "",
    val organizerName: String = "",
    val tournamentDate: String? = null,
    val prizePool: String? = null,
    val sponsorInfo: String? = null,
    val description: String? = null,
    val logoColorHex: String = "#8B5CF6",
    val logoUri: String? = null,
    val bannerUri: String? = null,
    val status: String = TournamentStatus.LIVE.name,
    val publicVisible: Boolean = true,
    val shareCode: String = "",
    val demo: Boolean = false,
    val activeStageId: String? = null,
    val lastInviteCode: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun roleFor(uid: String): MemberRole {
        if (uid == ownerId) return MemberRole.OWNER
        val raw = roles[uid]
        if (raw != null) return MemberRole.safeValueOf(raw)
        return if (uid in scorerUids) MemberRole.SCORER else MemberRole.VIEWER
    }

    fun canEditMatches(uid: String): Boolean {
        val r = roleFor(uid)
        return r == MemberRole.OWNER || r == MemberRole.SCORER
    }

    fun isOwner(uid: String): Boolean = uid == ownerId
}

@Keep
@IgnoreExtraProperties
data class Stage(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val scorerUids: List<String> = emptyList(),
    val publicVisible: Boolean = true,
    val name: String = "Stage 1",
    val stageType: String = StageType.QUALIFIER.name,
    val orderIndex: Int = 0,
    val groups: List<String> = listOf("Group A"),
    val qualifyingCount: Int = 4,
    val carryForwardPoints: Boolean = false,
    val matchPointEnabled: Boolean = false,
    val matchPointThreshold: Int = 80,
    val placementPoints: List<Int> = ScoringPreset.DEFAULT_PLACEMENT,
    val killPointValue: Int = 1,
    val tieBreakOrder: List<String> = TieBreakCriterion.DEFAULT_ORDER.map { it.name },
    val lobbySize: Int = 12,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Team(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val scorerUids: List<String> = emptyList(),
    val publicVisible: Boolean = true,
    val name: String = "",
    val tag: String = "",
    val logoColorHex: String = "#8B5CF6",
    val logoUri: String? = null,
    val groupId: String = "Group A",
    val stageIds: List<String> = emptyList(),
    val disqualified: Boolean = false,
    val playerNames: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PrivatePlayer(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val scorerUids: List<String> = emptyList(),
    val teamId: String = "",
    val teamName: String = "",
    val playerName: String = "",
    val inGameId: String = "",
    val roleLabel: String = "Rusher",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class PlayerKillEntry(
    val playerName: String = "",
    val kills: Int = 0,
    val damage: Int = 0,
    val confidence: ConfidenceLevel = ConfidenceLevel.HIGH
) {
    fun toMap(): Map<String, Any> = mapOf(
        "playerName" to playerName,
        "kills" to kills,
        "damage" to damage
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): PlayerKillEntry = PlayerKillEntry(
            playerName = map["playerName"] as? String ?: "",
            kills = (map["kills"] as? Number)?.toInt() ?: 0,
            damage = (map["damage"] as? Number)?.toInt() ?: 0
        )
    }
}

enum class ConfidenceLevel {
    HIGH, MEDIUM, LOW, UNREADABLE
}

data class SquadMatchResult(
    val teamId: String = "",
    val teamName: String = "",
    val teamTag: String = "",
    val placement: Int = 1,
    val teamKills: Int = 0,
    val placementPoints: Int = 0,
    val killPoints: Int = 0,
    val bonusPoints: Int = 0,
    val penaltyPoints: Int = 0,
    val totalPoints: Int = 0,
    val playerKills: List<PlayerKillEntry> = emptyList()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "teamId" to teamId,
        "teamName" to teamName,
        "teamTag" to teamTag,
        "placement" to placement,
        "teamKills" to teamKills,
        "placementPoints" to placementPoints,
        "killPoints" to killPoints,
        "bonusPoints" to bonusPoints,
        "penaltyPoints" to penaltyPoints,
        "totalPoints" to totalPoints,
        "playerKills" to playerKills.map { it.toMap() }
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): SquadMatchResult {
            val rawPlayers = (map["playerKills"] as? List<*>)
                ?.mapNotNull { it as? Map<*, *> }
                ?.map { raw ->
                    @Suppress("UNCHECKED_CAST")
                    PlayerKillEntry.fromMap(raw as Map<String, Any?>)
                }
                ?: emptyList()
            return SquadMatchResult(
                teamId = map["teamId"] as? String ?: "",
                teamName = map["teamName"] as? String ?: "",
                teamTag = map["teamTag"] as? String ?: "",
                placement = (map["placement"] as? Number)?.toInt() ?: 0,
                teamKills = (map["teamKills"] as? Number)?.toInt() ?: 0,
                placementPoints = (map["placementPoints"] as? Number)?.toInt() ?: 0,
                killPoints = (map["killPoints"] as? Number)?.toInt() ?: 0,
                bonusPoints = (map["bonusPoints"] as? Number)?.toInt() ?: 0,
                penaltyPoints = (map["penaltyPoints"] as? Number)?.toInt() ?: 0,
                totalPoints = (map["totalPoints"] as? Number)?.toInt() ?: 0,
                playerKills = rawPlayers
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class MatchRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val scorerUids: List<String> = emptyList(),
    val publicVisible: Boolean = true,
    val stageId: String = "",
    val groupId: String = "Group A",
    val matchNumber: Int = 1,
    val name: String = "Match 1",
    val mapName: String = "Bermuda",
    val scheduledTime: String? = null,
    val matchDay: String? = "Day 1",
    val status: String = MatchStatus.COMPLETED.name,
    val mvpPlayerName: String? = null,
    val mvpTeamId: String? = null,
    val mvpReason: String? = null,
    val screenshotCount: Int = 0,
    val results: List<Map<String, Any>> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun parsedResults(): List<SquadMatchResult> =
        results.map { SquadMatchResult.fromMap(it) }
}

@Keep
@IgnoreExtraProperties
data class PrivateScreenshot(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val scorerUids: List<String> = emptyList(),
    val matchId: String = "",
    val localUri: String = "",
    val summary: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val scorerUids: List<String> = emptyList(),
    val actorUid: String = "",
    val actorName: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val targetName: String = "",
    val previousValue: String = "",
    val newValue: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Invite(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val tournamentName: String = "",
    val ownerId: String = "",
    val role: String = MemberRole.SCORER.name,
    val code: String = "",
    val active: Boolean = true,
    val createdAt: Timestamp? = null
)

data class LeaderboardRow(
    val rank: Int,
    val team: Team,
    val matchesPlayed: Int,
    val booyahCount: Int,
    val placementPoints: Int,
    val totalKills: Int,
    val killPoints: Int,
    val bonusPoints: Int,
    val penaltyPoints: Int,
    val carryForwardPoints: Int,
    val totalPoints: Int,
    val qualified: Boolean,
    val matchPointEligible: Boolean,
    val matchPointChampion: Boolean,
    val tied: Boolean,
    val rankDelta: Int = 0
)

data class PlayerStatRow(
    val rank: Int,
    val playerName: String,
    val teamId: String,
    val teamName: String,
    val teamTag: String,
    val totalKills: Int,
    val potmCount: Int,
    val matchesPlayed: Int,
    val tied: Boolean
)

data class SquadKillRow(
    val rank: Int,
    val team: Team,
    val totalKills: Int,
    val avgKillsPerMatch: Double,
    val tied: Boolean
)

data class ValidationWarning(
    val code: String,
    val messageEn: String,
    val messageBn: String,
    val blocking: Boolean = false
)

data class ExtractedPlayerDraft(
    val rawName: String,
    val resolvedName: String,
    val kills: Int,
    val damage: Int = 0,
    val confidence: ConfidenceLevel = ConfidenceLevel.HIGH
)

data class ExtractedSquadDraft(
    val tempId: String,
    val rawSquadName: String,
    val matchedTeamId: String?,
    val resolvedSquadName: String,
    val placement: Int?,
    val squadKills: Int?,
    val bonusPoints: Int = 0,
    val penaltyPoints: Int = 0,
    val players: List<ExtractedPlayerDraft> = emptyList(),
    val confidence: ConfidenceLevel = ConfidenceLevel.HIGH,
    val matchSuggestionNote: String = "",
    val isAmbiguous: Boolean = false
)

data class ExtractedMatchReport(
    val screenshotType: String = "Match Result",
    val mapName: String? = null,
    val extractedMvpName: String? = null,
    val extractedMvpSquad: String? = null,
    val squads: List<ExtractedSquadDraft> = emptyList(),
    val unreadableNotes: List<String> = emptyList()
)

data class PendingSyncAction(
    val id: String,
    val tournamentId: String,
    val matchId: String,
    val payloadJson: String,
    val summary: String,
    val timestampMillis: Long
)
