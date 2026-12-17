package com.example.i18n

import com.example.model.AppLanguage

object AppStrings {

    fun digits(value: Int, lang: AppLanguage): String = digits(value.toString(), lang)

    fun digits(raw: String, lang: AppLanguage): String {
        if (lang == AppLanguage.EN) return raw
        val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        return buildString(raw.length) {
            for (ch in raw) {
                if (ch in '0'..'9') append(bnDigits[ch - '0']) else append(ch)
            }
        }
    }

    fun t(key: String, lang: AppLanguage): String {
        val pair = dict[key] ?: return key
        return if (lang == AppLanguage.BN) pair.second else pair.first
    }

    private val dict: Map<String, Pair<String, String>> = mapOf(
        "app_name" to ("NOIR POINT'S" to "নয়ার পয়েন্টস"),
        "tagline" to ("Every Match. Every Point. Every Victory." to "প্রতিটি ম্যাচ। প্রতিটি পয়েন্ট। প্রতিটি বিজয়।"),
        "nav_home" to ("Home" to "হোম"),
        "nav_tournaments" to ("Tournaments" to "টুর্নামেন্ট"),
        "nav_table" to ("Point Table" to "পয়েন্ট টেবিল"),
        "nav_highlights" to ("Highlights" to "হাইলাইটস"),
        "nav_settings" to ("Settings" to "সেটিংস"),

        "sign_in_google" to ("Sign in with Google" to "গুগল দিয়ে সাইন ইন করুন"),
        "sign_out" to ("Sign Out" to "সাইন আউট"),
        "onboarding_skip" to ("Skip" to "এড়িয়ে যান"),
        "onboarding_next" to ("Next" to "পরবর্তী"),
        "onboarding_start" to ("Enter Command Center" to "ড্যাশবোর্ডে প্রবেশ করুন"),

        "demo_badge" to ("DEMO DATA" to "ডেমো ডেটা"),
        "start_fresh" to ("Start Fresh" to "নতুন করে শুরু করুন"),
        "create_tournament" to ("Create Tournament" to "নতুন টুর্নামেন্ট"),
        "join_public" to ("Open Public Code" to "পাবলিক কোড খুলুন"),
        "join_invite" to ("Join Co-Host Invite" to "কো-হোস্ট ইনভাইট"),
        "active_tournaments" to ("Active Tournaments" to "চলমান টুর্নামেন্ট"),
        "quick_actions" to ("Quick Actions" to "দ্রুত অ্যাকশন"),
        "recent_matches" to ("Recent Matches" to "সাম্প্রতিক ম্যাচ"),

        "overview" to ("Overview" to "সংক্ষিপ্ত বিবরণ"),
        "stages" to ("Stages & Groups" to "স্টেজ ও গ্রুপ"),
        "teams" to ("Squads & Rosters" to "স্কোয়াড ও প্লেয়ার"),
        "matches" to ("Matches" to "ম্যাচসমূহ"),
        "scoring" to ("Scoring Engine" to "স্কোরিং সিস্টেম"),
        "export_center" to ("Export & Share" to "এক্সপোর্ট ও শেয়ার"),
        "cohosts" to ("Co-Hosts & Access" to "কো-হোস্ট ও অ্যাক্সেস"),
        "history" to ("Edit History & Undo" to "এডিট ইতিহাস ও আনডু"),
        "backup" to ("Backup & Sync" to "ব্যাকআপ ও সিঙ্ক"),
        "public_view" to ("Public Live View" to "পাবলিক লাইভ ভিউ"),

        "rank" to ("#" to "ক্রম"),
        "team" to ("SQUAD" to "স্কোয়াড"),
        "played" to ("MP" to "ম্যাচ"),
        "booyah" to ("WWCD" to "বুইয়া"),
        "place_pts" to ("PLC" to "প্লেস"),
        "kills" to ("KILLS" to "কিল"),
        "kill_pts" to ("KP" to "কিল প."),
        "bonus" to ("BON" to "বোনাস"),
        "penalty" to ("PEN" to "পেনাল্টি"),
        "total" to ("PTS" to "মোট"),

        "ai_scan" to ("AI Screenshot Scan" to "AI স্ক্রিনশট স্ক্যান"),
        "manual_entry" to ("Manual Result Entry" to "ম্যানুয়াল ফলাফল এন্ট্রি"),
        "review_ai" to ("AI Result Review" to "AI ফলাফল পর্যালোচনা"),
        "apply_results" to ("Confirm & Apply Results" to "নিশ্চিত ও সেভ করুন"),
        "top_killer" to ("Top Killer" to "টপ কিলার"),
        "potm" to ("Player of the Match" to "প্লেয়ার অব দ্য ম্যাচ"),
        "tournament_mvp" to ("Tournament MVP" to "টুর্নামেন্ট এমভিপি"),
        "top_10_killers" to ("Top 10 Killers" to "শীর্ষ ১০ কিলার"),
        "squad_kills" to ("Squad Kills Leaderboard" to "স্কোয়াড কিল লিডারবোর্ড"),
        "qualified" to ("QUALIFIED" to "কোয়ালিফাইড"),
        "dq" to ("DQ" to "অযোগ্য"),
        "match_point" to ("MATCH POINT" to "ম্যাচ পয়েন্ট"),
        "champion" to ("CHAMPION" to "চ্যাম্পিয়ন"),
        "tied" to ("TIED" to "টাই"),
        "offline_mode" to ("Offline Queue" to "অফলাইন কিউ"),
        "synced" to ("Cloud Synced" to "ক্লাউড সিঙ্কড"),
        "copy_text" to ("Copy Point Table Text" to "টেক্সট কপি করুন"),
        "export_png" to ("Export PNG Poster" to "PNG পোস্টার এক্সপোর্ট"),
        "export_pdf" to ("Export PDF Report" to "PDF রিপোর্ট এক্সপোর্ট"),
        "export_csv" to ("Export CSV" to "CSV এক্সপোর্ট"),
        "export_xlsx" to ("Export Excel (XLSX)" to "Excel (XLSX) এক্সপোর্ট"),
        "language" to ("Language" to "ভাষা"),
        "theme" to ("Theme" to "থিম"),
        "save" to ("Save" to "সংরক্ষণ"),
        "cancel" to ("Cancel" to "বাতিল"),
        "delete" to ("Delete" to "মুছে ফেলুন"),
        "confirm" to ("Confirm" to "নিশ্চিত করুন")
    )
}
