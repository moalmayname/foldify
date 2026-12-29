package com.foldify.app.data

import com.foldify.app.model.AppCategory
import com.foldify.app.model.InstalledApp
import org.junit.Assert.assertEquals
import org.junit.Test

class AppCategorizerTest {

    @Test
    fun classifiesKnownPopularAppsAccurately() {
        assertEquals(
            AppCategory.SOCIAL,
            AppCategorizer.classify(InstalledApp("com.whatsapp", "WhatsApp")),
        )
        assertEquals(
            AppCategory.MEDIA,
            AppCategorizer.classify(InstalledApp("com.spotify.music", "Spotify")),
        )
        assertEquals(
            AppCategory.AI_TOOLS,
            AppCategorizer.classify(InstalledApp("com.openai.chatgpt", "ChatGPT")),
        )
        assertEquals(
            AppCategory.FINANCE,
            AppCategorizer.classify(InstalledApp("com.paypal.android.p2pmobile", "PayPal")),
        )
        assertEquals(
            AppCategory.GAMES,
            AppCategorizer.classify(InstalledApp("com.supercell.clashofclans", "Clash of Clans")),
        )
        assertEquals(
            AppCategory.SHOPPING,
            AppCategorizer.classify(InstalledApp("com.amazon.mShop.android.shopping", "Amazon")),
        )
    }

    @Test
    fun classifiesUsingAndroidOsCategory() {
        val unknownGame = InstalledApp(
            packageName = "com.indie.mysterytitle",
            label = "Starfall",
            osCategory = InstalledApp.OS_CATEGORY_GAME,
        )
        assertEquals(AppCategory.GAMES, AppCategorizer.classify(unknownGame))

        val unknownVideo = InstalledApp(
            packageName = "com.indie.cinema",
            label = "ReelBox",
            osCategory = InstalledApp.OS_CATEGORY_VIDEO,
        )
        assertEquals(AppCategory.MEDIA, AppCategorizer.classify(unknownVideo))

        val legacyGame = InstalledApp(
            packageName = "com.retro.pixel",
            label = "PixelRunner",
            isLegacyGame = true,
        )
        assertEquals(AppCategory.GAMES, AppCategorizer.classify(legacyGame))
    }

    @Test
    fun classifiesUnknownRegionalAppsByKeywords() {
        val localBank = InstalledApp(
            packageName = "ye.kuraimi.mobilebank",
            label = "Kuraimi Jawal Bank",
            osCategory = InstalledApp.OS_CATEGORY_PRODUCTIVITY,
        )
        assertEquals(AppCategory.FINANCE, AppCategorizer.classify(localBank))

        val localShop = InstalledApp(
            packageName = "com.example.quickmart",
            label = "QuickMart Grocery Delivery",
        )
        assertEquals(AppCategory.SHOPPING, AppCategorizer.classify(localShop))

        val localVpn = InstalledApp(
            packageName = "org.shield.fastvpn",
            label = "Shield VPN",
        )
        assertEquals(AppCategory.UTILITIES, AppCategorizer.classify(localVpn))
    }

    @Test
    fun fallsBackToUtilitiesForSystemAppsAndOtherForUnknownUserApps() {
        val sysApp = InstalledApp(
            packageName = "com.oem.diagtool",
            label = "Device Care",
            isSystemApp = true,
        )
        assertEquals(AppCategory.UTILITIES, AppCategorizer.classify(sysApp))

        val unknownUserApp = InstalledApp(
            packageName = "com.acme.xyz",
            label = "Zeta",
            isSystemApp = false,
        )
        assertEquals(AppCategory.OTHER, AppCategorizer.classify(unknownUserApp))
    }

    @Test
    fun classifiesArabicMotorolaAndRegionalApps() {
        assertEquals(
            AppCategory.FINANCE,
            AppCategorizer.classify(InstalledApp("com.local.wallet", "محفظة جوالي")),
        )
        assertEquals(
            AppCategory.READING_NEWS,
            AppCategorizer.classify(InstalledApp("com.islamic.app", "القرآن الكريم")),
        )
        assertEquals(
            AppCategory.PHOTO_DESIGN,
            AppCategorizer.classify(InstalledApp("com.motorola.camera3", "Camera")),
        )
        assertEquals(
            AppCategory.TRAVEL_MAPS,
            AppCategorizer.classify(InstalledApp("com.motorola.timeweatherwidget", "الطقس")),
        )
    }
}
