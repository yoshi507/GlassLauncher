package com.yoshi507.glasslauncher

import org.junit.Assert.*
import org.junit.Test

class ModelsTest {
    @Test fun presetsCoverAllBrands() {
        assertEquals(listOf("apple","samsung","redmi","pixel","oneplus","oppo"), Presets.all.map { it.id })
        assertEquals("Apple Glass", Presets.byId("apple").name)
        assertEquals(IconShape.CIRCLE, Presets.pixel.iconShape)
    }
    @Test fun applyPresetChangesLayout() {
        val s = Settings(); s.applyPreset(Presets.pixel)
        assertEquals(5, s.cols); assertEquals(5, s.dockCount); assertEquals("bottom", s.searchStyle)
        s.applyPreset(Presets.apple); assertEquals("SQUIRCLE", s.iconShape)
    }
    @Test fun settingsRoundTrip() {
        val s = Settings(); s.applyPreset(Presets.samsung); s.hiddenApps.add("a/b"); s.renamedApps["a/b"]="Thing"
        val back = Settings.fromJson(s.toJson())
        assertEquals("samsung", back.presetId); assertTrue("a/b" in back.hiddenApps); assertEquals("Thing", back.renamedApps["a/b"])
    }
    @Test fun layoutRoundTripAndPrune() {
        val l = Layout(); l.pages[0].add(HomeItem.AppItem("a/b"))
        l.pages[0].add(HomeItem.FolderItem("F", mutableListOf("a/b","gone/x")))
        l.dock.add(HomeItem.AppItem("gone/x")); l.recordLaunch("a/b")
        val back = Layout.fromJson(l.toJson()); back.prune(setOf("a/b"))
        assertEquals(2, back.pages[0].size); assertTrue(back.dock.isEmpty())
        assertEquals(listOf("a/b"), (back.pages[0][1] as HomeItem.FolderItem).apps)
        assertEquals(1, back.launchCounts["a/b"])
    }
    @Test fun searchRanksPrefixFirst() {
        val r = searchApps("cam", listOf("1" to "Scamper", "2" to "Camera", "3" to "Notes"))
        assertEquals(listOf("Camera","Scamper"), r.map { it.second })
    }
    @Test fun presetBehaviourMatchesRealPhones() {
        // iPhone: all apps on home, App Library, swipe down Search, no drawer swipe-up
        assertEquals("allApps", Presets.apple.homeMode)
        assertEquals("library", Presets.apple.appAccess)
        assertEquals("none", Presets.apple.swipeUp)
        assertEquals("spotlight", Presets.apple.swipeDown)
        assertEquals("library", Presets.apple.extraPanel)
        // Samsung: sparse home, swipe up Apps screen (paged, Finder), swipe down notifications
        assertEquals("sparse", Presets.samsung.homeMode)
        assertEquals("drawerPages", Presets.samsung.appAccess)
        assertEquals("drawer", Presets.samsung.swipeUp)
        assertEquals("notifications", Presets.samsung.swipeDown)
        assertEquals("drawerTop", Presets.samsung.searchPlacement)
        // Pixel: bottom search bar, alphabetical all-apps
        assertEquals("bottomBar", Presets.pixel.searchPlacement)
        assertEquals("drawerAlpha", Presets.pixel.appAccess)
        assertEquals("glance", Presets.pixel.clockStyle)
        // Redmi / OnePlus: categorised drawer; OnePlus also Shelf
        assertEquals("drawerCategories", Presets.redmi.appAccess)
        assertEquals("drawerCategories", Presets.oneplus.appAccess)
        assertEquals("shelf", Presets.oneplus.extraPanel)
        // Oppo: drawer mode by default
        assertEquals("sparse", Presets.oppo.homeMode)
        assertEquals("drawer", Presets.oppo.appAccess)
    }
    @Test fun applyPresetChangesBehaviourAndRoundTrips() {
        val s = Settings(); s.applyPreset(Presets.samsung)
        assertEquals("sparse", s.homeMode); assertEquals("drawer", s.swipeUpAction)
        assertFalse(s.showSearchBar)
        val back = Settings.fromJson(s.toJson())
        assertEquals("drawerPages", back.appAccess); assertEquals("notifications", back.swipeDownAction)
        s.applyPreset(Presets.apple)
        assertEquals("allApps", s.homeMode); assertEquals("spotlight", s.swipeDownAction); assertFalse(s.showClock)
    }
    @Test fun oldBackupDerivesBehaviourFromPreset() {
        val o = org.json.JSONObject().put("presetId", "pixel")
        val s = Settings.fromJson(o)
        assertEquals("drawerAlpha", s.appAccess); assertEquals("bottomBar", s.searchPlacement)
    }
    @Test fun categories() {
        assertEquals("Media", categoryFor("com.spotify.music","Spotify"))
        assertEquals("Communication", categoryFor("com.whatsapp","WhatsApp"))
        assertEquals("Other", categoryFor("com.example.thing","Thing"))
    }
}
