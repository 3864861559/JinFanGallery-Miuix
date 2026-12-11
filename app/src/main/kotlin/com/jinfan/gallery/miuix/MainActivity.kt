package com.jinfan.gallery.miuix

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        runCatching { stopService(Intent(this, PlaybackService::class.java)) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val dark = isSystemInDarkTheme()
            MiuixTheme(colors = if (dark) darkColorScheme() else lightColorScheme()) {
                App()
            }
        }
    }
}

sealed interface Screen {
    data object Home : Screen
    data class Viewer(val item: MediaItem) : Screen
    data class Video(val item: MediaItem) : Screen
    data object About : Screen
    data object Egg : Screen
    data object Settings : Screen
}

@Composable
private fun App() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("launch", Context.MODE_PRIVATE) }
    val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
    val current = stack.last()
    var groups by remember { mutableStateOf<List<DayGroup>>(emptyList()) }
    var detailItem by remember { mutableStateOf<MediaItem?>(null) }
    var showVideos by remember { mutableStateOf(prefs.getBoolean("show_videos", true)) }
    var sharedTransition by remember { mutableStateOf(prefs.getBoolean("shared_transition", true)) }
    var preview by remember { mutableStateOf<MediaItem?>(null) }
    var columns by remember { mutableStateOf(prefs.getInt("columns", 3)) }
    val scope = rememberCoroutineScope()

    BackHandler(enabled = stack.size > 1) { stack.removeAt(stack.lastIndex) }

    val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
    } else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    LaunchedEffect(Unit) {
        val ok = permissions.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
        if (!ok) permissionLauncher.launch(permissions)
        groups = runCatching { MediaRepo.load(context) }.getOrDefault(emptyList())
    }

    val reload: () -> Unit = {
        scope.launch {
            groups = runCatching { MediaRepo.load(context) }.getOrDefault(groups)
            if (stack.last() !is Screen.Home) stack.removeAt(stack.lastIndex)
        }
    }

    Box(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.background)) {
        AnimatedContent(
            targetState = current,
            transitionSpec = {
                if (sharedTransition) {
                    (scaleIn(initialScale = 0.92f, animationSpec = tween(240)) + fadeIn(tween(200)))
                        .togetherWith(fadeOut(tween(140)))
                } else {
                    fadeIn(tween(160)).togetherWith(fadeOut(tween(120)))
                }
            },
            label = "page"
        ) { screen ->
            when (screen) {
                Screen.Home -> GalleryScreen(
                    groups = groups,
                    showVideos = showVideos,
                    columns = columns,
                    onOpen = { stack.add(if (it.video) Screen.Video(it) else Screen.Viewer(it)) },
                    onPreview = { preview = it },
                    onSearch = { },
                    onSettings = { stack.add(Screen.Settings) },
                    onAbout = { stack.add(Screen.About) }
                )
                is Screen.Viewer -> ViewerScreen(
                    item = screen.item,
                    onClose = { if (stack.size > 1) stack.removeAt(stack.lastIndex) },
                    onDelete = {
                        scope.launch {
                            runCatching { context.contentResolver.delete(screen.item.uri, null, null) }
                            reload()
                        }
                    },
                    onMore = { detailItem = screen.item }
                )
                is Screen.Video -> VideoScreen(
                    item = screen.item,
                    onClose = { if (stack.size > 1) stack.removeAt(stack.lastIndex) },
                    onSend = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "video/*"
                            putExtra(Intent.EXTRA_STREAM, screen.item.uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching { context.startActivity(Intent.createChooser(intent, "发送")) }
                    },
                    onDelete = {
                        scope.launch {
                            runCatching { context.contentResolver.delete(screen.item.uri, null, null) }
                            reload()
                        }
                    },
                    onMore = { detailItem = screen.item }
                )
                Screen.About -> AboutScreen(
                    onBack = { if (stack.size > 1) stack.removeAt(stack.lastIndex) },
                    onEgg = { stack.add(Screen.Egg) }
                )
                Screen.Egg -> EggScreen(onBack = { if (stack.size > 1) stack.removeAt(stack.lastIndex) })
                Screen.Settings -> SettingsScreen(
                    showVideos = showVideos,
                    columns = columns,
                    sharedTransition = sharedTransition,
                    onSharedTransition = {
                        sharedTransition = it
                        prefs.edit().putBoolean("shared_transition", it).apply()
                    },
                    onShowVideos = { v -> showVideos = v; prefs.edit().putBoolean("show_videos", v).apply() },
                    onColumns = { v -> columns = v; prefs.edit().putInt("columns", v).apply() },
                    onAbout = { stack.add(Screen.About) },
                    onBack = { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
                )
            }
        }

        preview?.let { p ->
            PreviewOverlay(p) { preview = null }
        }

        detailItem?.let { item ->
            Box(
                Modifier.fillMaxSize().background(Color(0x66000000)).clickable { detailItem = null },
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(12.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MiuixTheme.colorScheme.surface)
                        .padding(vertical = 8.dp)
                ) {
                    SheetRow("详情") {
                        detailItem = null
                        Toast.makeText(context, item.uri.toString(), Toast.LENGTH_LONG).show()
                    }
                    SheetRow("用其他应用打开") {
                        detailItem = null
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(item.uri, if (item.video) "video/*" else "image/*")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching { context.startActivity(intent) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetRow(label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 20.dp, vertical = 16.dp)) {
        Text(label, style = miuixText(16))
    }
}
