package com.yoshi507.glasslauncher

import android.Manifest
import android.app.Activity
import android.app.WallpaperManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUpOrCanceled
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    lateinit var widgetHost: AppWidgetHost
    var pendingWidget: AppWidgetProviderInfo? = null
    var pendingWidgetId: Int = -1
    val widgetAdded = mutableStateOf(0)
    var startInSettings = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        widgetHost = AppWidgetHost(this, 1024)
        startInSettings = intent?.action == Intent.ACTION_APPLICATION_PREFERENCES
        setContent { LauncherApp(this) }
    }
    override fun onStart() { super.onStart(); try { widgetHost.startListening() } catch (e: Exception) { } }
    override fun onStop() { try { widgetHost.stopListening() } catch (e: Exception) { }; super.onStop() }
    @Deprecated("widget bind/configure results")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if ((requestCode == 7001 || requestCode == 7002) && pendingWidgetId != -1) {
            if (resultCode == Activity.RESULT_OK) {
                val provider = pendingWidget
                if (requestCode == 7001 && provider?.configure != null) {
                    try {
                        val i = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                            .setComponent(provider.configure).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId)
                        @Suppress("DEPRECATION") startActivityForResult(i, 7002); return
                    } catch (e: Exception) { }
                }
                widgetAdded.value = pendingWidgetId
            } else {
                try { widgetHost.deleteAppWidgetId(pendingWidgetId) } catch (e: Exception) { }
                Toast.makeText(this, "Widget not added", Toast.LENGTH_SHORT).show()
            }
            pendingWidget = null; pendingWidgetId = -1
        }
    }
    fun addWidget(provider: AppWidgetProviderInfo) {
        val manager = AppWidgetManager.getInstance(this)
        val id = widgetHost.allocateAppWidgetId()
        pendingWidget = provider; pendingWidgetId = id
        val bound = try { manager.bindAppWidgetIdIfAllowed(id, provider.provider) } catch (e: Exception) { false }
        if (bound) {
            if (provider.configure != null) {
                try {
                    val i = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                        .setComponent(provider.configure).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    @Suppress("DEPRECATION") startActivityForResult(i, 7002); return
                } catch (e: Exception) { }
            }
            widgetAdded.value = id; pendingWidget = null; pendingWidgetId = -1
        } else {
            try {
                val i = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
                @Suppress("DEPRECATION") startActivityForResult(i, 7001)
            } catch (e: Exception) {
                Toast.makeText(this, "Widget binding not allowed here", Toast.LENGTH_LONG).show()
                try { widgetHost.deleteAppWidgetId(id) } catch (e2: Exception) { }
                pendingWidget = null; pendingWidgetId = -1
            }
        }
    }
}

class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        val host = AppWidgetHost(this, 1025)
        setContent { LauncherApp(null, host, startSettings = true) }
    }
}

fun defaultLayout(apps: List<AppInfo>, settings: Settings): Layout {
    val layout = Layout()
    val wanted = listOf("dialer","phone","messaging","messages","whatsapp","chrome","opera","browser","camera","photos","gallery","settings","clock","calendar","play")
    val picked = mutableListOf<AppInfo>()
    for (w in wanted) apps.firstOrNull { w in it.packageName.lowercase() || w in it.label.lowercase() }
        ?.let { if (it !in picked) picked.add(it) }
    val dockApps = (picked + apps).distinctBy { it.key }.take(settings.dockCount)
    layout.dock.addAll(dockApps.map { HomeItem.AppItem(it.key) })
    val rest = apps.filter { it.key !in dockApps.map { d -> d.key } }
    val perPage = settings.cols * settings.rows
    layout.pages.clear()
    if (rest.isEmpty()) layout.pages.add(mutableListOf())
    rest.chunked(perPage).forEach { chunk -> layout.pages.add(chunk.map { HomeItem.AppItem(it.key) }.toMutableList()) }
    return layout
}

@Composable
fun LauncherApp(activity: MainActivity?, widgetHostOverride: AppWidgetHost? = null, startSettings: Boolean = false) {
    val ctx = LocalContext.current
    val store = remember { Store(ctx) }
    val scope = rememberCoroutineScope()
    val settingsFlow by store.settingsFlow.collectAsState(initial = null)
    val layoutFlow by store.layoutFlow.collectAsState(initial = null)
    var settings by remember { mutableStateOf<Settings?>(null) }
    var layout by remember { mutableStateOf<Layout?>(null) }
    var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var screen by remember { mutableStateOf(if (startSettings || activity?.startInSettings == true) "settings" else "home") }
    var badges by remember { mutableStateOf(BadgeStore.counts) }
    val widgetHost = activity?.widgetHost ?: widgetHostOverride

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { AppRepository.loadApps(ctx) }
        BadgeStore.listener = { badges = BadgeStore.counts }
    }
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                scope.launch { apps = withContext(Dispatchers.IO) { AppRepository.loadApps(ctx) } }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED); addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED); addDataScheme("package")
        }
        try { ctx.registerReceiver(receiver, filter) } catch (e: Exception) { }
        onDispose { try { ctx.unregisterReceiver(receiver) } catch (e: Exception) { }; BadgeStore.listener = null }
    }
    LaunchedEffect(settingsFlow, apps) {
        if (settings == null && settingsFlow != null) settings = settingsFlow
    }
    LaunchedEffect(layoutFlow, apps, settings) {
        if (layout == null && apps.isNotEmpty() && settings != null) {
            val loaded = layoutFlow
            layout = if (loaded != null && (loaded.pages.any { it.isNotEmpty() } || loaded.dock.isNotEmpty())) {
                loaded.prune(apps.map { it.key }.toSet()); loaded
            } else defaultLayout(apps, settings!!)
            scope.launch { store.saveLayout(layout!!) }
        }
    }
    // Widget added callback
    val addedId = activity?.widgetAdded?.value ?: 0
    LaunchedEffect(addedId) {
        if (addedId != 0 && layout != null) {
            layout!!.pages.firstOrNull()?.add(0, HomeItem.WidgetItem(addedId, settings?.cols ?: 4, 2))
            scope.launch { store.saveLayout(layout!!) }
            activity?.widgetAdded?.value = 0
        }
    }

    val s = settings; val l = layout
    val systemDark = isSystemInDarkTheme()
    val dark = when (s?.themeMode) { "DARK" -> true; "LIGHT" -> false; else -> systemDark }
    MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = Color(s?.accent ?: 0xFF0A84FF))
        else lightColorScheme(primary = Color(s?.accent ?: 0xFF0A84FF))) {
        Box(Modifier.fillMaxSize()) {
            if (s != null && s.wallpaperDim > 0f)
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = s.wallpaperDim)))
            if (s == null || l == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Color.White)
                        Spacer(Modifier.height(12.dp)); Text("GlassLauncher", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                fun saveSettings(ns: Settings) { settings = ns; scope.launch { store.saveSettings(ns) } }
                fun saveLayout() { val copy = Layout.fromJson(l.toJson()); layout = copy; scope.launch { store.saveLayout(copy) } }
                fun mutateSettings(block: Settings.() -> Unit) { val ns = Settings.fromJson(s.toJson()); ns.block(); saveSettings(ns) }

                val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
                    if (uri != null) scope.launch(Dispatchers.IO) {
                        try { ctx.contentResolver.openOutputStream(uri)?.use { it.write(JSONObject().put("settings",s.toJson()).put("layout",l.toJson()).toString(2).toByteArray()) }
                            withContext(Dispatchers.Main){ Toast.makeText(ctx,"Backup exported",Toast.LENGTH_SHORT).show() } }
                        catch (e: Exception) { withContext(Dispatchers.Main){ Toast.makeText(ctx,"Export failed",Toast.LENGTH_SHORT).show() } }
                    }
                }
                val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                    if (uri != null) scope.launch(Dispatchers.IO) {
                        try {
                            val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: ""
                            val o = JSONObject(text)
                            val ns = Settings.fromJson(o.getJSONObject("settings"))
                            val nl = Layout.fromJson(o.getJSONObject("layout"))
                            withContext(Dispatchers.Main) { settings = ns; layout = nl }
                            store.saveBoth(ns, nl)
                            withContext(Dispatchers.Main){ Toast.makeText(ctx,"Backup imported",Toast.LENGTH_SHORT).show() }
                        } catch (e: Exception) { withContext(Dispatchers.Main){ Toast.makeText(ctx,"Import failed — not a GlassLauncher backup",Toast.LENGTH_LONG).show() } }
                    }
                }
                val wallpaperLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                    if (uri != null) scope.launch(Dispatchers.IO) {
                        try { ctx.contentResolver.openInputStream(uri)?.use { WallpaperManager.getInstance(ctx).setStream(it) }
                            withContext(Dispatchers.Main){ Toast.makeText(ctx,"Wallpaper set",Toast.LENGTH_SHORT).show() } }
                        catch (e: Exception) { withContext(Dispatchers.Main){ Toast.makeText(ctx,"Could not set wallpaper",Toast.LENGTH_SHORT).show() } }
                    }
                }

                when (screen) {
                    "settings" -> SettingsScreen(s, apps, dark,
                        onChange = { saveSettings(it) }, onClose = { screen = "home" },
                        onExport = { exportLauncher.launch("glasslauncher-backup.json") },
                        onImport = { importLauncher.launch(arrayOf("application/json","text/plain","*/*")) },
                        onPickWallpaper = { wallpaperLauncher.launch("image/*") },
                        onResetLayout = { layout = defaultLayout(apps, s); scope.launch { store.saveLayout(layout!!) }; Toast.makeText(ctx,"Layout reset",Toast.LENGTH_SHORT).show() })
                    else -> HomeScreen(activity, widgetHost, s, l, apps, badges, dark,
                        onSettings = { screen = "settings" },
                        onSaveLayout = { saveLayout() },
                        onMutateSettings = { mutateSettings(it) },
                        onPickWallpaper = { wallpaperLauncher.launch("image/*") })
                }
                if (!s.onboarded && screen == "home") {
                    Onboarding(s, dark, onPreset = { p -> mutateSettings { applyPreset(p) } },
                        onDone = { mutateSettings { onboarded = true } })
                }
            }
        }
    }
}

@Composable
fun Onboarding(settings: Settings, dark: Boolean, onPreset: (Preset) -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=.72f)).padding(24.dp), contentAlignment = Alignment.Center) {
        GlassCard(Modifier.fillMaxWidth(), alpha=.5f, radius=32, dark=true) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("GlassLauncher", color=Color.White, fontSize=30.sp, fontWeight=FontWeight.Bold)
                Text("Apple-style glass out of the box.\nExtremely customisable. No ads, no tracking.", color=Color.White.copy(.8f), textAlign=TextAlign.Center)
                Spacer(Modifier.height(18.dp))
                Text("Pick your look", color=Color.White, fontWeight=FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Presets.all.chunked(2).forEach { row ->
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        row.forEach { p ->
                            FilterChip(selected=settings.presetId==p.id, onClick={onPreset(p)}, label={Text(p.name)},
                                colors=FilterChipDefaults.filterChipColors(labelColor=Color.White, selectedLabelColor=Color.White, selectedContainerColor=Color(settings.accent)))
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Button(onClick={ requestDefaultLauncher(ctx) }, Modifier.fillMaxWidth()) { Text("Set as default launcher") }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick=onDone, Modifier.fillMaxWidth()) { Text("Start using GlassLauncher") }
                Text("Swipe up for apps · long-press anything to customise · long-press empty space for widgets & settings",
                    color=Color.White.copy(.65f), fontSize=12.sp, textAlign=TextAlign.Center, modifier=Modifier.padding(top=12.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    activity: MainActivity?, widgetHost: AppWidgetHost?, settings: Settings, layout: Layout,
    apps: List<AppInfo>, badges: Map<String,Int>, dark: Boolean,
    onSettings: () -> Unit, onSaveLayout: () -> Unit,
    onMutateSettings: (Settings.() -> Unit) -> Unit, onPickWallpaper: () -> Unit
) {
    val ctx = LocalContext.current
    val appsByKey = remember(apps) { apps.associateBy { it.key } }
    var drawerOpen by remember { mutableStateOf(false) }
    var menuApp by remember { mutableStateOf<AppInfo?>(null) }
    var menuFolder by remember { mutableStateOf<HomeItem.FolderItem?>(null) }
    var openFolder by remember { mutableStateOf<HomeItem.FolderItem?>(null) }
    var homeMenu by remember { mutableStateOf(false) }
    var widgetPicker by remember { mutableStateOf(false) }
    var renameApp by remember { mutableStateOf<AppInfo?>(null) }
    var customIconApp by remember { mutableStateOf<AppInfo?>(null) }
    var addToFolderApp by remember { mutableStateOf<AppInfo?>(null) }
    var menuWidget by remember { mutableStateOf<HomeItem.WidgetItem?>(null) }
    val pagerState = rememberPagerState(pageCount = { layout.pages.size.coerceAtLeast(1) })
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(20_000) } }

    val customIconLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val app = customIconApp
        if (uri != null && app != null) {
            try {
                val dir = File(ctx.filesDir, "icons").apply { mkdirs() }
                val dest = File(dir, app.key.hashCode().toString() + ".img")
                ctx.contentResolver.openInputStream(uri)?.use { input -> dest.outputStream().use { input.copyTo(it) } }
                onMutateSettings { customIcons[app.key] = dest.absolutePath }
                Toast.makeText(ctx, "Custom icon set", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) { Toast.makeText(ctx, "Could not set icon", Toast.LENGTH_SHORT).show() }
        }
        customIconApp = null
    }

    fun launch(app: AppInfo) {
        layout.recordLaunch(app.key); onSaveLayout()
        if (!AppRepository.launch(ctx, app)) Toast.makeText(ctx, "Could not open ${app.label}", Toast.LENGTH_SHORT).show()
    }
    fun moveItem(page: Int, index: Int, dx: Int, dy: Int, dock: Boolean = false) {
        val list = if (dock) layout.dock else layout.pages.getOrNull(page) ?: return
        if (index !in list.indices) return
        val cols = if (dock) settings.dockCount else settings.cols
        val target = (index + dy * cols + dx).coerceIn(0, list.lastIndex)
        if (target != index) { val item = list.removeAt(index); list.add(target, item); onSaveLayout() }
    }

    Box(Modifier.fillMaxSize()
        .pointerInput(settings.swipeDownNotifications, settings.doubleTapLock) {
            detectTapGestures(onDoubleTap = {
                if (settings.doubleTapLock && !LockBridge.lock())
                    Toast.makeText(ctx, "Enable GlassLauncher accessibility to lock on double-tap", Toast.LENGTH_LONG).show()
            })
        }
        .pointerInput(settings.swipeDownNotifications) {
            // Observe (don't consume) vertical swipes anywhere on home, incl. over the grid
            awaitPointerEventScope {
                while (true) {
                    val down = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        .changes.firstOrNull { it.changedToDown() } ?: continue
                    val startY = down.position.y; var lastY = startY; var up = false
                    while (!up) {
                        val ev = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        lastY = ch.position.y
                        if (ch.changedToUpOrCanceled()) up = true
                    }
                    val dy = lastY - startY
                    if (dy < -160f) drawerOpen = true
                    else if (dy > 220f && settings.swipeDownNotifications) expandNotifications(ctx)
                }
            }
        }
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            if (settings.showClock) ClockHeader(settings, now)
            if (settings.showSearchBar && settings.searchStyle == "top")
                SearchPill(settings) { drawerOpen = true }
            Box(Modifier.weight(1f)
                .pointerInput(settings.swipeDownNotifications) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = {
                            if (total < -140f) drawerOpen = true
                            else if (total > 140f && settings.swipeDownNotifications) expandNotifications(ctx)
                        },
                        onVerticalDrag = { change, amount -> total += amount; if (kotlin.math.abs(total) > 30f) change.consume() }
                    )
                }
            ) {
                HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    val items = layout.pages.getOrNull(page) ?: emptyList()
                    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
                        // Widgets row(s) first
                        items.filterIsInstance<HomeItem.WidgetItem>().forEach { w ->
                            WidgetView(widgetHost, w, settings, onLongClick = { menuWidget = w })
                            Spacer(Modifier.height(10.dp))
                        }
                        val gridItems = items.filter { it !is HomeItem.WidgetItem }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(settings.cols),
                            modifier = Modifier.fillMaxSize()
                                .combinedClickable(onClick = {}, onLongClick = { homeMenu = true }),
                            contentPadding = PaddingValues(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            itemsIndexed(gridItems) { index, item ->
                                when (item) {
                                    is HomeItem.AppItem -> appsByKey[item.key]?.let { app ->
                                        AppCell(app, settings, badges[app.packageName] ?: 0, dark,
                                            onClick = { launch(app) }, onLongClick = { menuApp = app },
                                            onDragCells = { dx, dy -> moveItem(page, items.indexOf(item), dx, dy) })
                                    }
                                    is HomeItem.FolderItem -> FolderCell(item, appsByKey, settings, dark,
                                        onClick = { openFolder = item }, onLongClick = { menuFolder = item },
                                        onDragCells = { dx, dy -> moveItem(page, items.indexOf(item), dx, dy) })
                                    is HomeItem.WidgetItem -> { }
                                }
                            }
                        }
                    }
                }
            }
            // Page dots
            if (layout.pages.size > 1) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.Center) {
                layout.pages.indices.forEach { i ->
                    Box(Modifier.padding(horizontal=3.dp).size(if (i==pagerState.currentPage)8.dp else 6.dp)
                        .clip(CircleShape).background(Color.White.copy(alpha=if(i==pagerState.currentPage).95f else .45f)))
                }
            }
            if (settings.showSearchBar && settings.searchStyle != "top")
                SearchPill(settings) { drawerOpen = true }
            // Dock
            GlassCard(Modifier.fillMaxWidth().padding(horizontal=14.dp, vertical=10.dp),
                alpha=settings.dockAlpha, radius=settings.dockRadius, dark=dark) {
                Row(Modifier.fillMaxWidth().padding(horizontal=8.dp, vertical=8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly) {
                    layout.dock.take(settings.dockCount).forEachIndexed { index, item ->
                        when (item) {
                            is HomeItem.AppItem -> appsByKey[item.key]?.let { app ->
                                AppCell(app, settings, badges[app.packageName] ?: 0, dark,
                                    showLabel = settings.dockLabels,
                                    onClick = { launch(app) }, onLongClick = { menuApp = app },
                                    onDragCells = { dx, _ -> moveItem(0, index, dx, 0, dock=true) })
                            }
                            is HomeItem.FolderItem -> FolderCell(item, appsByKey, settings, dark,
                                onClick={openFolder=item}, onLongClick={menuFolder=item})
                            is HomeItem.WidgetItem -> { }
                        }
                    }
                }
            }
        }

        if (drawerOpen) Drawer(settings, layout, apps, badges, dark,
            onClose = { drawerOpen = false },
            onLaunch = { drawerOpen = false; launch(it) },
            onLongClick = { menuApp = it },
            onSettings = { drawerOpen = false; onSettings() })

        openFolder?.let { folder ->
            FolderOverlay(folder, appsByKey, settings, dark,
                onClose = { openFolder = null },
                onLaunch = { openFolder = null; launch(it) },
                onRemoveApp = { app -> folder.apps.remove(app.key); onSaveLayout() },
                onRename = { name -> folder.name = name; onSaveLayout() })
        }
    }

    // ---- Menus & dialogs ----
    menuApp?.let { app ->
        AppMenu(app, settings, inDock = layout.dock.any { it is HomeItem.AppItem && it.key == app.key },
            onDismiss = { menuApp = null },
            onLaunch = { menuApp=null; launch(app) },
            onAddHome = { layout.pages.firstOrNull()?.add(HomeItem.AppItem(app.key)); onSaveLayout(); menuApp=null; Toast.makeText(ctx,"Added to home",Toast.LENGTH_SHORT).show() },
            onAddDock = { if (layout.dock.size >= settings.dockCount) layout.dock.removeAt(layout.dock.lastIndex)
                layout.dock.add(HomeItem.AppItem(app.key)); onSaveLayout(); menuApp=null },
            onRemoveHome = { layout.pages.forEach { p -> p.removeAll { it is HomeItem.AppItem && it.key==app.key } }
                layout.dock.removeAll { it is HomeItem.AppItem && it.key==app.key }; onSaveLayout(); menuApp=null },
            onCreateFolder = { layout.pages.firstOrNull()?.add(HomeItem.FolderItem("Folder", mutableListOf(app.key)))
                layout.pages.forEach { p -> p.removeAll { it is HomeItem.AppItem && it.key==app.key && p !== layout.pages.firstOrNull() } }
                onSaveLayout(); menuApp=null },
            onAddToFolder = { addToFolderApp = app; menuApp = null },
            onRename = { renameApp = app; menuApp = null },
            onCustomIcon = { customIconApp = app; menuApp = null; customIconLauncher.launch("image/*") },
            onHide = { onMutateSettings { hiddenApps.add(app.key) }; menuApp=null; Toast.makeText(ctx,"Hidden — unhide in Settings",Toast.LENGTH_SHORT).show() },
            onInfo = { menuApp=null; try{ctx.startActivity(AppRepository.appInfoIntent(app))}catch(e:Exception){} },
            onUninstall = { menuApp=null; try{ctx.startActivity(AppRepository.uninstallIntent(app))}catch(e:Exception){} },
            onShortcut = { s -> menuApp=null; AppRepository.launchShortcut(ctx,s) })
    }
    menuFolder?.let { folder ->
        AlertDialog(onDismissRequest={menuFolder=null}, title={Text(folder.name)},
            text={ Column {
                MenuRow("Open") { openFolder=folder; menuFolder=null }
                MenuRow("Add app to folder") { addToFolderApp = null; menuFolder=null; openFolder=folder }
                MenuRow("Remove folder (apps stay installed)") {
                    layout.pages.forEach { it.remove(folder) }; layout.dock.remove(folder); onSaveLayout(); menuFolder=null }
            } }, confirmButton={ TextButton(onClick={menuFolder=null}){Text("Close")} })
    }
    menuWidget?.let { w ->
        AlertDialog(onDismissRequest={menuWidget=null}, title={Text("Widget")},
            text={ Column {
                MenuRow("Wider") { w.spanX=(w.spanX+1).coerceAtMost(settings.cols); onSaveLayout(); menuWidget=null }
                MenuRow("Narrower") { w.spanX=(w.spanX-1).coerceAtLeast(1); onSaveLayout(); menuWidget=null }
                MenuRow("Taller") { w.spanY=(w.spanY+1).coerceAtMost(4); onSaveLayout(); menuWidget=null }
                MenuRow("Shorter") { w.spanY=(w.spanY-1).coerceAtLeast(1); onSaveLayout(); menuWidget=null }
                MenuRow("Remove widget") { layout.pages.forEach{it.remove(w)}
                    try{widgetHost?.deleteAppWidgetId(w.widgetId)}catch(e:Exception){}
                    onSaveLayout(); menuWidget=null }
            } }, confirmButton={ TextButton(onClick={menuWidget=null}){Text("Close")} })
    }
    if (homeMenu) {
        AlertDialog(onDismissRequest={homeMenu=false}, title={Text("Home screen")},
            text={ Column {
                MenuRow("Add widget") { homeMenu=false; widgetPicker=true }
                MenuRow("Add page") { layout.pages.add(mutableListOf()); onSaveLayout(); homeMenu=false }
                MenuRow("Wallpaper") { homeMenu=false; onPickWallpaper() }
                MenuRow(if(settings.lockLayout)"Unlock layout" else "Lock layout") { onMutateSettings{lockLayout=!lockLayout}; homeMenu=false }
                MenuRow("Presets & customisation") { homeMenu=false; onSettings() }
                MenuRow("Launcher settings") { homeMenu=false; onSettings() }
            } }, confirmButton={ TextButton(onClick={homeMenu=false}){Text("Close")} })
    }
    if (widgetPicker) WidgetPicker(onDismiss={widgetPicker=false}, onPick={ provider ->
        widgetPicker=false
        if (activity != null) activity.addWidget(provider)
        else Toast.makeText(ctx,"Open GlassLauncher home to add widgets",Toast.LENGTH_LONG).show()
    })
    renameApp?.let { app ->
        var name by remember(app.key) { mutableStateOf(settings.renamedApps[app.key] ?: app.label) }
        AlertDialog(onDismissRequest={renameApp=null}, title={Text("Rename app")},
            text={ OutlinedTextField(name,{name=it},singleLine=true,label={Text("Name")}) },
            confirmButton={ TextButton(onClick={ onMutateSettings{ if(name.isBlank()||name==app.label) renamedApps.remove(app.key) else renamedApps[app.key]=name }; renameApp=null }){Text("Save")} },
            dismissButton={ TextButton(onClick={renameApp=null}){Text("Cancel")} })
    }
    addToFolderApp?.let { app ->
        val folders = layout.pages.flatten().filterIsInstance<HomeItem.FolderItem>() + layout.dock.filterIsInstance<HomeItem.FolderItem>()
        AlertDialog(onDismissRequest={addToFolderApp=null}, title={Text("Add to folder")},
            text={ Column(Modifier.verticalScroll(rememberScrollState())) {
                if (folders.isEmpty()) Text("No folders yet — long-press an app and choose Create folder.")
                folders.forEach { f -> MenuRow(f.name) { if(app.key !in f.apps) f.apps.add(app.key); onSaveLayout(); addToFolderApp=null } }
            } }, confirmButton={ TextButton(onClick={addToFolderApp=null}){Text("Close")} })
    }
}

@Composable fun MenuRow(text: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick=onClick).padding(vertical=12.dp)) { Text(text, fontSize=16.sp) }
}

@Composable
fun ClockHeader(settings: Settings, now: Date) {
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
    val date = SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(now)
    Column(Modifier.fillMaxWidth().padding(horizontal=22.dp, vertical=10.dp)) {
        when (settings.clockStyle) {
            "minimal" -> Text("$time · $date", color=Color.White, fontSize=15.sp, fontWeight=FontWeight.Medium)
            "glance" -> { Text(date, color=Color.White.copy(.9f), fontSize=16.sp, fontWeight=FontWeight.Medium)
                Text(time, color=Color.White.copy(.75f), fontSize=14.sp) }
            "samsung" -> { Text(time, color=Color.White, fontSize=44.sp, fontWeight=FontWeight.Light)
                Text(date, color=Color.White.copy(.85f), fontSize=15.sp) }
            else -> { Text(date, color=Color.White.copy(.9f), fontSize=16.sp, fontWeight=FontWeight.SemiBold)
                Text(time, color=Color.White, fontSize=64.sp, fontWeight=FontWeight.Bold) }
        }
    }
}

@Composable
fun SearchPill(settings: Settings, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(horizontal=42.dp, vertical=6.dp)
        .clip(RoundedCornerShape(50)).background(Color.White.copy(alpha=.32f))
        .border(.7.dp, Color.White.copy(.35f), RoundedCornerShape(50))
        .clickable(onClick=onClick).padding(vertical=9.dp), contentAlignment=Alignment.Center) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Icon(Icons.Default.Search, null, tint=Color.White, modifier=Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp)); Text("Search", color=Color.White, fontSize=14.sp)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WidgetView(host: AppWidgetHost?, item: HomeItem.WidgetItem, settings: Settings, onLongClick: () -> Unit) {
    val ctx = LocalContext.current
    val height = (item.spanY * 84).dp
    Box(Modifier.fillMaxWidth().height(height)
        .clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha=.22f))
        .combinedClickable(onClick={}, onLongClick=onLongClick)) {
        if (host != null) {
            AndroidView(factory = { c ->
                val manager = AppWidgetManager.getInstance(c)
                val info = manager.getAppWidgetInfo(item.widgetId)
                if (info != null) host.createView(c, item.widgetId, info).apply {
                    setAppWidget(item.widgetId, info)
                    updateAppWidgetSize(null, 200, item.spanY*80, 400, item.spanY*90)
                } else android.widget.TextView(c).apply { text = "Widget unavailable — long-press to remove"; setTextColor(android.graphics.Color.WHITE) }
            }, modifier = Modifier.fillMaxSize())
        } else Text("Widget", color=Color.White, modifier=Modifier.align(Alignment.Center))
    }
}

@Composable
fun WidgetPicker(onDismiss: () -> Unit, onPick: (AppWidgetProviderInfo) -> Unit) {
    val ctx = LocalContext.current
    val providers = remember { try { AppWidgetManager.getInstance(ctx).installedProviders
        .sortedBy { it.loadLabel(ctx.packageManager).lowercase() } } catch(e:Exception){ emptyList() } }
    var query by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest=onDismiss, title={Text("Add widget")},
        text={ Column {
            OutlinedTextField(query,{query=it},placeholder={Text("Search widgets")},singleLine=true)
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.height(420.dp)) {
                val filtered = providers.filter { query.isBlank() || it.loadLabel(ctx.packageManager).lowercase().contains(query.lowercase()) }
                items(filtered.size) { i ->
                    val p = filtered[i]
                    Row(Modifier.fillMaxWidth().clickable{onPick(p)}.padding(vertical=10.dp)) {
                        Column { Text(p.loadLabel(ctx.packageManager), fontWeight=FontWeight.Medium)
                            Text(p.provider.packageName, fontSize=12.sp, color=Color.Gray) }
                    }
                }
            }
        } }, confirmButton={ TextButton(onClick=onDismiss){Text("Close")} })
}

@Composable
fun Drawer(settings: Settings, layout: Layout, apps: List<AppInfo>, badges: Map<String,Int>, dark: Boolean,
           onClose: () -> Unit, onLaunch: (AppInfo) -> Unit, onLongClick: (AppInfo) -> Unit, onSettings: () -> Unit) {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf("All") }
    val visible = apps.filter { it.key !in settings.hiddenApps }
    val categories = listOf("All","Frequent","Recent") + visible.map { categoryFor(it.packageName, it.label) }.distinct().sorted()
    var contacts by remember { mutableStateOf<List<Pair<String,String>>>(emptyList()) }
    LaunchedEffect(query) {
        contacts = if (query.length >= 2) withContext(Dispatchers.IO) { AppRepository.searchContacts(ctx, query) } else emptyList()
    }
    val shown = remember(query, tab, visible, layout) {
        val base = when (tab) {
            "Frequent" -> visible.sortedByDescending { layout.launchCounts[it.key] ?: 0 }
            "Recent" -> layout.recent.mapNotNull { k -> visible.firstOrNull { it.key == k } }
            "All" -> visible
            else -> visible.filter { categoryFor(it.packageName, it.label) == tab }
        }
        if (query.isBlank()) base else {
            val pairs = searchApps(query, base.map { it.key to (settings.renamedApps[it.key] ?: it.label) })
            pairs.mapNotNull { p -> base.firstOrNull { it.key == p.first } }
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=.55f))
        .pointerInput(Unit){ detectVerticalDragGestures(onDragEnd={}, onVerticalDrag={c,a-> if(a>40f){onClose();c.consume()} }) }) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal=16.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically, modifier=Modifier.padding(top=10.dp)) {
                OutlinedTextField(query,{query=it},Modifier.weight(1f),placeholder={Text("Search apps, contacts, web…")},
                    leadingIcon={Icon(Icons.Default.Search,null,tint=Color.White)},singleLine=true,
                    shape=RoundedCornerShape(50),
                    colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Color.White,unfocusedTextColor=Color.White,
                        focusedContainerColor=Color.White.copy(.18f),unfocusedContainerColor=Color.White.copy(.18f),
                        focusedBorderColor=Color.White.copy(.4f),unfocusedBorderColor=Color.Transparent))
                IconButton(onClick=onSettings){ Icon(Icons.Default.Settings,"Settings",tint=Color.White) }
                IconButton(onClick=onClose){ Icon(Icons.Default.Close,"Close",tint=Color.White) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical=10.dp), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                categories.forEach { c -> FilterChip(selected=tab==c,onClick={tab=c},label={Text(c)},colors=FilterChipDefaults.filterChipColors(labelColor=Color.White,selectedLabelColor=Color.White,selectedContainerColor=Color(settings.accent))) }
            }
            if (query.isNotBlank()) {
                Column {
                    contacts.forEach { (id,name) ->
                        Row(Modifier.fillMaxWidth().clickable{
                            try{ctx.startActivity(Intent(Intent.ACTION_VIEW,Uri.withAppendedPath(android.provider.ContactsContract.Contacts.CONTENT_URI,id)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}catch(e:Exception){}
                        }.padding(10.dp), verticalAlignment=Alignment.CenterVertically){
                            Icon(Icons.Default.Person,null,tint=Color.White); Spacer(Modifier.width(10.dp)); Text(name,color=Color.White) }
                    }
                    if (ContextCompat.checkSelfPermission(ctx,Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED) {
                        val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){ }
                        TextButton(onClick={permLauncher.launch(Manifest.permission.READ_CONTACTS)}){Text("Allow contacts in search",color=Color.White)}
                    }
                    Row(Modifier.fillMaxWidth().clickable{
                        try{ctx.startActivity(Intent(Intent.ACTION_WEB_SEARCH).putExtra(android.app.SearchManager.QUERY,query).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
                        catch(e:Exception){ try{ctx.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://duckduckgo.com/?q="+URLEncoder.encode(query,"UTF-8"))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}catch(e2:Exception){} }
                    }.padding(10.dp), verticalAlignment=Alignment.CenterVertically){
                        Icon(Icons.Default.Search,null,tint=Color.White); Spacer(Modifier.width(10.dp)); Text("Search web for “$query”",color=Color.White) }
                    if ("settings preset wallpaper icon gesture backup".split(" ").any{it.startsWith(query.lowercase())||query.lowercase().startsWith(it)})
                        Row(Modifier.fillMaxWidth().clickable{onSettings()}.padding(10.dp), verticalAlignment=Alignment.CenterVertically){
                            Icon(Icons.Default.Settings,null,tint=Color.White); Spacer(Modifier.width(10.dp)); Text("GlassLauncher settings",color=Color.White) }
                }
            }
            LazyVerticalGrid(columns=GridCells.Fixed(settings.cols), modifier=Modifier.weight(1f),
                contentPadding=PaddingValues(vertical=10.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                items(shown, key={it.key}) { app ->
                    AppCell(app,settings,badges[app.packageName]?:0,dark,onClick={onLaunch(app)},onLongClick={onLongClick(app)})
                }
            }
            Text("${shown.size} apps · long-press to add, hide, rename or customise",color=Color.White.copy(.6f),fontSize=12.sp,
                modifier=Modifier.fillMaxWidth().padding(bottom=10.dp),textAlign=TextAlign.Center)
        }
    }
}

@Composable
fun FolderOverlay(folder: HomeItem.FolderItem, appsByKey: Map<String,AppInfo>, settings: Settings, dark: Boolean,
                  onClose: () -> Unit, onLaunch: (AppInfo) -> Unit, onRemoveApp: (AppInfo) -> Unit, onRename: (String) -> Unit) {
    var name by remember(folder) { mutableStateOf(folder.name) }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=.6f)).clickable(onClick=onClose).padding(28.dp),
        contentAlignment=Alignment.Center) {
        GlassCard(Modifier.fillMaxWidth(),alpha=.55f,radius=32,dark=true) {
            Column(Modifier.padding(20.dp).clickable(enabled=false){}) {
                OutlinedTextField(name,{name=it;onRename(it)},singleLine=true,label={Text("Folder name")},
                    colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Color.White,unfocusedTextColor=Color.White))
                Spacer(Modifier.height(14.dp))
                val folderApps = folder.apps.mapNotNull { appsByKey[it] }
                if (folderApps.isEmpty()) Text("Empty folder. Long-press an app → Add to folder.",color=Color.White.copy(.8f))
                LazyVerticalGrid(columns=GridCells.Fixed(4), modifier=Modifier.heightIn(max=420.dp)) {
                    items(folderApps,key={it.key}) { app ->
                        AppCell(app,settings,0,dark,onClick={onLaunch(app)},onLongClick={onRemoveApp(app)})
                    }
                }
                Text("Long-press an app here to remove it from the folder",color=Color.White.copy(.6f),fontSize=12.sp)
                TextButton(onClick=onClose){Text("Done")}
            }
        }
    }
}

@Composable
fun AppMenu(app: AppInfo, settings: Settings, inDock: Boolean, onDismiss: () -> Unit,
            onLaunch: () -> Unit, onAddHome: () -> Unit, onAddDock: () -> Unit, onRemoveHome: () -> Unit,
            onCreateFolder: () -> Unit, onAddToFolder: () -> Unit, onRename: () -> Unit, onCustomIcon: () -> Unit,
            onHide: () -> Unit, onInfo: () -> Unit, onUninstall: () -> Unit,
            onShortcut: (android.content.pm.ShortcutInfo) -> Unit) {
    val ctx = LocalContext.current
    val shortcuts = remember(app.key) { AppRepository.shortcuts(ctx, app) }
    AlertDialog(onDismissRequest=onDismiss, title={Text(settings.renamedApps[app.key] ?: app.label)},
        text={ Column(Modifier.verticalScroll(rememberScrollState())) {
            shortcuts.forEach { s -> MenuRow(s.shortLabel?.toString() ?: "Shortcut") { onShortcut(s) } }
            if (shortcuts.isNotEmpty()) HorizontalDivider()
            MenuRow("Open") { onLaunch() }
            MenuRow("Add to home screen") { onAddHome() }
            MenuRow(if(inDock)"Move to end of dock" else "Add to dock") { onAddDock() }
            MenuRow("Create folder with this app") { onCreateFolder() }
            MenuRow("Add to folder…") { onAddToFolder() }
            MenuRow("Remove from home/dock") { onRemoveHome() }
            MenuRow("Rename") { onRename() }
            MenuRow("Custom icon from image") { onCustomIcon() }
            MenuRow("Hide app") { onHide() }
            MenuRow("App info") { onInfo() }
            MenuRow("Uninstall") { onUninstall() }
        } }, confirmButton={ TextButton(onClick=onDismiss){Text("Close")} })
}
