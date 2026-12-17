package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ExportEngine
import com.example.model.AppLanguage
import com.example.model.LeaderboardRow
import com.example.model.PlayerStatRow
import com.example.model.Team
import com.example.model.Tournament
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Noir Point's", appName)
    }

    @Test
    fun `export engine generates valid whatsapp csv and xlsx files`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tourney = Tournament(id = "t1", name = "Noir Scrims", organizerName = "Host", shareCode = "DEMO1234")
        val team = Team(id = "sq1", name = "Phantom Vipers", tag = "PHX")
        val rows = listOf(
            LeaderboardRow(
                rank = 1, team = team, matchesPlayed = 3, booyahCount = 2,
                placementPoints = 30, totalKills = 22, killPoints = 22,
                bonusPoints = 0, penaltyPoints = 0, carryForwardPoints = 0,
                totalPoints = 52, qualified = true, matchPointEligible = false,
                matchPointChampion = false, tied = false
            )
        )
        val players = listOf(
            PlayerStatRow(1, "ViperX", "sq1", "Phantom Vipers", "PHX", 12, 1, 3, false)
        )

        val bnShare = ExportEngine.buildSocialShareText(tourney, "Finals", rows, players.first(), null, AppLanguage.BN)
        assertTrue(bnShare.contains("লাইভ পয়েন্ট টেবিল"))
        assertTrue(bnShare.contains("৫২"))

        val csv = ExportEngine.generateCsvExport(context, tourney, rows, players)
        assertTrue(csv.exists() && csv.readText().contains("Phantom Vipers"))

        val xlsx = ExportEngine.generateXlsxExport(context, tourney, rows, players)
        assertTrue(xlsx.exists() && xlsx.length() > 100L)
    }
}
