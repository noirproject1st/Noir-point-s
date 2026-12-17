package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.engine.MatchConfidence
import com.example.engine.NameMatcher
import com.example.model.ConfidenceLevel
import com.example.model.ExtractedMatchReport
import com.example.model.ExtractedPlayerDraft
import com.example.model.ExtractedSquadDraft
import com.example.model.Team
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID
import kotlin.math.max

class AiScreenshotExtractor {

    private companion object {
        const val TAG = "AiScreenshotExtractor"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand",
            "resource exhausted", "resource_exhausted",
            "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }

    private val extractionSchema = Schema.obj(
        properties = mapOf(
            "screenshotType" to Schema.string(description = "Detected screenshot type e.g. Squad Ranking, Match Result, Player Kill List, MVP"),
            "mapName" to Schema.string(description = "Map name if visible e.g. Bermuda, Purgatory, Kalahari, Alpine, Nexterra", nullable = true),
            "extractedMvpName" to Schema.string(description = "MVP / Player of the Match name if explicitly shown", nullable = true),
            "extractedMvpSquad" to Schema.string(description = "MVP squad name if shown", nullable = true),
            "unreadableNotes" to Schema.array(
                items = Schema.string(),
                description = "Any fields or rows that could not be read reliably"
            ),
            "squads" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "squadName" to Schema.string(description = "Exact squad/team name visible on screenshot"),
                        "placement" to Schema.integer(description = "Final rank/position (1-24). Null if not visible", nullable = true),
                        "squadKills" to Schema.integer(description = "Total squad kills. Null if not visible", nullable = true),
                        "confidence" to Schema.enumeration(
                            values = listOf("HIGH", "MEDIUM", "LOW", "UNREADABLE"),
                            description = "Extraction confidence for this squad row"
                        ),
                        "players" to Schema.array(
                            items = Schema.obj(
                                properties = mapOf(
                                    "playerName" to Schema.string(description = "In-game player name"),
                                    "kills" to Schema.integer(description = "Player kill count", nullable = true),
                                    "damage" to Schema.integer(description = "Player damage if visible", nullable = true),
                                    "confidence" to Schema.enumeration(
                                        values = listOf("HIGH", "MEDIUM", "LOW", "UNREADABLE"),
                                        description = "Extraction confidence for this player"
                                    )
                                ),
                                optionalProperties = listOf("kills", "damage")
                            ),
                            description = "Individual players detected for this squad"
                        )
                    ),
                    optionalProperties = listOf("placement", "squadKills", "players")
                ),
                description = "List of squads extracted from the screenshots"
            )
        ),
        optionalProperties = listOf("mapName", "extractedMvpName", "extractedMvpSquad", "unreadableNotes")
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = extractionSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun extractFromUris(
        context: Context,
        uris: List<Uri>,
        existingTeams: List<Team>,
        learnedAliases: Map<String, String>,
        lobbySize: Int
    ): Result<ExtractedMatchReport> = withContext(Dispatchers.IO) {
        try {
            val bitmaps = uris.mapNotNull { uri -> loadScaledBitmap(context, uri) }
            if (bitmaps.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Unable to decode selected screenshot image(s)."))
            }

            val knownTeamsHint = existingTeams.joinToString(", ") {
                if (it.tag.isNotBlank()) "${it.name} [${it.tag}]" else it.name
            }

            val promptText = buildString {
                appendLine("You are an expert Free Fire Esports custom-room result parser.")
                appendLine("Analyze the uploaded Free Fire match screenshot(s). Multiple screenshots may show squad rankings, player kill lists, or MVP screens from the SAME match—combine them carefully without inventing missing numbers.")
                appendLine("Rules:")
                appendLine("1. NEVER invent or guess values that are cropped, blurred, or not visible. Mark unclear fields as null and set confidence to LOW or UNREADABLE, explaining in unreadableNotes.")
                appendLine("2. Extract squad name, final position/rank (1..$lobbySize), squad total kills, individual player names, player kills, damage (if shown), map name, and MVP / Player of the Match if explicitly shown.")
                if (knownTeamsHint.isNotBlank()) {
                    appendLine("3. Known registered squads in this lobby (for spelling reference only, keep extracted text faithful): $knownTeamsHint")
                }
            }

            val inputContent = content {
                text(promptText)
                bitmaps.forEach { bmp -> image(bmp) }
            }

            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(inputContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) buffer.append(delta)
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Gemini returned an empty extraction response."))
            }

            val report = parseAndReconcile(jsonString, existingTeams, learnedAliases)
            Result.success(report)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI screenshot analysis timed out", e)
            Result.failure(Exception("Screenshot analysis timed out. Please try fewer images or use Manual Entry.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI screenshot analysis failed", e)
            Result.failure(e)
        }
    }

    private fun parseAndReconcile(
        jsonString: String,
        existingTeams: List<Team>,
        learnedAliases: Map<String, String>
    ): ExtractedMatchReport {
        val root = JSONObject(jsonString)
        val screenshotType = root.optString("screenshotType", "Match Result")
        val mapName = root.optString("mapName").takeIf { it.isNotBlank() && it != "null" }
        val mvpName = root.optString("extractedMvpName").takeIf { it.isNotBlank() && it != "null" }
        val mvpSquad = root.optString("extractedMvpSquad").takeIf { it.isNotBlank() && it != "null" }

        val notesArr = root.optJSONArray("unreadableNotes")
        val notes = mutableListOf<String>()
        if (notesArr != null) {
            for (i in 0 until notesArr.length()) {
                notesArr.optString(i).takeIf { it.isNotBlank() }?.let { notes.add(it) }
            }
        }

        val squadsArr = root.optJSONArray("squads")
        val drafts = mutableListOf<ExtractedSquadDraft>()
        if (squadsArr != null) {
            for (i in 0 until squadsArr.length()) {
                val sqObj = squadsArr.optJSONObject(i) ?: continue
                val rawName = sqObj.optString("squadName", "").trim()
                val placement = if (sqObj.has("placement") && !sqObj.isNull("placement")) sqObj.optInt("placement") else null
                val rawKills = if (sqObj.has("squadKills") && !sqObj.isNull("squadKills")) sqObj.optInt("squadKills") else null
                val rawConf = parseConfidence(sqObj.optString("confidence", "MEDIUM"))

                val matchRes = NameMatcher.matchTeam(rawName, existingTeams, learnedAliases)
                val matchedTeam = matchRes.matchedTeam
                val resolvedName = matchedTeam?.name ?: rawName
                val teamPlayerCandidates = matchedTeam?.playerNames ?: emptyList()

                val playersArr = sqObj.optJSONArray("players")
                val playerDrafts = mutableListOf<ExtractedPlayerDraft>()
                if (playersArr != null) {
                    for (j in 0 until playersArr.length()) {
                        val pObj = playersArr.optJSONObject(j) ?: continue
                        val pRawName = pObj.optString("playerName", "").trim()
                        val pKills = if (pObj.has("kills") && !pObj.isNull("kills")) pObj.optInt("kills") else 0
                        val pDamage = if (pObj.has("damage") && !pObj.isNull("damage")) pObj.optInt("damage") else 0
                        val pConf = parseConfidence(pObj.optString("confidence", "MEDIUM"))
                        val (resolvedPlayer, _) = NameMatcher.matchPlayerName(pRawName, teamPlayerCandidates, learnedAliases)
                        if (pRawName.isNotBlank()) {
                            playerDrafts.add(
                                ExtractedPlayerDraft(
                                    rawName = pRawName,
                                    resolvedName = resolvedPlayer,
                                    kills = pKills,
                                    damage = pDamage,
                                    confidence = pConf
                                )
                            )
                        }
                    }
                }

                val computedConfidence = when {
                    placement == null || rawKills == null -> ConfidenceLevel.UNREADABLE
                    matchRes.confidence == MatchConfidence.UNMATCHED || matchRes.confidence == MatchConfidence.AMBIGUOUS ->
                        if (rawConf == ConfidenceLevel.HIGH) ConfidenceLevel.MEDIUM else rawConf
                    else -> rawConf
                }

                drafts.add(
                    ExtractedSquadDraft(
                        tempId = UUID.randomUUID().toString(),
                        rawSquadName = rawName,
                        matchedTeamId = if (matchRes.confidence != MatchConfidence.AMBIGUOUS) matchedTeam?.id else null,
                        resolvedSquadName = resolvedName,
                        placement = placement,
                        squadKills = rawKills,
                        players = playerDrafts,
                        confidence = computedConfidence,
                        matchSuggestionNote = matchRes.note,
                        isAmbiguous = matchRes.confidence == MatchConfidence.AMBIGUOUS
                    )
                )
            }
        }

        return ExtractedMatchReport(
            screenshotType = screenshotType,
            mapName = mapName,
            extractedMvpName = mvpName,
            extractedMvpSquad = mvpSquad,
            squads = drafts.sortedBy { it.placement ?: 999 },
            unreadableNotes = notes
        )
    }

    private fun parseConfidence(raw: String): ConfidenceLevel =
        ConfidenceLevel.entries.firstOrNull { it.name == raw.uppercase() } ?: ConfidenceLevel.MEDIUM

    private fun loadScaledBitmap(context: Context, uri: Uri): Bitmap? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val maxDim = max(boundsOpts.outWidth, boundsOpts.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > 1600) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode bitmap from URI: $uri", e)
            null
        }
    }
}
