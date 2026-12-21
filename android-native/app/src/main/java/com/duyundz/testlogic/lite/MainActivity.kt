package com.duyundz.testlogic.lite

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val PREFS_NAME = "testlogic_prefs_v3"
private const val KEY_HISTORY = "history"
private const val MAX_HISTORY_BEADS = 15
private const val MIN_VISIBLE_COLS = 18
private const val THINKING_STEP_MS = 300L

private val THINKING_STEPS = listOf(
    "Đang quét chuỗi L/H...",
    "Đang đối chiếu bệt...",
    "Đang tính tỷ lệ..."
)

private val TabularNumStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = "tnum"
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            TestLogicLiteApp()
        }
    }
}

private fun loadTokens(ctx: Context): List<Token> {
    val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_HISTORY, "") ?: ""
    if (raw.isBlank()) return emptyList()
    return raw.split(",").mapNotNull {
        when (it.trim().uppercase()) {
            "L" -> Token.L
            "H" -> Token.H
            else -> null
        }
    }
}

private fun saveTokens(ctx: Context, tokens: List<Token>) {
    ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        .putString(KEY_HISTORY, tokens.joinToString(",") { it.name })
        .apply()
}

@Composable
private fun TestLogicLiteApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var tokens by remember { mutableStateOf(loadTokens(context)) }
    var prediction by remember { mutableStateOf<Prediction?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isThinking by remember { mutableStateOf(false) }
    var thinkingStep by remember { mutableIntStateOf(0) }
    var thinkingJob by remember { mutableStateOf<Job?>(null) }

    val stats = remember(tokens) { RoadLogic.computeStats(tokens) }

    fun cancelThinking() {
        thinkingJob?.cancel()
        thinkingJob = null
        isThinking = false
        thinkingStep = 0
    }

    fun appendToken(token: Token) {
        if (isThinking) return
        val next = tokens + token
        tokens = next
        errorText = null
        saveTokens(context, next)
    }

    fun undoToken() {
        if (isThinking || tokens.isEmpty()) return
        val next = tokens.dropLast(1)
        tokens = next
        errorText = null
        saveTokens(context, next)
    }

    fun clearAll() {
        cancelThinking()
        tokens = emptyList()
        prediction = null
        errorText = null
        saveTokens(context, emptyList())
    }

    fun runPredict() {
        if (isThinking) return
        if (tokens.size < PredictionEngine.MIN_SESSIONS) {
            prediction = null
            errorText = "Cần ít nhất ${PredictionEngine.MIN_SESSIONS} phiên."
            return
        }
        errorText = null
        isThinking = true
        thinkingStep = 0
        val snapshot = tokens.map { it.name }
        thinkingJob = scope.launch {
            for (idx in THINKING_STEPS.indices) {
                thinkingStep = idx
                delay(THINKING_STEP_MS)
            }
            prediction = PredictionEngine.predict(snapshot)
            isThinking = false
            thinkingJob = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LiteColors.Bg)
            .safeDrawingPadding()
    ) {
        LiteHeaderBar(stats = stats)

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isTablet = maxWidth >= 600.dp
            val pad = if (isTablet) 12.dp else 8.dp
            val hasData = tokens.isNotEmpty() || prediction != null || errorText != null

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiteResultCard(
                    prediction = prediction,
                    errorText = errorText,
                    isThinking = isThinking,
                    thinkingStep = thinkingStep,
                    stats = stats,
                    isTablet = isTablet
                )

                LiteHistoryStrip(tokens = tokens)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiteBigRoadBoard(
                        tokens = tokens,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                    LiteBeadPlateBoard(
                        tokens = tokens,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }

                LiteControlDock(
                    isTablet = isTablet,
                    hasTokens = tokens.isNotEmpty(),
                    hasData = hasData,
                    isThinking = isThinking,
                    onAddLow = { appendToken(Token.L) },
                    onAddHigh = { appendToken(Token.H) },
                    onUndo = { undoToken() },
                    onClear = { clearAll() },
                    onPredict = { runPredict() }
                )

                Text(
                    text = "Chỉ dùng để kiểm chứng logic · Không phải AI · Không đảm bảo thắng cược",
                    color = LiteColors.TextSubtle,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun LiteHeaderBar(stats: HistoryStats) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(LiteColors.Surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "TestLogic",
                    color = LiteColors.Text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "LITE",
                    color = LiteColors.Accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    style = TabularNumStyle,
                    modifier = Modifier.padding(bottom = 1.dp)
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${stats.total} phiên · ",
                    color = LiteColors.TextMuted,
                    fontSize = 12.sp,
                    style = TabularNumStyle
                )
                Text(
                    text = "${stats.lowCount}L",
                    color = LiteColors.Low,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    style = TabularNumStyle
                )
                Text(
                    text = "/",
                    color = LiteColors.TextMuted,
                    fontSize = 12.sp,
                    style = TabularNumStyle
                )
                Text(
                    text = "${stats.highCount}H",
                    color = LiteColors.High,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    style = TabularNumStyle
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = LiteColors.Border)
    }
}

@Composable
private fun LiteResultCard(
    prediction: Prediction?,
    errorText: String?,
    isThinking: Boolean,
    thinkingStep: Int,
    stats: HistoryStats,
    isTablet: Boolean
) {
    val shape = RoundedCornerShape(LiteColors.CardRadius)
    val isReady = stats.total >= PredictionEngine.MIN_SESSIONS
    val progressRatio = min(100, ((stats.total * 100f) / PredictionEngine.MIN_SESSIONS).roundToInt())

    val lLeads = prediction != null && !isThinking && prediction.firstPercent > prediction.secondPercent
    val hLeads = prediction != null && !isThinking && prediction.secondPercent > prediction.firstPercent
    val delta = if (prediction != null) abs(prediction.firstPercent - prediction.secondPercent) else 0

    val statusText = when {
        errorText != null -> errorText
        prediction != null -> when {
            lLeads -> "Ưu tiên L (+$delta%)"
            hLeads -> "Ưu tiên H (+$delta%)"
            else -> "Cân bằng 50 / 50"
        }
        isReady -> "Đủ 10 phiên · Nhấn Dự đoán"
        else -> "Cần thêm ${PredictionEngine.MIN_SESSIONS - stats.total} phiên"
    }

    val statusColor = when {
        errorText != null -> LiteColors.High
        lLeads -> LiteColors.Low
        hLeads -> LiteColors.High
        else -> LiteColors.TextMuted
    }

    val streakText = if (stats.currentStreakToken != null && stats.currentStreakLength >= 2) {
        val prefix = if (stats.currentStreakLength >= 4) "Rồng " else "Chuỗi "
        "$prefix${stats.currentStreakToken.label}×${stats.currentStreakLength}"
    } else {
        "—"
    }

    val streakColor = if (stats.currentStreakToken != null && stats.currentStreakLength >= 2) {
        if (stats.currentStreakToken == Token.L) LiteColors.Low else LiteColors.High
    } else {
        LiteColors.TextSubtle
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(LiteColors.Surface)
            .border(1.dp, LiteColors.Border, shape)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isTablet) 82.dp else 68.dp)
                .padding(horizontal = if (isTablet) 20.dp else 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isThinking) {
                LiteThinkingVisual(
                    stepText = THINKING_STEPS[thinkingStep.coerceIn(0, THINKING_STEPS.lastIndex)],
                    stepIndex = thinkingStep
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isTablet) 20.dp else 12.dp)
                ) {
                    Column(modifier = Modifier.width(if (isTablet) 108.dp else 76.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(LiteColors.Low)
                            )
                            Text(
                                text = "L · Thấp",
                                color = LiteColors.TextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = prediction?.firstText ?: "--%",
                            color = if (prediction != null) LiteColors.Low else LiteColors.TextSubtle,
                            fontSize = if (isTablet) 34.sp else 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            style = TabularNumStyle,
                            maxLines = 1
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = statusText,
                            color = statusColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isTablet) 14.dp else 12.dp)
                                .clip(CircleShape)
                                .background(LiteColors.GridBg)
                        ) {
                            if (prediction != null) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .weight(max(1, prediction.firstPercent).toFloat())
                                            .background(LiteColors.Low)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .weight(max(1, prediction.secondPercent).toFloat())
                                            .background(LiteColors.High)
                                    )
                                }
                            } else {
                                val frac = (progressRatio / 100f).coerceIn(0f, 1f)
                                if (frac > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(frac)
                                            .clip(CircleShape)
                                            .background(
                                                if (isReady) LiteColors.Accent else LiteColors.BorderStrong
                                            )
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .width(2.dp)
                                    .fillMaxHeight()
                                    .background(Color(0x8C000000))
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.width(if (isTablet) 108.dp else 76.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "H · Cao",
                                color = LiteColors.TextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(LiteColors.High)
                            )
                        }
                        Text(
                            text = prediction?.secondText ?: "--%",
                            color = if (prediction != null) LiteColors.High else LiteColors.TextSubtle,
                            fontSize = if (isTablet) 34.sp else 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            style = TabularNumStyle,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = LiteColors.Border)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .background(LiteColors.GridBg)
                .padding(horizontal = if (isTablet) 20.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Tổng ",
                        color = LiteColors.TextMuted,
                        fontSize = 11.sp,
                        style = TabularNumStyle
                    )
                    Text(
                        text = "${stats.total}",
                        color = LiteColors.Text,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        style = TabularNumStyle
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${stats.lowCount}L",
                        color = LiteColors.Low,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        style = TabularNumStyle
                    )
                    Text(
                        text = " / ",
                        color = LiteColors.TextMuted,
                        fontSize = 11.sp,
                        style = TabularNumStyle
                    )
                    Text(
                        text = "${stats.highCount}H",
                        color = LiteColors.High,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        style = TabularNumStyle
                    )
                }
                if (isTablet) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Bệt max ",
                            color = LiteColors.TextMuted,
                            fontSize = 11.sp,
                            style = TabularNumStyle
                        )
                        Text(
                            text = "${stats.maxLowStreak}",
                            color = LiteColors.Low,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            style = TabularNumStyle
                        )
                        Text(
                            text = "/",
                            color = LiteColors.TextMuted,
                            fontSize = 11.sp,
                            style = TabularNumStyle
                        )
                        Text(
                            text = "${stats.maxHighStreak}",
                            color = LiteColors.High,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            style = TabularNumStyle
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isTablet) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Rồng ",
                            color = LiteColors.TextMuted,
                            fontSize = 11.sp,
                            style = TabularNumStyle
                        )
                        Text(
                            text = "${stats.dragonRuns}",
                            color = LiteColors.Text,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            style = TabularNumStyle
                        )
                    }
                }
                Text(
                    text = streakText,
                    color = streakColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TabularNumStyle
                )
            }
        }
    }
}

@Composable
private fun LiteThinkingVisual(
    stepText: String,
    stepIndex: Int
) {
    val infinite = rememberInfiniteTransition(label = "lite_thinking")
    val sweep by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep"
    )
    val pulseA by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 375, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotA"
    )
    val pulseB by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 375, delayMillis = 120, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotB"
    )
    val pulseC by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 375, delayMillis = 240, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotC"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .alpha(pulseA)
                        .clip(CircleShape)
                        .background(LiteColors.Low)
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .alpha(pulseB)
                        .clip(CircleShape)
                        .background(LiteColors.Accent)
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .alpha(pulseC)
                        .clip(CircleShape)
                        .background(LiteColors.High)
                )
            }
            Text(
                text = stepText,
                color = LiteColors.Accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                style = TabularNumStyle,
                maxLines = 1
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .height(8.dp)
                .clip(CircleShape)
                .background(LiteColors.GridBg)
        ) {
            val density = LocalDensity.current
            val trackPx = with(density) { maxWidth.toPx() }
            val barWidthDp = maxWidth / 3f
            val barPx = trackPx / 3f
            val tx = -barPx + sweep * (trackPx + barPx)

            Box(
                modifier = Modifier
                    .width(barWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = tx }
                    .clip(CircleShape)
                    .background(LiteColors.Accent)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 0 until 3) {
                Box(
                    modifier = Modifier
                        .width(20.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (i <= stepIndex) LiteColors.Accent else LiteColors.BorderStrong)
                )
            }
        }
    }
}

@Composable
private fun LiteHistoryStrip(tokens: List<Token>) {
    val shape = RoundedCornerShape(LiteColors.CardRadius)
    val startOffset = max(0, tokens.size - MAX_HISTORY_BEADS)
    val visibleTokens = remember(tokens, startOffset) {
        if (startOffset == 0) tokens else tokens.subList(startOffset, tokens.size)
    }
    var selectedSession by remember { mutableStateOf<Int?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(tokens.size, visibleTokens.size) {
        if (selectedSession != null && (selectedSession!! <= startOffset || selectedSession!! > tokens.size)) {
            selectedSession = null
        }
        if (visibleTokens.isNotEmpty()) {
            listState.scrollToItem(visibleTokens.lastIndex)
        }
    }

    val activeSession = selectedSession ?: if (tokens.isNotEmpty()) tokens.size else null
    val activeToken = if (activeSession != null && activeSession in 1..tokens.size) {
        tokens[activeSession - 1]
    } else null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(LiteColors.Surface)
            .border(1.dp, LiteColors.Border, shape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Lịch sử hạt",
                    color = LiteColors.Text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${visibleTokens.size}/$MAX_HISTORY_BEADS",
                    color = LiteColors.TextMuted,
                    fontSize = 11.sp,
                    style = TabularNumStyle
                )
            }

            if (activeSession != null && activeToken != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "#$activeSession ",
                        color = LiteColors.TextMuted,
                        fontSize = 11.sp,
                        style = TabularNumStyle
                    )
                    Text(
                        text = activeToken.label,
                        color = if (activeToken == Token.L) LiteColors.Low else LiteColors.High,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        style = TabularNumStyle
                    )
                }
            } else {
                Text(
                    text = "—",
                    color = LiteColors.TextMuted,
                    fontSize = 11.sp,
                    style = TabularNumStyle
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(LiteColors.GridBg)
                .border(1.dp, LiteColors.Border, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (visibleTokens.isEmpty()) {
                Text(
                    text = "Chưa có phiên nào · Tối đa $MAX_HISTORY_BEADS hạt gần nhất",
                    color = LiteColors.TextSubtle,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                LazyRow(
                    state = listState,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    itemsIndexed(
                        items = visibleTokens,
                        key = { idx, token -> "${startOffset + idx + 1}-${token.name}" }
                    ) { idx, token ->
                        val sessionNumber = startOffset + idx + 1
                        val isLow = token == Token.L
                        val isSelected = selectedSession == sessionNumber

                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .then(
                                    if (isSelected) {
                                        Modifier
                                            .border(2.dp, LiteColors.Accent, CircleShape)
                                            .padding(2.dp)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clip(CircleShape)
                                .background(if (isLow) LiteColors.Low else LiteColors.High)
                                .clickable {
                                    selectedSession = if (isSelected) null else sessionNumber
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = token.label,
                                color = if (isLow) LiteColors.LowText else LiteColors.HighText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiteBigRoadBoard(
    tokens: List<Token>,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(LiteColors.CardRadius)
    val road = remember(tokens) { RoadLogic.buildBigRoad(tokens, RoadLogic.ROAD_ROWS) }
    var selectedCell by remember { mutableStateOf<BigRoadCell?>(null) }
    val scrollState = rememberScrollState()

    LaunchedEffect(tokens.size) {
        if (selectedCell != null && selectedCell!!.sessionIndex > tokens.size) {
            selectedCell = null
        }
    }

    val activeCell = selectedCell ?: road.cells.lastOrNull()

    Column(
        modifier = modifier
            .clip(shape)
            .background(LiteColors.Surface)
            .border(1.dp, LiteColors.Border, shape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Đường Rồng",
                    color = LiteColors.Text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Big Road · 6 hàng",
                    color = LiteColors.TextMuted,
                    fontSize = 11.sp
                )
            }

            if (activeCell != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "#${activeCell.sessionIndex} ",
                        color = LiteColors.TextMuted,
                        fontSize = 11.sp,
                        style = TabularNumStyle
                    )
                    Text(
                        text = activeCell.token.label,
                        color = if (activeCell.token == Token.L) LiteColors.Low else LiteColors.High,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        style = TabularNumStyle
                    )
                    Text(
                        text = " · ×${activeCell.streakLength}${if (activeCell.isTurn) " ↳" else ""}",
                        color = LiteColors.TextMuted,
                        fontSize = 11.sp,
                        style = TabularNumStyle
                    )
                }
            } else {
                Text(
                    text = "Chờ phiên",
                    color = LiteColors.TextMuted,
                    fontSize = 11.sp,
                    style = TabularNumStyle
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(LiteColors.GridBg)
                .border(1.dp, LiteColors.Border, RoundedCornerShape(8.dp))
        ) {
            val density = LocalDensity.current
            val cellDp = max(20f, min(44f, floor((maxHeight.value - 4f) / RoadLogic.ROAD_ROWS))).dp
            val minCols = max(MIN_VISIBLE_COLS, floor(maxWidth.value / cellDp.value).toInt())
            val totalCols = max(minCols, road.columns + 3)
            val gridWidthDp = cellDp * totalCols
            val gridHeightDp = cellDp * RoadLogic.ROAD_ROWS
            val nodeDp = max(14f, cellDp.value * 0.72f).dp
            val fontSp = when {
                cellDp.value < 26f -> 9.sp
                cellDp.value < 34f -> 10.sp
                else -> 12.sp
            }
            val cellPx = with(density) { cellDp.toPx() }
            val viewportPx = with(density) { maxWidth.toPx() }

            LaunchedEffect(road.cells.size, cellPx, viewportPx) {
                val latest = road.cells.lastOrNull() ?: return@LaunchedEffect
                val targetPx = ((latest.col + 2) * cellPx - viewportPx).roundToInt()
                if (targetPx > scrollState.value) {
                    scrollState.scrollTo(targetPx.coerceAtLeast(0))
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(scrollState),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .width(gridWidthDp)
                        .height(gridHeightDp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val step = cellDp.toPx()
                        for (c in 0..totalCols) {
                            val x = c * step
                            drawLine(
                                color = LiteColors.GridLine,
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = 1f
                            )
                        }
                        for (r in 0..RoadLogic.ROAD_ROWS) {
                            val y = r * step
                            drawLine(
                                color = LiteColors.GridLine,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1f
                            )
                        }
                        for (i in 1 until road.cells.size) {
                            val prev = road.cells[i - 1]
                            val curr = road.cells[i]
                            if (curr.token == prev.token && curr.streakLength > 1) {
                                val isDragon = curr.streakLength >= 4
                                val col = if (curr.token == Token.L) LiteColors.Low else LiteColors.High
                                drawLine(
                                    color = col.copy(alpha = if (isDragon) 0.7f else 0.35f),
                                    start = Offset(prev.col * step + step / 2f, prev.row * step + step / 2f),
                                    end = Offset(curr.col * step + step / 2f, curr.row * step + step / 2f),
                                    strokeWidth = if (isDragon) 2.5.dp.toPx() else 1.5.dp.toPx()
                                )
                            }
                        }
                    }

                    road.cells.forEach { cell ->
                        val isLow = cell.token == Token.L
                        val isSelected = selectedCell?.sessionIndex == cell.sessionIndex
                        val highlight = isSelected || cell.isLatest

                        Box(
                            modifier = Modifier
                                .offset(x = cellDp * cell.col, y = cellDp * cell.row)
                                .size(cellDp)
                                .clickable {
                                    selectedCell = if (isSelected) null else cell
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(nodeDp)
                                    .then(
                                        if (highlight) {
                                            Modifier
                                                .border(2.dp, LiteColors.Accent, CircleShape)
                                                .padding(2.dp)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clip(CircleShape)
                                    .background(if (isLow) LiteColors.LowSoft else LiteColors.HighSoft)
                                    .border(
                                        width = 2.dp,
                                        color = if (isLow) LiteColors.Low else LiteColors.High,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = cell.token.label,
                                    color = if (isLow) LiteColors.Low else LiteColors.High,
                                    fontSize = fontSp,
                                    fontWeight = FontWeight.Bold,
                                    style = TabularNumStyle
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiteBeadPlateBoard(
    tokens: List<Token>,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(LiteColors.CardRadius)
    val plate = remember(tokens) { RoadLogic.buildBeadPlate(tokens, RoadLogic.ROAD_ROWS) }
    var selectedCell by remember { mutableStateOf<BeadCell?>(null) }
    val scrollState = rememberScrollState()

    LaunchedEffect(tokens.size) {
        if (selectedCell != null && selectedCell!!.sessionIndex > tokens.size) {
            selectedCell = null
        }
    }

    val activeCell = selectedCell ?: plate.cells.lastOrNull()

    Column(
        modifier = modifier
            .clip(shape)
            .background(LiteColors.Surface)
            .border(1.dp, LiteColors.Border, shape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Bảng Hạt",
                    color = LiteColors.Text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Bead Plate · Cột 6 hàng",
                    color = LiteColors.TextMuted,
                    fontSize = 11.sp
                )
            }

            if (activeCell != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "#${activeCell.sessionIndex} ",
                        color = LiteColors.TextMuted,
                        fontSize = 11.sp,
                        style = TabularNumStyle
                    )
                    Text(
                        text = if (activeCell.token == Token.L) "L (Thấp)" else "H (Cao)",
                        color = if (activeCell.token == Token.L) LiteColors.Low else LiteColors.High,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        style = TabularNumStyle
                    )
                }
            } else {
                Text(
                    text = "0 phiên",
                    color = LiteColors.TextMuted,
                    fontSize = 11.sp,
                    style = TabularNumStyle
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(LiteColors.GridBg)
                .border(1.dp, LiteColors.Border, RoundedCornerShape(8.dp))
        ) {
            val density = LocalDensity.current
            val cellDp = max(20f, min(44f, floor((maxHeight.value - 4f) / RoadLogic.ROAD_ROWS))).dp
            val minCols = max(MIN_VISIBLE_COLS, floor(maxWidth.value / cellDp.value).toInt())
            val totalCols = max(minCols, plate.columns + 2)
            val gridWidthDp = cellDp * totalCols
            val gridHeightDp = cellDp * RoadLogic.ROAD_ROWS
            val beadDp = max(15f, cellDp.value * 0.76f).dp
            val fontSp = when {
                cellDp.value < 26f -> 9.sp
                cellDp.value < 34f -> 11.sp
                else -> 13.sp
            }
            val cellPx = with(density) { cellDp.toPx() }
            val viewportPx = with(density) { maxWidth.toPx() }

            LaunchedEffect(plate.cells.size, cellPx, viewportPx) {
                val latest = plate.cells.lastOrNull() ?: return@LaunchedEffect
                val targetPx = ((latest.col + 2) * cellPx - viewportPx).roundToInt()
                if (targetPx > scrollState.value) {
                    scrollState.scrollTo(targetPx.coerceAtLeast(0))
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(scrollState),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .width(gridWidthDp)
                        .height(gridHeightDp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val step = cellDp.toPx()
                        for (c in 0..totalCols) {
                            val x = c * step
                            drawLine(
                                color = LiteColors.GridLine,
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = 1f
                            )
                        }
                        for (r in 0..RoadLogic.ROAD_ROWS) {
                            val y = r * step
                            drawLine(
                                color = LiteColors.GridLine,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1f
                            )
                        }
                    }

                    plate.cells.forEach { cell ->
                        val isLow = cell.token == Token.L
                        val isSelected = selectedCell?.sessionIndex == cell.sessionIndex
                        val highlight = isSelected || cell.isLatest

                        Box(
                            modifier = Modifier
                                .offset(x = cellDp * cell.col, y = cellDp * cell.row)
                                .size(cellDp)
                                .clickable {
                                    selectedCell = if (isSelected) null else cell
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(beadDp)
                                    .then(
                                        if (highlight) {
                                            Modifier
                                                .border(2.dp, LiteColors.Accent, CircleShape)
                                                .padding(2.dp)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clip(CircleShape)
                                    .background(if (isLow) LiteColors.Low else LiteColors.High),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = cell.token.label,
                                    color = if (isLow) LiteColors.LowText else LiteColors.HighText,
                                    fontSize = fontSp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiteControlDock(
    isTablet: Boolean,
    hasTokens: Boolean,
    hasData: Boolean,
    isThinking: Boolean,
    onAddLow: () -> Unit,
    onAddHigh: () -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    onPredict: () -> Unit
) {
    val shape = RoundedCornerShape(LiteColors.CardRadius)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(LiteColors.Surface)
            .border(1.dp, LiteColors.Border, shape)
            .padding(if (isTablet) 10.dp else 8.dp)
    ) {
        if (isTablet) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiteButton(
                    text = "Thêm L",
                    subText = "Thấp",
                    bg = LiteColors.Low,
                    fg = LiteColors.LowText,
                    height = 48.dp,
                    enabled = !isThinking,
                    onClick = onAddLow,
                    modifier = Modifier.weight(3f)
                )
                LiteButton(
                    text = "Hoàn tác",
                    subText = null,
                    bg = LiteColors.Neutral,
                    fg = LiteColors.Text,
                    height = 48.dp,
                    enabled = hasTokens && !isThinking,
                    onClick = onUndo,
                    modifier = Modifier.weight(2f)
                )
                LitePredictButton(
                    isThinking = isThinking,
                    height = 48.dp,
                    onClick = onPredict,
                    modifier = Modifier.weight(2f)
                )
                LiteButton(
                    text = "Xóa hết",
                    subText = null,
                    bg = LiteColors.Neutral,
                    fg = LiteColors.Text,
                    height = 48.dp,
                    enabled = hasData,
                    onClick = onClear,
                    modifier = Modifier.weight(2f)
                )
                LiteButton(
                    text = "Thêm H",
                    subText = "Cao",
                    bg = LiteColors.High,
                    fg = LiteColors.HighText,
                    height = 48.dp,
                    enabled = !isThinking,
                    onClick = onAddHigh,
                    modifier = Modifier.weight(3f)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiteButton(
                        text = "Thêm L",
                        subText = "Thấp",
                        bg = LiteColors.Low,
                        fg = LiteColors.LowText,
                        height = 48.dp,
                        enabled = !isThinking,
                        onClick = onAddLow,
                        modifier = Modifier.weight(1f)
                    )
                    LiteButton(
                        text = "Thêm H",
                        subText = "Cao",
                        bg = LiteColors.High,
                        fg = LiteColors.HighText,
                        height = 48.dp,
                        enabled = !isThinking,
                        onClick = onAddHigh,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiteButton(
                        text = "Hoàn tác",
                        subText = null,
                        bg = LiteColors.Neutral,
                        fg = LiteColors.Text,
                        height = 40.dp,
                        enabled = hasTokens && !isThinking,
                        onClick = onUndo,
                        modifier = Modifier.weight(4f)
                    )
                    LiteButton(
                        text = "Xóa",
                        subText = null,
                        bg = LiteColors.Neutral,
                        fg = LiteColors.Text,
                        height = 40.dp,
                        enabled = hasData,
                        onClick = onClear,
                        modifier = Modifier.weight(3f)
                    )
                    LitePredictButton(
                        isThinking = isThinking,
                        height = 40.dp,
                        onClick = onPredict,
                        modifier = Modifier.weight(5f)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiteButton(
    text: String,
    subText: String?,
    bg: Color,
    fg: Color,
    height: Dp,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(LiteColors.BtnRadius)
    Box(
        modifier = modifier
            .height(height)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = text,
                color = fg,
                fontSize = if (subText != null) 16.sp else 12.sp,
                fontWeight = if (subText != null) FontWeight.ExtraBold else FontWeight.Bold,
                maxLines = 1
            )
            if (subText != null) {
                Text(
                    text = subText,
                    color = fg.copy(alpha = 0.8f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun LitePredictButton(
    isThinking: Boolean,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(LiteColors.BtnRadius)
    Box(
        modifier = modifier
            .height(height)
            .alpha(if (isThinking) 0.7f else 1f)
            .clip(shape)
            .background(LiteColors.Accent)
            .clickable(enabled = !isThinking, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isThinking) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    color = LiteColors.AccentText,
                    strokeWidth = 2.dp
                )
                Text(
                    text = "Đang tính...",
                    color = LiteColors.AccentText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        } else {
            Text(
                text = "Dự đoán",
                color = LiteColors.AccentText,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}
