package com.duyundz.testlogic.lite.hybrid

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.WindowCompat
import org.json.JSONObject

/**
 * Hybrid Architecture:
 * Minimal obsidian native Kotlin shell (slim toggleable haptic bridge bar)
 * wrapping the hardware-accelerated React web app inside WebView at full visual fidelity,
 * connected via @JavascriptInterface to the native Kotlin PredictionEngine & RoadLogic.
 */
class MainActivity : Activity() {

    private lateinit var webView: WebView
    private lateinit var dock: LinearLayout
    private lateinit var toggleDockBtn: TextView
    private var dockVisible = false

    inner class TestLogicBridge {
        @JavascriptInterface
        fun predict(tokensCsv: String): String {
            val tokens = parseTokens(tokensCsv)
            val result = PredictionEngine.predict(tokens.map { it.name })
            val json = JSONObject()
            if (result == null) {
                json.put("ready", false)
                json.put("minSessions", PredictionEngine.MIN_SESSIONS)
            } else {
                json.put("ready", true)
                json.put("firstPercent", result.firstPercent)
                json.put("secondPercent", result.secondPercent)
            }
            return json.toString()
        }

        @JavascriptInterface
        fun stats(tokensCsv: String): String {
            val stats = RoadLogic.computeStats(parseTokens(tokensCsv))
            return JSONObject().apply {
                put("total", stats.total)
                put("lowCount", stats.lowCount)
                put("highCount", stats.highCount)
                put("maxLowStreak", stats.maxLowStreak)
                put("maxHighStreak", stats.maxHighStreak)
                put("dragonRuns", stats.dragonRuns)
            }.toString()
        }

        @JavascriptInterface
        fun engineInfo(): String = "Kotlin+WebView Bridge v2.1"

        @JavascriptInterface
        fun hapticTap() {
            runOnUiThread {
                webView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val bgDark = Color.parseColor("#0B0E14")
        val surfaceDark = Color.parseColor("#111620")
        val borderDark = Color.parseColor("#1F2838")

        window.statusBarColor = bgDark
        window.navigationBarColor = bgDark
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgDark)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            fitsSystemWindows = true
        }

        // Ultra-slim obsidian native bridge strip (keeps React UI prominent & spacious)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(surfaceDark)
            setPadding(dp(12), dp(4), dp(10), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val statusDot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(6), dp(6)).apply {
                setMargins(0, 0, dp(6), 0)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#F59E0B"))
            }
        }

        val title = TextView(this).apply {
            text = "Hybrid · Kotlin Bridge"
            setTextColor(Color.parseColor("#93A0B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        toggleDockBtn = TextView(this).apply {
            text = "Phím cứng ▾"
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setPadding(dp(8), dp(2), dp(8), dp(2))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1A2231"))
                setStroke(dp(1), borderDark)
                cornerRadius = dp(6).toFloat()
            }
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                dockVisible = !dockVisible
                dock.visibility = if (dockVisible) View.VISIBLE else View.GONE
                text = if (dockVisible) "Ẩn phím ▴" else "Phím cứng ▾"
            }
        }

        val reloadBtn = TextView(this).apply {
            text = "↻"
            setTextColor(Color.parseColor("#93A0B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(dp(8), dp(1), dp(2), dp(1))
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                webView.reload()
            }
        }

        header.addView(statusDot)
        header.addView(title)
        header.addView(toggleDockBtn)
        header.addView(reloadBtn)

        val topDivider = View(this).apply {
            setBackgroundColor(borderDark)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1)
        }

        // Hardware-accelerated WebView loading bundled React app at exact 1:1 scale
        webView = WebView(this).apply {
            setBackgroundColor(bgDark)
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                allowFileAccess = true
                allowContentAccess = true
                useWideViewPort = true
                loadWithOverviewMode = true
                textZoom = 100
                setSupportZoom(false)
                builtInZoomControls = false
                displayZoomControls = false
                cacheMode = WebSettings.LOAD_DEFAULT
                mediaPlaybackRequiresUserGesture = false
            }
            webChromeClient = WebChromeClient()
            webViewClient = WebViewClient()
            addJavascriptInterface(TestLogicBridge(), "TestLogicBridge")
            loadUrl("file:///android_asset/www/index.html")
        }

        // Optional collapsible native Kotlin 3D haptic quick-control bar (collapsed by default so React UI isn't doubled)
        dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setBackgroundColor(surfaceDark)
            setPadding(dp(8), dp(6), dp(8), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        fun makeActionButton(
            label: String,
            topHex: String,
            faceHex: String,
            lipHex: String,
            textHex: String,
            weight: Float,
            jsKey: String
        ): Button {
            val lipDrawable = GradientDrawable().apply {
                setColor(Color.parseColor(lipHex))
                cornerRadius = dp(9).toFloat()
            }
            val faceDrawable = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor(topHex), Color.parseColor(faceHex))
            ).apply {
                cornerRadius = dp(9).toFloat()
                setStroke(1, Color.parseColor("#44FFFFFF"))
            }
            val layered = LayerDrawable(arrayOf(lipDrawable, faceDrawable)).apply {
                setLayerInset(1, 0, 0, 0, dp(3))
            }
            return Button(this).apply {
                text = label
                isAllCaps = false
                setTextColor(Color.parseColor(textHex))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.DEFAULT_BOLD
                background = layered
                setPadding(0, 0, 0, dp(2))
                val lp = LinearLayout.LayoutParams(0, dp(36), weight)
                lp.setMargins(dp(3), 0, dp(3), 0)
                layoutParams = lp
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    dispatchKeyToWeb(jsKey)
                }
            }
        }

        dock.addView(makeActionButton("L · Thấp", "#34D399", "#10B981", "#047857", "#FFFFFF", 1.15f, "l"))
        dock.addView(makeActionButton("Hoàn tác", "#334155", "#242D3E", "#131926", "#E5EBF5", 0.9f, "Backspace"))
        dock.addView(makeActionButton("Dự đoán", "#FBBF24", "#F59E0B", "#B45309", "#161103", 1.0f, "Enter"))
        dock.addView(makeActionButton("H · Cao", "#FB7185", "#F43F5E", "#BE123C", "#FFFFFF", 1.15f, "h"))

        root.addView(header)
        root.addView(topDivider)
        root.addView(webView)
        root.addView(dock)
        setContentView(root)
    }

    private fun dispatchKeyToWeb(key: String) {
        val safeKey = key.replace("'", "")
        webView.evaluateJavascript(
            "window.dispatchEvent(new KeyboardEvent('keydown',{key:'$safeKey',bubbles:true}));",
            null
        )
    }

    private fun parseTokens(csv: String): List<Token> {
        if (csv.isBlank()) return emptyList()
        return csv.split(",").mapNotNull {
            when (it.trim().uppercase()) {
                "L" -> Token.L
                "H" -> Token.H
                else -> null
            }
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (this::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        if (this::webView.isInitialized) {
            webView.destroy()
        }
        super.onDestroy()
    }
}
