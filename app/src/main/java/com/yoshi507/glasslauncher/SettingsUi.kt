package com.yoshi507.glasslauncher

import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

@Composable
fun SettingsScreen(
    settings: Settings, apps: List<AppInfo>, dark: Boolean,
    onChange: (Settings) -> Unit, onClose: () -> Unit,
    onExport: () -> Unit, onImport: () -> Unit, onPickWallpaper: () -> Unit,
    onResetLayout: () -> Unit, onApplyPresetLayout: (Preset) -> Unit = {}
) {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    var showHidden by remember { mutableStateOf(false) }
    var showIconPacks by remember { mutableStateOf(false) }
    var showSavePreset by remember { mutableStateOf(false) }
    var pendingPreset by remember { mutableStateOf<Preset?>(null) }
    val bg = if (dark) Color(0xFF101014) else Color(0xFFF2F2F7)
    val fg = if (dark) Color.White else Color(0xFF111111)
    fun match(s: String) = query.isBlank() || s.lowercase().contains(query.lowercase())
    fun update(block: Settings.() -> Unit) { val s = Settings.fromJson(settings.toJson()); s.block(); onChange(s) }

    Column(Modifier.fillMaxSize().background(bg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Default.ArrowBack, "Back", tint = fg) }
            Column { Text("GlassLauncher", color = fg, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("v1.0.0 · extremely customisable", color = fg.copy(alpha=.6f), fontSize = 13.sp) }
        }
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal=16.dp),
            placeholder = { Text("Search settings") }, leadingIcon = { Icon(Icons.Default.Search,null) },
            singleLine = true, shape = RoundedCornerShape(16.dp))
        LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (match("preset apple samsung redmi pixel oneplus oppo look")) item {
                Section("Presets", fg) {
                    Text("Presets change how the phone behaves, not just how it looks: where apps live, what swipe up/down does, and where search sits. Tap one and choose whether to keep your layout or rebuild Home like that phone.", color=fg.copy(alpha=.65f), fontSize=13.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(Presets.byId(settings.presetId).behaviour, color=fg.copy(alpha=.8f), fontSize=13.sp)
                    Spacer(Modifier.height(10.dp))
                    Presets.all.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { p ->
                                val selected = settings.presetId == p.id
                                Box(Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                                    .background(Color(p.accent).copy(alpha=if(selected).9f else .18f))
                                    .border(if(selected)2.dp else 0.dp, Color(p.accent), RoundedCornerShape(18.dp))
                                    .clickable { pendingPreset = p }.padding(14.dp)) {
                                    Column { Text(p.name, color=if(selected)Color.White else fg, fontWeight=FontWeight.Bold, fontSize=15.sp)
                                        Text(p.blurb, color=if(selected)Color.White.copy(.85f) else fg.copy(.6f), fontSize=11.sp) }
                                }
                            }
                            if (row.size==1) Spacer(Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick={showSavePreset=true}) { Text("Save my preset") }
                    }
                    settings.customPresets.forEachIndexed { idx, raw ->
                        val name = try { JSONObject(raw).optString("name","Custom") } catch(e:Exception){"Custom"}
                        Row(Modifier.fillMaxWidth().padding(top=8.dp), verticalAlignment=Alignment.CenterVertically) {
                            Text(name,color=fg,modifier=Modifier.weight(1f))
                            TextButton(onClick={ try{ val o=JSONObject(raw); val s=Settings.fromJson(o.getJSONObject("settings")); s.customPresets=settings.customPresets; s.hiddenApps=settings.hiddenApps; onChange(s)}catch(e:Exception){} }){Text("Apply")}
                            TextButton(onClick={ update{ customPresets.removeAt(idx) } }){Text("Delete")}
                        }
                    }
                }
            }
            if (match("home grid columns rows dock icons size shape labels")) item {
                Section("Home screen & icons", fg) {
                    SliderRow("Columns", settings.cols.toFloat(), 3f, 7f, fg) { update{cols=it.toInt()} }
                    SliderRow("Rows", settings.rows.toFloat(), 4f, 8f, fg) { update{rows=it.toInt()} }
                    SliderRow("Dock icons", settings.dockCount.toFloat(), 3f, 6f, fg) { update{dockCount=it.toInt()} }
                    SliderRow("Icon size", settings.iconSize.toFloat(), 40f, 64f, fg) { update{iconSize=it.toInt()} }
                    SliderRow("Label size", settings.labelSize.toFloat(), 9f, 18f, fg) { update{labelSize=it.toInt()} }
                    SliderRow("Font scale", settings.fontScale, 0.8f, 1.4f, fg) { update{fontScale=it} }
                    Text("Icon shape",color=fg,fontWeight=FontWeight.SemiBold)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp), modifier=Modifier.horizontalScroll(rememberScrollState())) {
                        IconShape.values().forEach { sh ->
                            FilterChip(selected=settings.iconShape==sh.name, onClick={update{iconShape=sh.name}}, label={Text(sh.name.lowercase().replaceFirstChar{it.uppercase()})})
                        }
                    }
                    ToggleRow("Show labels",settings.showLabels,fg){update{showLabels=it}}
                    ToggleRow("Dock labels",settings.dockLabels,fg){update{dockLabels=it}}
                    ToggleRow("Lock layout (no dragging)",settings.lockLayout,fg){update{lockLayout=it}}
                    ToggleRow("Show clock / At a Glance",settings.showClock,fg){update{showClock=it}}
                    ToggleRow("Show search bar",settings.showSearchBar,fg){update{showSearchBar=it}}
                    ToggleRow("All apps on home (iPhone / ColorOS standard)",settings.homeMode=="allApps",fg){ v->
                        update{ homeMode = if (v) "allApps" else "sparse"
                            if (v && extraPanel=="none" && presetId=="oppo") { swipeUpAction="none" } }
                    }
                    Text("Then tap Reset home layout (Backup section) to rebuild Home that way. Swipe up: ${settings.swipeUpAction} · swipe down: ${settings.swipeDownAction} · search: ${settings.searchPlacement}.",
                        color=fg.copy(alpha=.6f), fontSize=12.sp)
                    Text("Clock style",color=fg,fontWeight=FontWeight.SemiBold)
                    ChipRow(listOf("big","glance","samsung","minimal"),settings.clockStyle){update{clockStyle=it}}
                    Text("Search bar style",color=fg,fontWeight=FontWeight.SemiBold)
                    ChipRow(listOf("pill","top","bottom"),settings.searchStyle){update{searchStyle=it}}
                    Text("App screen style",color=fg,fontWeight=FontWeight.SemiBold)
                    ChipRow(listOf("library","drawerPages","drawerCategories","drawerAlpha","drawer"),settings.appAccess){ v->
                        update{ appAccess=v; drawerStyle=v
                            extraPanel = if (v=="library") "library" else if (extraPanel=="library") "none" else extraPanel
                            swipeUpAction = if (v=="library") "none" else "drawer" }
                    }
                }
            }
            if (match("theme dark light accent colour dock glass wallpaper blur dim")) item {
                Section("Look & feel", fg) {
                    Text("Theme",color=fg,fontWeight=FontWeight.SemiBold)
                    ChipRow(listOf("SYSTEM","LIGHT","DARK"),settings.themeMode){update{themeMode=it}}
                    Text("Accent colour",color=fg,fontWeight=FontWeight.SemiBold)
                    Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        listOf(0xFF0A84FF,0xFF7C5CFF,0xFFFF375F,0xFFFF6900,0xFF30D158,0xFF00B578,0xFFEB0028,0xFF64D2FF).forEach { c ->
                            Box(Modifier.size(36.dp).clip(CircleShape).background(Color(c))
                                .border(if(settings.accent==c)3.dp else 0.dp,fg,CircleShape)
                                .clickable{update{accent=c}})
                        }
                    }
                    SliderRow("Dock glass opacity",settings.dockAlpha,0f,0.9f,fg){update{dockAlpha=it}}
                    SliderRow("Dock corner radius",settings.dockRadius.toFloat(),0f,40f,fg){update{dockRadius=it.toInt()}}
                    SliderRow("Wallpaper dim",settings.wallpaperDim,0f,0.7f,fg){update{wallpaperDim=it}}
                    SliderRow("Wallpaper blur overlay",settings.wallpaperBlur.toFloat(),0f,25f,fg){update{wallpaperBlur=it.toInt()}}
                    SliderRow("Animation speed",settings.animationScale,0.5f,1.6f,fg){update{animationScale=it}}
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick=onPickWallpaper){Text("Pick wallpaper")}
                        OutlinedButton(onClick={showIconPacks=true}){Text(if(settings.iconPack.isEmpty())"Icon pack: System" else "Icon pack: ${settings.iconPack}")}
                    }
                    if (settings.iconPack.isNotEmpty()) TextButton(onClick={update{iconPack=""}}){Text("Use system icons")}
                }
            }
            if (match("gesture swipe notifications double tap lock badges hidden apps")) item {
                Section("Gestures & apps", fg) {
                    ToggleRow("Swipe down for notifications",settings.swipeDownNotifications,fg){update{swipeDownNotifications=it}}
                    ToggleRow("Double-tap to lock (needs accessibility)",settings.doubleTapLock,fg){ v->update{doubleTapLock=v}
                        if(v) try{ctx.startActivity(Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}catch(e:Exception){} }
                    ToggleRow("Notification badges",settings.showBadges,fg){update{showBadges=it}}
                    OutlinedButton(onClick={ try{ctx.startActivity(Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}catch(e:Exception){} }){Text("Badge permission (notification access)")}
                    OutlinedButton(onClick={showHidden=true}){Text("Hidden apps (${settings.hiddenApps.size})")}
                    OutlinedButton(onClick={requestDefaultLauncher(ctx)}){Text(if(isDefaultLauncher(ctx))"GlassLauncher is your default home app ✓" else "Set as default launcher")}
                }
            }
            if (match("backup restore export import reset")) item {
                Section("Backup", fg) {
                    Text("Export/import settings, layout, folders and presets as JSON. No account, no tracking.",color=fg.copy(.65f),fontSize=13.sp)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick=onExport){Text("Export backup")}
                        OutlinedButton(onClick=onImport){Text("Import backup")}
                    }
                    TextButton(onClick=onResetLayout){Text("Reset home layout")}
                }
            }
            if (match("about privacy permissions")) item {
                Section("About & privacy", fg) {
                    Text("GlassLauncher v1.0.0 — free, open source (MIT), no ads, no tracking, no accounts.\n\nPermissions are optional and explained: notification access only counts badges, accessibility only locks on double-tap, contacts only powers search results you type. Layouts stay on your phone unless you export a backup.",color=fg.copy(.75f),fontSize=13.sp)
                }
            }
        }
    }
    pendingPreset?.let { preset ->
        AlertDialog(onDismissRequest={pendingPreset=null}, title={Text(preset.name)},
            text={ Column(Modifier.heightIn(max=380.dp).verticalScroll(rememberScrollState())) {
                Text(preset.behaviour, fontSize=14.sp)
                Spacer(Modifier.height(10.dp))
                Text("Keep my layout applies the look + behaviour and leaves your home screens as they are. " +
                    "Rebuild like this phone also resets Home to that phone's default (favourites only, or every app on Home).",
                    fontSize=13.sp)
            } },
            confirmButton={ TextButton(onClick={ pendingPreset=null; onApplyPresetLayout(preset) }){Text("Rebuild like this phone")} },
            dismissButton={ TextButton(onClick={ pendingPreset=null; update{ applyPreset(preset) } }){Text("Keep my layout")} })
    }
    if (showSavePreset) {
        var name by remember { mutableStateOf("My preset") }
        AlertDialog(onDismissRequest={showSavePreset=false}, title={Text("Save preset")},
            text={ OutlinedTextField(name,{name=it},label={Text("Name")},singleLine=true) },
            confirmButton={ TextButton(onClick={ update{ customPresets.add(JSONObject().put("name",name).put("settings",settings.toJson()).toString()) }; showSavePreset=false }){Text("Save")} },
            dismissButton={ TextButton(onClick={showSavePreset=false}){Text("Cancel")} })
    }
    if (showIconPacks) {
        val packs = remember { AppRepository.findIconPacks(ctx) }
        AlertDialog(onDismissRequest={showIconPacks=false}, title={Text("Icon packs")},
            text={ Column(Modifier.heightIn(max=380.dp).verticalScroll(rememberScrollState())) {
                if (packs.isEmpty()) Text("No icon packs found. Install any Nova/ADW-compatible icon pack and it will appear here.")
                packs.forEach { (pkg,label) -> Row(Modifier.fillMaxWidth().clickable{update{iconPack=pkg};showIconPacks=false}.padding(12.dp)){ Text(label) } }
            } },
            confirmButton={ TextButton(onClick={showIconPacks=false}){Text("Close")} })
    }
    if (showHidden) {
        AlertDialog(onDismissRequest={showHidden=false}, title={Text("Hidden apps")},
            text={ LazyColumn(Modifier.heightIn(max=380.dp)) { items(apps) { app ->
                Row(Modifier.fillMaxWidth().padding(vertical=6.dp), verticalAlignment=Alignment.CenterVertically) {
                    Text(settings.renamedApps[app.key] ?: app.label, Modifier.weight(1f))
                    Switch(checked=app.key in settings.hiddenApps, onCheckedChange={ v->update{ if(v)hiddenApps.add(app.key) else hiddenApps.remove(app.key) } })
                } } } },
            confirmButton={ TextButton(onClick={showHidden=false}){Text("Done")} })
    }
}

@Composable fun Section(title: String, fg: Color, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(fg.copy(alpha=.06f)).padding(16.dp)) {
        Text(title,color=fg,fontSize=17.sp,fontWeight=FontWeight.Bold); Spacer(Modifier.height(10.dp)); content()
    }
}
@Composable fun SliderRow(label:String,value:Float,min:Float,max:Float,fg:Color,onValue:(Float)->Unit){
    Row(verticalAlignment=Alignment.CenterVertically){ Text(label,color=fg,modifier=Modifier.weight(1f),fontSize=14.sp)
        Text(if(max<=2f) String.format("%.2f",value) else value.toInt().toString(),color=fg.copy(.6f),fontSize=13.sp) }
    Slider(value=value,onValueChange=onValue,valueRange=min..max)
}
@Composable fun ToggleRow(label:String,value:Boolean,fg:Color,onValue:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth().padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
        Text(label,color=fg,modifier=Modifier.weight(1f),fontSize=14.sp); Switch(checked=value,onCheckedChange=onValue) }
}
@Composable fun ChipRow(options:List<String>,selected:String,onSelect:(String)->Unit){
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.horizontalScroll(rememberScrollState()).padding(vertical=6.dp)){
        options.forEach{ o-> FilterChip(selected=selected==o,onClick={onSelect(o)},label={Text(o.lowercase().replaceFirstChar{it.uppercase()})}) }
    }
}
