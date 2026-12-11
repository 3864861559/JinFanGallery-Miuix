package com.jinfan.gallery.miuix

import android.graphics.Bitmap
import android.media.MediaPlayer
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val GlassFill = Color(0xE8FFFFFF)
private val GlassStroke = Color(0x14000000)

@Composable
fun ActivationScreen(onEnter: () -> Unit) {
    Box(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.background), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("欢迎使用金凡图库", style = miuixText(32, FontWeight.Bold))
            Spacer(Modifier.height(120.dp))
            Box(
                Modifier.size(96.dp).clip(RoundedCornerShape(48.dp))
                    .background(MiuixTheme.colorScheme.primary).clickable { onEnter() },
                contentAlignment = Alignment.Center
            ) { Text("›", style = miuixText(40, FontWeight.Bold, MiuixTheme.colorScheme.onPrimary)) }
        }
    }
}

@Composable
fun GalleryScreen(
    groups: List<DayGroup>,
    showVideos: Boolean,
    columns: Int,
    onOpen: (MediaItem) -> Unit,
    onPreview: (MediaItem?) -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.background).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("图库", style = miuixText(32, FontWeight.Bold))
            Spacer(Modifier.weight(1f))
            CircleButton("⌕") { onSearch() }
            Spacer(Modifier.width(8.dp))
            CircleButton("⚙") { onSettings() }
            Spacer(Modifier.width(8.dp))
            CircleButton("ⓘ") { onAbout() }
        }

        val visible = remember(groups, showVideos) {
            if (showVideos) groups else groups.map { it.copy(items = it.items.filter { m -> !m.video }) }.filter { it.items.isNotEmpty() }
        }
        val rows = remember(visible) {
            buildList<Any> {
                visible.forEach { g -> add(g); addAll(g.items) }
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(count = rows.size, span = { idx -> if (rows[idx] is DayGroup) GridItemSpan(columns) else GridItemSpan(1) }) { idx ->
                when (val row = rows[idx]) {
                    is DayGroup -> Row(
                        Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(row.label, style = miuixText(24, FontWeight.Bold))
                        Spacer(Modifier.width(8.dp))
                        Text("${row.items.size} 项", style = miuixText(14, color = MiuixTheme.colorScheme.onBackgroundVariant))
                    }
                    is MediaItem -> ThumbCell(row, onClick = { onOpen(row) }, onLongPress = { onPreview(row) })
                }
            }
        }
    }
}

@Composable
private fun ThumbCell(item: MediaItem, onClick: () -> Unit, onLongPress: () -> Unit) {
    val ctx = LocalContext.current
    var bmp by remember(item.uri) { mutableStateOf<Bitmap?>(Thumbs.cached(item.uri.toString())) }
    LaunchedEffect(item.uri) { if (bmp == null) bmp = Thumbs.load(ctx, item) }
    Box(
        Modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp))
            .background(MiuixTheme.colorScheme.surfaceVariant)
            .pointerInput(item.uri) {
                detectTapGestures(onTap = { onClick() }, onLongPress = { onLongPress() })
            }
    ) {
        bmp?.let {
            Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        if (item.video) {
            Text("▶", style = miuixText(22, FontWeight.Bold, Color.White), modifier = Modifier.align(Alignment.Center))
            Box(
                Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(RoundedCornerShape(6.dp))
                    .background(Color(0x99000000)).padding(horizontal = 5.dp, vertical = 1.dp)
            ) { Text(MediaRepo.formatDuration(item.durationMs), style = miuixText(11, color = Color.White)) }
        }
    }
}

@Composable
fun PreviewOverlay(item: MediaItem, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var bmp by remember(item.uri) { mutableStateOf<Bitmap?>(Thumbs.cached(item.uri.toString())) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(item.uri) {
        if (bmp == null) bmp = Thumbs.load(ctx, item)
        shown = true
    }
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (shown) 1f else 0.88f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = 0.72f, stiffness = 420f
        ),
        label = "preview"
    )
    Box(
        Modifier.fillMaxSize().background(Color(0xAA000000))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        contentAlignment = Alignment.Center
    ) {
        bmp?.let {
            Image(
                it.asImageBitmap(), null, contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth(0.9f).aspectRatio(1f)
                    .clip(RoundedCornerShape(20.dp)).graphicsLayer { scaleX = scale; scaleY = scale }
            )
        }
    }
}

@Composable
fun ViewerScreen(item: MediaItem, onClose: () -> Unit, onDelete: () -> Unit, onMore: () -> Unit) {
    val ctx = LocalContext.current
    var bmp by remember(item.uri) { mutableStateOf<Bitmap?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(item.uri) {
        bmp = runCatching {
            ctx.contentResolver.openInputStream(item.uri)?.use { android.graphics.BitmapFactory.decodeStream(it) }
        }.getOrNull()
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        bmp?.let {
            Image(
                it.asImageBitmap(), null, contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y
                }.pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 5f)
                        offset = if (scale <= 1.01f) Offset.Zero else offset + pan
                    }
                }.pointerInput(Unit) {
                    detectTapGestures { if (scale <= 1.01f) onClose() else { scale = 1f; offset = Offset.Zero } }
                }
            )
        }
        Box(Modifier.statusBarsPadding().padding(12.dp)) { CircleButton("‹") { onClose() } }
        BottomPill(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp),
            listOf("删除" to onDelete, "更多" to onMore)
        )
    }
}

@Composable
fun VideoScreen(
    item: MediaItem,
    onClose: () -> Unit,
    onSend: () -> Unit,
    onDelete: () -> Unit,
    onMore: () -> Unit
) {
    val ctx = LocalContext.current
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var prepared by remember { mutableStateOf(false) }
    var surface by remember { mutableStateOf<Surface?>(null) }
    var playing by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }
    var position by remember { mutableFloatStateOf(0f) }
    var duration by remember { mutableFloatStateOf(1f) }
    var showBar by remember { mutableStateOf(true) }

    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_STOP) {
        if (prepared) {
            val wasPlaying = runCatching { player?.isPlaying == true }.getOrDefault(false)
            val pos = runCatching { (player?.currentPosition ?: 0).toLong() }.getOrDefault(0)
            if (wasPlaying) PlaybackService.start(ctx, item.uri, "视频 · " + MediaRepo.formatDuration(pos), null)
        }
    }

    DisposableEffect(item.uri) {
        val mp = MediaPlayer()
        runCatching {
            mp.setDataSource(ctx, item.uri)
            mp.setOnPreparedListener {
                prepared = true
                duration = it.duration.toFloat().coerceAtLeast(1f)
                surface?.let { s -> runCatching { it.setSurface(s) } }
                it.start(); playing = true
            }
            mp.setOnErrorListener { _, _, _ -> true }
            mp.prepareAsync()
        }
        player = mp
        onDispose { runCatching { mp.release() }; player = null; prepared = false }
    }

    LaunchedEffect(surface, prepared) {
        if (prepared) runCatching { player?.setSurface(surface) }
    }

    LaunchedEffect(playing) {
        while (playing) {
            player?.let { if (it.isPlaying) position = it.currentPosition.toFloat() }
            delay(300)
        }
    }
    LaunchedEffect(showBar, playing) {
        if (showBar && playing) { delay(3200); showBar = false }
    }

    Box(Modifier.fillMaxSize().background(Color.Black).clickable { showBar = !showBar }) {
        AndroidView(
            factory = { c ->
                SurfaceView(c).also { sv ->
                    sv.holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(h: SurfaceHolder) { surface = h.surface }
                        override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, hh: Int) { surface = h.surface }
                        override fun surfaceDestroyed(h: SurfaceHolder) { surface = null }
                    })
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        Box(Modifier.statusBarsPadding().padding(12.dp)) { CircleButton("‹") { onClose() } }

        if (showBar) {
            Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(12.dp)) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(GlassFill)
                        .border(1.dp, GlassStroke, RoundedCornerShape(26.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(40.dp).clickable {
                        player?.let {
                            if (it.isPlaying) { it.pause(); playing = false } else { it.start(); playing = true }
                        }
                    }, contentAlignment = Alignment.Center) {
                        Text(if (playing) "❚❚" else "▶", style = miuixText(18, FontWeight.Bold))
                    }
                    Box(
                        Modifier.weight(1f).height(24.dp).pointerInput(duration) {
                            detectHorizontalDragGestures { change, _ ->
                                val ratio = (change.position.x / size.width).coerceIn(0f, 1f)
                                position = ratio * duration
                                player?.seekTo(position.toInt())
                            }
                        }
                    ) {
                        Box(Modifier.align(Alignment.CenterStart).fillMaxWidth().height(3.dp)
                            .clip(RoundedCornerShape(2.dp)).background(Color(0x33FFFFFF)))
                        Box(Modifier.align(Alignment.CenterStart)
                            .fillMaxWidth((position / duration).coerceIn(0f, 1f)).height(3.dp)
                            .clip(RoundedCornerShape(2.dp)).background(Color(0xFF303030)))
                    }
                    Box(Modifier.size(40.dp).clickable {
                        muted = !muted
                        player?.setVolume(if (muted) 0f else 1f, if (muted) 0f else 1f)
                    }, contentAlignment = Alignment.Center) {
                        Text(if (muted) "静" else "声", style = miuixText(13, color = MiuixTheme.colorScheme.onBackgroundVariant))
                    }
                }
                Spacer(Modifier.height(10.dp))
                BottomPill(Modifier.fillMaxWidth(), listOf("发送" to onSend, "删除" to onDelete, "更多" to onMore))
            }
        }
    }
}

@Composable
fun SettingsScreen(
    showVideos: Boolean,
    columns: Int,
    sharedTransition: Boolean,
    onSharedTransition: (Boolean) -> Unit,
    onShowVideos: (Boolean) -> Unit,
    onColumns: (Int) -> Unit,
    onAbout: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(MiuixTheme.colorScheme.background)
            .statusBarsPadding().padding(horizontal = 16.dp)
    ) {
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleButton("‹") { onBack() }
            Spacer(Modifier.width(12.dp))
            Text("设置", style = miuixText(32, FontWeight.Bold))
        }
        Spacer(Modifier.height(20.dp))

        SectionCard {
            Text("网络列数", style = miuixText(17, FontWeight.Medium))
            Spacer(Modifier.height(10.dp))
            SegmentedControl(listOf("3 列", "4 列", "5 列"),
                selected = when (columns) { 3 -> 0; 4 -> 1; else -> 2 }) { idx ->
                onColumns(listOf(3, 4, 5)[idx])
            }
        }

        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("显示视频", style = miuixText(17, FontWeight.Medium), modifier = Modifier.weight(1f))
            Toggle(showVideos) { onShowVideos(it) }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "外观跟随系统深色模式",
            style = miuixText(14, color = MiuixTheme.colorScheme.onBackgroundVariant),
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Spacer(Modifier.height(28.dp))
        Text("页面转场", style = miuixText(17, FontWeight.Medium), modifier = Modifier.padding(horizontal = 4.dp))
        Spacer(Modifier.height(10.dp))
        SegmentedControl(listOf("一镜到底", "原生"), selected = if (sharedTransition) 0 else 1) { idx ->
            onSharedTransition(idx == 0)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            if (sharedTransition) "应用内连续放大转场（共享元素），设备不支持时自动退回淡入"
            else "跟随系统默认的淡入淡出",
            style = miuixText(14, color = MiuixTheme.colorScheme.onBackgroundVariant),
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Spacer(Modifier.height(32.dp))
        Text(
            "关于金凡图库",
            style = miuixText(18, FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 4.dp).clickable { onAbout() }
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().shadow(12.dp, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(MiuixTheme.colorScheme.surface)
            .padding(16.dp)
    ) { content() }
}

@Composable
private fun SegmentedControl(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Color(0xFFE3E8F5)).padding(4.dp)
    ) {
        options.forEachIndexed { i, label ->
            val sel = i == selected
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                    .background(
                        if (sel) SolidColor(Color(0xFF2F6BFF))
                        else SolidColor(Color.Transparent)
                    )
                    .clickable { onSelect(i) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = miuixText(16, if (sel) FontWeight.Medium else FontWeight.Normal,
                        if (sel) Color.White else MiuixTheme.colorScheme.onBackgroundVariant)
                )
            }
        }
    }
}

@Composable
private fun Toggle(on: Boolean, onChange: (Boolean) -> Unit) {
    Box(
        Modifier.size(52.dp, 30.dp).clip(RoundedCornerShape(15.dp))
            .background(if (on) Color(0xFF2F6BFF) else Color(0xFFDDE1EA))
            .clickable { onChange(!on) },
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(Modifier.padding(3.dp).size(24.dp).clip(RoundedCornerShape(12.dp)).background(Color.White))
    }
}

private data class Ver(val v: String, val text: String)

private val CHANGELOG = listOf(
    Ver("v2.3", "新增后台播放：切后台后视频继续播放，按官方规范写入 miui.focus.param，支持小米超级岛（OS3）与焦点通知（OS2）。"),
    Ver("v2.2", "设置页与关于页按澎湃美学重绘：白色大圆角卡片、蓝色分段胶囊、发光开关；版本日志合并去重。"),
    Ver("v2.1", "修复 3D touch 预览，支持金标安卓的一镜到底。"),
    Ver("v2.0", "全面底层重构，部分功能可能未适配完全。"),
    Ver("v1.8", "看图页底栏（删除 / 更多）；引导页只在首次启动或升级后出现。"),
    Ver("v1.7", "视频播放：网格时长角标、全屏播放条、发送 / 删除 / 更多。"),
    Ver("v1.6", "双指缩放、拖动、双击复位；放大状态下单击不再误退出。"),
    Ver("v1.5", "看大图支持双指放大与拖动，双击复位。"),
    Ver("v1.4", "关于页加入功能介绍与完整版本日志。"),
    Ver("v1.3", "新增右上角「更多」入口与关于页；长按关于页图标进入彩蛋。"),
    Ver("v1.2", "换回第一版图标；预览支持点空白收起；移除底部悬浮栏。"),
    Ver("v1.1", "新增短按看大图；欢迎页只在首次启动出现。"),
    Ver("v1.0", "初版：日期分组网格、缩略图缓存、长按 3D Touch 预览。"),
)

@Composable
fun AboutScreen(onBack: () -> Unit, onEgg: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MiuixTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleButton("‹") { onBack() }
            Spacer(Modifier.width(12.dp))
            Text("关于", style = miuixText(32, FontWeight.Bold))
        }
        androidx.compose.foundation.lazy.LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp)
        ) {
            item {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(64.dp).clip(RoundedCornerShape(16.dp))
                                .background(MiuixTheme.colorScheme.primaryContainer)
                                .pointerInput(Unit) { detectTapGestures(onLongPress = { onEgg() }) },
                            contentAlignment = Alignment.Center
                        ) { Text("金", style = miuixText(28, FontWeight.Bold, MiuixTheme.colorScheme.primary)) }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("金凡图库", style = miuixText(24, FontWeight.Bold))
                            Text("Miuix 重构版 · 2.2", style = miuixText(14, color = MiuixTheme.colorScheme.onBackgroundVariant))
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("由野正 レイ开发与调试。一个不想被系统绑架的图库。", style = miuixText(16))
                    Spacer(Modifier.height(8.dp))
                    Text("长按上面的图标有彩蛋。", style = miuixText(13, color = MiuixTheme.colorScheme.onBackgroundVariant))
                }
            }
            item {
                Spacer(Modifier.height(20.dp))
                Text("版本日志", style = miuixText(20, FontWeight.Bold), modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp))
            }
            items(CHANGELOG.size) { i ->
                val ver = CHANGELOG[i]
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp)) {
                    Text(ver.v, style = miuixText(15, FontWeight.Bold), modifier = Modifier.width(56.dp))
                    Text(ver.text, style = miuixText(14, color = MiuixTheme.colorScheme.onBackgroundVariant))
                }
            }
        }
    }
}

@Composable
fun EggScreen(onBack: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black).clickable { onBack() }, contentAlignment = Alignment.Center) {
        Text("Ciallo～(∠・ω< )⌒★", style = miuixText(28, FontWeight.Bold, Color.White))
    }
}

@Composable
fun CircleButton(glyph: String, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).shadow(6.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp)).background(GlassFill)
            .border(1.dp, GlassStroke, RoundedCornerShape(20.dp)).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) { Text(glyph, style = miuixText(16, FontWeight.Medium)) }
}

@Composable
fun BottomPill(modifier: Modifier = Modifier, actions: List<Pair<String, () -> Unit>>) {
    Row(
        modifier.shadow(10.dp, RoundedCornerShape(28.dp))
            .clip(RoundedCornerShape(28.dp)).background(GlassFill)
            .border(1.dp, GlassStroke, RoundedCornerShape(28.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        actions.forEach { (label, action) ->
            Column(
                Modifier.weight(1f).clickable { action() }.padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) { Text(label, style = miuixText(16, FontWeight.Medium)) }
        }
    }
}
