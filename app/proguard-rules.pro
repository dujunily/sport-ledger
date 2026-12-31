# ============ 动账 Release 混淆规则 ============
# 依赖库大多自带 consumer rules（Room / WorkManager / OkHttp / kotlinx-serialization），
# 这里补的是「本项目自己的代码」在 R8 下会被误伤的部分。
#
# 开启前 release 包 12.0 MB（未混淆 + material-icons-extended 全量资源），
# 开启后跟课时簿同一量级，靠的就是 minify + shrinkResources。

# ---- kotlinx.serialization ----
# @Serializable 类的 Companion.serializer() 是反射拿到的，必须留住
-keepclassmembers class ** {
    *** Companion;
}
-keepclasseswithmembers class ** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.dongzhang.app.**$$serializer { *; }

# 云端快照 / 应用内更新 / 演示数据都在这些包里，字段改名等于换了协议 ——
# 老版本传上去的 JSON 会解析失败，所以整个 data / sync / update / core 原样留住
-keep class com.dongzhang.app.data.** { *; }
-keep class com.dongzhang.app.sync.** { *; }
-keep class com.dongzhang.app.update.** { *; }
-keep class com.dongzhang.app.core.** { *; }

# ---- Room ----
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# ---- WorkManager ----
# SyncWorker 由系统反射实例化，构造函数不能丢
-keep class * extends androidx.work.ListenableWorker { <init>(...); }
-keep class * extends androidx.work.Worker
-keepnames class androidx.work.impl.model.WorkSpec

# ---- AppWidget / 广播接收器：Manifest 里声明，由系统反射拉起 ----
-keep class * extends android.appwidget.AppWidgetProvider { <init>(); }
-keep class * extends android.content.BroadcastReceiver { <init>(); }
# 桌面小部件走 RemoteViews，包名和布局 id 都是按字符串查的
-keep class com.dongzhang.app.widget.** { *; }
-keep class com.dongzhang.app.reminder.** { *; }

# ---- OkHttp ----
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn okio.**

# ---- 枚举：主题 / 数据源 / 同步阶段都按 name 持久化，R8 内联后会对不上 ----
-keepclassmembers enum com.dongzhang.app.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# ---- Kotlin 协程 ----
-dontwarn kotlinx.coroutines.**

# ---- 保留崩溃栈可读性：不混淆行号，release 也带完整调试信息 ----
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
