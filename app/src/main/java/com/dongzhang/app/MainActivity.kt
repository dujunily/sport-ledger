package com.dongzhang.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.dongzhang.app.ui.AppRoot
import com.dongzhang.app.ui.AppViewModel

/** 桌面组件点进来时要做的事 */
sealed interface WidgetLink {
    /** 直接开到「记一笔」，运动已选好 */
    data class Add(val activityId: String) : WidgetLink
    /** 开到「记一笔」第一步，自己挑运动 */
    data object New : WidgetLink
    /** 看某一天的记录 */
    data class Day(val dayStart: Long) : WidgetLink
}

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    /** 组件传来的意图。处理完由 UI 侧置空，避免重进页面重复弹 */
    private val link = mutableStateOf<WidgetLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 状态栏、导航栏全部透明，内容画到系统栏下面（沉浸式）。
        // enableEdgeToEdge 内部就是 setDecorFitsSystemWindows(false)，外加接管两栏的颜色与图标深浅
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
        )
        // 小白条（手势条）适配，照课时簿：
        // 关掉系统给系统栏铺的「对比度蒙层」——国产 ROM（HyperOS / MIUI）上它会按
        // 系统深浅画一条底，App 自己的极光背景盖不住它，屏幕最底下永远垫着一条
        // 突兀的横杠，怎么调 App 的颜色都盖不掉，这就是「没适配小白条」的观感来源。
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        link.value = read(intent)
        setContent {
            AppRoot(vm, link.value) { link.value = null }
        }
        // 通知权限：没有它提醒等于不存在，第一次打开就问
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        link.value = read(intent)
    }

    override fun onResume() {
        super.onResume()
        // 回到前台时重排一次：系统可能在这期间清掉了闹钟
        vm.rescheduleReminders()
    }

    /** dongzhang://widget/add/{id}  /  dongzhang://widget/new  /  dongzhang://widget/day/{dayStart} */
    private fun read(i: Intent?): WidgetLink? {
        val uri = i?.data ?: return null
        if (uri.scheme != "dongzhang") return null
        val parts = uri.pathSegments
        return when (parts.getOrNull(0)) {
            "add" -> WidgetLink.Add(parts.getOrNull(1).orEmpty())
            "new" -> WidgetLink.New
            "day" -> WidgetLink.Day(parts.getOrNull(1)?.toLongOrNull() ?: System.currentTimeMillis())
            else -> null
        }
    }
}
