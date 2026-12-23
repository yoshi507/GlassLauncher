package com.yoshi507.glasslauncher

import android.content.*
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Process
import android.provider.ContactsContract
import android.provider.Settings as AndroidSettings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import org.xmlpull.v1.XmlPullParser

data class AppInfo(val key: String, val packageName: String, val className: String, val label: String) {
    val component get() = ComponentName(packageName, className)
}

object AppRepository {
    fun loadApps(ctx: Context): List<AppInfo> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = try { pm.queryIntentActivities(intent, 0) } catch (e: Exception) { emptyList() }
        return resolved.mapNotNull { ri ->
            val pkg = ri.activityInfo.packageName; val cls = ri.activityInfo.name
            if (pkg == ctx.packageName && cls.endsWith("SettingsActivity")) null
            else AppInfo("$pkg/$cls", pkg, cls, ri.loadLabel(pm).toString())
        }.distinctBy { it.key }.sortedBy { it.label.lowercase() }
    }

    fun launch(ctx: Context, app: AppInfo): Boolean = try {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(app.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        ctx.startActivity(i); true
    } catch (e: Exception) {
        try { ctx.packageManager.getLaunchIntentForPackage(app.packageName)?.let { it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); ctx.startActivity(it); true } ?: false }
        catch (e2: Exception) { false }
    }

    fun appInfoIntent(app: AppInfo) = Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    fun uninstallIntent(app: AppInfo) = Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun shortcuts(ctx: Context, app: AppInfo): List<ShortcutInfo> = try {
        val la = ctx.getSystemService(LauncherApps::class.java)
        if (la == null || !la.hasShortcutHostPermission()) emptyList()
        else la.getShortcuts(LauncherApps.ShortcutQuery().setPackage(app.packageName)
            .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED),
            Process.myUserHandle()) ?: emptyList()
    } catch (e: Exception) { emptyList() }

    fun launchShortcut(ctx: Context, s: ShortcutInfo): Boolean = try {
        ctx.getSystemService(LauncherApps::class.java)?.startShortcut(s, null, null); true
    } catch (e: Exception) { false }

    // ---- Icon packs (standard ADW/Nova appfilter.xml format) ----
    fun findIconPacks(ctx: Context): List<Pair<String,String>> {
        val pm = ctx.packageManager; val out = mutableListOf<Pair<String,String>>()
        for (action in listOf("org.adw.launcher.THEMES","com.gau.go.launcherex.theme","org.adw.launcher.icons.ACTION_PICK_ICON")) {
            try { pm.queryIntentActivities(Intent(action), 0).forEach { ri ->
                val p = ri.activityInfo.packageName
                if (out.none { it.first == p }) out.add(p to ri.loadLabel(pm).toString())
            } } catch (e: Exception) { }
        }
        // Also scan installed packages exposing appfilter.xml
        try { pm.getInstalledPackages(0).forEach { pi ->
            if (out.none { it.first == pi.packageName }) {
                try {
                    val res = pm.getResourcesForApplication(pi.applicationInfo!!)
                    if (res.getIdentifier("appfilter","xml",pi.packageName) != 0)
                        out.add(pi.packageName to pi.applicationInfo!!.loadLabel(pm).toString())
                } catch (e: Exception) { }
            }
        } } catch (e: Exception) { }
        return out.sortedBy { it.second.lowercase() }
    }

    private var packCachePkg: String? = null
    private var packCache: Map<String,String> = emptyMap()
    fun iconPackMap(ctx: Context, packPkg: String): Map<String,String> {
        if (packPkg.isEmpty()) return emptyMap()
        if (packCachePkg == packPkg) return packCache
        val map = mutableMapOf<String,String>()
        try {
            val res = ctx.packageManager.getResourcesForApplication(packPkg)
            val id = res.getIdentifier("appfilter","xml",packPkg)
            if (id != 0) {
                val parser = res.getXml(id); var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && parser.name == "item") {
                        val comp = parser.getAttributeValue(null,"component") ?: ""
                        val drawable = parser.getAttributeValue(null,"drawable") ?: ""
                        val inner = comp.removePrefix("ComponentInfo{").removeSuffix("}")
                        if (inner.isNotEmpty() && drawable.isNotEmpty()) map[inner] = drawable
                    }
                    event = parser.next()
                }
            }
        } catch (e: Exception) { }
        packCachePkg = packPkg; packCache = map; return map
    }

    fun iconBitmap(ctx: Context, app: AppInfo, iconPack: String, sizePx: Int = 192): ImageBitmap? {
        try {
            if (iconPack.isNotEmpty()) {
                val name = iconPackMap(ctx, iconPack)[app.key]
                if (name != null) {
                    val res = ctx.packageManager.getResourcesForApplication(iconPack)
                    val id = res.getIdentifier(name,"drawable",iconPack)
                    if (id != 0) {
                        @Suppress("DEPRECATION") val d = res.getDrawable(id)
                        if (d != null) return drawableToBitmap(d, sizePx, legacyInsetFraction = 0f).asImageBitmap()
                    }
                }
            }
            val d = ctx.packageManager.getActivityIcon(app.component)
            return drawableToBitmap(d, sizePx).asImageBitmap()
        } catch (e: Exception) { return null }
    }

    /**
     * Render an icon at exactly [size]x[size] with nothing cropped.
     *
     * Adaptive icons: the layers are 108dp with a 72dp masked viewport and a 66dp
     * safe zone. Android expands the layer bounds by getExtraInsetFraction() (25%)
     * on every side internally, so drawing the AdaptiveIconDrawable with expanded
     * bounds zooms it a second time and crops the safe zone — that was the v0.2.0
     * "icons cut off" bug. Instead draw the background/foreground layers ourselves
     * expanded by exactly that fraction, with no system mask, so the 72dp viewport
     * maps 1:1 onto the bitmap and the UI can clip it to the chosen icon shape.
     *
     * Legacy (non-adaptive) system icons are inset by [legacyInsetFraction] so a
     * square icon's artwork is not sliced by a circle/squircle clip. Icon-pack
     * drawables pass 0 because they are already designed full-bleed for their shape.
     * Non-square drawables are fitted, never stretched.
     */
    fun drawableToBitmap(drawable: Drawable, size: Int, legacyInsetFraction: Float = 0.07f): Bitmap {
        val d = drawable.mutate()
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        if (d is AdaptiveIconDrawable) {
            val inset = (size * AdaptiveIconDrawable.getExtraInsetFraction()).toInt()
            listOfNotNull(d.background, d.foreground).forEach { layer ->
                layer.mutate().setBounds(-inset, -inset, size + inset, size + inset)
                layer.draw(canvas)
            }
        } else {
            val inset = (size * legacyInsetFraction).toInt()
            val box = size - inset * 2
            val iw = d.intrinsicWidth; val ih = d.intrinsicHeight
            var w = box; var h = box
            if (iw > 0 && ih > 0 && iw != ih) {
                if (iw > ih) h = (box.toFloat() * ih / iw).toInt().coerceAtLeast(1)
                else w = (box.toFloat() * iw / ih).toInt().coerceAtLeast(1)
            }
            val left = (size - w) / 2; val top = (size - h) / 2
            d.setBounds(left, top, left + w, top + h)
            d.draw(canvas)
        }
        return bmp
    }

    fun searchContacts(ctx: Context, query: String): List<Pair<String,String>> {
        if (query.length < 2) return emptyList()
        val out = mutableListOf<Pair<String,String>>()
        try {
            val uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_FILTER_URI, Uri.encode(query))
            ctx.contentResolver.query(uri, arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME), null, null, null)?.use { c ->
                while (c.moveToNext() && out.size < 5) out.add(c.getString(0) to (c.getString(1) ?: ""))
            }
        } catch (e: SecurityException) { } catch (e: Exception) { }
        return out
    }
}

fun expandNotifications(ctx: Context) {
    try {
        val sb = ctx.getSystemService("statusbar")
        sb?.javaClass?.getMethod("expandNotificationsPanel")?.invoke(sb)
    } catch (e: Exception) { }
}

fun isDefaultLauncher(ctx: Context): Boolean {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val ri = ctx.packageManager.resolveActivity(intent, 0)
    return ri?.activityInfo?.packageName == ctx.packageName
}

fun requestDefaultLauncher(ctx: Context) {
    try {
        val rm = ctx.getSystemService(android.app.role.RoleManager::class.java)
        if (rm != null && rm.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME) && !rm.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)) {
            val i = rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_HOME)
            if (ctx is android.app.Activity) { ctx.startActivityForResult(i, 4242); return }
        }
    } catch (e: Exception) { }
    try { ctx.startActivity(Intent(AndroidSettings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    catch (e: Exception) {
        try { ctx.startActivity(Intent(AndroidSettings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e2: Exception) { }
    }
}
