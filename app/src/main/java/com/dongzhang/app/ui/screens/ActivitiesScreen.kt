package com.dongzhang.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.dongzhang.app.data.ActivityDef
import com.dongzhang.app.data.ActivityKind
import com.dongzhang.app.ui.AppUiState
import com.dongzhang.app.ui.components.PageHeader
import com.dongzhang.app.ui.components.pageBottomInset
import com.dongzhang.app.ui.components.statusTopInset
import com.dongzhang.app.ui.theme.DongTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 每行的高度。拖拽换算格位就靠它，改行高一定同步改这里 */
private val RowH = 58.dp

/** 手指进到离上下沿这么近就开始自动滚 */
private val DragEdgeZone = 64.dp

/** 自动滚的最快速度（每帧像素） */
private val DragMaxStep = 26.dp

/**
 * 「我的 · 我的运动 · 查看全部」的独立页面：
 * 列出全部未归档的运动，长按右侧手柄拖动即可排顺序，松手落库。
 * 这个顺序会被记一笔的快捷区、桌面组件、首页快捷区共用。
 */
@Composable
fun ActivitiesScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onEdit: (ActivityDef) -> Unit,
    onAdd: () -> Unit,
    onReorder: (List<ActivityDef>) -> Unit
) {
    val c = DongTheme.colors
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    // 换顺序后要把滚动位置按索引钉回去，scrollToItem 是挂起函数，得有个作用域
    val scope = rememberCoroutineScope()

    // 拖拽期间以本地顺序为准，拖完再落库；库里回来时同步一次
    var list by remember { mutableStateOf(state.activities) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(state.activities) {
        if (!dragging) list = state.activities
    }

    val density = LocalDensity.current
    // 行距就是行高：之前按 62dp 估的，实际行高 58dp，每跨一格少算 4dp，
    // 拖十格就差出多半行，看起来就是「拖不到位」
    val rowH = with(density) { RowH.toPx() }
    val maxStep = with(density) { DragMaxStep.toPx() }
    val minStep = with(density) { 3.dp.toPx() }
    val zone = with(density) { DragEdgeZone.toPx() }
    val handleTopInRow = with(density) { 7.dp.toPx() }

    // 被拖的那一项
    var dragId by remember { mutableStateOf<String?>(null) }
    /** 最近一次手指移动的方向（<0 向上，>0 向下）。自动滚动靠它判断该往哪边滚 */
    var lastMoveDir by remember { mutableFloatStateOf(0f) }
    /** 手指走了多远（相对起手点） */
    var fingerDy by remember { mutableFloatStateOf(0f) }
    /** 手指按在「行内的哪个位置」。拖起来后这个偏移保持不变，项才不会一拿就跳 */
    var grabInRow by remember { mutableFloatStateOf(0f) }
    // 起手时手指在屏幕上的绝对纵坐标，自动滚动靠它判断有没有贴到边缘
    var fingerStartY by remember { mutableFloatStateOf(0f) }
    // 列表内容区在屏幕上的位置和高度（外层 padding 之外的那块）
    var listTop by remember { mutableFloatStateOf(0f) }
    var listH by remember { mutableFloatStateOf(0f) }

    /** 手指此刻在屏幕上的绝对纵坐标 */
    val fingerY = fingerStartY + fingerDy

    /**
     * 第 i 行此刻在屏幕上的顶部纵坐标。
     *
     * 位置一律以**屏幕**为准，不用「累计位移除行高」那一套：
     * 自动滚动会把列表整体带走，累计位移和真实行位置会越差越远，
     * 最后被拖的那一项被算到屏幕外的行号上，LazyColumn 直接不渲染它——
     * 表现就是「拖到边缘、项滚出这一屏就不见了」。
     */
    fun rowTop(i: Int): Float =
        listTop + (i - listState.firstVisibleItemIndex) * rowH -
            listState.firstVisibleItemScrollOffset

    /**
     * 手指压着的是哪一行（带小数），插到它四舍五入后的位置。
     *
     * 手指的屏幕纵坐标要当场传进来：pointerInput 的块只在首次组合时建一次，
     * 直接捕获 `val fingerY` 会把它冻在 0，拖动就永远算在第 0 行。
     */
    fun slotUnderFinger(fy: Float): Float =
        listState.firstVisibleItemIndex +
            (fy - grabInRow - listTop + listState.firstVisibleItemScrollOffset) / rowH
    val dragIndex = list.indexOfFirst { it.id == dragId }

    /**
     * 把手指压着的槽位换算成目标位置，需要的话就把被拖项挪过去。
     *
     * 只在手指移动（onDrag）和松手（onDragEnd）时调用——自动滚动期间不调：
     * 那时手指没动，被拖项靠 visualOffset 一直贴在手指底下，看着是对的，
     * 没必要每帧改顺序；等手指再动一下或松手，一次落到位。
     */
    fun retarget(fy: Float) {
        val id = dragId ?: return
        val visible = listState.layoutInfo.visibleItemsInfo
        if (visible.isEmpty()) return
        val lo = visible.first().index
        val hi = visible.last().index
        // 只认得见的行才算得准，屏幕外的一律不猜
        val to = slotUnderFinger(fy).roundToInt()
            .coerceIn(0, list.lastIndex)
            .coerceIn(lo, hi)
        val cur = list.indexOfFirst { it.id == id }
        if (to == cur || cur < 0) return
        // 换顺序**之前**的滚动锚点：第几个可见项 + 它被滚出去多少像素
        val anchorIdx = listState.firstVisibleItemIndex
        val anchorOff = listState.firstVisibleItemScrollOffset
        val next = list.toMutableList()
        next.add(to, next.removeAt(cur))
        list = next
        // ── 换完顺序后按**索引**把滚动位置钉回去 ──
        // LazyColumn 天生按 key 锚定：谁在第一个可见位置，它就一直钉在那儿不动。
        // 于是往它前面插一项时，列表会被整体拉回来保住它，
        // 刚落到最顶的那一项反而被顶到视口上方——松手后看不见，像没拖上去一样。
        // 改成按索引锚定，插入的位置让出一行：被拖项稳稳停在手指底下，
        // 下面的项整体下沉一格，正是「给别人让位」该有的样子。
        scope.launch { listState.scrollToItem(anchorIdx, anchorOff) }
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    /**
     * 贴边自动滚动。
     * 之前拖拽时列表被锁住滚不动，长列表里把最后一项搬到最前面，
     * 只能「拖一段、松手、手动滚、再拖」来回好几次。
     *
     * 判断依据是**手指**贴到列表上下沿（不是被拖项，项一旦被甩出屏幕就查不到，
     * 而且第一行本来就贴着顶边，拿它判断会一拿起来就自己滚）。
     * 再加一条方向意图：手指得真的朝那边走过 10dp，光按住不动不滚。
     */
    LaunchedEffect(dragId) {
        if (dragId == null) return@LaunchedEffect
        while (true) {
            // 用固定节奏的 delay，不用 withFrameNanos：
            // 手指停在边缘不动时界面是静止的，没有新帧，withFrameNanos 会一直挂住不返回，
            // 自动滚动就停在半路——「按住不动列表不滚」就是这么来的。
            delay(16)
            if (listH <= 0f) continue
            val fingerY = fingerStartY + fingerDy
            val upBand = listTop + zone - fingerY
            val downBand = fingerY - (listTop + listH - zone)
            // 方向看**最近一次移动**，不是累计位移：手指拖出去又拖回来后，
            // 累计位移可能是反的，贴着上沿却往下滚，就永远到不了顶
            val up = upBand > 0f && lastMoveDir < 0f
            val down = downBand > 0f && lastMoveDir > 0f
            if (!up && !down) continue
            if (up && !listState.canScrollBackward) continue
            if (down && !listState.canScrollForward) continue
            // 越往里越快的，最多 DragMaxStep 一帧
            val ratio = (if (up) upBand else downBand) / zone
            val step = (maxStep * ratio.coerceIn(0f, 1f)).coerceAtLeast(minStep)
            val signed = if (up) -step else step
            // 这里只管滚，不顺手改顺序。
            // 被拖项的位置是「手指此刻压着屏幕哪一行」实时算出来的，
            // 列表滚走之后它照样跟在手指底下，不会漂，也不会滚出这一屏就消失；
            // 真正的换位交给手指移动（onDrag）和松手那一刻（onDragEnd）。
            listState.scrollBy(signed)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .padding(top = statusTopInset(), bottom = pageBottomInset(12.dp))
    ) {
        PageHeader(
            "我的运动",
            "${state.activities.size} 项 · 长按右侧手柄拖动排序",
            onBack
        )

        Spacer(Modifier.height(10.dp))

        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(c.surface2)
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "拖到边缘会自动滚，一口气能从最下面拖到最上面。松手就保存，顺序决定记一笔快捷区和桌面组件的排列。",
                color = c.muted,
                fontSize = 10.sp,
                lineHeight = 15.sp,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "＋ 新建",
                color = c.accent,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { onAdd() }
            )
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.86f))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp)
                // 放在 padding 之后：量到的是内容区，跟 layoutInfo 的坐标同一套
                .onGloballyPositioned {
                    listTop = it.positionInRoot().y
                    listH = it.size.height.toFloat()
                }
                // ── 拖拽手势挂在**整个列表**上 ──
                // 以前挂在每一行的手柄方块上：手指一移出那一小块，Compose 就判定
                // 指针离开了节点，直接 onDragCancel，长距离拖动每次都断在半路，
                // 「从最后一项拖到最顶」根本走不完。挂到列表上，手指在整个列表
                // 范围内移动都不会断，只要按在右侧手柄区就起拖。
                .pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { offset ->
                            val idx = listState.firstVisibleItemIndex +
                                ((offset.y + listState.firstVisibleItemScrollOffset) / rowH).toInt()
                            // 只有按在右侧手柄区才起拖，别和整行点击、列表滚动打架
                            val inHandle = offset.x >= size.width - with(density) { 52.dp.toPx() }
                            val picked = list.getOrNull(idx)
                            if (!inHandle || picked == null) {
                                dragId = null
                                return@detectDragGesturesAfterLongPress
                            }
                            dragId = picked.id
                            dragging = true
                            fingerDy = 0f
                            lastMoveDir = 0f
                            // 手指按在这一行的哪个位置，之后一直按这个偏移跟手
                            grabInRow = offset.y -
                                ((idx - listState.firstVisibleItemIndex) * rowH -
                                    listState.firstVisibleItemScrollOffset)
                            fingerStartY = listTop + offset.y
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDragEnd = {
                            // 松手前按手指最后的位置落一次位：手指停在边缘不动时
                            // onDrag 不触发，位置全靠这一次补上
                            retarget(fingerStartY + fingerDy)
                            dragId = null
                            dragging = false
                            fingerDy = 0f
                            lastMoveDir = 0f
                                    onReorder(list)
                        },
                        onDragCancel = {
                            dragId = null
                            dragging = false
                            fingerDy = 0f
                            lastMoveDir = 0f
                        },
                        onDrag = { _, amount ->
                            if (dragId == null) return@detectDragGesturesAfterLongPress
                            fingerDy += amount.y
                            if (amount.y != 0f) lastMoveDir = amount.y
                            retarget(fingerStartY + fingerDy)
                        }
                    )
                },
            // 这里**不能**用 userScrollEnabled = false 锁滚动：
            // 它会把程序化的 scrollBy 一起禁掉，贴边自动滚动就成了空转——
            // 表现是「拖到边缘列表不动，项永远到不了顶」。
            // 拖拽的手势事件已经被下面的 detectDragGesturesAfterLongPress 消费掉，
            // 列表不会自己跟手滚，不需要额外锁。
            userScrollEnabled = dragId == null
        ) {
            itemsIndexed(list, key = { _, a -> a.id }) { i, a ->
                val lifted = i == dragIndex
                // 被拖的项永远画在手指底下：位移 = 手指屏幕位置 - 它这一行此刻的屏幕顶部。
                // 列表被自动滚走、它换了行、甚至滚出过一屏，这个差值都还是对的，
                // 不会出现「算到屏幕外的行号 → LazyColumn 不渲染 → 项消失」。
                val visualOffset = if (lifted) fingerY - grabInRow - rowTop(i) else 0f
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(RowH)
                        .then(if (lifted) Modifier.zIndex(1f) else Modifier)
                        .then(
                            if (lifted) {
                                Modifier
                                    .offset { IntOffset(0, visualOffset.roundToInt()) }
                                    .shadow(12.dp, RoundedCornerShape(14.dp))
                            } else {
                                // 别人让位时滑过去，不是硬跳
                                Modifier.animateItem()
                            }
                        )
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (lifted) c.surface2 else Color.Transparent)
                        .clickable { onEdit(a) }
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.surface2),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(a.icon, fontSize = 14.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.name, color = c.text, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "单位：" + a.unitList.joinToString(" / "),
                            color = c.muted,
                            fontSize = 9.5.sp
                        )
                    }
                    Text(
                        ActivityKind.label(a.kind),
                        color = if (ActivityKind.isHabit(a.kind)) c.blue else c.muted,
                        fontSize = 9.sp
                    )
                    Spacer(Modifier.width(4.dp))
                    // 拖拽手柄：长按才开始拖，避免和整行的点击、列表的滚动打架
                    Box(
                        Modifier
                            .size(width = 34.dp, height = 44.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            repeat(3) {
                                Box(
                                    Modifier
                                        .size(width = 14.dp, height = 1.5.dp)
                                        .clip(CircleShape)
                                        .background(c.muted.copy(alpha = 0.7f))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
