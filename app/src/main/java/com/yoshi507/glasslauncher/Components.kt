package com.yoshi507.glasslauncher

import android.graphics.BitmapFactory
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.animation.core.*
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

fun shapeFor(name: String, size: Int): RoundedCornerShape = when(name) {
    "CIRCLE" -> RoundedCornerShape(percent = 50)
    "SQUARE" -> RoundedCornerShape(4.dp)
    "ROUNDED" -> RoundedCornerShape((size*0.28f).dp)
    "TEARDROP" -> RoundedCornerShape(topStart=(size*0.45f).dp, topEnd=(size*0.45f).dp, bottomStart=(size*0.45f).dp, bottomEnd=6.dp)
    else -> RoundedCornerShape((size*0.30f).dp) // squircle-ish
}

@Composable
fun rememberAppIcon(app: AppInfo, settings: Settings): ImageBitmap? {
    val ctx = LocalContext.current
    var bmp by remember(app.key, settings.iconPack, settings.customIcons[app.key]) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(app.key, settings.iconPack, settings.customIcons[app.key]) {
        bmp = withContext(Dispatchers.IO) {
            val custom = settings.customIcons[app.key]
            if (custom != null) {
                val f = File(custom)
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap()
                else AppRepository.iconBitmap(ctx, app, settings.iconPack)
            } else AppRepository.iconBitmap(ctx, app, settings.iconPack)
        }
    }
    return bmp
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppCell(
    app: AppInfo, settings: Settings, badge: Int, dark: Boolean,
    showLabel: Boolean = settings.showLabels,
    onClick: () -> Unit, onLongClick: () -> Unit,
    onDragCells: ((Int,Int) -> Unit)? = null,
    onLongClickAt: ((Offset) -> Unit)? = null,
    editMode: Boolean = false, onRemoveFromHome: (() -> Unit)? = null,
    columns: Int = settings.cols, isDock: Boolean = false, labelMaxLines: Int = 1
) {
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val iconDp = if (isDock) dockIconSizeDp(settings.iconSize, settings.dockCount, screenWidthDp)
                 else effectiveIconSizeDp(settings.iconSize, columns, screenWidthDp)
    var center by remember { mutableStateOf(Offset.Zero) }
    val wiggle = if (editMode) {
        val tr = rememberInfiniteTransition(label = "jiggle")
        tr.animateFloat(-2.2f, 2.2f, infiniteRepeatable(tween(110), RepeatMode.Reverse), label = "jiggle").value
    } else 0f
    fun fireLongClick() { if (onLongClickAt != null) onLongClickAt(center) else onLongClick() }
    val icon = rememberAppIcon(app, settings)
    var drag by remember { mutableStateOf(Offset.Zero) }
    var dragging by remember { mutableStateOf(false) }
    val label = settings.renamedApps[app.key] ?: app.label
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .offset(x = drag.x.dp, y = drag.y.dp)
            .rotate(wiggle)
            .zIndex(if (dragging) 10f else 0f)
            .onGloballyPositioned { c ->
                val pos = c.positionInRoot()
                center = Offset(pos.x + c.size.width / 2f, pos.y + c.size.height / 2f)
            }
            .combinedClickable(onClick = { if (!editMode) onClick() },
                onLongClick = { if (onDragCells == null) fireLongClick() })
            .pointerInput(app.key, settings.lockLayout) {
                if (onDragCells != null && !settings.lockLayout) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { dragging = true },
                        onDragEnd = {
                            val cellW = labelWidthDp(columns, screenWidthDp).toFloat(); val cellH = (iconDp + 38).toFloat()
                            val dx = (drag.x / cellW).toInt(); val dy = (drag.y / cellH).toInt()
                            drag = Offset.Zero; dragging = false
                            if (dx == 0 && dy == 0) fireLongClick() else onDragCells(dx, dy)
                        },
                        onDragCancel = { drag = Offset.Zero; dragging = false },
                        onDrag = { change, amount -> change.consume(); drag += Offset(amount.x / density, amount.y / density) }
                    )
                }
            }
            .padding(vertical = 4.dp)
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Box(
                Modifier.size(iconDp.dp)
                    .clip(shapeFor(settings.iconShape, iconDp))
                    .background(Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                if (icon != null) Image(icon, label, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                else Text(label.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
            }
            if (editMode && onRemoveFromHome != null) {
                Box(Modifier.align(Alignment.TopStart).offset(x = (-4).dp, y = (-4).dp).size(22.dp)
                    .clip(CircleShape).background(Color.White)
                    .combinedClickable(onClick = onRemoveFromHome, onLongClick = {}),
                    contentAlignment = Alignment.Center) {
                    Text("−", color = Color.Black, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (settings.showBadges && badge > 0) {
                Box(Modifier.offset(x = 4.dp, y = (-4).dp).size(20.dp).clip(CircleShape).background(Color(0xFFFF3B30)),
                    contentAlignment = Alignment.Center) {
                    Text(if (badge > 99) "99" else badge.toString(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (showLabel) {
            Spacer(Modifier.height(3.dp))
            Text(label, color = Color.White,
                fontSize = (effectiveLabelSizeSp(settings.labelSize, columns) * settings.fontScale).sp,
                lineHeight = (effectiveLabelSizeSp(settings.labelSize, columns) * settings.fontScale * 1.15f).sp,
                maxLines = labelMaxLines, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                modifier = Modifier.width(labelWidthDp(columns, screenWidthDp).dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderCell(folder: HomeItem.FolderItem, appsByKey: Map<String,AppInfo>, settings: Settings, dark: Boolean,
               onClick: () -> Unit, onLongClick: () -> Unit, onDragCells: ((Int,Int)->Unit)? = null,
               onLongClickAt: ((Offset) -> Unit)? = null,
               columns: Int = settings.cols, isDock: Boolean = false) {
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val iconDp = if (isDock) dockIconSizeDp(settings.iconSize, settings.dockCount, screenWidthDp)
                 else effectiveIconSizeDp(settings.iconSize, columns, screenWidthDp)
    var center by remember { mutableStateOf(Offset.Zero) }
    fun fireLongClick() { if (onLongClickAt != null) onLongClickAt(center) else onLongClick() }
    var drag by remember { mutableStateOf(Offset.Zero) }; var dragging by remember { mutableStateOf(false) }
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.offset(x=drag.x.dp,y=drag.y.dp).zIndex(if(dragging)10f else 0f)
            .onGloballyPositioned { c -> val pos=c.positionInRoot()
                center = Offset(pos.x + c.size.width/2f, pos.y + c.size.height/2f) }
            .combinedClickable(onClick=onClick,onLongClick={ if(onDragCells==null) fireLongClick() })
            .pointerInput(folder.name, settings.lockLayout) {
                if (onDragCells != null && !settings.lockLayout) detectDragGesturesAfterLongPress(
                    onDragStart={dragging=true},
                    onDragEnd={ val dx=(drag.x/labelWidthDp(columns,screenWidthDp)).toInt(); val dy=(drag.y/(iconDp+38)).toInt(); drag=Offset.Zero; dragging=false
                        if(dx==0&&dy==0) fireLongClick() else onDragCells(dx,dy) },
                    onDragCancel={drag=Offset.Zero;dragging=false},
                    onDrag={c,a->c.consume();drag+=Offset(a.x/density,a.y/density)})
            }.padding(vertical=4.dp)) {
        Box(Modifier.size(iconDp.dp).clip(shapeFor(settings.iconShape,iconDp))
            .background(Color.White.copy(alpha=if(dark)0.28f else 0.45f)).padding(6.dp)) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                for (r in 0..1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    for (c in 0..1) {
                        val app = folder.apps.getOrNull(r*2+c)?.let { appsByKey[it] }
                        Box(Modifier.size(((iconDp-18)/2).coerceAtLeast(14).dp).clip(shapeFor(settings.iconShape,iconDp/2))) {
                            if (app != null) { val ic = rememberAppIcon(app,settings); if(ic!=null) Image(ic,app.label,Modifier.fillMaxSize(),contentScale=ContentScale.Fit) }
                        }
                    }
                }
            }
        }
        if (settings.showLabels) { Spacer(Modifier.height(3.dp))
            Text(folder.name,color=Color.White,fontSize=(effectiveLabelSizeSp(settings.labelSize,columns)*settings.fontScale).sp,maxLines=1,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center,modifier=Modifier.width(labelWidthDp(columns,screenWidthDp).dp)) }
    }
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, alpha: Float = 0.35f, radius: Int = 28, dark: Boolean = true, content: @Composable BoxScope.() -> Unit) {
    if (alpha <= 0.01f) {
        Box(modifier, content = content)
    } else {
        Box(modifier.clip(RoundedCornerShape(radius.dp))
            .background(if (dark) Color.White.copy(alpha=alpha*0.55f) else Color.White.copy(alpha=alpha))
            .border(0.7.dp, Color.White.copy(alpha=0.35f), RoundedCornerShape(radius.dp)), content = content)
    }
}
