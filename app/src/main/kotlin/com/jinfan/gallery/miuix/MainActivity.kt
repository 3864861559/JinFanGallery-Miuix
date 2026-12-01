package com.jinfan.gallery.miuix

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MiuixTheme {
                App()
            }
        }
    }
}

private sealed interface Screen {
    data object Activation : Screen
    data object Home : Screen
    data class Viewer(val item: MediaItem) : Screen
    data class Video(val item: MediaItem) : Screen
    data object About : Screen
    data object Egg : Screen
}

@Composable
private fun App() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("launch", android.content.Context.MODE_PRIVATE) }
    var screen by remember { mutableStateOf<Screen>(if (prefs.getBoolean("activated", false)) Screen.Home else Screen.Activation) }
    var groups by remember { mutableStateOf<List<DayGroup>>(emptyList()) }
    var detailItem by remember { mutableStateOf<MediaItem?>(null) }

    val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.any { it }) {
            // 触发重新加载
            groups = groups
        }
    }

    LaunchedEffect(Unit) {
        val ok = permissions.all {
            context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
        }
        if (!ok) permissionLauncher.launch(permissions)
    }

    LaunchedEffect(screen) {
        if (screen is Screen.Home && groups.isEmpty()) {
            groups = try {
                MediaRepo.load(context)
            } catch (t: Throwable) {
                emptyList()
            }
        }
    }

    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val delete: (MediaItem) -> Unit = { item ->
        scope.launch {
            val ok = try {
                context.contentResolver.delete(item.uri, null, null) > 0
            } catch (t: Throwable) {
                false
            }
            Toast.makeText(context, if (ok) "已删除" else "删除失败", Toast.LENGTH_SHORT).show()
            groups = try {
                MediaRepo.load(context)
            } catch (t: Throwable) {
                groups
            }
            screen = Screen.Home
        }
    }

    val share: (MediaItem) -> Unit = { item ->
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = if (item.video) "video/*" else "image/*"
            putExtra(Intent.EXTRA_STREAM, item.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "发送")) }
    }

    Box(Modifier.fillMaxSize().background(Tokens.Background)) {
        when (val s = screen) {
            Screen.Activation -> ActivationScreen(onEnter = {
                prefs.edit().putBoolean("activated", true).apply()
                screen = Screen.Home
            })
            Screen.Home -> GalleryScreen(
                groups = groups,
                onOpen = { screen = if (it.video) Screen.Video(it) else Screen.Viewer(it) },
                onAbout = { screen = Screen.About }
            )
            is Screen.Viewer -> ViewerScreen(
                item = s.item,
                onClose = { screen = Screen.Home },
                onDelete = { delete(s.item) },
                onMore = { detailItem = s.item }
            )
            is Screen.Video -> VideoScreen(
                item = s.item,
                onClose = { screen = Screen.Home },
                onSend = { share(s.item) },
                onDelete = { delete(s.item) },
                onMore = { detailItem = s.item }
            )
            Screen.About -> AboutScreen(onBack = { screen = Screen.Home }, onEgg = { screen = Screen.Egg })
            Screen.Egg -> EggScreen(onBack = { screen = Screen.About })
        }

        detailItem?.let { item ->
            Box(
                Modifier.fillMaxSize().background(Color(0x66000000)).clickable { detailItem = null },
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Tokens.Surface)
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
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(label, style = miuixText(16))
    }
}
