package com.example.data

import android.content.Context
import com.example.R
import com.example.engine.ScoringEngine
import com.example.model.AppLanguage
import com.example.model.AuditLog
import com.example.model.Invite
import com.example.model.MatchRecord
import com.example.model.MatchStatus
import com.example.model.MemberRole
import com.example.model.PrivatePlayer
import com.example.model.PrivateScreenshot
import com.example.model.ScoringPreset
import com.example.model.SquadMatchResult
import com.example.model.Stage
import com.example.model.StageType
import com.example.model.Team
import com.example.model.ThemeMode
import com.example.model.TieBreakCriterion
import com.example.model.Tournament
import com.example.model.TournamentStatus
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class TournamentRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    private fun currentActorName(): String =
        auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: auth.currentUser?.email ?: "Host"

    private fun <T> Flow<T>.guardFirestore(op: OperationType, path: String, uid: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- USER PROFILE & SETTINGS ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(OperationType.GET, path, uid)
        )
    }

    suspend fun ensureUserProfile(lang: AppLanguage, theme: ThemeMode): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to (auth.currentUser?.displayName?.take(80)?.ifBlank { "Noir Host" } ?: "Noir Host"),
                    "email" to auth.currentUser?.email?.take(160),
                    "languageCode" to lang.code,
                    "themeMode" to theme.wireValue,
                    "learnedAliases" to emptyMap<String, String>(),
                    "scoringPresets" to listOf(ScoringPreset().toMap()),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferences(lang: AppLanguage, theme: ThemeMode): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "languageCode" to lang.code,
                    "themeMode" to theme.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveLearnedAlias(rawAlias: String, confirmedName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val current = docRef.get().await().toObject(UserProfile::class.java)?.learnedAliases ?: emptyMap()
            val updated = current.toMutableMap().apply {
                if (size < 195) put(rawAlias.trim().lowercase(), confirmedName.trim())
            }
            docRef.update(
                mapOf(
                    "learnedAliases" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveScoringPresets(presets: List<ScoringPreset>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "scoringPresets" to presets.take(20).map { it.toMap() },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- TOURNAMENTS ---

    fun observeMyTournaments(userId: String): Flow<List<Tournament>> = flow {
        val uid = requireUserId()
        val path = "tournaments"
        emitAll(
            db.collection("tournaments")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .guardFirestore(OperationType.LIST, path, uid)
        )
    }

    suspend fun ensureDemoTournamentIfEmpty(): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        return try {
            val existing = db.collection("tournaments")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            if (existing.isEmpty) {
                SampleTournamentSeeder.seedDemoTournament(db, uid)
                Result.success(true)
            } else {
                Result.success(false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "tournaments")
            Result.failure(e)
        }
    }

    suspend fun findPublicTournamentByCode(shareCode: String): Result<Tournament?> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val clean = shareCode.trim().uppercase()
        if (clean.length < 4) return Result.failure(IllegalArgumentException("Enter a valid share code."))
        return try {
            val snap = db.collection("tournaments")
                .whereEqualTo("publicVisible", true)
                .whereEqualTo("shareCode", clean)
                .get()
                .await()
            val found = snap.toObjects(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).firstOrNull()
            Result.success(found)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "tournaments")
            Result.failure(e)
        }
    }

    fun observeTournament(tournamentId: String): Flow<Tournament?> = flow {
        val uid = requireUserId()
        val path = "tournaments/$tournamentId"
        emitAll(
            db.collection("tournaments").document(tournamentId)
                .snapshots()
                .map { it.toObject(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(OperationType.GET, path, uid)
        )
    }

    fun observeStages(tournamentId: String, publicOnly: Boolean = false): Flow<List<Stage>> = flow {
        val uid = requireUserId()
        val path = "tournaments/$tournamentId/stages"
        val query = if (publicOnly) {
            db.collection("tournaments").document(tournamentId).collection("stages")
                .whereEqualTo("publicVisible", true)
        } else {
            db.collection("tournaments").document(tournamentId).collection("stages")
                .whereArrayContains("memberUids", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Stage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.orderIndex }
                }
                .guardFirestore(OperationType.LIST, path, uid)
        )
    }

    fun observeTeams(tournamentId: String, publicOnly: Boolean = false): Flow<List<Team>> = flow {
        val uid = requireUserId()
        val path = "tournaments/$tournamentId/teams"
        val query = if (publicOnly) {
            db.collection("tournaments").document(tournamentId).collection("teams")
                .whereEqualTo("publicVisible", true)
        } else {
            db.collection("tournaments").document(tournamentId).collection("teams")
                .whereArrayContains("memberUids", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Team::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .guardFirestore(OperationType.LIST, path, uid)
        )
    }

    fun observeMatches(tournamentId: String, publicOnly: Boolean = false): Flow<List<MatchRecord>> = flow {
        val uid = requireUserId()
        val path = "tournaments/$tournamentId/matches"
        val query = if (publicOnly) {
            db.collection("tournaments").document(tournamentId).collection("matches")
                .whereEqualTo("publicVisible", true)
        } else {
            db.collection("tournaments").document(tournamentId).collection("matches")
                .whereArrayContains("memberUids", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.matchNumber }
                }
                .guardFirestore(OperationType.LIST, path, uid)
        )
    }

    fun observePrivatePlayers(tournamentId: String, isOwner: Boolean): Flow<List<PrivatePlayer>> = flow {
        val uid = requireUserId()
        val path = "tournaments/$tournamentId/private_players"
        val col = db.collection("tournaments").document(tournamentId).collection("private_players")
        val query = if (isOwner) col.whereEqualTo("ownerId", uid) else col.whereArrayContains("scorerUids", uid)
        emitAll(
            query.snapshots()
                .map { it.toObjects(PrivatePlayer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(OperationType.LIST, path, uid)
        )
    }

    fun observeAuditLogs(tournamentId: String, isOwner: Boolean): Flow<List<AuditLog>> = flow {
        val uid = requireUserId()
        val path = "tournaments/$tournamentId/audit_logs"
        val col = db.collection("tournaments").document(tournamentId).collection("audit_logs")
        val query = if (isOwner) col.whereEqualTo("ownerId", uid) else col.whereArrayContains("scorerUids", uid)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .guardFirestore(OperationType.LIST, path, uid)
        )
    }

    fun observePrivateScreenshots(tournamentId: String, isOwner: Boolean): Flow<List<PrivateScreenshot>> = flow {
        val uid = requireUserId()
        val path = "tournaments/$tournamentId/private_screenshots"
        val col = db.collection("tournaments").document(tournamentId).collection("private_screenshots")
        val query = if (isOwner) col.whereEqualTo("ownerId", uid) else col.whereArrayContains("scorerUids", uid)
        emitAll(
            query.snapshots()
                .map { it.toObjects(PrivateScreenshot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(OperationType.LIST, path, uid)
        )
    }

    fun observeInvites(ownerId: String): Flow<List<Invite>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("invites")
                .whereEqualTo("ownerId", ownerId)
                .snapshots()
                .map { it.toObjects(Invite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(OperationType.LIST, "invites", uid)
        )
    }

    suspend fun createTournament(
        name: String,
        organizerName: String,
        dateStr: String,
        prizePool: String,
        sponsorInfo: String,
        description: String,
        accentHex: String,
        publicVisible: Boolean,
        initialStageType: StageType,
        lobbySize: Int
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val cleanName = name.trim().take(100)
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Tournament name is required"))
        val tourneyId = "tr_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val stageId = "st_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val shareCode = "NP${UUID.randomUUID().toString().take(6).uppercase()}"

        return try {
            val batch = db.batch()
            val tRef = db.collection("tournaments").document(tourneyId)
            val tPayload = mapOf(
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "scorerUids" to emptyList<String>(),
                "roles" to mapOf(uid to MemberRole.OWNER.name),
                "name" to cleanName,
                "organizerName" to organizerName.trim().take(80),
                "tournamentDate" to dateStr.trim().take(60).ifBlank { null },
                "prizePool" to prizePool.trim().take(60).ifBlank { null },
                "sponsorInfo" to sponsorInfo.trim().take(160).ifBlank { null },
                "description" to description.trim().take(500).ifBlank { null },
                "logoColorHex" to accentHex,
                "status" to TournamentStatus.LIVE.name,
                "publicVisible" to publicVisible,
                "shareCode" to shareCode,
                "demo" to false,
                "activeStageId" to stageId,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(tRef, tPayload)

            val sRef = tRef.collection("stages").document(stageId)
            val stageName = when (initialStageType) {
                StageType.QUALIFIER -> "Qualifiers"
                StageType.SEMI_FINAL -> "Semi Finals"
                StageType.GRAND_FINAL -> "Grand Final"
                StageType.CUSTOM -> "Stage 1"
            }
            batch.set(
                sRef,
                mapOf(
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "scorerUids" to emptyList<String>(),
                    "publicVisible" to publicVisible,
                    "name" to stageName,
                    "stageType" to initialStageType.name,
                    "orderIndex" to 0,
                    "groups" to listOf("Group A"),
                    "qualifyingCount" to 4,
                    "carryForwardPoints" to false,
                    "matchPointEnabled" to false,
                    "matchPointThreshold" to 80,
                    "placementPoints" to ScoringPreset.DEFAULT_PLACEMENT,
                    "killPointValue" to 1,
                    "tieBreakOrder" to TieBreakCriterion.DEFAULT_ORDER.map { it.name },
                    "lobbySize" to lobbySize.coerceIn(2, 24),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            logAudit(tourneyId, uid, emptyList(), "CREATE_TOURNAMENT", "TOURNAMENT", tourneyId, cleanName, "", cleanName)
            Result.success(tourneyId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "tournaments/$tourneyId")
            Result.failure(e)
        }
    }

    suspend fun updateTournamentDetails(
        tournament: Tournament,
        name: String,
        organizerName: String,
        dateStr: String?,
        prizePool: String?,
        sponsorInfo: String?,
        description: String?,
        status: TournamentStatus,
        publicVisible: Boolean,
        activeStageId: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "tournaments/${tournament.id}"
        return try {
            val cleanName = name.trim().take(100)
            require(cleanName.isNotBlank()) { "Tournament name required" }
            val batch = db.batch()
            val tRef = db.collection("tournaments").document(tournament.id)
            val updates = mapOf(
                "name" to cleanName,
                "organizerName" to organizerName.trim().take(80),
                "tournamentDate" to (dateStr?.trim()?.take(60) ?: ""),
                "prizePool" to (prizePool?.trim()?.take(60) ?: ""),
                "sponsorInfo" to (sponsorInfo?.trim()?.take(160) ?: ""),
                "description" to (description?.trim()?.take(500) ?: ""),
                "status" to status.name,
                "publicVisible" to publicVisible,
                "activeStageId" to (activeStageId ?: tournament.activeStageId ?: ""),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.update(tRef, updates)

            if (publicVisible != tournament.publicVisible) {
                propagateSubcollectionVisibility(tRef, publicVisible, tournament.memberUids, tournament.scorerUids, batch)
            }
            batch.commit().await()
            logAudit(tournament.id, tournament.ownerId, tournament.scorerUids, "UPDATE_TOURNAMENT", "TOURNAMENT", tournament.id, cleanName, tournament.name, cleanName)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun duplicateTournament(source: Tournament, stages: List<Stage>, teams: List<Team>): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val newId = "tr_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val newCode = "NP${UUID.randomUUID().toString().take(6).uppercase()}"
        return try {
            val batch = db.batch()
            val newRef = db.collection("tournaments").document(newId)
            val firstStageId = stages.firstOrNull()?.id ?: "stage_1"
            batch.set(
                newRef,
                mapOf(
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "scorerUids" to emptyList<String>(),
                    "roles" to mapOf(uid to MemberRole.OWNER.name),
                    "name" to "${source.name} (Copy)".take(100),
                    "organizerName" to source.organizerName,
                    "tournamentDate" to source.tournamentDate,
                    "prizePool" to source.prizePool,
                    "sponsorInfo" to source.sponsorInfo,
                    "description" to source.description,
                    "logoColorHex" to source.logoColorHex,
                    "status" to TournamentStatus.UPCOMING.name,
                    "publicVisible" to false,
                    "shareCode" to newCode,
                    "demo" to false,
                    "activeStageId" to firstStageId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
            )
            stages.forEach { st ->
                batch.set(
                    newRef.collection("stages").document(st.id),
                    mapOf(
                        "ownerId" to uid,
                        "memberUids" to listOf(uid),
                        "scorerUids" to emptyList<String>(),
                        "publicVisible" to false,
                        "name" to st.name,
                        "stageType" to st.stageType,
                        "orderIndex" to st.orderIndex,
                        "groups" to st.groups,
                        "qualifyingCount" to st.qualifyingCount,
                        "carryForwardPoints" to st.carryForwardPoints,
                        "matchPointEnabled" to st.matchPointEnabled,
                        "matchPointThreshold" to st.matchPointThreshold,
                        "placementPoints" to st.placementPoints,
                        "killPointValue" to st.killPointValue,
                        "tieBreakOrder" to st.tieBreakOrder,
                        "lobbySize" to st.lobbySize,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            teams.forEach { tm ->
                batch.set(
                    newRef.collection("teams").document(tm.id),
                    mapOf(
                        "ownerId" to uid,
                        "memberUids" to listOf(uid),
                        "scorerUids" to emptyList<String>(),
                        "publicVisible" to false,
                        "name" to tm.name,
                        "tag" to tm.tag,
                        "logoColorHex" to tm.logoColorHex,
                        "groupId" to tm.groupId,
                        "stageIds" to tm.stageIds,
                        "disqualified" to false,
                        "playerNames" to tm.playerNames,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(newId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "tournaments/$newId")
            Result.failure(e)
        }
    }

    suspend fun deleteTournament(tournamentId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val tRef = db.collection("tournaments").document(tournamentId)
        return try {
            // Delete subcollections cleanly first
            val subNames = listOf("stages", "teams", "private_players", "matches", "private_screenshots", "audit_logs")
            val batch = db.batch()
            for (sub in subNames) {
                val docs = tRef.collection(sub).get().await().documents
                docs.forEach { batch.delete(it.reference) }
            }
            batch.delete(tRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "tournaments/$tournamentId")
            Result.failure(e)
        }
    }

    // --- STAGES & SCORING ---

    suspend fun saveStage(tournament: Tournament, stage: Stage, isNew: Boolean): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val stageId = if (isNew || stage.id.isBlank()) "st_${UUID.randomUUID().toString().replace("-", "").take(10)}" else stage.id
        val ref = db.collection("tournaments").document(tournament.id).collection("stages").document(stageId)
        return try {
            if (isNew) {
                ref.set(
                    mapOf(
                        "ownerId" to tournament.ownerId,
                        "memberUids" to tournament.memberUids,
                        "scorerUids" to tournament.scorerUids,
                        "publicVisible" to tournament.publicVisible,
                        "name" to stage.name.trim().take(80),
                        "stageType" to stage.stageType,
                        "orderIndex" to stage.orderIndex,
                        "groups" to stage.groups.ifEmpty { listOf("Group A") },
                        "qualifyingCount" to stage.qualifyingCount,
                        "carryForwardPoints" to stage.carryForwardPoints,
                        "matchPointEnabled" to stage.matchPointEnabled,
                        "matchPointThreshold" to stage.matchPointThreshold,
                        "placementPoints" to stage.placementPoints,
                        "killPointValue" to stage.killPointValue,
                        "tieBreakOrder" to stage.tieBreakOrder,
                        "lobbySize" to stage.lobbySize.coerceIn(2, 24),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val updates = if (uid == tournament.ownerId) {
                    mapOf(
                        "name" to stage.name.trim().take(80),
                        "stageType" to stage.stageType,
                        "orderIndex" to stage.orderIndex,
                        "groups" to stage.groups.ifEmpty { listOf("Group A") },
                        "qualifyingCount" to stage.qualifyingCount,
                        "carryForwardPoints" to stage.carryForwardPoints,
                        "matchPointEnabled" to stage.matchPointEnabled,
                        "matchPointThreshold" to stage.matchPointThreshold,
                        "placementPoints" to stage.placementPoints,
                        "killPointValue" to stage.killPointValue,
                        "tieBreakOrder" to stage.tieBreakOrder,
                        "lobbySize" to stage.lobbySize.coerceIn(2, 24),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                } else {
                    mapOf(
                        "placementPoints" to stage.placementPoints,
                        "killPointValue" to stage.killPointValue,
                        "tieBreakOrder" to stage.tieBreakOrder,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                }
                ref.update(updates).await()
            }
            logAudit(tournament.id, tournament.ownerId, tournament.scorerUids, "UPDATE_STAGE_SCORING", "STAGE", stageId, stage.name, "", "Kill=${stage.killPointValue}, Q=${stage.qualifyingCount}")
            Result.success(stageId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun promoteQualifiedTeams(
        tournament: Tournament,
        targetStage: Stage,
        qualifiedTeamIds: List<String>
    ): Result<Unit> {
        val tRef = db.collection("tournaments").document(tournament.id)
        return try {
            val batch = db.batch()
            val teamDocs = tRef.collection("teams").get().await()
            teamDocs.documents.forEach { doc ->
                if (doc.id in qualifiedTeamIds) {
                    val currentStages = (doc.get("stageIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                    val nextStages = (currentStages + targetStage.id).distinct()
                    batch.update(doc.reference, mapOf("stageIds" to nextStages, "updatedAt" to FieldValue.serverTimestamp()))
                }
            }
            batch.update(tRef, mapOf("activeStageId" to targetStage.id, "updatedAt" to FieldValue.serverTimestamp()))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, tRef.path)
            Result.failure(e)
        }
    }

    // --- TEAMS & PRIVATE PLAYERS ---

    suspend fun saveTeam(tournament: Tournament, team: Team, isNew: Boolean): Result<String> {
        val teamId = if (isNew || team.id.isBlank()) "tm_${UUID.randomUUID().toString().replace("-", "").take(10)}" else team.id
        val ref = db.collection("tournaments").document(tournament.id).collection("teams").document(teamId)
        return try {
            val cleanName = team.name.trim().take(80)
            require(cleanName.isNotBlank()) { "Squad name required" }
            if (isNew) {
                ref.set(
                    mapOf(
                        "ownerId" to tournament.ownerId,
                        "memberUids" to tournament.memberUids,
                        "scorerUids" to tournament.scorerUids,
                        "publicVisible" to tournament.publicVisible,
                        "name" to cleanName,
                        "tag" to team.tag.trim().take(16),
                        "logoColorHex" to team.logoColorHex,
                        "logoUri" to team.logoUri?.take(500),
                        "groupId" to team.groupId.ifBlank { "Group A" },
                        "stageIds" to team.stageIds.ifEmpty { listOfNotNull(tournament.activeStageId) },
                        "disqualified" to team.disqualified,
                        "playerNames" to team.playerNames.take(10),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "name" to cleanName,
                        "tag" to team.tag.trim().take(16),
                        "logoColorHex" to team.logoColorHex,
                        "groupId" to team.groupId.ifBlank { "Group A" },
                        "stageIds" to team.stageIds,
                        "disqualified" to team.disqualified,
                        "playerNames" to team.playerNames.take(10),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            logAudit(tournament.id, tournament.ownerId, tournament.scorerUids, if (isNew) "ADD_TEAM" else "EDIT_TEAM", "TEAM", teamId, cleanName, "", "DQ=${team.disqualified}")
            Result.success(teamId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun bulkAddTeams(
        tournament: Tournament,
        entries: List<Pair<String, String>>, // name to tag
        groupId: String,
        stageId: String
    ): Result<Int> {
        val tRef = db.collection("tournaments").document(tournament.id)
        val colors = listOf("#8B5CF6", "#38BDF8", "#10B981", "#F59E0B", "#EF4444", "#EC4899", "#6366F1", "#14B8A6")
        return try {
            val batch = db.batch()
            var count = 0
            entries.forEachIndexed { idx, (rawName, rawTag) ->
                val clean = rawName.trim().take(80)
                if (clean.isNotBlank()) {
                    val id = "tm_${UUID.randomUUID().toString().replace("-", "").take(10)}"
                    val tag = rawTag.trim().ifBlank { clean.take(3).uppercase() }.take(16)
                    batch.set(
                        tRef.collection("teams").document(id),
                        mapOf(
                            "ownerId" to tournament.ownerId,
                            "memberUids" to tournament.memberUids,
                            "scorerUids" to tournament.scorerUids,
                            "publicVisible" to tournament.publicVisible,
                            "name" to clean,
                            "tag" to tag,
                            "logoColorHex" to colors[idx % colors.size],
                            "groupId" to groupId,
                            "stageIds" to listOf(stageId),
                            "disqualified" to false,
                            "playerNames" to emptyList<String>(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    count++
                }
            }
            if (count > 0) batch.commit().await()
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "${tRef.path}/teams")
            Result.failure(e)
        }
    }

    suspend fun deleteTeam(tournament: Tournament, teamId: String): Result<Unit> {
        val ref = db.collection("tournaments").document(tournament.id).collection("teams").document(teamId)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun savePrivatePlayer(
        tournament: Tournament,
        team: Team,
        playerName: String,
        inGameId: String,
        roleLabel: String,
        existingPlayerId: String? = null
    ): Result<Unit> {
        val pId = existingPlayerId?.takeIf { it.isNotBlank() } ?: "pl_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val tRef = db.collection("tournaments").document(tournament.id)
        val pRef = tRef.collection("private_players").document(pId)
        return try {
            val cleanName = playerName.trim().take(60)
            require(cleanName.isNotBlank()) { "Player name required" }
            val batch = db.batch()
            if (existingPlayerId == null) {
                batch.set(
                    pRef,
                    mapOf(
                        "ownerId" to tournament.ownerId,
                        "scorerUids" to tournament.scorerUids,
                        "teamId" to team.id,
                        "teamName" to team.name,
                        "playerName" to cleanName,
                        "inGameId" to inGameId.trim().take(40),
                        "roleLabel" to roleLabel.trim().take(40),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    pRef,
                    mapOf(
                        "playerName" to cleanName,
                        "inGameId" to inGameId.trim().take(40),
                        "roleLabel" to roleLabel.trim().take(40),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val updatedPublicNames = (team.playerNames + cleanName).distinct().take(10)
            batch.update(
                tRef.collection("teams").document(team.id),
                mapOf("playerNames" to updatedPublicNames, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, pRef.path)
            Result.failure(e)
        }
    }

    suspend fun deletePrivatePlayer(tournament: Tournament, player: PrivatePlayer, team: Team?): Result<Unit> {
        val tRef = db.collection("tournaments").document(tournament.id)
        return try {
            val batch = db.batch()
            batch.delete(tRef.collection("private_players").document(player.id))
            if (team != null) {
                batch.update(
                    tRef.collection("teams").document(team.id),
                    mapOf(
                        "playerNames" to team.playerNames.filterNot { it == player.playerName },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "${tRef.path}/private_players/${player.id}")
            Result.failure(e)
        }
    }

    // --- MATCHES & RESULTS ---

    suspend fun createOrUpdateMatchMeta(
        tournament: Tournament,
        stageId: String,
        groupId: String,
        matchNumber: Int,
        name: String,
        mapName: String,
        scheduledTime: String?,
        existingMatchId: String? = null
    ): Result<String> {
        val matchId = existingMatchId ?: "mt_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val ref = db.collection("tournaments").document(tournament.id).collection("matches").document(matchId)
        return try {
            if (existingMatchId == null) {
                ref.set(
                    mapOf(
                        "ownerId" to tournament.ownerId,
                        "memberUids" to tournament.memberUids,
                        "scorerUids" to tournament.scorerUids,
                        "publicVisible" to tournament.publicVisible,
                        "stageId" to stageId,
                        "groupId" to groupId,
                        "matchNumber" to matchNumber,
                        "name" to name.trim().take(100),
                        "mapName" to mapName.trim().take(60),
                        "scheduledTime" to scheduledTime?.trim()?.take(60),
                        "matchDay" to "Day 1",
                        "status" to MatchStatus.SCHEDULED.name,
                        "screenshotCount" to 0,
                        "results" to emptyList<Map<String, Any>>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "name" to name.trim().take(100),
                        "mapName" to mapName.trim().take(60),
                        "matchNumber" to matchNumber,
                        "scheduledTime" to (scheduledTime?.trim()?.take(60) ?: ""),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(matchId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun saveMatchResults(
        tournament: Tournament,
        match: MatchRecord,
        stage: Stage,
        squadResults: List<SquadMatchResult>,
        mvpPlayerName: String?,
        mvpTeamId: String?,
        mvpReason: String?,
        screenshotUris: List<String> = emptyList()
    ): Result<Unit> {
        val tRef = db.collection("tournaments").document(tournament.id)
        val mRef = tRef.collection("matches").document(match.id)
        return try {
            val scoredMaps = squadResults.map {
                ScoringEngine.scoreSquadResult(it, stage.placementPoints, stage.killPointValue).toMap()
            }
            val prevSnapshot = "Results=${match.results.size}, MVP=${match.mvpPlayerName.orEmpty()}"
            val batch = db.batch()
            batch.update(
                mRef,
                mapOf(
                    "status" to MatchStatus.COMPLETED.name,
                    "mvpPlayerName" to (mvpPlayerName?.trim()?.take(80) ?: ""),
                    "mvpTeamId" to (mvpTeamId ?: ""),
                    "mvpReason" to (mvpReason?.trim()?.take(120) ?: "Top Performer"),
                    "screenshotCount" to (match.screenshotCount + screenshotUris.size),
                    "results" to scoredMaps,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            screenshotUris.forEach { uri ->
                val ssRef = tRef.collection("private_screenshots").document("ss_${UUID.randomUUID().toString().replace("-", "").take(10)}")
                batch.set(
                    ssRef,
                    mapOf(
                        "ownerId" to tournament.ownerId,
                        "scorerUids" to tournament.scorerUids,
                        "matchId" to match.id,
                        "localUri" to uri.take(500),
                        "summary" to "${match.name} (${match.mapName}) confirmed upload",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            logAudit(
                tournament.id,
                tournament.ownerId,
                tournament.scorerUids,
                "SAVE_MATCH_RESULTS",
                "MATCH",
                match.id,
                match.name,
                prevSnapshot,
                "Squads=${scoredMaps.size}, MVP=${mvpPlayerName.orEmpty()}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, mRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteMatch(tournament: Tournament, matchId: String): Result<Unit> {
        val ref = db.collection("tournaments").document(tournament.id).collection("matches").document(matchId)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deleteScreenshot(tournament: Tournament, screenshotId: String): Result<Unit> {
        val ref = db.collection("tournaments").document(tournament.id).collection("private_screenshots").document(screenshotId)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    // --- CO-HOST INVITES ---

    suspend fun createInvite(tournament: Tournament, role: MemberRole): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        if (role == MemberRole.OWNER) return Result.failure(IllegalArgumentException("Cannot invite as OWNER"))
        val code = "NP${UUID.randomUUID().toString().replace("-", "").take(8).uppercase()}"
        return try {
            db.collection("invites").document(code).set(
                mapOf(
                    "tournamentId" to tournament.id,
                    "tournamentName" to tournament.name,
                    "ownerId" to uid,
                    "role" to role.name,
                    "code" to code,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "invites/$code")
            Result.failure(e)
        }
    }

    suspend fun redeemInvite(inviteCode: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val clean = inviteCode.trim().uppercase()
        if (clean.length < 6) return Result.failure(IllegalArgumentException("Invalid invite code."))
        return try {
            val invSnap = db.collection("invites").document(clean).get().await()
            val invite = invSnap.toObject(Invite::class.java) ?: return Result.failure(IllegalArgumentException("Invite not found."))
            if (!invite.active) return Result.failure(IllegalStateException("Invite has been revoked."))

            val tRef = db.collection("tournaments").document(invite.tournamentId)
            val tourney = tRef.get().await().toObject(Tournament::class.java)
                ?: return Result.failure(IllegalStateException("Tournament not found."))

            val nextMembers = (tourney.memberUids + uid).distinct()
            val nextScorers = if (invite.role == MemberRole.SCORER.name) (tourney.scorerUids + uid).distinct() else tourney.scorerUids
            val nextRoles = tourney.roles.toMutableMap().apply { put(uid, invite.role) }

            tRef.update(
                mapOf(
                    "memberUids" to nextMembers,
                    "scorerUids" to nextScorers,
                    "roles" to nextRoles,
                    "lastInviteCode" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(invite.tournamentId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "invites/$clean")
            Result.failure(e)
        }
    }

    suspend fun revokeInvite(code: String): Result<Unit> {
        return try {
            db.collection("invites").document(code).update("active", false).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "invites/$code")
            Result.failure(e)
        }
    }

    // --- BACKUP & RESTORE ---

    fun exportTournamentBackupJson(
        tournament: Tournament,
        stages: List<Stage>,
        teams: List<Team>,
        matches: List<MatchRecord>
    ): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("name", tournament.name)
        root.put("organizerName", tournament.organizerName)
        root.put("tournamentDate", tournament.tournamentDate ?: "")
        root.put("prizePool", tournament.prizePool ?: "")
        root.put("sponsorInfo", tournament.sponsorInfo ?: "")
        root.put("description", tournament.description ?: "")
        root.put("logoColorHex", tournament.logoColorHex)

        val stagesJson = JSONArray()
        stages.forEach { st ->
            stagesJson.put(JSONObject().apply {
                put("id", st.id)
                put("name", st.name)
                put("stageType", st.stageType)
                put("orderIndex", st.orderIndex)
                put("groups", JSONArray(st.groups))
                put("qualifyingCount", st.qualifyingCount)
                put("carryForwardPoints", st.carryForwardPoints)
                put("matchPointEnabled", st.matchPointEnabled)
                put("matchPointThreshold", st.matchPointThreshold)
                put("placementPoints", JSONArray(st.placementPoints))
                put("killPointValue", st.killPointValue)
                put("lobbySize", st.lobbySize)
            })
        }
        root.put("stages", stagesJson)

        val teamsJson = JSONArray()
        teams.forEach { tm ->
            teamsJson.put(JSONObject().apply {
                put("id", tm.id)
                put("name", tm.name)
                put("tag", tm.tag)
                put("logoColorHex", tm.logoColorHex)
                put("groupId", tm.groupId)
                put("stageIds", JSONArray(tm.stageIds))
                put("disqualified", tm.disqualified)
                put("playerNames", JSONArray(tm.playerNames))
            })
        }
        root.put("teams", teamsJson)

        val matchesJson = JSONArray()
        matches.forEach { mt ->
            matchesJson.put(JSONObject().apply {
                put("id", mt.id)
                put("stageId", mt.stageId)
                put("groupId", mt.groupId)
                put("matchNumber", mt.matchNumber)
                put("name", mt.name)
                put("mapName", mt.mapName)
                put("status", mt.status)
                put("mvpPlayerName", mt.mvpPlayerName ?: "")
                put("mvpTeamId", mt.mvpTeamId ?: "")
                val resArr = JSONArray()
                mt.parsedResults().forEach { r ->
                    resArr.put(JSONObject(r.toMap()))
                }
                put("results", resArr)
            })
        }
        root.put("matches", matchesJson)
        return root.toString(2)
    }

    suspend fun restoreTournamentFromJson(jsonText: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        return try {
            val root = JSONObject(jsonText)
            val newId = "tr_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val shareCode = "NP${UUID.randomUUID().toString().take(6).uppercase()}"
            val tRef = db.collection("tournaments").document(newId)
            val batch = db.batch()

            val stagesArr = root.optJSONArray("stages") ?: JSONArray()
            val firstStageId = if (stagesArr.length() > 0) stagesArr.getJSONObject(0).optString("id", "stage_1") else "stage_1"

            batch.set(
                tRef,
                mapOf(
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "scorerUids" to emptyList<String>(),
                    "roles" to mapOf(uid to MemberRole.OWNER.name),
                    "name" to "${root.optString("name", "Restored Tournament")} (Restored)".take(100),
                    "organizerName" to root.optString("organizerName", "Noir Host").take(80),
                    "tournamentDate" to root.optString("tournamentDate").ifBlank { null },
                    "prizePool" to root.optString("prizePool").ifBlank { null },
                    "sponsorInfo" to root.optString("sponsorInfo").ifBlank { null },
                    "description" to root.optString("description").ifBlank { null },
                    "logoColorHex" to root.optString("logoColorHex", "#8B5CF6"),
                    "status" to TournamentStatus.LIVE.name,
                    "publicVisible" to false,
                    "shareCode" to shareCode,
                    "demo" to false,
                    "activeStageId" to firstStageId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
            )

            for (i in 0 until stagesArr.length()) {
                val st = stagesArr.getJSONObject(i)
                val stId = st.optString("id", "stage_$i")
                val groups = st.optJSONArray("groups")?.let { arr -> (0 until arr.length()).map { arr.getString(it) } } ?: listOf("Group A")
                val pts = st.optJSONArray("placementPoints")?.let { arr -> (0 until arr.length()).map { arr.getInt(it) } } ?: ScoringPreset.DEFAULT_PLACEMENT
                batch.set(
                    tRef.collection("stages").document(stId),
                    mapOf(
                        "ownerId" to uid,
                        "memberUids" to listOf(uid),
                        "scorerUids" to emptyList<String>(),
                        "publicVisible" to false,
                        "name" to st.optString("name", "Stage ${i + 1}"),
                        "stageType" to st.optString("stageType", StageType.QUALIFIER.name),
                        "orderIndex" to st.optInt("orderIndex", i),
                        "groups" to groups,
                        "qualifyingCount" to st.optInt("qualifyingCount", 4),
                        "carryForwardPoints" to st.optBoolean("carryForwardPoints", false),
                        "matchPointEnabled" to st.optBoolean("matchPointEnabled", false),
                        "matchPointThreshold" to st.optInt("matchPointThreshold", 80),
                        "placementPoints" to pts,
                        "killPointValue" to st.optInt("killPointValue", 1),
                        "tieBreakOrder" to TieBreakCriterion.DEFAULT_ORDER.map { it.name },
                        "lobbySize" to st.optInt("lobbySize", 12),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val teamsArr = root.optJSONArray("teams") ?: JSONArray()
            for (i in 0 until teamsArr.length()) {
                val tm = teamsArr.getJSONObject(i)
                val tmId = tm.optString("id", "team_$i")
                val stageIds = tm.optJSONArray("stageIds")?.let { arr -> (0 until arr.length()).map { arr.getString(it) } } ?: listOf(firstStageId)
                val pNames = tm.optJSONArray("playerNames")?.let { arr -> (0 until arr.length()).map { arr.getString(it) } } ?: emptyList()
                batch.set(
                    tRef.collection("teams").document(tmId),
                    mapOf(
                        "ownerId" to uid,
                        "memberUids" to listOf(uid),
                        "scorerUids" to emptyList<String>(),
                        "publicVisible" to false,
                        "name" to tm.optString("name", "Squad $i"),
                        "tag" to tm.optString("tag", "SQ"),
                        "logoColorHex" to tm.optString("logoColorHex", "#8B5CF6"),
                        "groupId" to tm.optString("groupId", "Group A"),
                        "stageIds" to stageIds,
                        "disqualified" to tm.optBoolean("disqualified", false),
                        "playerNames" to pNames,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val matchesArr = root.optJSONArray("matches") ?: JSONArray()
            for (i in 0 until matchesArr.length()) {
                val mt = matchesArr.getJSONObject(i)
                val mtId = mt.optString("id", "match_$i")
                val resArr = mt.optJSONArray("results") ?: JSONArray()
                val resultsList = (0 until resArr.length()).map { rIdx ->
                    jsonToMap(resArr.getJSONObject(rIdx))
                }
                batch.set(
                    tRef.collection("matches").document(mtId),
                    mapOf(
                        "ownerId" to uid,
                        "memberUids" to listOf(uid),
                        "scorerUids" to emptyList<String>(),
                        "publicVisible" to false,
                        "stageId" to mt.optString("stageId", firstStageId),
                        "groupId" to mt.optString("groupId", "Group A"),
                        "matchNumber" to mt.optInt("matchNumber", i + 1),
                        "name" to mt.optString("name", "Match ${i + 1}"),
                        "mapName" to mt.optString("mapName", "Bermuda"),
                        "status" to mt.optString("status", MatchStatus.COMPLETED.name),
                        "mvpPlayerName" to mt.optString("mvpPlayerName").ifBlank { null },
                        "mvpTeamId" to mt.optString("mvpTeamId").ifBlank { null },
                        "screenshotCount" to 0,
                        "results" to resultsList,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                )
            }

            batch.commit().await()
            Result.success(newId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "tournaments")
            Result.failure(e)
        }
    }

    private fun jsonToMap(obj: JSONObject): Map<String, Any> {
        val map = mutableMapOf<String, Any>()
        obj.keys().forEach { key ->
            when (val v = obj.get(key)) {
                is JSONObject -> map[key] = jsonToMap(v)
                is JSONArray -> map[key] = (0 until v.length()).map { idx ->
                    val item = v.get(idx)
                    if (item is JSONObject) jsonToMap(item) else item
                }
                else -> if (v != JSONObject.NULL) map[key] = v
            }
        }
        return map
    }

    private suspend fun propagateSubcollectionVisibility(
        tRef: com.google.firebase.firestore.DocumentReference,
        publicVisible: Boolean,
        memberUids: List<String>,
        scorerUids: List<String>,
        batch: com.google.firebase.firestore.WriteBatch
    ) {
        val subs = listOf("stages", "teams", "matches")
        for (sub in subs) {
            val docs = tRef.collection(sub).get().await().documents
            docs.forEach { doc ->
                batch.update(
                    doc.reference,
                    mapOf(
                        "publicVisible" to publicVisible,
                        "memberUids" to memberUids,
                        "scorerUids" to scorerUids,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }
    }

    private suspend fun logAudit(
        tournamentId: String,
        ownerId: String,
        scorerUids: List<String>,
        action: String,
        targetType: String,
        targetId: String,
        targetName: String,
        previousValue: String,
        newValue: String
    ) {
        val uid = auth.currentUser?.uid ?: return
        try {
            val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(10)}"
            db.collection("tournaments").document(tournamentId)
                .collection("audit_logs").document(logId)
                .set(
                    mapOf(
                        "ownerId" to ownerId,
                        "scorerUids" to scorerUids,
                        "actorUid" to uid,
                        "actorName" to currentActorName().take(80),
                        "action" to action.take(60),
                        "targetType" to targetType.take(40),
                        "targetId" to targetId.take(128),
                        "targetName" to targetName.take(100),
                        "previousValue" to previousValue.take(1000),
                        "newValue" to newValue.take(1000),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (_: Exception) {
            // Audit log failures should not crash primary actions
        }
    }
}
