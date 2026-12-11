package com.jinfan.gallery.miuix

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.LruCache
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.io.File
import java.io.FileOutputStream

/**
 * 后台继续播放：MediaPlayer + MediaSession + 媒体样式通知。
 * 小米 / HyperOS 会依据该媒体通知自动投射到「小米超级岛」。
 */
class PlaybackService : Service() {

    companion object {
        const val ACTION_PLAY = "com.jinfan.gallery.miuix.PLAY"
        const val ACTION_PAUSE = "com.jinfan.gallery.miuix.PAUSE"
        const val ACTION_SEEK = "com.jinfan.gallery.miuix.SEEK"
        const val ACTION_STOP = "com.jinfan.gallery.miuix.STOP"
        const val EXTRA_URI = "extra_uri"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_ART = "extra_art"
        const val CHANNEL_ID = "playback"

        fun start(ctx: Context, uri: Uri, title: String, art: Bitmap?) {
            val i = Intent(ctx, PlaybackService::class.java).apply {
                action = ACTION_PLAY
                putExtra(EXTRA_URI, uri.toString())
                putExtra(EXTRA_TITLE, title)
            }
            saveArt(ctx, uri, art)
            ContextCompat.startForegroundService(ctx, i)
        }

        fun pause(ctx: Context) {
            ctx.startService(Intent(ctx, PlaybackService::class.java).apply { action = ACTION_PAUSE })
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, PlaybackService::class.java))
        }

        private fun artFile(ctx: Context, uri: Uri) = File(ctx.cacheDir, "art_${uri.hashCode()}.jpg")

        fun saveArt(ctx: Context, uri: Uri, bmp: Bitmap?) {
            bmp ?: return
            runCatching {
                FileOutputStream(artFile(ctx, uri)).use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            }
        }

        fun loadArt(ctx: Context, uri: Uri): Bitmap? =
            runCatching { android.graphics.BitmapFactory.decodeFile(artFile(ctx, uri).absolutePath) }.getOrNull()
    }

    private var player: MediaPlayer? = null
    private var session: MediaSession? = null
    private var currentUri: Uri? = null
    private var title: String = ""
    private var durationMs: Long = 0
    private var started = false

    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            updateNotification()
            handler.postDelayed(this, 500)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> {
                val uriStr = intent.getStringExtra(EXTRA_URI)
                if (uriStr != null && uriStr != currentUri?.toString()) {
                    startPlayback(Uri.parse(uriStr), intent.getStringExtra(EXTRA_TITLE) ?: "视频")
                }
            }
            ACTION_PAUSE -> { player?.let { if (it.isPlaying) it.pause() else it.start() }; updateNotification() }
            ACTION_STOP -> { stopSelf() }
            ACTION_SEEK -> { }
        }
        return START_NOT_STICKY
    }

    private fun startPlayback(uri: Uri, t: String) {
        player?.release()
        player = MediaPlayer().apply {
            setDataSource(this@PlaybackService, uri)
            setOnPreparedListener {
                durationMs = it.duration.toLong()
                it.start()
                started = true
                handler.removeCallbacks(ticker)
                handler.post(ticker)
            }
            prepareAsync()
        }
        currentUri = uri
        title = t
        createSessionIfNeeded()
        startForeground(1001, buildNotification())
    }

    private fun createSessionIfNeeded() {
        if (session != null) return
        session = MediaSession(this, "JinFanGallery").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() { player?.start(); updateNotification() }
                override fun onPause() { player?.pause(); updateNotification() }
                override fun onSeekTo(pos: Long) { player?.seekTo(pos.toInt()); updateNotification() }
                override fun onStop() { stopSelf() }
            })
            setFlags(MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS)
            isActive = true
        }
    }

    private fun updateSessionState() {
        val p = player ?: return
        val playing = runCatching { p.isPlaying == true }.getOrDefault(false)
        val pos = runCatching { p.currentPosition.toLong() }.getOrDefault(0L)
        session?.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, "金凡图库")
                .putBitmap(MediaMetadata.METADATA_KEY_ART, currentUri?.let { loadArt(this, it) })
                .putLong(MediaMetadata.METADATA_KEY_DURATION, durationMs)
                .build()
        )
        session?.setPlaybackState(
            PlaybackState.Builder()
                .setState(
                    if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    pos,
                    if (playing) 1f else 0f,
                    SystemClock.elapsedRealtime()
                )
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_SEEK_TO or PlaybackState.ACTION_STOP
                )
                .build()
        )
    }

    private fun buildNotification(): Notification {
        val p = player
        val playing: Boolean = runCatching { p?.isPlaying == true }.getOrDefault(false)
        val pos: Long = runCatching { (p?.currentPosition ?: 0).toLong() }.getOrDefault(0L)
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(EXTRA_URI, currentUri?.toString())
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val toggle = PendingIntent.getService(
            this, 1,
            Intent(this, PlaybackService::class.java).apply {
                action = if (playing) ACTION_PAUSE else ACTION_PLAY
                putExtra(EXTRA_URI, currentUri?.toString())
                putExtra(EXTRA_TITLE, title)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this, 2,
            Intent(this, PlaybackService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val art = currentUri?.let { loadArt(this, it) }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(MediaRepo.formatDuration(pos) + " / " + MediaRepo.formatDuration(durationMs))
            .setLargeIcon(art)
            .setContentIntent(open)
            .setOngoing(playing)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setMediaSession(android.support.v4.media.session.MediaSessionCompat.Token.fromToken(session!!.sessionToken))
                    .setShowActionsInCompactView(0, 1)
            )
            .addAction(if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (playing) "暂停" else "播放", toggle)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "停止", stop)

        attachFocusIslandExtras(builder, playing, pos, art)
        return builder.build()
    }

    /**
     * 小米超级岛 / 焦点通知：按《小米超级岛通知模板库》文本组件 2 + 识别图形组件 1 填充。
     * 模板编号 2：主要文本 1、次要文本 1、识别图形 1。
     */
    private fun attachFocusIslandExtras(
        b: NotificationCompat.Builder,
        playing: Boolean,
        pos: Long,
        art: Bitmap?
    ) {
        val baseInfo = """
            {"type":1,
             "title":"${esc(title)}",
             "content":"${esc(if (playing) "正在播放" else "已暂停")} · ${MediaRepo.formatDuration(pos)}/${MediaRepo.formatDuration(durationMs)}",
             "colorTitle":"#000000","colorTitleDark":"#FFFFFF",
             "colorContent":"#000000","colorContentDark":"#FFFFFF",
             "showDivider":false,"showContentDivider":false}
        """.trimIndent().replace("\n", "")

        b.setSubText(if (playing) "正在播放" else "已暂停")
        b.setProgress(
            (durationMs / 1000).toInt().coerceAtLeast(1),
            (pos / 1000).toInt(),
            false
        )
        b.setShowWhen(false)

        // 第三方 App 可写入的焦点通知字段（系统仅在读取时生效，未适配的机型会忽略）
        android.util.Log.d("IslandFocus", "param_v2=$baseInfo")
        runCatching {
            b.extras.putString("miui.focus.param", "{\"param_v2\":$baseInfo}")
            b.extras.putString("miui.focus.picInfo", "{\"pic\":\"miui.focus.pic_large_v2\",\"type\":1}")
            b.extras.putBoolean("miui.focus.island", true)
        }
    }

    private fun esc(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ")

    private fun updateNotification() {
        if (player == null) return
        updateSessionState()
        runCatching {
            val nm = getSystemService(NotificationManager::class.java)
            nm.notify(1001, buildNotification())
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, "视频播放", NotificationManager.IMPORTANCE_LOW).apply {
                description = "后台播放视频时显示"
                setShowBadge(false)
                enableVibration(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        runCatching { player?.release() }
        session?.release()
        player = null
        session = null
        super.onDestroy()
    }
}
