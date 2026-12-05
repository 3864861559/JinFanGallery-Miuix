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
import androidx.compose.ui.graphics.Color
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
    Column(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.background).statusBarsPadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircleButton("‹") { onBack() }
            Spacer(Modifier.width(12.dp))
            Text("设置", style = miuixText(24, FontWeight.Bold))
        }
        Spacer(Modifier.height(16.dp))
        Card(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
            Column(Modifier.padding(16.dp)) {
                Text("网格列数", style = miuixText(16))
                Spacer(Modifier.height(8.dp))
                Row {
                    listOf(3, 4, 5).forEach { n ->
                        ChoiceChip("$n 列", columns == n) { onColumns(n) }
                        Spacer(Modifier.width(8.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("显示视频", style = miuixText(16), modifier = Modifier.weight(1f))
                    Toggle(showVideos) { onShowVideos(it) }
                }
                Spacer(Modifier.height(12.dp))
                Text("外观跟随系统深色模式", style = miuixText(13, color = MiuixTheme.colorScheme.onBackgroundVariant))
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
            Column(Modifier.padding(16.dp)) {
                Text("页面转场", style = miuixText(16))
                Spacer(Modifier.height(8.dp))
                Row {
                    ChoiceChip("一镜到底", sharedTransition) { onSharedTransition(true) }
                    Spacer(Modifier.width(8.dp))
                    ChoiceChip("原生", !sharedTransition) { onSharedTransition(false) }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (sharedTransition) "应用内连续放大转场（共享元素），设备不支持时自动退回淡入"
                    else "跟随系统默认的淡入淡出",
                    style = miuixText(13, color = MiuixTheme.colorScheme.onBackgroundVariant)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
            Column(Modifier.padding(16.dp)) {
                Text("关于金凡图库", style = miuixText(16), modifier = Modifier.clickable { onAbout() })
            }
        }
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.surfaceVariant
    val fg = if (selected) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onBackground
    Box(Modifier.clip(RoundedCornerShape(16.dp)).background(bg).clickable { onClick() }
        .padding(horizontal = 14.dp, vertical = 8.dp)) {
        Text(label, style = miuixText(14, color = fg))
    }
}

@Composable
private fun Toggle(on: Boolean, onChange: (Boolean) -> Unit) {
    Box(
        Modifier.size(48.dp, 28.dp).clip(RoundedCornerShape(14.dp))
            .background(if (on) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.surfaceVariant)
            .clickable { onChange(!on) },
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(Modifier.padding(2.dp).size(24.dp).clip(RoundedCornerShape(12.dp)).background(Color.White))
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit, onEgg: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.background).statusBarsPadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircleButton("‹") { onBack() }
            Spacer(Modifier.width(12.dp))
            Text("关于", style = miuixText(24, FontWeight.Bold))
        }
        Spacer(Modifier.height(16.dp))
        Card(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
            Column(Modifier.padding(16.dp)) {
                Text("金凡图库", style = miuixText(24, FontWeight.Bold))
                Spacer(Modifier.height(4.dp))
                Text("Miuix 重构版 · 2.0", style = miuixText(14, color = MiuixTheme.colorScheme.onBackgroundVariant))
                Spacer(Modifier.height(16.dp))
                Text("由野正 レイ开发与调试。一个不想被系统绑架的图库。", style = miuixText(16))
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier.size(64.dp).clip(RoundedCornerShape(16.dp))
                        .background(MiuixTheme.colorScheme.primaryContainer)
                        .pointerInput(Unit) { detectTapGestures(onLongPress = { onEgg() }) },
                    contentAlignment = Alignment.Center
                ) { Text("金", style = miuixText(28, FontWeight.Bold, MiuixTheme.colorScheme.primary)) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
            Column(Modifier.padding(16.dp)) {
                Text("更新日志", style = miuixText(18, FontWeight.Bold))
                Spacer(Modifier.height(8.dp))
                Text(
                    "v2.0　全面重构版：整包改用 Kotlin + Compose + Miuix，字体换 MiSans，支持深色模式与毛玻璃底栏。\n\n" +
                        "v1.8　看图页底栏；引导页只在首次启动出现。\n" +
                        "v1.7　视频播放、时长角标。\n" +
                        "v1.6　双指缩放、双击复位。",
                    style = miuixText(14, color = MiuixTheme.colorScheme.onBackgroundVariant)
                )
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
