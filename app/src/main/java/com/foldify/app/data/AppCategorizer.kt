package com.foldify.app.data

import com.foldify.app.model.AppCategory
import com.foldify.app.model.InstalledApp

/**
 * Multi-layer offline app categorization engine.
 *
 * Layer 1: Known exact & prefix package registry for popular global & regional apps.
 * Layer 2: Android OS ApplicationInfo.category & legacy game flag.
 * Layer 3: Smart keyword heuristics across package segments and display label.
 */
object AppCategorizer {

    private val exactPackageMap: Map<String, AppCategory> = mapOf(
        // Social & Chat
        "com.whatsapp" to AppCategory.SOCIAL,
        "com.whatsapp.w4b" to AppCategory.SOCIAL,
        "org.telegram.messenger" to AppCategory.SOCIAL,
        "org.telegram.plus" to AppCategory.SOCIAL,
        "org.thunderdog.challegram" to AppCategory.SOCIAL,
        "com.instagram.android" to AppCategory.SOCIAL,
        "com.instagram.barcelona" to AppCategory.SOCIAL,
        "com.facebook.katana" to AppCategory.SOCIAL,
        "com.facebook.lite" to AppCategory.SOCIAL,
        "com.facebook.orca" to AppCategory.SOCIAL,
        "com.facebook.mlite" to AppCategory.SOCIAL,
        "com.snapchat.android" to AppCategory.SOCIAL,
        "com.twitter.android" to AppCategory.SOCIAL,
        "com.discord" to AppCategory.SOCIAL,
        "com.reddit.frontpage" to AppCategory.SOCIAL,
        "org.thoughtcrime.securesms" to AppCategory.SOCIAL,
        "com.viber.voip" to AppCategory.SOCIAL,
        "com.skype.raider" to AppCategory.SOCIAL,
        "jp.naver.line.android" to AppCategory.SOCIAL,
        "com.tencent.mm" to AppCategory.SOCIAL,
        "com.imo.android.imoim" to AppCategory.SOCIAL,
        "com.linkedin.android" to AppCategory.SOCIAL,
        "com.pinterest" to AppCategory.SOCIAL,
        "com.tumblr" to AppCategory.SOCIAL,
        "com.google.android.apps.messaging" to AppCategory.SOCIAL,
        "com.samsung.android.messaging" to AppCategory.SOCIAL,
        "com.google.android.dialer" to AppCategory.SOCIAL,
        "com.samsung.android.dialer" to AppCategory.SOCIAL,
        "com.google.android.contacts" to AppCategory.SOCIAL,
        "com.samsung.android.app.contacts" to AppCategory.SOCIAL,
        "com.truecaller" to AppCategory.SOCIAL,
        "com.tinder" to AppCategory.SOCIAL,
        "com.bumble.app" to AppCategory.SOCIAL,
        "com.zhiliaoapp.musically" to AppCategory.SOCIAL,
        "com.ss.android.ugc.trill" to AppCategory.SOCIAL,
        "com.bsky.app" to AppCategory.SOCIAL,
        "xyz.blueskyweb.app" to AppCategory.SOCIAL,

        // Media & Video
        "com.google.android.youtube" to AppCategory.MEDIA,
        "com.google.android.apps.youtube.music" to AppCategory.MEDIA,
        "com.google.android.apps.youtube.kids" to AppCategory.MEDIA,
        "com.netflix.mediaclient" to AppCategory.MEDIA,
        "com.spotify.music" to AppCategory.MEDIA,
        "com.amazon.avod.thirdpartyclient" to AppCategory.MEDIA,
        "com.disney.disneyplus" to AppCategory.MEDIA,
        "com.hbo.hbonow" to AppCategory.MEDIA,
        "com.wbd.stream" to AppCategory.MEDIA,
        "tv.twitch.android.app" to AppCategory.MEDIA,
        "org.videolan.vlc" to AppCategory.MEDIA,
        "com.mxtech.videoplayer.ad" to AppCategory.MEDIA,
        "com.mxtech.videoplayer.pro" to AppCategory.MEDIA,
        "com.soundcloud.android" to AppCategory.MEDIA,
        "com.shazam.android" to AppCategory.MEDIA,
        "com.apple.android.music" to AppCategory.MEDIA,
        "deezer.android.app" to AppCategory.MEDIA,
        "com.anghami" to AppCategory.MEDIA,
        "com.shahid.android" to AppCategory.MEDIA,
        "com.google.android.videos" to AppCategory.MEDIA,
        "com.plexapp.android" to AppCategory.MEDIA,
        "com.audible.application" to AppCategory.MEDIA,
        "au.com.shiftyjelly.pocketcasts" to AppCategory.MEDIA,

        // AI & Smart Tools
        "com.openai.chatgpt" to AppCategory.AI_TOOLS,
        "com.anthropic.claude" to AppCategory.AI_TOOLS,
        "com.google.android.apps.bard" to AppCategory.AI_TOOLS,
        "ai.perplexity.app.android" to AppCategory.AI_TOOLS,
        "com.microsoft.copilot" to AppCategory.AI_TOOLS,
        "com.deepseek.chat" to AppCategory.AI_TOOLS,
        "com.quora.poe" to AppCategory.AI_TOOLS,
        "com.google.android.apps.translate" to AppCategory.AI_TOOLS,
        "com.deepl.mobiletranslator" to AppCategory.AI_TOOLS,
        "com.google.ar.lens" to AppCategory.AI_TOOLS,
        "com.duolingo" to AppCategory.AI_TOOLS,
        "com.photomath.app" to AppCategory.AI_TOOLS,

        // Work & Productivity
        "com.google.android.gm" to AppCategory.PRODUCTIVITY,
        "com.microsoft.office.outlook" to AppCategory.PRODUCTIVITY,
        "ch.protonmail.android" to AppCategory.PRODUCTIVITY,
        "com.google.android.apps.docs" to AppCategory.PRODUCTIVITY,
        "com.google.android.apps.docs.editors.docs" to AppCategory.PRODUCTIVITY,
        "com.google.android.apps.docs.editors.sheets" to AppCategory.PRODUCTIVITY,
        "com.google.android.apps.docs.editors.slides" to AppCategory.PRODUCTIVITY,
        "com.google.android.keep" to AppCategory.PRODUCTIVITY,
        "com.google.android.calendar" to AppCategory.PRODUCTIVITY,
        "com.samsung.android.calendar" to AppCategory.PRODUCTIVITY,
        "com.google.android.apps.tasks" to AppCategory.PRODUCTIVITY,
        "com.google.android.apps.meetings" to AppCategory.PRODUCTIVITY,
        "com.microsoft.teams" to AppCategory.PRODUCTIVITY,
        "us.zoom.videomeetings" to AppCategory.PRODUCTIVITY,
        "com.Slack" to AppCategory.PRODUCTIVITY,
        "notion.id" to AppCategory.PRODUCTIVITY,
        "md.obsidian" to AppCategory.PRODUCTIVITY,
        "com.trello" to AppCategory.PRODUCTIVITY,
        "com.todoist" to AppCategory.PRODUCTIVITY,
        "com.ticktick.task" to AppCategory.PRODUCTIVITY,
        "com.evernote" to AppCategory.PRODUCTIVITY,
        "com.dropbox.android" to AppCategory.PRODUCTIVITY,
        "com.microsoft.skydrive" to AppCategory.PRODUCTIVITY,
        "com.microsoft.office.word" to AppCategory.PRODUCTIVITY,
        "com.microsoft.office.excel" to AppCategory.PRODUCTIVITY,
        "com.microsoft.office.powerpoint" to AppCategory.PRODUCTIVITY,
        "com.microsoft.office.officehubrow" to AppCategory.PRODUCTIVITY,
        "com.adobe.reader" to AppCategory.PRODUCTIVITY,
        "com.intsig.camscanner" to AppCategory.PRODUCTIVITY,
        "com.github.android" to AppCategory.PRODUCTIVITY,
        "com.samsung.android.app.notes" to AppCategory.PRODUCTIVITY,

        // Finance & Banking
        "com.paypal.android.p2pmobile" to AppCategory.FINANCE,
        "com.squareup.cash" to AppCategory.FINANCE,
        "com.venmo" to AppCategory.FINANCE,
        "com.revolut.revolut" to AppCategory.FINANCE,
        "com.transferwise.android" to AppCategory.FINANCE,
        "com.binance.dev" to AppCategory.FINANCE,
        "com.coinbase.android" to AppCategory.FINANCE,
        "com.wallet.crypto.trustapp" to AppCategory.FINANCE,
        "io.metamask" to AppCategory.FINANCE,
        "com.robinhood.android" to AppCategory.FINANCE,
        "com.google.android.apps.walletnfcrel" to AppCategory.FINANCE,
        "com.samsung.android.spay" to AppCategory.FINANCE,
        "com.westernunion.moneytransferr3app.eu" to AppCategory.FINANCE,

        // Shopping
        "com.amazon.mShop.android.shopping" to AppCategory.SHOPPING,
        "com.ebay.mobile" to AppCategory.SHOPPING,
        "com.alibaba.aliexpresshd" to AppCategory.SHOPPING,
        "com.zzkko" to AppCategory.SHOPPING, // Shein
        "com.einnovation.temu" to AppCategory.SHOPPING,
        "com.noon.buyerapp" to AppCategory.SHOPPING,
        "com.etsy.android" to AppCategory.SHOPPING,
        "com.walmart.android" to AppCategory.SHOPPING,
        "com.target.ui" to AppCategory.SHOPPING,
        "com.ikea.kompis" to AppCategory.SHOPPING,
        "com.talabat" to AppCategory.SHOPPING,
        "com.ubercab.eats" to AppCategory.SHOPPING,
        "com.dd.doordash" to AppCategory.SHOPPING,

        // Photo & Design
        "com.google.android.apps.photos" to AppCategory.PHOTO_DESIGN,
        "com.sec.android.gallery3d" to AppCategory.PHOTO_DESIGN,
        "com.google.android.GoogleCamera" to AppCategory.PHOTO_DESIGN,
        "com.sec.android.app.camera" to AppCategory.PHOTO_DESIGN,
        "com.canva.editor" to AppCategory.PHOTO_DESIGN,
        "com.lemon.lvoverseas" to AppCategory.PHOTO_DESIGN, // CapCut
        "com.picsart.studio" to AppCategory.PHOTO_DESIGN,
        "com.niksoftware.snapseed" to AppCategory.PHOTO_DESIGN,
        "com.adobe.lrmobile" to AppCategory.PHOTO_DESIGN,
        "com.vsco.cam" to AppCategory.PHOTO_DESIGN,
        "com.camerasideas.instashot" to AppCategory.PHOTO_DESIGN,

        // Travel & Maps
        "com.google.android.apps.maps" to AppCategory.TRAVEL_MAPS,
        "com.waze" to AppCategory.TRAVEL_MAPS,
        "com.ubercab" to AppCategory.TRAVEL_MAPS,
        "com.careem.acma" to AppCategory.TRAVEL_MAPS,
        "me.lyft.android" to AppCategory.TRAVEL_MAPS,
        "com.airbnb.android" to AppCategory.TRAVEL_MAPS,
        "com.booking" to AppCategory.TRAVEL_MAPS,
        "com.tripadvisor.tripadvisor" to AppCategory.TRAVEL_MAPS,
        "com.expedia.bookings" to AppCategory.TRAVEL_MAPS,
        "net.skyscanner.android.main" to AppCategory.TRAVEL_MAPS,
        "com.google.earth" to AppCategory.TRAVEL_MAPS,

        // News & Reading
        "com.google.android.apps.magazines" to AppCategory.READING_NEWS,
        "com.amazon.kindle" to AppCategory.READING_NEWS,
        "com.google.android.apps.books" to AppCategory.READING_NEWS,
        "com.medium.reader" to AppCategory.READING_NEWS,
        "com.goodreads" to AppCategory.READING_NEWS,
        "flipboard.app" to AppCategory.READING_NEWS,
        "com.bbc.news" to AppCategory.READING_NEWS,
        "com.cnn.mobile.android.phone" to AppCategory.READING_NEWS,
        "com.nytimes.android" to AppCategory.READING_NEWS,
        "net.aljazeera.english" to AppCategory.READING_NEWS,
        "com.quran.labs.androidquran" to AppCategory.READING_NEWS,

        // Health & Fitness
        "com.google.android.apps.fitness" to AppCategory.HEALTH_FITNESS,
        "com.sec.android.app.shealth" to AppCategory.HEALTH_FITNESS,
        "com.strava" to AppCategory.HEALTH_FITNESS,
        "com.myfitnesspal.android" to AppCategory.HEALTH_FITNESS,
        "com.fitbit.FitbitMobile" to AppCategory.HEALTH_FITNESS,
        "com.nike.plusgps" to AppCategory.HEALTH_FITNESS,
        "com.calm.android" to AppCategory.HEALTH_FITNESS,
        "com.getsomeheadspace.android" to AppCategory.HEALTH_FITNESS,

        // Games
        "com.tencent.ig" to AppCategory.GAMES,
        "com.pubg.imobile" to AppCategory.GAMES,
        "com.roblox.client" to AppCategory.GAMES,
        "com.mojang.minecraftpe" to AppCategory.GAMES,
        "com.supercell.clashofclans" to AppCategory.GAMES,
        "com.supercell.clashroyale" to AppCategory.GAMES,
        "com.supercell.brawlstars" to AppCategory.GAMES,
        "com.miHoYo.GenshinImpact" to AppCategory.GAMES,
        "com.king.candycrushsaga" to AppCategory.GAMES,
        "com.kiloo.subwaysurf" to AppCategory.GAMES,
        "com.chess" to AppCategory.GAMES,
        "com.dts.freefireth" to AppCategory.GAMES,
        "com.activision.callofduty.shooter" to AppCategory.GAMES,
        "com.valvesoftware.android.steam.community" to AppCategory.GAMES,
        "com.google.android.play.games" to AppCategory.GAMES,

        // Utilities & System
        "com.android.chrome" to AppCategory.UTILITIES,
        "org.mozilla.firefox" to AppCategory.UTILITIES,
        "com.brave.browser" to AppCategory.UTILITIES,
        "com.opera.browser" to AppCategory.UTILITIES,
        "com.microsoft.emmx" to AppCategory.UTILITIES,
        "com.sec.android.app.sbrowser" to AppCategory.UTILITIES,
        "com.android.settings" to AppCategory.UTILITIES,
        "com.android.vending" to AppCategory.UTILITIES,
        "com.google.android.apps.nbu.files" to AppCategory.UTILITIES,
        "com.sec.android.app.myfiles" to AppCategory.UTILITIES,
        "com.google.android.calculator" to AppCategory.UTILITIES,
        "com.sec.android.app.popupcalculator" to AppCategory.UTILITIES,
        "com.google.android.deskclock" to AppCategory.UTILITIES,
        "com.sec.android.app.clockpackage" to AppCategory.UTILITIES,
        "com.google.android.apps.recorder" to AppCategory.UTILITIES,
        "com.google.android.apps.authenticator2" to AppCategory.UTILITIES,
        "com.x8bit.bitwarden" to AppCategory.UTILITIES,
        "com.onepassword.android" to AppCategory.UTILITIES,
        "com.nordvpn.android" to AppCategory.UTILITIES,
        "ch.protonvpn.android" to AppCategory.UTILITIES,
        "com.cloudflare.onedotonedotonedotone" to AppCategory.UTILITIES,
        "com.speedtest.android" to AppCategory.UTILITIES,
        "org.zwanoo.android.speedtest" to AppCategory.UTILITIES,
        "com.termux" to AppCategory.UTILITIES,
    )

    private val prefixRules: List<Pair<String, AppCategory>> = listOf(
        "com.supercell." to AppCategory.GAMES,
        "com.ea.game" to AppCategory.GAMES,
        "com.ea.gp." to AppCategory.GAMES,
        "com.gameloft." to AppCategory.GAMES,
        "com.zynga." to AppCategory.GAMES,
        "com.rovio." to AppCategory.GAMES,
        "com.miniclip." to AppCategory.GAMES,
        "com.king." to AppCategory.GAMES,
        "com.epicgames." to AppCategory.GAMES,
        "com.riotgames." to AppCategory.GAMES,
        "com.ubisoft." to AppCategory.GAMES,
        "com.miHoYo." to AppCategory.GAMES,
        "com.HoYoverse." to AppCategory.GAMES,
        "com.microsoft.office." to AppCategory.PRODUCTIVITY,
        "com.adobe.creativeapps." to AppCategory.PHOTO_DESIGN,
        // Motorola built-in apps
        "com.motorola.camera" to AppCategory.PHOTO_DESIGN,
        "com.motorola.motocamera" to AppCategory.PHOTO_DESIGN,
        "com.motorola.fmplayer" to AppCategory.MEDIA,
        "com.motorola.dolby" to AppCategory.MEDIA,
        "com.motorola.gamemode" to AppCategory.GAMES,
        "com.motorola.timeweatherwidget" to AppCategory.TRAVEL_MAPS,
        "com.motorola.audiorecorder" to AppCategory.UTILITIES,
        "com.motorola.moto" to AppCategory.UTILITIES,
        "com.motorola.help" to AppCategory.UTILITIES,
        "com.motorola.spaces" to AppCategory.UTILITIES,
        "com.motorola.securefolder" to AppCategory.UTILITIES,
        "com.motorola.readyfor" to AppCategory.UTILITIES,
    )

    private val keywordRules: List<Pair<AppCategory, List<String>>> = listOf(
        AppCategory.GAMES to listOf(
            "game", "gaming", "arcade", "puzzle", "chess", "sudoku", "solitaire",
            "racing", "shooter", "craft", "clash", "casino", "poker", "brawl",
            "royale", "quest", "rpg", "tycoon", "simulator", "soccer", "football",
            "لعبة", "ألعاب", "العاب", "شطرنج", "لعب", "كلاش", "ببجي",
        ),
        AppCategory.FINANCE to listOf(
            "bank", "banking", "wallet", "pay", "finance", "credit", "debit",
            "money", "crypto", "bitcoin", "trading", "invest", "stock", "forex",
            "budget", "expense", "invoice", "remit", "cash", "loan", "insurance",
            "kuraimi", "jawali", "floosak", "onecash", "jaib", "mfloos", "tadhamon",
            "بنك", "مصرف", "محفظة", "كريمي", "جوالي", "فلوسك", "جيب", "ون كاش",
            "حوالة", "صرافة", "دفع", "رصيد", "تضامن",
        ),
        AppCategory.SOCIAL to listOf(
            "chat", "messenger", "social", "dating", "call", "dialer", "contact",
            "sms", "mms", "message", "forum", "community", "meet",
            "واتساب", "تليجرام", "رسائل", "هاتف", "اتصال", "جهات الاتصال", "دردشة",
        ),
        AppCategory.AI_TOOLS to listOf(
            "chatgpt", "openai", "claude", "gemini", "copilot", "perplexity",
            "translate", "translator", "dictionary", "ai ", " llm", "assistant",
            "learn", "course", "study", "flashcard", "tutor", "academy",
            "ترجمة", "مترجم", "قاموس", "تعلم", "ذكاء",
        ),
        AppCategory.SHOPPING to listOf(
            "shop", "shopping", "store", "mall", "market", "mart", "cart",
            "deal", "coupon", "delivery", "food", "eats", "grocery", "fashion",
            "order", "boutique", "buy", "haraj", "opensooq", "souq",
            "تسوق", "متجر", "سوق", "توصيل", "مطاعم", "طعام", "حراج", "طلبات",
        ),
        AppCategory.MEDIA to listOf(
            "music", "video", "player", "stream", "radio", "podcast", "audio",
            "tv", "movie", "cinema", "anime", "karaoke", "mp3", "sound", "fm",
            "tube", "iptv", "equalizer",
            "موسيقى", "فيديو", "أفلام", "راديو", "صوت", "مشغل", "انمي", "شاهد",
        ),
        AppCategory.PHOTO_DESIGN to listOf(
            "camera", "photo", "gallery", "collage", "filter", "selfie", "draw",
            "paint", "sketch", "design", "edit", "editor", "studio", "wallpaper",
            "sticker", "gif", "meme", "lightroom", "photoshop",
            "كاميرا", "صور", "معرض", "تصميم", "تعديل", "خلفيات",
        ),
        AppCategory.TRAVEL_MAPS to listOf(
            "map", "maps", "gps", "nav", "navigation", "taxi", "ride", "flight",
            "airline", "hotel", "travel", "trip", "transit", "bus", "train",
            "metro", "parking", "compass", "weather", "forecast",
            "خرائط", "طقس", "الطقس", "سفر", "طيران", "فنادق", "تاكسي", "مواصلات",
        ),
        AppCategory.PRODUCTIVITY to listOf(
            "mail", "email", "office", "doc", "docs", "sheet", "slide", "pdf",
            "scan", "scanner", "note", "notes", "memo", "todo", "task", "calendar",
            "schedule", "drive", "cloud", "workspace", "meet", "zoom", "crm",
            "code", "git", "jira", "slack", "notion", "sign",
            "بريد", "ملاحظات", "تقويم", "مستندات", "ملف pdf", "مهام", "ماسح",
        ),
        AppCategory.READING_NEWS to listOf(
            "news", "book", "books", "ebook", "reader", "manga", "comic",
            "novel", "quran", "bible", "article", "magazine", "journal", "rss",
            "wiki", "press", "times", "daily", "athan", "adhan", "qibla", "muslim",
            "أخبار", "اخبار", "قرآن", "القرآن", "قران", "أذكار", "اذكار", "صلاة",
            "أذان", "قبلة", "كتب", "كتاب", "قراءة", "روايات", "مصحف",
        ),
        AppCategory.HEALTH_FITNESS to listOf(
            "health", "fitness", "workout", "gym", "run", "running", "step",
            "pedometer", "calorie", "diet", "yoga", "meditat", "sleep", "medical",
            "doctor", "pharmacy", "heart", "cycle", "water",
            "صحة", "رياضة", "تمارين", "طبيب", "صيدلية", "لياقة", "خطوات",
        ),
        AppCategory.UTILITIES to listOf(
            "browser", "vpn", "proxy", "calc", "calculator", "clock", "alarm",
            "timer", "file", "files", "explorer", "manager", "cleaner", "boost",
            "battery", "wifi", "bluetooth", "qr", "barcode", "flashlight", "torch",
            "password", "vault", "authenticator", "settings", "keyboard", "backup",
            "zip", "rar", "speedtest", "remote", "printer", "mirror", "cast",
            "recorder", "voice", "compass", "level", "ruler", "unit", "converter",
            "yemenmobile", "sabafon", "mtn", "telecom", "sim",
            "إعدادات", "الاعدادات", "ملفات", "حاسبة", "ساعة", "منبه", "متصفح",
            "مسجل", "بوصلة", "كشاف", "تنظيف", "يمن موبايل", "سبأفون", "اتصالات",
        ),
    )

    fun classify(app: InstalledApp): AppCategory {
        // Layer 1: Exact known package match
        exactPackageMap[app.packageName]?.let { return it }

        // Layer 1b: Prefix publisher match
        for ((prefix, category) in prefixRules) {
            if (app.packageName.startsWith(prefix, ignoreCase = true)) {
                return category
            }
        }

        // Layer 2: Explicit Android OS category or legacy game flag
        if (app.isLegacyGame || app.osCategory == InstalledApp.OS_CATEGORY_GAME) {
            return AppCategory.GAMES
        }
        val osMapped = mapOsCategory(app.osCategory)

        // For well-defined OS categories, prefer them unless a strong specialized heuristic
        // (like Finance, Shopping, AI Tools, or Health/Reading) matches cleanly.
        val heuristic = classifyByKeywords(app.packageName, app.label)
        if (heuristic == AppCategory.FINANCE ||
            heuristic == AppCategory.SHOPPING ||
            heuristic == AppCategory.AI_TOOLS ||
            heuristic == AppCategory.HEALTH_FITNESS ||
            heuristic == AppCategory.READING_NEWS
        ) {
            return heuristic
        }

        if (osMapped != null) {
            return osMapped
        }

        // Layer 3: General keyword heuristics
        if (heuristic != null) {
            return heuristic
        }

        // Fallback: system apps without a clear category belong in Utilities & System
        if (app.isSystemApp) {
            return AppCategory.UTILITIES
        }

        return AppCategory.OTHER
    }

    private fun mapOsCategory(osCategory: Int): AppCategory? = when (osCategory) {
        InstalledApp.OS_CATEGORY_GAME -> AppCategory.GAMES
        InstalledApp.OS_CATEGORY_AUDIO,
        InstalledApp.OS_CATEGORY_VIDEO -> AppCategory.MEDIA
        InstalledApp.OS_CATEGORY_IMAGE -> AppCategory.PHOTO_DESIGN
        InstalledApp.OS_CATEGORY_SOCIAL -> AppCategory.SOCIAL
        InstalledApp.OS_CATEGORY_NEWS -> AppCategory.READING_NEWS
        InstalledApp.OS_CATEGORY_MAPS -> AppCategory.TRAVEL_MAPS
        InstalledApp.OS_CATEGORY_PRODUCTIVITY -> AppCategory.PRODUCTIVITY
        InstalledApp.OS_CATEGORY_ACCESSIBILITY -> AppCategory.UTILITIES
        else -> null
    }

    private fun classifyByKeywords(packageName: String, label: String): AppCategory? {
        val tokens = tokenize(packageName) + tokenize(label)
        val combinedLabel = " ${label.lowercase()} "

        for ((category, keywords) in keywordRules) {
            for (keyword in keywords) {
                val trimmed = keyword.trim()
                if (keyword.startsWith(" ") || keyword.endsWith(" ") || trimmed.contains(" ")) {
                    if (combinedLabel.contains(trimmed)) return category
                } else if (tokens.any { token ->
                        token == trimmed || (trimmed.length >= 3 && token.contains(trimmed))
                    }
                ) {
                    return category
                }
            }
        }
        return null
    }

    private fun tokenize(text: String): List<String> {
        return text
            .replace(Regex("([a-z])([A-Z])"), "$1 $2")
            .lowercase()
            .split(Regex("[^\\p{L}\\p{Nd}]+"))
            .filter { it.length >= 2 }
    }
}
