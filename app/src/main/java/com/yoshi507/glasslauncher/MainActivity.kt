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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
    var startPreset: String? = null
    var startOpen: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        widgetHost = AppWidgetHost(this, 1024)
        startInSettings = intent?.action == Intent.ACTION_APPLICATION_PREFERENCES
        startPreset = intent?.getStringExtra("preset")
        startOpen = intent?.getStringExtra("open")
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
    val dockKeys = dockApps.map { it.key }.toSet()
    val rest = apps.filter { it.key !in dockKeys }
    layout.pages.clear()
    if (settings.homeMode == "allApps") {
        // iPhone / ColorOS standard mode: every app lives on the home pages.
        val perPage = (settings.cols * settings.rows).coerceAtLeast(1)
        if (rest.isEmpty()) layout.pages.add(mutableListOf())
        rest.chunked(perPage).forEach { chunk -> layout.pages.add(chunk.map { HomeItem.AppItem(it.key) }.toMutableList()) }
    } else {
        // Samsung / Pixel / HyperOS / OxygenOS / ColorOS drawer mode:
        // only favourites on Home, everything else behind swipe-up.
        val favourites = (picked.filter { it.key !in dockKeys } + rest).distinctBy { it.key }
            .take((settings.cols * 2).coerceAtMost(10))
        layout.pages.add(favourites.map { HomeItem.AppItem(it.key) }.toMutableList())
    }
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

                // Deep link: glasslauncher --es preset samsung --es open drawer
                val startPreset = activity?.startPreset
                LaunchedEffect(startPreset, apps) {
                    if (startPreset != null && apps.isNotEmpty()) {
                        val preset = Presets.byId(startPreset)
                        val ns = Settings.fromJson(s.toJson()); ns.applyPreset(preset); ns.onboarded = true
                        val nl = defaultLayout(apps, ns)
                        settings = ns; layout = nl; store.saveBoth(ns, nl)
                        activity?.startPreset = null
                    }
                }
                when (screen) {
                    "settings" -> SettingsScreen(s, apps, dark,
                        onChange = { saveSettings(it) }, onClose = { screen = "home" },
                        onExport = { exportLauncher.launch("glasslauncher-backup.json") },
                        onImport = { importLauncher.launch(arrayOf("application/json","text/plain","*/*")) },
                        onPickWallpaper = { wallpaperLauncher.launch("image/*") },
                        onResetLayout = { layout = defaultLayout(apps, s); scope.launch { store.saveLayout(layout!!) }; Toast.makeText(ctx,"Layout reset",Toast.LENGTH_SHORT).show() },
                        onApplyPresetLayout = { preset ->
                            val ns = Settings.fromJson(s.toJson()); ns.applyPreset(preset)
                            val nl = defaultLayout(apps, ns)
                            settings = ns; layout = nl; scope.launch { store.saveBoth(ns, nl) }
                            Toast.makeText(ctx,"${preset.name} home layout applied",Toast.LENGTH_SHORT).show()
                        })
                    else -> HomeScreen(activity, widgetHost, s, l, apps, badges, dark,
                        onSettings = { screen = "settings" },
                        onSaveLayout = { saveLayout() },
                        onMutateSettings = { mutateSettings(it) },
                        onPickWallpaper = { wallpaperLauncher.launch("image/*") },
                        startOpen = activity?.startOpen)
                }
                if (!s.onboarded && screen == "home") {
                    Onboarding(s, dark, onPreset = { p ->
                        val ns = Settings.fromJson(s.toJson()); ns.applyPreset(p)
                        val nl = defaultLayout(apps, ns)
                        settings = ns; layout = nl; scope.launch { store.saveBoth(ns, nl) }
                    },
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
        Box(Modifier.fillMaxWidth().heightIn(max=640.dp).clip(RoundedCornerShape(32.dp))
            .background(Color(0xFF1C1C22).copy(alpha=.94f))
            .border(.7.dp, Color.White.copy(alpha=.25f), RoundedCornerShape(32.dp))) {
            Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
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
                Text(Presets.byId(settings.presetId).behaviour,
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
    onMutateSettings: (Settings.() -> Unit) -> Unit, onPickWallpaper: () -> Unit,
    startOpen: String? = null
) {
    val ctx = LocalContext.current
    val appsByKey = remember(apps) { apps.associateBy { it.key } }
    var drawerOpen by remember { mutableStateOf(false) }
    var drawerMode by remember { mutableStateOf(settings.appAccess) }
    var editMode by remember { mutableStateOf(false) }
    var menuAnchor by remember { mutableStateOf(Offset.Zero) }
    var menuApp by remember { mutableStateOf<AppInfo?>(null) }
    var menuFolder by remember { mutableStateOf<HomeItem.FolderItem?>(null) }
    var openFolder by remember { mutableStateOf<HomeItem.FolderItem?>(null) }
    var homeMenu by remember { mutableStateOf(false) }
    var widgetPicker by remember { mutableStateOf(false) }
    var renameApp by remember { mutableStateOf<AppInfo?>(null) }
    var customIconApp by remember { mutableStateOf<AppInfo?>(null) }
    var addToFolderApp by remember { mutableStateOf<AppInfo?>(null) }
    var menuWidget by remember { mutableStateOf<HomeItem.WidgetItem?>(null) }
    val hasLibrary = settings.extraPanel == "library"
    val hasShelf = settings.extraPanel == "shelf"
    val pageOffset = if (hasShelf) 1 else 0
    val totalPages = layout.pages.size.coerceAtLeast(1) + pageOffset + if (hasLibrary) 1 else 0
    val pagerState = rememberPagerState(
        initialPage = when (startOpen) {
            "library" -> (totalPages - 1).coerceAtLeast(0)
            "shelf" -> 0
            else -> pageOffset
        },
        pageCount = { totalPages })
    LaunchedEffect(startOpen, apps) {
        when (startOpen) {
            "drawer" -> { drawerMode = settings.appAccess; drawerOpen = true }
            "spotlight" -> { drawerMode = "spotlight"; drawerOpen = true }
            "menu" -> apps.firstOrNull()?.let { menuApp = it }
        }
    }
    LaunchedEffect(settings.presetId, startOpen, totalPages) {
        val target = when (startOpen) {
            "library" -> (totalPages - 1).coerceAtLeast(0)
            "shelf" -> 0
            else -> pageOffset
        }
        if (pagerState.currentPage != target) try { pagerState.scrollToPage(target) } catch (e: Exception) { }
    }
    fun openApps() { drawerMode = settings.appAccess; drawerOpen = true }
    fun openSpotlight() { drawerMode = "spotlight"; drawerOpen = true }
    fun swipeUp() { if (settings.swipeUpAction == "drawer") openApps() }
    fun swipeDown() {
        when {
            settings.swipeDownAction == "spotlight" -> openSpotlight()
            settings.swipeDownNotifications -> expandNotifications(ctx)
        }
    }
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
                        if (!ch.pressed) up = true
                    }
                    val dy = lastY - startY
                    if (dy < -160f) swipeUp()
                    else if (dy > 220f) swipeDown()
                }
            }
        }
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            if (settings.showClock) ClockHeader(settings, now)
            if (editMode) Row(Modifier.fillMaxWidth().padding(horizontal=18.dp, vertical=6.dp),
                horizontalArrangement = Arrangement.End) {
                Button(onClick = { editMode = false }) { Text("Done") }
            }
            Box(Modifier.weight(1f)
                .pointerInput(settings.swipeDownNotifications) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = {
                            if (total < -140f) swipeUp()
                            else if (total > 140f) swipeDown()
                        },
                        onVerticalDrag = { change, amount -> total += amount; if (kotlin.math.abs(total) > 30f) change.consume() }
                    )
                }
            ) {
                HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { pagerPage ->
                    if (hasShelf && pagerPage == 0) {
                        ShelfPanel(settings, layout, apps, badges, dark, now,
                            onLaunch = { launch(it) },
                            onLongClickAt = { app, at -> menuAnchor = at; menuApp = app },
                            onSettings = onSettings, onWidgets = { widgetPicker = true },
                            onWallpaper = onPickWallpaper)
                        return@HorizontalPager
                    }
                    if (hasLibrary && pagerPage == totalPages - 1) {
                        AppLibrary(settings, layout, apps, badges, dark,
                            onLaunch = { launch(it) },
                            onLongClickAt = { app, at -> menuAnchor = at; menuApp = app })
                        return@HorizontalPager
                    }
                    val page = pagerPage - pageOffset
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
                                            onDragCells = { dx, dy -> moveItem(page, items.indexOf(item), dx, dy) },
                                            onLongClickAt = { at -> menuAnchor = at; menuApp = app },
                                            editMode = editMode,
                                            onRemoveFromHome = {
                                                layout.pages.forEach { pg -> pg.removeAll { it is HomeItem.AppItem && it.key == app.key } }
                                                onSaveLayout()
                                            })
                                    }
                                    is HomeItem.FolderItem -> FolderCell(item, appsByKey, settings, dark,
                                        onClick = { openFolder = item }, onLongClick = { menuFolder = item },
                                        onDragCells = { dx, dy -> moveItem(page, items.indexOf(item), dx, dy) },
                                        onLongClickAt = { at -> menuAnchor = at; menuFolder = item })
                                    is HomeItem.WidgetItem -> { }
                                }
                            }
                        }
                    }
                }
            }
            // Page dots
            if (totalPages > 1) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                for (i in 0 until totalPages) {
                    val isPanel = (hasShelf && i == 0) || (hasLibrary && i == totalPages - 1)
                    Box(Modifier.padding(horizontal=3.dp)
                        .size(if (i==pagerState.currentPage)8.dp else 6.dp)
                        .clip(if (isPanel) RoundedCornerShape(2.dp) else CircleShape)
                        .background(Color.White.copy(alpha=if(i==pagerState.currentPage).95f else .45f)))
                }
            }
            if (settings.showSearchBar) when (settings.searchPlacement) {
                "homePill" -> SearchPill(settings) { openSpotlight() }
                "bottomBar" -> PixelSearchBar()
                else -> { }
            }
            // Dock
            GlassCard(Modifier.fillMaxWidth().padding(horizontal=14.dp, vertical=10.dp),
                alpha=settings.dockAlpha, radius=settings.dockRadius, dark=dark) {
                Row(Modifier.fillMaxWidth().padding(horizontal=8.dp, vertical=8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly) {
                    layout.dock.take(settings.dockCount).forEachIndexed { index, item ->
                        when (item) {
                            is HomeItem.AppItem -> appsByKey[item.key]?.let { app ->
                                AppCell(app, settings, badges[app.packageName] ?: 0, dark,
                                    showLabel = settings.dockLabels, isDock = true,
                                    onClick = { launch(app) }, onLongClick = { menuApp = app },
                                    onDragCells = { dx, _ -> moveItem(0, index, dx, 0, dock=true) },
                                    onLongClickAt = { at -> menuAnchor = at; menuApp = app })
                            }
                            is HomeItem.FolderItem -> FolderCell(item, appsByKey, settings, dark, isDock = true,
                                onClick={openFolder=item}, onLongClick={menuFolder=item},
                                onLongClickAt={ at -> menuAnchor = at; menuFolder = item })
                            is HomeItem.WidgetItem -> { }
                        }
                    }
                }
            }
        }

        if (drawerOpen) Drawer(settings, layout, apps, badges, dark, mode = if (drawerMode == "spotlight") "spotlight" else settings.appAccess,
            onClose = { drawerOpen = false },
            onLaunch = { drawerOpen = false; launch(it) },
            onLongClick = { menuApp = it },
            onLongClickAt = { app, at -> menuAnchor = at; menuApp = app },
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
        AppMenu(app, settings, anchor = menuAnchor,
            inDock = layout.dock.any { it is HomeItem.AppItem && it.key == app.key },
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
        CompactMenuDialog(title = folder.name, anchor = menuAnchor, onDismiss = { menuFolder = null }) {
            MenuRow("Open") { openFolder=folder; menuFolder=null }
            MenuRow("Add app to folder") { addToFolderApp = null; menuFolder=null; openFolder=folder }
            MenuRow("Remove folder (apps stay installed)") {
                layout.pages.forEach { it.remove(folder) }; layout.dock.remove(folder); onSaveLayout(); menuFolder=null }
        }
    }
    menuWidget?.let { w ->
        CompactMenuDialog(title = "Widget", anchor = Offset.Zero, onDismiss = { menuWidget = null }) {
            MenuRow("Wider") { w.spanX=(w.spanX+1).coerceAtMost(settings.cols); onSaveLayout(); menuWidget=null }
            MenuRow("Narrower") { w.spanX=(w.spanX-1).coerceAtLeast(1); onSaveLayout(); menuWidget=null }
            MenuRow("Taller") { w.spanY=(w.spanY+1).coerceAtMost(4); onSaveLayout(); menuWidget=null }
            MenuRow("Shorter") { w.spanY=(w.spanY-1).coerceAtLeast(1); onSaveLayout(); menuWidget=null }
            MenuRow("Remove widget") { layout.pages.forEach{it.remove(w)}
                try{widgetHost?.deleteAppWidgetId(w.widgetId)}catch(e:Exception){}
                onSaveLayout(); menuWidget=null }
        }
    }
    if (homeMenu) {
        CompactMenuDialog(title = "Home screen", anchor = Offset.Zero, onDismiss = { homeMenu = false }) {
            if (settings.presetId == "apple" || settings.homeMode == "allApps")
                MenuRow(if (editMode) "Done editing" else "Edit home screen (jiggle mode)") { editMode = !editMode; homeMenu = false }
            MenuRow("Add widget") { homeMenu=false; widgetPicker=true }
            MenuRow("Add page") { layout.pages.add(mutableListOf()); onSaveLayout(); homeMenu=false }
            MenuRow("Wallpaper") { homeMenu=false; onPickWallpaper() }
            MenuRow(if(settings.lockLayout)"Unlock layout" else "Lock layout") { onMutateSettings{lockLayout=!lockLayout}; homeMenu=false }
            MenuRow("Presets & customisation") { homeMenu=false; onSettings() }
            MenuRow("Launcher settings") { homeMenu=false; onSettings() }
        }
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
        CompactMenuDialog(title = "Add to folder", anchor = menuAnchor, onDismiss = { addToFolderApp = null }) {
            if (folders.isEmpty()) Text("No folders yet — long-press an app and choose Create folder.",
                modifier = Modifier.padding(vertical = 10.dp))
            folders.forEach { f -> MenuRow(f.name) { if(app.key !in f.apps) f.apps.add(app.key); onSaveLayout(); addToFolderApp=null } }
        }
    }
}

@Composable fun MenuRow(text: String, color: Color = Color.Unspecified, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick=onClick).padding(vertical=7.dp, horizontal=4.dp)) {
        Text(text, fontSize=15.sp, maxLines=1, color=color)
    }
}


/** Compact popup menu: anchored near the long-pressed icon, never a full-screen sheet.
 *  Width 300dp, height capped at 60% of the screen, scrolls inside. */
@Composable
fun CompactMenuDialog(title: String, anchor: Offset, onDismiss: () -> Unit,
                      content: @Composable ColumnScope.() -> Unit) {
    val config = LocalConfiguration.current
    val density = LocalDensity.current
    val screenW = config.screenWidthDp; val screenH = config.screenHeightDp
    val menuW = 288
    val maxH = (screenH * 0.6f).toInt()
    val anchorX = with(density) { anchor.x.toDp().value }
    val anchorY = with(density) { anchor.y.toDp().value }
    val x = if (anchor == Offset.Zero) (screenW - menuW) / 2
        else (anchorX - menuW / 2).toInt().coerceIn(12, (screenW - menuW - 12).coerceAtLeast(12))
    // Prefer below the icon; flip above when the icon is in the lower half.
    val y = when {
        anchor == Offset.Zero -> (screenH * 0.22f).toInt()
        anchorY > screenH * 0.55f -> (anchorY - maxH * 0.72f).toInt().coerceAtLeast(24)
        else -> (anchorY + 36).toInt().coerceAtMost((screenH - 160).coerceAtLeast(24))
    }
    Dialog(onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().clickable(onClick = onDismiss)) {
            Card(
                modifier = Modifier.offset(x = x.dp, y = y.dp).width(menuW.dp)
                    .heightIn(max = maxH.dp)
                    .clickable(enabled = false) {},
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f))
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                        modifier = Modifier.padding(vertical = 6.dp))
                    Column(Modifier.verticalScroll(rememberScrollState()), content = content)
                }
            }
        }
    }
}

/**
 * Pixel/Google search bar. The G is the real multicolour vector, the field
 * actually accepts typing and submits to Google, the mic opens Google voice
 * search (RecognizerIntent fallback, result submitted to Google), and the
 * camera opens Google Lens (honest message if Lens/Google app is absent).
 * Mic and camera are their own tap targets, not part of the bar click.
 */
@Composable
fun PixelSearchBar() {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    // Fallback speech recogniser: capture what was said, submit it to Google.
    val recognizer = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data
            ?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (!spoken.isNullOrBlank()) { query = spoken; GoogleSearch.submit(ctx, spoken) }
    }
    fun voiceSearch() {
        val googleVoice = GoogleSearch.voiceSpecs().dropLast(1)
        if (GoogleSearch.launchFirst(ctx, googleVoice)) return
        val fallback = GoogleSearch.firstResolvable(ctx, listOf(GoogleSearch.recognizerSpec()))
        if (fallback != null) {
            try { recognizer.launch(fallback); return } catch (e: Exception) { }
        }
        Toast.makeText(ctx, "Voice search isn't available on this phone", Toast.LENGTH_LONG).show()
    }
    Row(Modifier.fillMaxWidth().padding(horizontal=18.dp, vertical=6.dp)
        .clip(RoundedCornerShape(50)).background(Color.White.copy(alpha=.94f))
        .padding(start=8.dp, end=4.dp, top=4.dp, bottom=4.dp),
        verticalAlignment=Alignment.CenterVertically) {
        IconButton(onClick={ GoogleSearch.submit(ctx, query) }, modifier=Modifier.size(40.dp)) {
            Icon(painterResource(R.drawable.ic_google_g), contentDescription="Google search",
                tint=Color.Unspecified, modifier=Modifier.size(24.dp))
        }
        BasicTextField(value=query, onValueChange={ query=it },
            modifier=Modifier.weight(1f).padding(horizontal=4.dp, vertical=10.dp),
            singleLine=true,
            textStyle=TextStyle(color=Color(0xFF202124), fontSize=15.sp),
            cursorBrush=SolidColor(Color(0xFF4285F4)),
            keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
            keyboardActions=KeyboardActions(onSearch={ GoogleSearch.submit(ctx, query) }),
            decorationBox={ inner ->
                if (query.isEmpty()) Text("Search", color=Color(0xFF5F6368), fontSize=15.sp)
                inner()
            })
        IconButton(onClick={ voiceSearch() }, modifier=Modifier.size(40.dp)) {
            Icon(Icons.Default.Mic, contentDescription="Voice search",
                tint=Color(0xFF4285F4), modifier=Modifier.size(22.dp))
        }
        IconButton(onClick={ GoogleSearch.openLens(ctx) }, modifier=Modifier.size(40.dp)) {
            Icon(Icons.Default.PhotoCamera, contentDescription="Google Lens",
                tint=Color(0xFFEA4335), modifier=Modifier.size(22.dp))
        }
    }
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
    Box(Modifier.fillMaxWidth().padding(horizontal=118.dp, vertical=5.dp)
        .clip(RoundedCornerShape(50)).background(Color.White.copy(alpha=.32f))
        .border(.7.dp, Color.White.copy(.35f), RoundedCornerShape(50))
        .clickable(onClick=onClick).padding(vertical=6.dp), contentAlignment=Alignment.Center) {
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
    CompactMenuDialog(title = "Add widget", anchor = Offset.Zero, onDismiss = onDismiss) {
        OutlinedTextField(query,{query=it},placeholder={Text("Search widgets")},singleLine=true,
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        val filtered = providers.filter { query.isBlank() || it.loadLabel(ctx.packageManager).lowercase().contains(query.lowercase()) }
        filtered.take(60).forEach { p ->
            Row(Modifier.fillMaxWidth().clickable{onPick(p)}.padding(vertical=8.dp)) {
                Column { Text(p.loadLabel(ctx.packageManager), fontWeight=FontWeight.Medium, fontSize=15.sp, maxLines=1)
                    Text(p.provider.packageName, fontSize=12.sp, color=Color.Gray, maxLines=1) }
            }
        }
        if (filtered.size > 60) Text("Keep typing to narrow ${filtered.size} widgets",
            fontSize=12.sp, color=Color.Gray, modifier=Modifier.padding(vertical=6.dp))
    }
}

@Composable
fun AppLibrary(settings: Settings, layout: Layout, apps: List<AppInfo>, badges: Map<String,Int>, dark: Boolean,
               onLaunch: (AppInfo) -> Unit, onLongClickAt: (AppInfo, Offset) -> Unit) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<String?>(null) }
    var alphabetical by remember { mutableStateOf(false) }
    val visible = apps.filter { it.key !in settings.hiddenApps }
    val byCategory = visible.groupBy { categoryFor(it.packageName, it.label) }.toSortedMap()
    val frequent = visible.sortedByDescending { layout.launchCounts[it.key] ?: 0 }
        .filter { (layout.launchCounts[it.key] ?: 0) > 0 }.take(8)
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text("App Library", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
        val libCtx = LocalContext.current
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
            placeholder = { Text("Search", maxLines = 1, color = Color.White.copy(.55f)) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = Color.White) }, singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { if (query.isNotBlank()) GoogleSearch.submit(libCtx, query) }),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                focusedContainerColor = Color.White.copy(.22f), unfocusedContainerColor = Color.White.copy(.22f),
                focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent))
        Spacer(Modifier.height(10.dp))
        when {
            query.isNotBlank() -> {
                val results = searchApps(query, visible.map { it.key to (settings.renamedApps[it.key] ?: it.label) })
                    .mapNotNull { p -> visible.firstOrNull { it.key == p.first } }
                LazyColumn(Modifier.weight(1f)) {
                    items(results, key = { it.key }) { app ->
                        AppListRow(app, settings, dark, onLaunch, onLongClickAt)
                    }
                }
            }
            alphabetical -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("All apps A–Z", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = { alphabetical = false }) { Text("Categories", color = Color.White) }
                }
                LazyColumn(Modifier.weight(1f)) {
                    var lastLetter = ""
                    visible.sortedBy { (settings.renamedApps[it.key] ?: it.label).lowercase() }.forEach { app ->
                        val letter = (settings.renamedApps[app.key] ?: app.label).take(1).uppercase()
                        if (letter != lastLetter) { lastLetter = letter
                            item(key = "h-$letter") { Text(letter, color = Color.White.copy(.7f),
                                fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)) } }
                        item(key = app.key) { AppListRow(app, settings, dark, onLaunch, onLongClickAt) }
                    }
                }
            }
            category != null -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { category = null }) { Icon(Icons.Default.ArrowBack, "Back", tint = Color.White) }
                    Text(category!!, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
                LazyVerticalGrid(columns = GridCells.Fixed(4), modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(byCategory[category] ?: emptyList(), key = { it.key }) { app ->
                        AppCell(app, settings, badges[app.packageName] ?: 0, dark,
                            onClick = { onLaunch(app) }, onLongClick = {},
                            onLongClickAt = { at -> onLongClickAt(app, at) },
                            columns = 4, labelMaxLines = 2)
                    }
                }
            }
            else -> {
                LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)) {
                    if (frequent.isNotEmpty()) item(key = "suggestions") {
                        LibraryCard("Suggestions", frequent, settings, dark, onLaunch, onLongClickAt) { }
                    }
                    items(byCategory.entries.toList(), key = { it.key }) { (name, catApps) ->
                        LibraryCard(name, catApps, settings, dark, onLaunch, onLongClickAt) { category = name }
                    }
                    item(key = "az") {
                        Box(Modifier.clip(RoundedCornerShape(26.dp)).background(Color.White.copy(.28f))
                            .clickable { alphabetical = true }.padding(18.dp)) {
                            Column {
                                Text("A–Z", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                Text("Every app, alphabetical", color = Color.White.copy(.8f), fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LibraryCard(name: String, catApps: List<AppInfo>, settings: Settings, dark: Boolean,
                onLaunch: (AppInfo) -> Unit, onLongClickAt: (AppInfo, Offset) -> Unit, onOpen: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(26.dp)).background(Color.White.copy(.28f))
        .clickable(onClick = onOpen).padding(14.dp)) {
        Text(name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
        Spacer(Modifier.height(8.dp))
        val mini = Settings.fromJson(settings.toJson()).apply { iconSize = 40; showLabels = false }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (r in 0..1) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (c in 0..1) {
                    val app = catApps.getOrNull(r * 2 + c)
                    Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                        if (app != null) AppCell(app, mini, 0, dark, showLabel = false,
                            onClick = { onLaunch(app) }, onLongClick = {},
                            onLongClickAt = { at -> onLongClickAt(app, at) })
                    }
                }
            }
        }
    }
}

@Composable
fun AppListRow(app: AppInfo, settings: Settings, dark: Boolean,
               onLaunch: (AppInfo) -> Unit, onLongClickAt: (AppInfo, Offset) -> Unit) {
    val mini = remember(settings.iconShape) { Settings.fromJson(settings.toJson()).apply { iconSize = 40; showLabels = false } }
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        AppCell(app, mini, 0, dark, showLabel = false,
            onClick = { onLaunch(app) }, onLongClick = {},
            onLongClickAt = { at -> onLongClickAt(app, at) })
        Spacer(Modifier.width(10.dp))
        Text(settings.renamedApps[app.key] ?: app.label, color = Color.White, fontSize = 16.sp, maxLines = 1,
            modifier = Modifier.weight(1f).clickable { onLaunch(app) })
    }
}

@Composable
fun ShelfPanel(settings: Settings, layout: Layout, apps: List<AppInfo>, badges: Map<String,Int>, dark: Boolean,
               now: Date, onLaunch: (AppInfo) -> Unit, onLongClickAt: (AppInfo, Offset) -> Unit,
               onSettings: () -> Unit, onWidgets: () -> Unit, onWallpaper: () -> Unit) {
    val ctx = LocalContext.current
    val battery = remember {
        try {
            val intent = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100) ?: 100
            if (level >= 0) level * 100 / scale else -1
        } catch (e: Exception) { -1 }
    }
    val visible = apps.filter { it.key !in settings.hiddenApps }
    val frequent = visible.sortedByDescending { layout.launchCounts[it.key] ?: 0 }.take(8)
    val recent = layout.recent.mapNotNull { k -> visible.firstOrNull { it.key == k } }.take(4)
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp).verticalScroll(rememberScrollState())) {
        Text("Shelf", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 12.dp))
        Text(SimpleDateFormat("EEEE d MMMM · HH:mm", Locale.getDefault()).format(now),
            color = Color.White.copy(.85f), fontSize = 15.sp)
        Spacer(Modifier.height(14.dp))
        GlassCard(Modifier.fillMaxWidth(), alpha = .4f, radius = 24, dark = dark) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.BatteryFull, null, tint = Color.White)
                Spacer(Modifier.width(10.dp))
                Text(if (battery >= 0) "Battery $battery%" else "Battery unavailable",
                    color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("Frequent apps", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(6.dp))
        frequent.chunked(4).forEach { rowApps ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                rowApps.forEach { app ->
                    AppCell(app, settings, badges[app.packageName] ?: 0, dark,
                        onClick = { onLaunch(app) }, onLongClick = {},
                        onLongClickAt = { at -> onLongClickAt(app, at) }, columns = 4)
                }
            }
        }
        if (recent.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Recent", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            recent.forEach { app -> AppListRow(app, settings, dark, onLaunch, onLongClickAt) }
        }
        Spacer(Modifier.height(14.dp))
        GlassCard(Modifier.fillMaxWidth(), alpha = .35f, radius = 24, dark = dark) {
            Column(Modifier.padding(8.dp)) {
                MenuRow("Add widget", color = Color.White) { onWidgets() }
                MenuRow("Wallpaper", color = Color.White) { onWallpaper() }
                MenuRow("Launcher settings", color = Color.White) { onSettings() }
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Drawer(settings: Settings, layout: Layout, apps: List<AppInfo>, badges: Map<String,Int>, dark: Boolean,
           mode: String,
           onClose: () -> Unit, onLaunch: (AppInfo) -> Unit, onLongClick: (AppInfo) -> Unit,
           onLongClickAt: (AppInfo, Offset) -> Unit, onSettings: () -> Unit) {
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
        val base = when {
            mode == "spotlight" && query.isBlank() ->
                visible.sortedByDescending { layout.launchCounts[it.key] ?: 0 }.take(12)
            tab == "Frequent" -> visible.sortedByDescending { layout.launchCounts[it.key] ?: 0 }
            tab == "Recent" -> layout.recent.mapNotNull { k -> visible.firstOrNull { it.key == k } }
            tab == "All" || mode != "drawerCategories" -> visible
            else -> visible.filter { categoryFor(it.packageName, it.label) == tab }
        }
        if (query.isBlank()) base else {
            val pairs = searchApps(query, base.map { it.key to (settings.renamedApps[it.key] ?: it.label) })
            pairs.mapNotNull { p -> base.firstOrNull { it.key == p.first } }
        }
    }
    val title = when (mode) {
        "spotlight" -> "Search"
        "drawerPages" -> "Apps"
        "drawerAlpha" -> "All apps"
        else -> "Apps"
    }
    val searchHint = when (mode) {
        "drawerPages" -> "Finder search"
        "spotlight" -> "Search apps, contacts, web"
        else -> "Search apps…"
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=.97f))
        .pointerInput(Unit){ detectVerticalDragGestures(onDragEnd={}, onVerticalDrag={c,a-> if(a>40f){onClose();c.consume()} }) }) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal=16.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically, modifier=Modifier.padding(top=10.dp)) {
                Text(title, color=Color.White, fontSize=20.sp, fontWeight=FontWeight.Bold, modifier=Modifier.weight(1f))
                IconButton(onClick=onSettings){ Icon(Icons.Default.Settings,"Settings",tint=Color.White) }
                IconButton(onClick=onClose){ Icon(Icons.Default.Close,"Close",tint=Color.White) }
            }
            OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),placeholder={Text(searchHint,maxLines=1,color=Color.White.copy(.55f))},
                leadingIcon={Icon(Icons.Default.Search,null,tint=Color.White)},singleLine=true,
                keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
                keyboardActions=KeyboardActions(onSearch={ if(query.isNotBlank()) GoogleSearch.submit(ctx,query) }),
                shape=RoundedCornerShape(50),
                colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Color.White,unfocusedTextColor=Color.White,
                    focusedContainerColor=Color.White.copy(.18f),unfocusedContainerColor=Color.White.copy(.18f),
                    focusedBorderColor=Color.White.copy(.4f),unfocusedBorderColor=Color.Transparent))
            if (mode == "drawerCategories") {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical=10.dp), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    categories.forEach { c -> FilterChip(selected=tab==c,onClick={tab=c},label={Text(c)},colors=FilterChipDefaults.filterChipColors(labelColor=Color.White,selectedLabelColor=Color.White,selectedContainerColor=Color(settings.accent))) }
                }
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
                    Row(Modifier.fillMaxWidth().clickable{ GoogleSearch.submit(ctx,query) }
                    .padding(10.dp), verticalAlignment=Alignment.CenterVertically){
                        Icon(painterResource(R.drawable.ic_google_g),null,tint=Color.Unspecified,modifier=Modifier.size(20.dp)); Spacer(Modifier.width(10.dp)); Text("Search Google for \u201c$query\u201d",color=Color.White) }
                    if ("settings preset wallpaper icon gesture backup".split(" ").any{it.startsWith(query.lowercase())||query.lowercase().startsWith(it)})
                        Row(Modifier.fillMaxWidth().clickable{onSettings()}.padding(10.dp), verticalAlignment=Alignment.CenterVertically){
                            Icon(Icons.Default.Settings,null,tint=Color.White); Spacer(Modifier.width(10.dp)); Text("GlassLauncher settings",color=Color.White) }
                }
            }
            when {
                mode == "spotlight" -> {
                    if (query.isBlank()) Text("Suggestions", color=Color.White.copy(.7f), fontWeight=FontWeight.Bold,
                        modifier=Modifier.padding(top=12.dp, bottom=4.dp))
                    LazyColumn(Modifier.weight(1f)) {
                        items(shown, key={it.key}) { app -> AppListRow(app, settings, dark, onLaunch, onLongClickAt) }
                    }
                }
                mode == "drawerPages" && query.isBlank() -> {
                    // One UI Apps screen: horizontal pages, Finder search above.
                    val perPage = settings.cols * 5
                    val pages = shown.chunked(perPage.coerceAtLeast(1)).ifEmpty { listOf(emptyList()) }
                    val drawerPager = rememberPagerState(pageCount = { pages.size })
                    HorizontalPager(state = drawerPager, modifier = Modifier.weight(1f)) { pg ->
                        LazyVerticalGrid(columns=GridCells.Fixed(settings.cols), modifier=Modifier.fillMaxSize(),
                            contentPadding=PaddingValues(vertical=12.dp), verticalArrangement=Arrangement.spacedBy(10.dp)) {
                            items(pages[pg], key={it.key}) { app ->
                                AppCell(app,settings,badges[app.packageName]?:0,dark,onClick={onLaunch(app)},
                                    onLongClick={onLongClick(app)}, onLongClickAt={at->onLongClickAt(app,at)}, labelMaxLines=2)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(bottom=8.dp), horizontalArrangement=Arrangement.Center) {
                        pages.indices.forEach { i ->
                            Box(Modifier.padding(horizontal=3.dp).size(if(i==drawerPager.currentPage)8.dp else 6.dp)
                                .clip(CircleShape).background(Color.White.copy(alpha=if(i==drawerPager.currentPage).95f else .45f)))
                        }
                    }
                }
                mode == "drawerAlpha" && query.isBlank() -> {
                    val suggested = visible.sortedByDescending { layout.launchCounts[it.key] ?: 0 }.take(5)
                    LazyVerticalGrid(columns=GridCells.Fixed(settings.cols), modifier=Modifier.weight(1f),
                        contentPadding=PaddingValues(vertical=10.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        if (suggested.isNotEmpty()) {
                            item(span={GridItemSpan(maxLineSpan)}) {
                                Text("Suggested apps", color=Color.White.copy(.75f), fontWeight=FontWeight.Bold) }
                            items(suggested, key={"sug-"+it.key}) { app ->
                                AppCell(app,settings,badges[app.packageName]?:0,dark,onClick={onLaunch(app)},
                                    onLongClick={onLongClick(app)}, onLongClickAt={at->onLongClickAt(app,at)}, labelMaxLines=2)
                            }
                            item(span={GridItemSpan(maxLineSpan)}) {
                                Text("All apps", color=Color.White.copy(.75f), fontWeight=FontWeight.Bold,
                                    modifier=Modifier.padding(top=8.dp)) }
                        }
                        items(shown, key={it.key}) { app ->
                            AppCell(app,settings,badges[app.packageName]?:0,dark,onClick={onLaunch(app)},
                                onLongClick={onLongClick(app)}, onLongClickAt={at->onLongClickAt(app,at)}, labelMaxLines=2)
                        }
                    }
                }
                else -> {
                    LazyVerticalGrid(columns=GridCells.Fixed(settings.cols), modifier=Modifier.weight(1f),
                        contentPadding=PaddingValues(vertical=10.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        items(shown, key={it.key}) { app ->
                            AppCell(app,settings,badges[app.packageName]?:0,dark,onClick={onLaunch(app)},
                                onLongClick={onLongClick(app)}, onLongClickAt={at->onLongClickAt(app,at)}, labelMaxLines=2)
                        }
                    }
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
        GlassCard(Modifier.fillMaxWidth().heightIn(max=560.dp),alpha=.55f,radius=32,dark=true) {
            Column(Modifier.padding(20.dp).clickable(enabled=false){}) {
                OutlinedTextField(name,{name=it;onRename(it)},singleLine=true,label={Text("Folder name")},
                    colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Color.White,unfocusedTextColor=Color.White))
                Spacer(Modifier.height(14.dp))
                val folderApps = folder.apps.mapNotNull { appsByKey[it] }
                if (folderApps.isEmpty()) Text("Empty folder. Long-press an app → Add to folder.",color=Color.White.copy(.8f))
                LazyVerticalGrid(columns=GridCells.Fixed(4), modifier=Modifier.heightIn(max=340.dp)) {
                    items(folderApps,key={it.key}) { app ->
                        AppCell(app,settings,0,dark,onClick={onLaunch(app)},onLongClick={onRemoveApp(app)},columns=4,labelMaxLines=2)
                    }
                }
                Text("Long-press an app here to remove it from the folder",color=Color.White.copy(.6f),fontSize=12.sp)
                TextButton(onClick=onClose){Text("Done")}
            }
        }
    }
}

@Composable
fun AppMenu(app: AppInfo, settings: Settings, anchor: Offset, inDock: Boolean, onDismiss: () -> Unit,
            onLaunch: () -> Unit, onAddHome: () -> Unit, onAddDock: () -> Unit, onRemoveHome: () -> Unit,
            onCreateFolder: () -> Unit, onAddToFolder: () -> Unit, onRename: () -> Unit, onCustomIcon: () -> Unit,
            onHide: () -> Unit, onInfo: () -> Unit, onUninstall: () -> Unit,
            onShortcut: (android.content.pm.ShortcutInfo) -> Unit) {
    val ctx = LocalContext.current
    val shortcuts = remember(app.key) { AppRepository.shortcuts(ctx, app) }
    CompactMenuDialog(title = settings.renamedApps[app.key] ?: app.label, anchor = anchor, onDismiss = onDismiss) {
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
    }
}
