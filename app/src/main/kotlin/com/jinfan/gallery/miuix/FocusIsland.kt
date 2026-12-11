package com.jinfan.gallery.miuix

import android.content.Context
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.Log

/** 小米超级岛接入（官方文档 pId=2131） */
object FocusIsland {

    const val KEY_PARAM = "miui.focus.param"
    const val KEY_PICS = "miui.focus.pics"
    const val PIC_MAIN = "miui.focus.pic_imageText"
    private const val TAG = "FocusIsland"

    fun supportsIsland(context: Context): Boolean {
        if (protocolVersion(context) >= 3) return true
        return runCatching {
            val c = Class.forName("android.os.SystemProperties")
            val m = c.getDeclaredMethod("getBoolean", String::class.java, Boolean::class.javaPrimitiveType)
            m.invoke(null, "persist.sys.feature.island", false) as? Boolean ?: false
        }.getOrDefault(false)
    }

    fun protocolVersion(context: Context): Int =
        runCatching { Settings.System.getInt(context.contentResolver, "notification_focus_protocol", 0) }.getOrDefault(0)

    fun hasFocusPermission(context: Context): Boolean = runCatching {
        val uri = Uri.parse("content://miui.statusbar.notification.public")
        val extras = Bundle().apply { putString("package", context.packageName) }
        val b = context.contentResolver.call(uri, "canShowFocus", null, extras)
        b?.getBoolean("canShowFocus", false) ?: false
    }.getOrDefault(false)

    fun logStatus(context: Context) {
        Log.d(TAG, "protocol=" + protocolVersion(context) + " island=" + supportsIsland(context) +
            " focusPerm=" + hasFocusPermission(context))
    }

    fun buildParam(title: String, content: String, ticker: String, playing: Boolean, progressText: String): String {
        val t = esc(title); val c = esc(content); val k = esc(ticker); val p = esc(progressText)
        val front = esc(if (playing) "金凡图库" else "已暂停")
        return "{\"param_v2\":{" +
            "\"protocol\":1,\"business\":\"media\",\"updatable\":true,\"enableFloat\":false,\"islandFirstFloat\":true," +
            "\"ticker\":\"$k\",\"tickerPic\":\"$PIC_MAIN\",\"aodTitle\":\"$k\",\"aodPic\":\"$PIC_MAIN\"," +
            "\"param_island\":{\"islandProperty\":2," +
            "\"bigIslandArea\":{\"imageTextInfoLeft\":{\"type\":1,\"picInfo\":{\"type\":1,\"pic\":\"$PIC_MAIN\"}," +
            "\"textInfo\":{\"frontTitle\":\"$front\",\"title\":\"$t\",\"content\":\"$p\",\"useHighLight\":false}}," +
            "\"picInfo\":{\"type\":1,\"pic\":\"$PIC_MAIN\"}}," +
            "\"smallIslandArea\":{\"picInfo\":{\"type\":1,\"pic\":\"$PIC_MAIN\"}}}," +
            "\"baseInfo\":{\"type\":1,\"title\":\"$t\",\"content\":\"$c\"," +
            "\"colorTitle\":\"#000000\",\"colorTitleDark\":\"#FFFFFF\"," +
            "\"colorContent\":\"#000000\",\"colorContentDark\":\"#FFFFFF\"," +
            "\"showDivider\":false,\"showContentDivider\":false}}}"
    }

    fun attachPics(context: Context, extras: Bundle) {
        val icon = Icon.createWithResource(context, R.mipmap.ic_launcher)
        extras.putBundle(KEY_PICS, Bundle().apply { putParcelable(PIC_MAIN, icon) })
    }

    private fun esc(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ")
}
