package com.example.engine

import com.example.model.Team
import java.text.Normalizer
import kotlin.math.max
import kotlin.math.min

enum class MatchConfidence {
    EXACT, ALIAS, FUZZY_HIGH, AMBIGUOUS, UNMATCHED
}

data class NameMatchResult(
    val matchedTeam: Team?,
    val score: Double,
    val confidence: MatchConfidence,
    val note: String
)

object NameMatcher {

    private val stripRegex = Regex("[^\\p{L}\\p{N}\\s]")
    private val multiSpaceRegex = Regex("\\s+")

    fun normalize(raw: String): String {
        val nfkc = Normalizer.normalize(raw, Normalizer.Form.NFKC)
        val cleaned = stripRegex.replace(nfkc, " ")
        return multiSpaceRegex.replace(cleaned, " ").trim().lowercase()
    }

    fun matchTeam(
        rawName: String,
        teams: List<Team>,
        learnedAliases: Map<String, String> = emptyMap()
    ): NameMatchResult {
        val normInput = normalize(rawName)
        if (normInput.isBlank()) {
            return NameMatchResult(null, 0.0, MatchConfidence.UNMATCHED, "Empty squad name")
        }

        // 1. Check host-confirmed learned alias memory first
        val aliasTarget = learnedAliases[normInput] ?: learnedAliases[rawName.trim()]
        if (aliasTarget != null) {
            val aliasedTeam = teams.firstOrNull {
                normalize(it.name) == normalize(aliasTarget) || it.id == aliasTarget
            }
            if (aliasedTeam != null) {
                return NameMatchResult(
                    matchedTeam = aliasedTeam,
                    score = 1.0,
                    confidence = MatchConfidence.ALIAS,
                    note = "Matched via remembered correction"
                )
            }
        }

        // 2. Exact normalized name or tag match
        val exact = teams.firstOrNull {
            normalize(it.name) == normInput ||
                (it.tag.isNotBlank() && normalize(it.tag) == normInput)
        }
        if (exact != null) {
            return NameMatchResult(exact, 1.0, MatchConfidence.EXACT, "Exact match")
        }

        // 3. Fuzzy Levenshtein + token similarity; never auto-merge if ambiguous
        val scored = teams.map { team ->
            val nameSim = similarity(normInput, normalize(team.name))
            val tagSim = if (team.tag.isNotBlank()) similarity(normInput, normalize(team.tag)) else 0.0
            val containsBoost = if (normalize(team.name).contains(normInput) || normInput.contains(normalize(team.name))) 0.12 else 0.0
            val best = min(1.0, max(nameSim, tagSim) + containsBoost)
            team to best
        }.sortedByDescending { it.second }

        val top = scored.firstOrNull() ?: return NameMatchResult(null, 0.0, MatchConfidence.UNMATCHED, "No squads in roster")
        val second = scored.getOrNull(1)

        return when {
            top.second >= 0.85 && (second == null || top.second - second.second >= 0.15) -> {
                NameMatchResult(
                    matchedTeam = top.first,
                    score = top.second,
                    confidence = MatchConfidence.FUZZY_HIGH,
                    note = "Suggested match (${(top.second * 100).toInt()}%)"
                )
            }
            top.second >= 0.55 -> {
                NameMatchResult(
                    matchedTeam = top.first,
                    score = top.second,
                    confidence = MatchConfidence.AMBIGUOUS,
                    note = "Ambiguous match (${(top.second * 100).toInt()}%) — confirm squad"
                )
            }
            else -> {
                NameMatchResult(
                    matchedTeam = null,
                    score = top.second,
                    confidence = MatchConfidence.UNMATCHED,
                    note = "Unmatched squad — select or add team"
                )
            }
        }
    }

    fun matchPlayerName(
        rawPlayer: String,
        candidates: List<String>,
        learnedAliases: Map<String, String> = emptyMap()
    ): Pair<String, Boolean> {
        val norm = normalize(rawPlayer)
        if (norm.isBlank()) return rawPlayer to false

        val alias = learnedAliases[norm] ?: learnedAliases[rawPlayer.trim()]
        if (alias != null) return alias to true

        val exact = candidates.firstOrNull { normalize(it) == norm }
        if (exact != null) return exact to true

        val best = candidates.map { it to similarity(norm, normalize(it)) }
            .maxByOrNull { it.second }
        return if (best != null && best.second >= 0.78) {
            best.first to false // suggests, requires host confirmation on review screen
        } else {
            rawPlayer.trim() to false
        }
    }

    fun similarity(a: String, b: String): Double {
        if (a == b) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val dist = levenshtein(a, b)
        val maxLen = max(a.length, b.length)
        return (1.0 - dist.toDouble() / maxLen.toDouble()).coerceIn(0.0, 1.0)
    }

    private fun levenshtein(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                dp[j] = if (a[i - 1] == b[j - 1]) {
                    prev
                } else {
                    1 + min(prev, min(dp[j], dp[j - 1]))
                }
                prev = temp
            }
        }
        return dp[b.length]
    }
}
