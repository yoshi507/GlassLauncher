package com.yoshi507.glasslauncher

import org.json.JSONArray
import org.json.JSONObject

enum class IconShape { SQUIRCLE, ROUNDED, CIRCLE, SQUARE, TEARDROP }
enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Preset(
    val id: String, val name: String, val blurb: String,
    val cols: Int, val rows: Int, val dockCount: Int,
    val iconShape: IconShape, val iconSize: Int, val labelSize: Int,
    val showLabels: Boolean, val dockLabels: Boolean,
    val accent: Long, val dockAlpha: Float, val dockRadius: Int,
    val searchStyle: String, val clockStyle: String, val drawerStyle: String,
    val wallpaperDim: Float, val animationScale: Float,
    // How the real phone behaves, not just how it looks:
    val homeMode: String,      // allApps (every app on home pages) | sparse (favourites only)
    val appAccess: String,     // library | drawerPages | drawerCategories | drawerAlpha | drawer
    val swipeUp: String,       // drawer | none
    val swipeDown: String,     // spotlight | notifications
    val searchPlacement: String, // homePill | drawerTop | bottomBar
    val extraPanel: String,    // library (swipe past last page) | shelf (swipe right) | none
    val showClock: Boolean, val showSearchBar: Boolean,
    val behaviour: String
)

object Presets {
    val apple = Preset("apple","Apple Glass","All apps on home pages, App Library past the last page, swipe down for Search",
        4,6,4,IconShape.SQUIRCLE,56,12,true,false,0xFF0A84FF,0.35f,32,"pill","big","library",0.05f,1f,
        "allApps","library","none","spotlight","homePill","library",false,true,
        "Like an iPhone: every app lives on your home pages. Swipe left past the last page for the App Library (auto categories + alphabetical list). Swipe down anywhere for Search. No swipe-up drawer. Long-press empty space, then Edit, for jiggle mode.")
    val samsung = Preset("samsung","Samsung One UI","Sparse home, swipe up to the Apps screen with Finder search",
        4,5,4,IconShape.ROUNDED,56,12,true,true,0xFF0381FE,0.55f,28,"top","samsung","drawerPages",0.08f,1f,
        "sparse","drawerPages","drawer","notifications","drawerTop","none",true,false,
        "Like One UI: only favourites on Home. Swipe up for the Apps screen — Finder search at the top, apps in horizontal pages. Swipe down for notifications.")
    val redmi = Preset("redmi","Redmi HyperOS","Sparse home, swipe up for the categorised app drawer",
        4,6,4,IconShape.SQUIRCLE,54,11,true,false,0xFFFF6900,0.25f,24,"pill","minimal","drawerCategories",0.05f,1.15f,
        "sparse","drawerCategories","drawer","notifications","drawerTop","none",true,false,
        "Like HyperOS with the app drawer on: favourites on Home, swipe up for the drawer with search and categories. Swipe down for notifications/control centre.")
    val pixel = Preset("pixel","Google Pixel","At a Glance, bottom search bar, swipe up for all apps",
        5,5,5,IconShape.CIRCLE,52,11,true,false,0xFF1A73E8,0.0f,0,"bottom","glance","drawerAlpha",0.05f,1f,
        "sparse","drawerAlpha","drawer","notifications","bottomBar","none",true,true,
        "Like a Pixel: At a Glance at the top, favourites + suggested apps, Google-style search bar above the dock. Swipe up for all apps (alphabetical, search at top). Swipe down for notifications.")
    val oneplus = Preset("oneplus","OnePlus OxygenOS","Sparse home, swipe up drawer, Shelf on swipe right",
        4,6,4,IconShape.ROUNDED,54,11,true,false,0xFFEB0028,0.30f,20,"top","minimal","drawerCategories",0.05f,1.3f,
        "sparse","drawerCategories","drawer","notifications","drawerTop","shelf",true,false,
        "Like OxygenOS: favourites on Home, swipe up for the drawer (search + categories), swipe right from the first page for Shelf (frequent apps, battery, shortcuts). Swipe down for notifications.")
    val oppo = Preset("oppo","Oppo ColorOS","Sparse home, swipe up drawer, or standard all-apps mode",
        4,6,4,IconShape.ROUNDED,54,11,true,false,0xFF00B578,0.40f,30,"pill","big","drawer",0.05f,1f,
        "sparse","drawer","drawer","notifications","drawerTop","none",true,false,
        "Like ColorOS in drawer mode: favourites on Home, swipe up for all apps with search. Prefer ColorOS standard mode (every app on Home)? Turn on \u201call apps on home\u201d in Settings \u2192 Home screen.")
    val all = listOf(apple, samsung, redmi, pixel, oneplus, oppo)
    fun byId(id: String) = all.firstOrNull { it.id == id } ?: apple
}

data class Settings(
    var presetId: String = "apple",
    var cols: Int = 4, var rows: Int = 6, var dockCount: Int = 4,
    var iconShape: String = "SQUIRCLE", var iconSize: Int = 56, var labelSize: Int = 12,
    var iconSizingVersion: Int = 1,
    var showLabels: Boolean = true, var dockLabels: Boolean = false,
    var themeMode: String = "SYSTEM", var accent: Long = 0xFF0A84FF,
    var dockAlpha: Float = 0.35f, var dockRadius: Int = 32,
    var searchStyle: String = "pill", var clockStyle: String = "big", var drawerStyle: String = "pages",
    var wallpaperDim: Float = 0.05f, var wallpaperBlur: Int = 0,
    var animationScale: Float = 1f, var fontScale: Float = 1f,
    var lockLayout: Boolean = false, var showClock: Boolean = false, var showSearchBar: Boolean = true,
    var showBadges: Boolean = true, var swipeDownNotifications: Boolean = true,
    var doubleTapLock: Boolean = false, var iconPack: String = "",
    var homeMode: String = "allApps", var appAccess: String = "library",
    var swipeUpAction: String = "none", var swipeDownAction: String = "spotlight",
    var searchPlacement: String = "homePill", var extraPanel: String = "library",
    var hiddenApps: MutableSet<String> = mutableSetOf(),
    var renamedApps: MutableMap<String,String> = mutableMapOf(),
    var customIcons: MutableMap<String,String> = mutableMapOf(),
    var customPresets: MutableList<String> = mutableListOf(),
    var onboarded: Boolean = false
) {
    fun applyPreset(p: Preset) {
        presetId=p.id; cols=p.cols; rows=p.rows; dockCount=p.dockCount
        iconShape=p.iconShape.name; iconSize=p.iconSize; labelSize=p.labelSize
        showLabels=p.showLabels; dockLabels=p.dockLabels; accent=p.accent
        dockAlpha=p.dockAlpha; dockRadius=p.dockRadius; searchStyle=p.searchStyle
        clockStyle=p.clockStyle; drawerStyle=p.drawerStyle; wallpaperDim=p.wallpaperDim
        animationScale=p.animationScale
        homeMode=p.homeMode; appAccess=p.appAccess; swipeUpAction=p.swipeUp
        swipeDownAction=p.swipeDown; searchPlacement=p.searchPlacement; extraPanel=p.extraPanel
        showClock=p.showClock; showSearchBar=p.showSearchBar
    }
    fun toJson(): JSONObject = JSONObject().apply {
        put("presetId",presetId);put("cols",cols);put("rows",rows);put("dockCount",dockCount)
        put("iconShape",iconShape);put("iconSize",iconSize);put("labelSize",labelSize);put("iconSizingVersion",iconSizingVersion)
        put("showLabels",showLabels);put("dockLabels",dockLabels);put("themeMode",themeMode)
        put("accent",accent);put("dockAlpha",dockAlpha.toDouble());put("dockRadius",dockRadius)
        put("searchStyle",searchStyle);put("clockStyle",clockStyle);put("drawerStyle",drawerStyle)
        put("wallpaperDim",wallpaperDim.toDouble());put("wallpaperBlur",wallpaperBlur)
        put("animationScale",animationScale.toDouble());put("fontScale",fontScale.toDouble())
        put("lockLayout",lockLayout);put("showClock",showClock);put("showSearchBar",showSearchBar)
        put("showBadges",showBadges);put("swipeDownNotifications",swipeDownNotifications)
        put("doubleTapLock",doubleTapLock);put("iconPack",iconPack);put("onboarded",onboarded)
        put("homeMode",homeMode);put("appAccess",appAccess);put("swipeUpAction",swipeUpAction)
        put("swipeDownAction",swipeDownAction);put("searchPlacement",searchPlacement);put("extraPanel",extraPanel)
        put("hiddenApps",JSONArray(hiddenApps.toList()))
        put("renamedApps",JSONObject(renamedApps as Map<*,*>))
        put("customIcons",JSONObject(customIcons as Map<*,*>))
        put("customPresets",JSONArray(customPresets))
    }
    companion object {
        fun fromJson(o: JSONObject): Settings {
            val s = Settings()
            s.presetId=o.optString("presetId","apple");s.cols=o.optInt("cols",4);s.rows=o.optInt("rows",6)
            s.dockCount=o.optInt("dockCount",4);s.iconShape=o.optString("iconShape","SQUIRCLE")
            s.iconSize=o.optInt("iconSize",56);s.labelSize=o.optInt("labelSize",12)
            s.iconSizingVersion=o.optInt("iconSizingVersion",0)
            s.showLabels=o.optBoolean("showLabels",true);s.dockLabels=o.optBoolean("dockLabels",false)
            s.themeMode=o.optString("themeMode","SYSTEM");s.accent=o.optLong("accent",0xFF0A84FF)
            s.dockAlpha=o.optDouble("dockAlpha",0.35).toFloat();s.dockRadius=o.optInt("dockRadius",32)
            s.searchStyle=o.optString("searchStyle","pill");s.clockStyle=o.optString("clockStyle","big")
            s.drawerStyle=o.optString("drawerStyle","pages");s.wallpaperDim=o.optDouble("wallpaperDim",0.05).toFloat()
            s.wallpaperBlur=o.optInt("wallpaperBlur",0);s.animationScale=o.optDouble("animationScale",1.0).toFloat()
            s.fontScale=o.optDouble("fontScale",1.0).toFloat();s.lockLayout=o.optBoolean("lockLayout",false)
            s.showClock=o.optBoolean("showClock",true);s.showSearchBar=o.optBoolean("showSearchBar",true)
            s.showBadges=o.optBoolean("showBadges",true);s.swipeDownNotifications=o.optBoolean("swipeDownNotifications",true)
            s.doubleTapLock=o.optBoolean("doubleTapLock",false);s.iconPack=o.optString("iconPack","")
            s.onboarded=o.optBoolean("onboarded",false)
            // Older backups (v0.1.0) have no behaviour fields: derive them from the preset.
            val preset = Presets.byId(s.presetId)
            s.homeMode=o.optString("homeMode",preset.homeMode);s.appAccess=o.optString("appAccess",preset.appAccess)
            s.swipeUpAction=o.optString("swipeUpAction",preset.swipeUp);s.swipeDownAction=o.optString("swipeDownAction",preset.swipeDown)
            s.searchPlacement=o.optString("searchPlacement",preset.searchPlacement);s.extraPanel=o.optString("extraPanel",preset.extraPanel)
            // v1.0.0 icon fix: pre-v1 defaults were oversized for their grids (e.g. 58dp
            // icons in a 5-column Pixel grid), so shrink stored settings to the preset's
            // corrected size once. Sizes chosen after v1 carry the marker and are kept.
            if (s.iconSizingVersion < 1) {
                s.iconSize = minOf(s.iconSize, preset.iconSize)
                s.labelSize = minOf(s.labelSize, preset.labelSize)
                s.iconSizingVersion = 1
            }
            o.optJSONArray("hiddenApps")?.let { a -> for(i in 0 until a.length()) s.hiddenApps.add(a.optString(i)) }
            o.optJSONObject("renamedApps")?.let { m -> m.keys().forEach { s.renamedApps[it]=m.optString(it) } }
            o.optJSONObject("customIcons")?.let { m -> m.keys().forEach { s.customIcons[it]=m.optString(it) } }
            o.optJSONArray("customPresets")?.let { a -> for(i in 0 until a.length()) s.customPresets.add(a.optString(i)) }
            return s
        }
    }
}

sealed class HomeItem {
    abstract fun toJson(): JSONObject
    data class AppItem(val key: String) : HomeItem() {
        override fun toJson() = JSONObject().put("t","app").put("k",key)
    }
    data class FolderItem(var name: String, val apps: MutableList<String>) : HomeItem() {
        override fun toJson() = JSONObject().put("t","folder").put("n",name).put("a",JSONArray(apps))
    }
    data class WidgetItem(val widgetId: Int, var spanX: Int = 4, var spanY: Int = 2) : HomeItem() {
        override fun toJson() = JSONObject().put("t","widget").put("id",widgetId).put("x",spanX).put("y",spanY)
    }
    companion object {
        fun fromJson(o: JSONObject): HomeItem? = when(o.optString("t")) {
            "app" -> AppItem(o.optString("k"))
            "folder" -> { val a=o.optJSONArray("a"); val l=mutableListOf<String>(); if(a!=null) for(i in 0 until a.length()) l.add(a.optString(i)); FolderItem(o.optString("n","Folder"),l) }
            "widget" -> WidgetItem(o.optInt("id"),o.optInt("x",4),o.optInt("y",2))
            else -> null
        }
    }
}

data class Layout(
    val pages: MutableList<MutableList<HomeItem>> = mutableListOf(mutableListOf()),
    val dock: MutableList<HomeItem> = mutableListOf(),
    val launchCounts: MutableMap<String,Int> = mutableMapOf(),
    val recent: MutableList<String> = mutableListOf()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("pages", JSONArray(pages.map { p -> JSONArray(p.map { it.toJson() }) }))
        put("dock", JSONArray(dock.map { it.toJson() }))
        put("counts", JSONObject(launchCounts as Map<*,*>))
        put("recent", JSONArray(recent))
    }
    fun recordLaunch(key: String) {
        launchCounts[key] = (launchCounts[key] ?: 0) + 1
        recent.remove(key); recent.add(0,key); while(recent.size>20) recent.removeAt(recent.lastIndex)
    }
    fun prune(validKeys: Set<String>) {
        pages.forEach { page -> page.removeAll { it is HomeItem.AppItem && it.key !in validKeys }
            page.filterIsInstance<HomeItem.FolderItem>().forEach { f -> f.apps.retainAll(validKeys) } }
        dock.removeAll { it is HomeItem.AppItem && it.key !in validKeys }
        if (pages.isEmpty()) pages.add(mutableListOf())
    }
    companion object {
        fun fromJson(o: JSONObject): Layout {
            val l = Layout(mutableListOf())
            o.optJSONArray("pages")?.let { ps -> for(i in 0 until ps.length()) {
                val page=mutableListOf<HomeItem>(); val arr=ps.optJSONArray(i)
                if(arr!=null) for(j in 0 until arr.length()) arr.optJSONObject(j)?.let { HomeItem.fromJson(it)?.let(page::add) }
                l.pages.add(page) } }
            if (l.pages.isEmpty()) l.pages.add(mutableListOf())
            o.optJSONArray("dock")?.let { d -> for(i in 0 until d.length()) d.optJSONObject(i)?.let { HomeItem.fromJson(it)?.let(l.dock::add) } }
            o.optJSONObject("counts")?.let { m -> m.keys().forEach { l.launchCounts[it]=m.optInt(it) } }
            o.optJSONArray("recent")?.let { a -> for(i in 0 until a.length()) l.recent.add(a.optString(i)) }
            return l
        }
    }
}

/**
 * Icon size that actually fits a grid cell with breathing room. The requested size is
 * honoured unless it would leave less than ~20dp between neighbouring icons, in which
 * case it is capped — icons must never touch or crowd their labels.
 */
fun effectiveIconSizeDp(requested: Int, columns: Int, screenWidthDp: Int, horizontalPaddingDp: Int = 28): Int {
    val cols = columns.coerceAtLeast(1)
    val cell = (screenWidthDp - horizontalPaddingDp).coerceAtLeast(cols * 48) / cols
    val maxForCell = (cell - 20).coerceIn(40, 64)
    return requested.coerceIn(36, maxForCell)
}

/** Dock icons sit a touch smaller than home icons and must fit the dock row. */
fun dockIconSizeDp(requested: Int, dockCount: Int, screenWidthDp: Int): Int =
    effectiveIconSizeDp(minOf(requested, 54), dockCount, screenWidthDp, horizontalPaddingDp = 44)

/** Labels get the full cell width (not just icon width) so they truncate as little as possible. */
fun labelWidthDp(columns: Int, screenWidthDp: Int, horizontalPaddingDp: Int = 28): Int {
    val cols = columns.coerceAtLeast(1)
    return ((screenWidthDp - horizontalPaddingDp).coerceAtLeast(cols * 48) / cols - 4).coerceAtLeast(48)
}

fun effectiveLabelSizeSp(requested: Int, columns: Int): Int =
    if (columns >= 5) minOf(requested, 11) else requested

fun searchApps(query: String, labels: List<Pair<String,String>>): List<Pair<String,String>> {
    val q = query.trim().lowercase(); if (q.isEmpty()) return labels
    return labels.filter { it.second.lowercase().contains(q) }
        .sortedWith(compareBy({ !it.second.lowercase().startsWith(q) }, { it.second.lowercase() }))
}

fun categoryFor(packageName: String, label: String): String {
    val s = (packageName+" "+label).lowercase()
    return when {
        listOf("camera","photo","gallery","instagram","snap").any{it in s} -> "Photos & Social"
        listOf("music","spotify","youtube","video","netflix","tiktok","player").any{it in s} -> "Media"
        listOf("message","whatsapp","telegram","discord","mail","gmail","outlook","chat").any{it in s} -> "Communication"
        listOf("game","play games","roblox","minecraft").any{it in s} -> "Games"
        listOf("bank","pay","wallet","shop","amazon","ebay").any{it in s} -> "Shopping & Money"
        listOf("setting","files","clock","calendar","calculator","notes","browser","chrome","opera").any{it in s} -> "Tools"
        else -> "Other"
    }
}
