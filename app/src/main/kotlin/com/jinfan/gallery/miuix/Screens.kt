package com.jinfan.gallery.miuix

import android.graphics.Bitmap
import android.media.MediaPlayer
import android.view.SurfaceView
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.aspectRatio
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
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Text

/* ---------------------------------------------------------------- 引导页 */

@Composable
fun ActivationScreen(onEnter: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Tokens.Background),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("欢迎使用金凡图库", style = miuixText(32, FontWeight.Bold))
            Spacer(Modifier.height(120.dp))
            Box(
                Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(48.dp))
                    .background(Tokens.Primary)
                    .clickable { onEnter() },
                contentAlignment = Alignment.Center
            ) {
                Text("›", style = miuixText(40, FontWeight.Bold, Tokens.OnPrimary))
            }
        }
    }
}

/* ---------------------------------------------------------------- 图库主页 */

@Composable
fun GalleryScreen(
    groups: List<DayGroup>,
    onOpen: (MediaItem) -> Unit,
    onAbout: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.background).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("图库", style = miuixText(32, FontWeight.Bold))
            Spacer(Modifier.weight(1f))
            CircleButton("⌕") { }
            Spacer(Modifier.size(8.dp))
            CircleButton("▦") { onAbout() }
        }
        val rows = remember(groups) {
            buildList<Any> {
                groups.forEach { g ->
                    add(g)
                    addAll(g.items)
                }
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(
                count = rows.size,
                span = { idx -> if (rows[idx] is DayGroup) GridItemSpan(3) else GridItemSpan(1) }
            ) { idx ->
                when (val row = rows[idx]) {
                    is DayGroup -> Row(
                        Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(row.label, style = miuixText(24, FontWeight.Bold))
                        Spacer(Modifier.size(8.dp))
                        Text("${row.items.size} 项", style = miuixText(14, color = MiuixTheme.colorScheme.onBackgroundVariant))
                    }
                    is MediaItem -> ThumbCell(row, onClick = { onOpen(row) })
                }
            }
        }
    }
}

@Composable
private fun ThumbCell(item: MediaItem, onClick: () -> Unit) {
    val ctx = LocalContext.current
    var bmp by remember(item.uri) { mutableStateOf<Bitmap?>(Thumbs.cached(item.uri.toString())) }
    LaunchedEffect(item.uri) {
        if (bmp == null) bmp = Thumbs.load(ctx, item)
    }
    Box(
        Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(MiuixTheme.colorScheme.surfaceVariant)
            .clickable { onClick() }
    ) {
        bmp?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (item.video) {
            Text(
                "▶",
                style = miuixText(22, FontWeight.Bold, Color.White),
                modifier = Modifier.align(Alignment.Center)
            )
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0x99000000))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(MediaRepo.formatDuration(item.durationMs), style = miuixText(11, color = Color.White))
            }
        }
    }
}

/* ---------------------------------------------------------------- 看图 */

@Composable
fun ViewerScreen(
    item: MediaItem,
    onClose: () -> Unit,
    onDelete: () -> Unit,
    onMore: () -> Unit
) {
    val ctx = LocalContext.current
    var bmp by remember(item.uri) { mutableStateOf<Bitmap?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var showBar by remember { mutableStateOf(true) }

    LaunchedEffect(item.uri) {
        bmp = runCatching {
            ctx.contentResolver.openInputStream(item.uri)?.use { input ->
                android.graphics.BitmapFactory.decodeStream(input)
            }
        }.getOrNull()
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        bmp?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale; scaleY = scale
                        translationX = offset.x; translationY = offset.y
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 5f)
                            offset = if (scale <= 1.01f) Offset.Zero else offset + pan
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures {
                            if (scale <= 1.01f) onClose() else { scale = 1f; offset = Offset.Zero }
                        }
                    }
            )
        }

        Box(Modifier.statusBarsPadding().padding(12.dp)) {
            CircleButton("‹") { onClose() }
        }

        if (showBar) {
            BottomPill(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp),
                listOf("删除" to onDelete, "更多" to onMore)
            )
        }
    }
}

/* ---------------------------------------------------------------- 视频 */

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
                duration = it.duration.toFloat().coerceAtLeast(1f)
                it.start()
                playing = true
            }
            mp.prepareAsync()
        }
        player = mp
        onDispose { runCatching { mp.release() } }
    }

    LaunchedEffect(playing) {
        while (playing) {
            player?.let {
                if (it.isPlaying) position = it.currentPosition.toFloat()
            }
            delay(300)
        }
    }

    LaunchedEffect(showBar, playing) {
        if (showBar && playing) {
            delay(3200)
            showBar = false
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black).clickable { showBar = !showBar }) {
        AndroidView(
            factory = { SurfaceView(it).also { sv -> player?.setDisplay(sv.holder) } },
            modifier = Modifier.fillMaxSize()
        )

        Box(Modifier.statusBarsPadding().padding(12.dp)) {
            CircleButton("‹") { onClose() }
        }

        if (showBar) {
            Column(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(12.dp)
            ) {
                // 播放条
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(Color(0xF2FFFFFF))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(40.dp).clickable {
                            player?.let {
                                if (it.isPlaying) { it.pause(); playing = false } else { it.start(); playing = true }
                            }
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (playing) "❚❚" else "▶", style = miuixText(18, FontWeight.Bold))
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(24.dp)
                            .pointerInput(duration) {
                                detectHorizontalDragGestures { change, _ ->
                                    val ratio = (change.position.x / size.width).coerceIn(0f, 1f)
                                    position = ratio * duration
                                    player?.seekTo((position).toInt())
                                }
                            }
                    ) {
                        Box(
                            Modifier.align(Alignment.CenterStart).fillMaxWidth().height(3.dp)
                                .clip(RoundedCornerShape(2.dp)).background(Color(0xFFE4E4E4))
                        )
                        Box(
                            Modifier.align(Alignment.CenterStart)
                                .fillMaxWidth((position / duration).coerceIn(0f, 1f))
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Tokens.TextMain)
                        )
                    }
                    Box(
                        Modifier.size(40.dp).clickable {
                            muted = !muted
                            player?.setVolume(if (muted) 0f else 1f, if (muted) 0f else 1f)
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (muted) "静" else "声", style = miuixText(13, color = MiuixTheme.colorScheme.onBackgroundVariant))
                    }
                }
                Spacer(Modifier.height(10.dp))
                BottomPill(
                    Modifier.fillMaxWidth(),
                    listOf("发送" to onSend, "删除" to onDelete, "更多" to onMore)
                )
            }
        }
    }
}

/* ---------------------------------------------------------------- 关于 / 彩蛋 */

@Composable
fun AboutScreen(onBack: () -> Unit, onEgg: () -> Unit) {
    Box(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircleButton("‹") { onBack() }
                Spacer(Modifier.size(12.dp))
                Text("关于", style = miuixText(24, FontWeight.Bold))
            }
            Spacer(Modifier.height(20.dp))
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
                            .background(Tokens.PrimaryLight)
                            .pointerInput(Unit) {
                                detectTapGestures(onLongPress = { onEgg() })
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("金", style = miuixText(28, FontWeight.Bold, Tokens.Primary))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Card(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                Column(Modifier.padding(16.dp)) {
                    Text("更新日志", style = miuixText(18, FontWeight.Bold))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "v2.0　全面重构版：整包改用 Kotlin + Compose + Miuix，视觉全面对齐 HyperOS；\n" +
                        "　　　图库、看图、视频、关于与彩蛋全部重写，功能一一复刻。\n\n" +
                        "v1.8　看图页底栏（删除 / 更多）；引导页只在首次启动出现。\n" +
                        "v1.7　新增视频播放、时长角标、发送 / 删除 / 更多。\n" +
                        "v1.6　双指缩放、拖动、双击复位；图标回退。",
                        style = miuixText(14, color = MiuixTheme.colorScheme.onBackgroundVariant)
                    )
                }
            }
        }
    }
}

@Composable
fun EggScreen(onBack: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color.Black).clickable { onBack() },
        contentAlignment = Alignment.Center
    ) {
        Text("Ciallo～(∠・ω< )⌒★", style = miuixText(28, FontWeight.Bold, Color.White))
    }
}

/* ---------------------------------------------------------------- 小部件 */

@Composable
fun CircleButton(glyph: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xF2FFFFFF))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(glyph, style = miuixText(22, FontWeight.Bold))
    }
}

@Composable
fun BottomPill(modifier: Modifier = Modifier, actions: List<Pair<String, () -> Unit>>) {
    Row(
        modifier
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xF2FFFFFF))
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        actions.forEach { (label, action) ->
            Column(
                Modifier
                    .weight(1f)
                    .clickable { action() }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(label, style = miuixText(16, FontWeight.Medium))
            }
        }
    }
}
