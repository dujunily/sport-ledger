package com.dongzhang.app.widget

import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.dongzhang.app.ui.theme.DongTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 把组件的 RemoteViews 直接渲染到界面上，尺寸就是组件在桌面的真实尺寸。
 * 这样加之前就能看到样子，也省得为了看一眼效果反复去桌面拖。
 */
@Composable
fun WidgetPreview(
    provider: Class<*>,
    widthDp: Int,
    heightDp: Int,
    version: Int = 0,
    modifier: Modifier = Modifier
) {
    val c = DongTheme.colors
    val ctx = LocalContext.current
    var views by remember(provider, widthDp, heightDp) { mutableStateOf<RemoteViews?>(null) }

    LaunchedEffect(provider, widthDp, heightDp, version) {
        val snap = withContext(Dispatchers.IO) {
            runCatching { WidgetData.load(ctx) }.getOrNull()
        } ?: return@LaunchedEffect
        // 和真机桌面用的是同一个渲染入口，样子不会跑偏
        views = WidgetViews.render(ctx, snap, provider, widthDp to heightDp)
    }

    val current = views
    if (current == null) {
        Box(
            modifier
                .size(widthDp.dp, heightDp.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(c.surface2)
        )
    } else {
        key(current) {
            AndroidView(
                modifier = modifier.size(widthDp.dp, heightDp.dp),
                factory = { context ->
                    FrameLayout(context).apply {
                        // 布局里有 RemoteViews 不认的控件时不要连带把 App 拖崩
                        runCatching {
                            val v = current.apply(context, this)
                            if (v.parent == null) addView(v)
                        }
                    }
                }
            )
        }
    }
}
