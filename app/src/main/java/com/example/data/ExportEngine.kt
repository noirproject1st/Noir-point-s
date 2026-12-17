package com.example.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.i18n.AppStrings
import com.example.model.AppLanguage
import com.example.model.LeaderboardRow
import com.example.model.MatchRecord
import com.example.model.PlayerStatRow
import com.example.model.Stage
import com.example.model.Tournament
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class PosterFormat(val width: Int, val height: Int, val label: String) {
    LANDSCAPE(1280, 720, "Landscape (16:9)"),
    SQUARE(1080, 1080, "Square (1:1)"),
    PORTRAIT(1080, 1920, "WhatsApp Status (9:16)")
}

enum class PosterTheme(val label: String) {
    DARK("Noir Dark"),
    LIGHT("Clean Light"),
    ACCENT("Tournament Violet")
}

object ExportEngine {

    fun buildSocialShareText(
        tournament: Tournament,
        stageName: String,
        rows: List<LeaderboardRow>,
        topKiller: PlayerStatRow?,
        latestMatch: MatchRecord?,
        lang: AppLanguage
    ): String = buildString {
        val trophy = "\uD83C\uDFC6"
        val fire = "\uD83D\uDD25"
        val star = "\u2B50"
        appendLine("$trophy *${tournament.name}*")
        appendLine("Stage: $stageName ${if (!tournament.tournamentDate.isNullOrBlank()) "• ${tournament.tournamentDate}" else ""}")
        appendLine("━━━━━━━━━━━━━━━━━━━━")
        if (lang == AppLanguage.BN) {
            appendLine("*লাইভ পয়েন্ট টেবিল*")
        } else {
            appendLine("*LIVE POINT TABLE*")
        }
        rows.forEach { row ->
            val rankStr = AppStrings.digits(row.rank, lang)
            val ptsStr = AppStrings.digits(row.totalPoints, lang)
            val killsStr = AppStrings.digits(row.totalKills, lang)
            val booyahStr = AppStrings.digits(row.booyahCount, lang)
            val flags = buildList {
                if (row.qualified) add("Q")
                if (row.team.disqualified) add("DQ")
                if (row.matchPointChampion) add("CHAMP")
                else if (row.matchPointEligible) add("MP")
            }.joinToString("/")
            val suffix = if (flags.isNotEmpty()) " [$flags]" else ""
            if (lang == AppLanguage.BN) {
                appendLine("$rankStr. *${row.team.name}* — $ptsStr পয়েন্ট (বুইয়া $booyahStr | কিল $killsStr)$suffix")
            } else {
                appendLine("#$rankStr *${row.team.name}* — $ptsStr PTS (WWCD: $booyahStr | Kills: $killsStr)$suffix")
            }
        }
        appendLine("━━━━━━━━━━━━━━━━━━━━")
        if (topKiller != null) {
            val k = AppStrings.digits(topKiller.totalKills, lang)
            if (lang == AppLanguage.BN) {
                appendLine("$fire টপ কিলার: *${topKiller.playerName}* ($k কিল)")
            } else {
                appendLine("$fire Top Killer: *${topKiller.playerName}* ($k Kills)")
            }
        }
        if (latestMatch != null && !latestMatch.mvpPlayerName.isNullOrBlank()) {
            if (lang == AppLanguage.BN) {
                appendLine("$star ম্যাচ এমভিপি (${latestMatch.name}): *${latestMatch.mvpPlayerName}*")
            } else {
                appendLine("$star POTM (${latestMatch.name}): *${latestMatch.mvpPlayerName}*")
            }
        }
        appendLine("Powered by NOIR POINT'S")
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun generatePngPoster(
        context: Context,
        tournament: Tournament,
        stage: Stage?,
        rows: List<LeaderboardRow>,
        topKiller: PlayerStatRow?,
        potmPlayer: String?,
        format: PosterFormat,
        theme: PosterTheme
    ): File {
        val w = format.width
        val h = format.height
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val accentColor = parseHexSafe(tournament.logoColorHex, Color.parseColor("#8B5CF6"))
        val bgStart: Int
        val bgEnd: Int
        val cardBg: Int
        val textPrimary: Int
        val textMuted: Int

        when (theme) {
            PosterTheme.DARK -> {
                bgStart = Color.parseColor("#08080E")
                bgEnd = Color.parseColor("#141225")
                cardBg = Color.parseColor("#19192B")
                textPrimary = Color.parseColor("#F4F4FB")
                textMuted = Color.parseColor("#A5A6C2")
            }
            PosterTheme.LIGHT -> {
                bgStart = Color.parseColor("#F4F5FB")
                bgEnd = Color.parseColor("#E8E6F8")
                cardBg = Color.WHITE
                textPrimary = Color.parseColor("#11111D")
                textMuted = Color.parseColor("#545572")
            }
            PosterTheme.ACCENT -> {
                bgStart = Color.parseColor("#1A0F33")
                bgEnd = Color.parseColor("#0B1124")
                cardBg = Color.parseColor("#21163D")
                textPrimary = Color.WHITE
                textMuted = Color.parseColor("#C7BFE8")
            }
        }

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), bgStart, bgEnd, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Subtle glowing top header stripe
        val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawRect(0f, 0f, w.toFloat(), 10f, stripePaint)

        val pad = w * 0.055f
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = if (format == PosterFormat.LANDSCAPE) 38f else 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = if (format == PosterFormat.LANDSCAPE) 20f else 24f
        }
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        canvas.drawText("NOIR POINT'S • OFFICIAL STANDINGS", pad, pad + 18f, brandPaint)
        canvas.drawText(tournament.name.uppercase(), pad, pad + 68f, titlePaint)
        val metaLine = buildString {
            append(stage?.name ?: "Overall Standings")
            if (!tournament.tournamentDate.isNullOrBlank()) append("  •  ${tournament.tournamentDate}")
            if (!tournament.prizePool.isNullOrBlank()) append("  •  Prize: ${tournament.prizePool}")
        }
        canvas.drawText(metaLine, pad, pad + 102f, subPaint)

        val tableTop = pad + 130f
        val bottomReserved = 135f
        val maxRows = rows.take(if (format == PosterFormat.LANDSCAPE) 12 else 14)
        val availableHeight = (h - tableTop - bottomReserved).coerceAtLeast(300f)
        val headerHeight = 46f
        val rowCount = maxRows.size.coerceAtLeast(1)
        val rowHeight = ((availableHeight - headerHeight) / rowCount).coerceIn(34f, 76f)

        val headerRect = RectF(pad, tableTop, w - pad, tableTop + headerHeight)
        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawRoundRect(headerRect, 12f, 12f, headerBgPaint)

        val colTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (format == PosterFormat.LANDSCAPE) 19f else 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val xRank = pad + 18f
        val xTeam = pad + 82f
        val xMp = w - pad - 340f
        val xWwcd = w - pad - 255f
        val xKills = w - pad - 165f
        val xPts = w - pad - 75f

        val hBaseline = tableTop + headerHeight * 0.66f
        canvas.drawText("#", xRank, hBaseline, colTextPaint)
        canvas.drawText("SQUAD", xTeam, hBaseline, colTextPaint)
        canvas.drawText("MP", xMp, hBaseline, colTextPaint)
        canvas.drawText("WWCD", xWwcd, hBaseline, colTextPaint)
        canvas.drawText("KILLS", xKills, hBaseline, colTextPaint)
        canvas.drawText("PTS", xPts, hBaseline, colTextPaint)

        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rowTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = if (format == PosterFormat.LANDSCAPE) 19f else 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = if (format == PosterFormat.LANDSCAPE) 19f else 22f
        }
        val ptsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = if (format == PosterFormat.LANDSCAPE) 21f else 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        maxRows.forEachIndexed { idx, row ->
            val yTop = tableTop + headerHeight + 8f + idx * rowHeight
            val yBot = yTop + rowHeight - 6f
            rowPaint.color = when {
                row.rank == 1 -> Color.argb(48, 245, 158, 11)
                row.qualified -> Color.argb(32, 16, 185, 129)
                else -> cardBg
            }
            canvas.drawRoundRect(RectF(pad, yTop, w - pad, yBot), 10f, 10f, rowPaint)

            val baseline = yTop + (rowHeight - 6f) * 0.65f
            canvas.drawText("${row.rank}", xRank, baseline, rowTextPaint)
            val label = if (row.team.tag.isNotBlank()) "[${row.team.tag}] ${row.team.name}" else row.team.name
            val clipped = if (label.length > 22) label.take(21) + "…" else label
            canvas.drawText(clipped, xTeam, baseline, rowTextPaint)
            canvas.drawText("${row.matchesPlayed}", xMp, baseline, numPaint)
            canvas.drawText("${row.booyahCount}", xWwcd, baseline, numPaint)
            canvas.drawText("${row.totalKills}", xKills, baseline, numPaint)
            canvas.drawText("${row.totalPoints}", xPts, baseline, ptsPaint)
        }

        // Highlights & Sponsor Footer
        val footerY = h - 75f
        val footerLine = buildString {
            if (topKiller != null) append("TOP KILLER: ${topKiller.playerName} (${topKiller.totalKills})   •   ")
            if (!potmPlayer.isNullOrBlank()) append("POTM: $potmPlayer   •   ")
            if (!tournament.sponsorInfo.isNullOrBlank()) append("Sponsor: ${tournament.sponsorInfo}")
            else append("NOIR POINT'S • Every Match. Every Point. Every Victory.")
        }
        canvas.drawText(footerLine, pad, footerY, subPaint)

        val outFile = exportFile(context, "noir_poster_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        bitmap.recycle()
        return outFile
    }

    fun generatePdfReport(
        context: Context,
        tournament: Tournament,
        stage: Stage?,
        rows: List<LeaderboardRow>,
        topKillers: List<PlayerStatRow>
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val bgPaint = Paint().apply { color = Color.parseColor("#0D0D16") }
        canvas.drawRect(0f, 0f, 595f, 842f, bgPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#A78BFA")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            textSize = 11f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 10f
        }

        var y = 46f
        canvas.drawText("NOIR POINT'S — TOURNAMENT STANDINGS REPORT", 36f, y, accentPaint)
        y += 24f
        canvas.drawText(tournament.name, 36f, y, titlePaint)
        y += 18f
        canvas.drawText("Stage: ${stage?.name ?: "Overall"}  |  Organizer: ${tournament.organizerName}", 36f, y, mutedPaint)
        y += 26f

        canvas.drawText("#   SQUAD                      MP   WWCD   PLC   KILLS   KP   BON   PEN   TOTAL", 36f, y, accentPaint)
        y += 16f

        rows.take(24).forEach { r ->
            val line = String.format(
                "%-3d %-26s %-4d %-6d %-5d %-7d %-4d %-5d %-5d %d",
                r.rank,
                r.team.name.take(25),
                r.matchesPlayed,
                r.booyahCount,
                r.placementPoints,
                r.totalKills,
                r.killPoints,
                r.bonusPoints,
                r.penaltyPoints,
                r.totalPoints
            )
            canvas.drawText(line, 36f, y, bodyPaint)
            y += 18f
        }

        y += 18f
        canvas.drawText("TOP KILLERS", 36f, y, accentPaint)
        y += 16f
        topKillers.take(10).forEach { p ->
            canvas.drawText("#${p.rank}  ${p.playerName} (${p.teamName}) — ${p.totalKills} Kills | ${p.potmCount} POTM", 36f, y, bodyPaint)
            y += 15f
        }

        doc.finishPage(page)
        val outFile = exportFile(context, "noir_report_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateCsvExport(
        context: Context,
        tournament: Tournament,
        rows: List<LeaderboardRow>,
        topKillers: List<PlayerStatRow>
    ): File {
        val csv = buildString {
            appendLine("Rank,Squad,Tag,MatchesPlayed,Booyah,PlacementPts,TotalKills,KillPts,Bonus,Penalty,TotalPts,Status")
            rows.forEach { r ->
                val status = when {
                    r.team.disqualified -> "DQ"
                    r.matchPointChampion -> "CHAMPION"
                    r.qualified -> "QUALIFIED"
                    else -> "ACTIVE"
                }
                appendLine(
                    "${r.rank},\"${r.team.name.replace("\"", "\"\"")}\",\"${r.team.tag}\",${r.matchesPlayed},${r.booyahCount},${r.placementPoints},${r.totalKills},${r.killPoints},${r.bonusPoints},${r.penaltyPoints},${r.totalPoints},$status"
                )
            }
            appendLine()
            appendLine("PlayerRank,PlayerName,Squad,Kills,POTM_Awards")
            topKillers.forEach { p ->
                appendLine("${p.rank},\"${p.playerName.replace("\"", "\"\"")}\",\"${p.teamName.replace("\"", "\"\"")}\",${p.totalKills},${p.potmCount}")
            }
        }
        val outFile = exportFile(context, "${tournament.shareCode}_standings.csv")
        outFile.writeText(csv)
        return outFile
    }

    fun generateXlsxExport(
        context: Context,
        tournament: Tournament,
        rows: List<LeaderboardRow>,
        topKillers: List<PlayerStatRow>
    ): File {
        val outFile = exportFile(context, "${tournament.shareCode}_standings.xlsx")
        val sheet1Rows = buildList {
            add(listOf("Rank", "Squad", "Tag", "MP", "Booyah", "PlacementPts", "Kills", "KillPts", "Bonus", "Penalty", "TotalPts", "Status"))
            rows.forEach { r ->
                val status = when {
                    r.team.disqualified -> "DQ"
                    r.matchPointChampion -> "CHAMPION"
                    r.qualified -> "QUALIFIED"
                    else -> "ACTIVE"
                }
                add(listOf(
                    r.rank.toString(), r.team.name, r.team.tag,
                    r.matchesPlayed.toString(), r.booyahCount.toString(),
                    r.placementPoints.toString(), r.totalKills.toString(),
                    r.killPoints.toString(), r.bonusPoints.toString(),
                    r.penaltyPoints.toString(), r.totalPoints.toString(), status
                ))
            }
        }
        val sheet2Rows = buildList {
            add(listOf("Rank", "Player", "Squad", "Kills", "POTM"))
            topKillers.forEach { p ->
                add(listOf(p.rank.toString(), p.playerName, p.teamName, p.totalKills.toString(), p.potmCount.toString()))
            }
        }

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", CONTENT_TYPES_XML)
            writeZipEntry(zip, "_rels/.rels", ROOT_RELS_XML)
            writeZipEntry(zip, "xl/workbook.xml", WORKBOOK_XML)
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", WORKBOOK_RELS_XML)
            writeZipEntry(zip, "xl/worksheets/sheet1.xml", buildWorksheetXml(sheet1Rows))
            writeZipEntry(zip, "xl/worksheets/sheet2.xml", buildWorksheetXml(sheet2Rows))
        }
        outFile.writeBytes(baos.toByteArray())
        return outFile
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun shareText(context: Context, text: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_SUBJECT, title)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun exportFile(context: Context, name: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        return File(dir, name)
    }

    private fun parseHexSafe(hex: String, fallback: Int): Int =
        try { Color.parseColor(hex) } catch (_: Exception) { fallback }

    private fun writeZipEntry(zip: ZipOutputStream, path: String, content: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun buildWorksheetXml(rows: List<List<String>>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rIdx, cols ->
            val rNum = rIdx + 1
            append("""<row r="$rNum">""")
            cols.forEachIndexed { cIdx, raw ->
                val colRef = "${('A' + cIdx)}$rNum"
                val num = raw.toDoubleOrNull()
                if (num != null && rIdx > 0) {
                    append("""<c r="$colRef"><v>$raw</v></c>""")
                } else {
                    val escaped = raw.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                    append("""<c r="$colRef" t="inlineStr"><is><t>$escaped</t></is></c>""")
                }
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    private const val CONTENT_TYPES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

    private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private const val WORKBOOK_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="PointTable" sheetId="1" r:id="rId1"/>
    <sheet name="TopKillers" sheetId="2" r:id="rId2"/>
  </sheets>
</workbook>"""

    private const val WORKBOOK_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
</Relationships>"""
}
