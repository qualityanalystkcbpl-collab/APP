package com.bengalilivenews.ticker.service

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.hardware.input.InputManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.bengalilivenews.ticker.R
import com.bengalilivenews.ticker.config.TickerAnimationConfig
import com.bengalilivenews.ticker.config.TickerThemeConfig
import com.bengalilivenews.ticker.model.BreakingNewsEvent
import com.bengalilivenews.ticker.model.NewsArticle
import com.bengalilivenews.ticker.model.TickerPosition
import com.bengalilivenews.ticker.model.TickerSettings
import com.bengalilivenews.ticker.model.WeatherState
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

class OverlayManager(
    private val context: Context,
    private val onPositionDragged: (TickerPosition, Int) -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val argbEvaluator = ArgbEvaluator()

    private var rootContainer: OverlayRootFrame? = null
    private var tickerCardFrame: FrameLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var dragGripOverlay: View? = null
    private var dragGripLayoutParams: WindowManager.LayoutParams? = null
    private var expandedRow: LinearLayout? = null
    private var tempBadgeContainer: LinearLayout? = null
    private var tempBadgeTextView: TextView? = null
    private var marqueeView: MarqueeTickerCanvasView? = null
    private var breakingBannerView: TextView? = null
    private var dragHandleView: ImageView? = null

    private var borderGlowAnimator: ValueAnimator? = null
    private var gradientDriftAnimator: ValueAnimator? = null
    private var shineSweepAnimator: ValueAnimator? = null
    private var themeTransitionAnimator: ValueAnimator? = null
    private var highlightAnimator: ValueAnimator? = null
    private var breakingDismissRunnable: Runnable? = null

    private var backgroundDrawable: AnimatedBroadcastGradientDrawable? = null
    private var shadowBackdropDrawable: SoftShadowBackdropDrawable? = null
    private var activePalette: TickerThemeConfig.ThemePalette? = null

    private var currentSettings: TickerSettings = TickerSettings()
    private var currentArticles: List<NewsArticle> = emptyList()
    private var currentWeather: WeatherState = WeatherState()
    private var activeBreakingEvent: BreakingNewsEvent? = null
    private var isAttached = false
    private var isDragGripAttached = false
    private var lastLeftCutoutPx = 0

    private var bengaliTypeface: Typeface = Typeface.SANS_SERIF

    init {
        loadBengaliTypeface()
    }

    private fun loadBengaliTypeface() {
        try {
            ResourcesCompat.getFont(
                context,
                R.font.noto_sans_bengali,
                object : ResourcesCompat.FontCallback() {
                    override fun onFontRetrieved(typeface: Typeface) {
                        bengaliTypeface = typeface
                        mainHandler.post {
                            marqueeView?.setBengaliTypeface(typeface)
                            breakingBannerView?.typeface = typeface
                            tempBadgeTextView?.typeface = typeface
                        }
                    }

                    override fun onFontRetrievalFailed(reason: Int) {
                        bengaliTypeface = Typeface.SANS_SERIF
                    }
                },
                mainHandler
            )
        } catch (_: Exception) {
            bengaliTypeface = Typeface.SANS_SERIF
        }
    }

    fun showOrUpdate(
        settings: TickerSettings,
        articles: List<NewsArticle>,
        weather: WeatherState
    ) {
        mainHandler.post {
            val previousArticlesCount = currentArticles.size
            val previousFirstId = currentArticles.firstOrNull()?.id
            currentSettings = settings
            currentArticles = articles
            currentWeather = weather

            if (!settings.floatOverOtherApps) {
                removeOverlayInternal()
                return@post
            }

            if (!isAttached) {
                attachOverlay(settings)
            }

            applySettingsToViews(settings, weather)
            marqueeView?.setArticles(articles)

            // Gentle fade-in + subtle glow highlight when a fresh headline arrives
            val newFirstId = articles.firstOrNull()?.id
            if (previousArticlesCount > 0 && newFirstId != null && newFirstId != previousFirstId) {
                triggerGentleHeadlineFadeIn()
                triggerSubtleNewHeadlineHighlight()
            }
        }
    }

    fun hide() {
        mainHandler.post {
            removeOverlayInternal()
        }
    }

    fun triggerBreakingNews(event: BreakingNewsEvent) {
        mainHandler.post {
            if (!currentSettings.floatOverOtherApps || !isAttached) return@post

            activeBreakingEvent = event
            breakingDismissRunnable?.let { mainHandler.removeCallbacks(it) }

            if (currentSettings.soundNotificationEnabled) {
                playBreakingChime()
            }

            // Smooth gentle fade-out of marquee and fade-in of highlighted breaking headline
            marqueeView?.animate()?.cancel()
            marqueeView?.animate()
                ?.alpha(0f)
                ?.setDuration(TickerAnimationConfig.FADE_TRANSITION_DURATION_MS)
                ?.withEndAction {
                    marqueeView?.visibility = View.GONE
                    marqueeView?.setExternalPaused(true)
                }
                ?.start()

            breakingBannerView?.apply {
                alpha = 0f
                visibility = View.VISIBLE
                text = event.article.title
                setTextColor(activePalette?.textColor ?: Color.WHITE)
                isClickable = false
                isFocusable = false
                setOnClickListener(null)
                animate()
                    .alpha(1f)
                    .setDuration(TickerAnimationConfig.HEADLINE_FADE_IN_DURATION_MS)
                    .start()
            }

            triggerSubtleNewHeadlineHighlight()

            val durationMs = event.durationSeconds.coerceIn(5, 20) * 1000L
            val runnable = Runnable {
                clearBreakingNewsState()
            }
            breakingDismissRunnable = runnable
            mainHandler.postDelayed(runnable, durationMs)
        }
    }

    private fun clearBreakingNewsState() {
        activeBreakingEvent = null
        highlightAnimator?.cancel()
        highlightAnimator = null
        backgroundDrawable?.setHighlightStrength(0f)

        breakingBannerView?.animate()?.cancel()
        breakingBannerView?.animate()
            ?.alpha(0f)
            ?.setDuration(TickerAnimationConfig.FADE_TRANSITION_DURATION_MS)
            ?.withEndAction {
                breakingBannerView?.visibility = View.GONE
            }
            ?.start()

        marqueeView?.apply {
            alpha = 0f
            visibility = View.VISIBLE
            setExternalPaused(false)
            animate()
                .alpha(1f)
                .setDuration(TickerAnimationConfig.HEADLINE_FADE_IN_DURATION_MS)
                .start()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachOverlay(settings: TickerSettings) {
        val horizMarginPx = dpToPx(TickerAnimationConfig.TICKER_HORIZONTAL_MARGIN_DP)
        val topPadPx = dpToPx(TickerAnimationConfig.TICKER_SHADOW_TOP_PAD_DP)
        val bottomPadPx = dpToPx(TickerAnimationConfig.TICKER_SHADOW_BOTTOM_PAD_DP)
        val visualHeightPx = dpToPx(settings.tickerHeight.dp)
        val windowHeightPx = visualHeightPx + topPadPx + bottomPadPx
        val cornerRadiusPx = dpToPxF(TickerAnimationConfig.TICKER_CORNER_RADIUS_DP)

        val shadowBackdrop = SoftShadowBackdropDrawable(
            leftInsetPx = horizMarginPx.toFloat(),
            topInsetPx = topPadPx.toFloat(),
            rightInsetPx = horizMarginPx.toFloat(),
            bottomInsetPx = bottomPadPx.toFloat(),
            cornerRadiusPx = cornerRadiusPx
        ).apply {
            setBackgroundOpacityPercent(settings.backgroundOpacityPercent)
        }
        shadowBackdropDrawable = shadowBackdrop

        val container = OverlayRootFrame(context) {
            repositionAfterOrientationChange()
        }.apply {
            alpha = 0f
            clipChildren = false
            clipToPadding = false
            background = shadowBackdrop
        }

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            windowHeightPx,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            alpha = resolvePassthroughWindowAlpha()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            y = resolveYPosition(settings, windowHeightPx)
        }

        val initialPalette = TickerThemeConfig.resolvePalette(
            settings.theme,
            settings.customBgColorHex,
            settings.customTextColorHex
        )
        activePalette = initialPalette

        val bgDrawable = AnimatedBroadcastGradientDrawable(
            startColor = initialPalette.gradientStart,
            midColor = initialPalette.gradientMid,
            endColor = initialPalette.gradientEnd,
            glowBorderColor = initialPalette.glowBorderColor,
            cornerRadiusPx = cornerRadiusPx,
            borderWidthPx = dpToPxF(TickerAnimationConfig.TICKER_BORDER_WIDTH_DP)
        ).apply {
            setBackgroundOpacityPercent(settings.backgroundOpacityPercent)
        }
        backgroundDrawable = bgDrawable

        val opacityFactor = settings.backgroundOpacityPercent.coerceIn(15, 100) / 100f

        // Rounded floating card host stretching 100% width with subtle shadow and 16dp corner outline
        val cardFrame = FrameLayout(context).apply {
            background = bgDrawable
            elevation = dpToPxF(5f * opacityFactor)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                outlineAmbientShadowColor = Color.argb((120f * opacityFactor).roundToInt(), 0, 0, 0)
                outlineSpotShadowColor = Color.argb((165f * opacityFactor).roundToInt(), 0, 0, 0)
            }
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    val r = min(cornerRadiusPx, view.height / 2f)
                    outline.setRoundRect(0, 0, view.width, view.height, r)
                }
            }
            clipToOutline = true
        }

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpToPx(6), 0, dpToPx(8), 0)
        }

        // 1. Slim Vertical Drag Handle visual indicator (left)
        val dragHandle = ImageView(context).apply {
            setImageResource(R.drawable.ic_drag_handle)
            contentDescription = "Drag ticker vertically"
            setPadding(dpToPx(1), dpToPx(2), dpToPx(1), dpToPx(2))
            layoutParams = LinearLayout.LayoutParams(dpToPx(14), LinearLayout.LayoutParams.MATCH_PARENT)
        }

        // 2. Slim Continuous Bengali Marquee Canvas (maximum horizontal room)
        val contentHost = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        }

        val marquee = MarqueeTickerCanvasView(
            context = context,
            onVerticalDragDelta = { deltaY -> handleExternalDragDelta(deltaY) },
            onVerticalDragFinished = { persistCurrentDraggedPosition() }
        ).apply {
            setBengaliTypeface(bengaliTypeface)
        }

        val breakingText = TextView(context).apply {
            visibility = View.GONE
            gravity = Gravity.CENTER_VERTICAL
            isSingleLine = true
            includeFontPadding = false
            isClickable = false
            isFocusable = false
            ellipsize = android.text.TextUtils.TruncateAt.MARQUEE
            marqueeRepeatLimit = -1
            isSelected = true
            letterSpacing = TickerAnimationConfig.BENGALI_LETTER_SPACING
            setTypeface(bengaliTypeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, settings.fontSize.sp)
        }

        contentHost.addView(
            marquee,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        contentHost.addView(
            breakingText,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        // 3. Compact Rounded Temperature-Only Badge (right side, no city name, no icons)
        val badge = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dpToPx(7), dpToPx(2), dpToPx(7), dpToPx(2))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dpToPx(8)
                marginEnd = 0
            }
            visibility = View.GONE
        }

        val badgeLabel = TextView(context).apply {
            text = ""
            textSize = 11.5f
            setTypeface(bengaliTypeface, Typeface.BOLD)
            isSingleLine = true
            includeFontPadding = false
        }
        badge.addView(badgeLabel)

        row.addView(dragHandle)
        row.addView(contentHost)
        row.addView(badge)

        cardFrame.addView(
            row,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val cardParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            visualHeightPx
        ).apply {
            setMargins(horizMarginPx, topPadPx, horizMarginPx, bottomPadPx)
        }
        container.addView(cardFrame, cardParams)

        container.setOnApplyWindowInsetsListener { _, insets ->
            applyHorizontalCutoutPadding(insets)
            repositionAfterOrientationChange()
            insets
        }

        // Tiny transparent touch-only hitbox over ONLY the left drag grip icon so touches anywhere
        // on the scrolling news box pass straight through to the underlying screen/apps.
        val gripView = View(context).apply {
            setBackgroundColor(Color.TRANSPARENT)
            contentDescription = "Drag ticker vertically"
        }
        attachVerticalDragListener(gripView)
        val gripParams = WindowManager.LayoutParams(
            dpToPx(24),
            visualHeightPx,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = horizMarginPx + lastLeftCutoutPx
            y = params.y + topPadPx
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        rootContainer = container
        tickerCardFrame = cardFrame
        layoutParams = params
        dragGripOverlay = gripView
        dragGripLayoutParams = gripParams
        expandedRow = row
        dragHandleView = dragHandle
        tempBadgeContainer = badge
        tempBadgeTextView = badgeLabel
        marqueeView = marquee
        breakingBannerView = breakingText

        try {
            windowManager.addView(container, params)
            isAttached = true
            applyHorizontalCutoutPadding(container.rootWindowInsets)
            try {
                windowManager.addView(gripView, gripParams)
                isDragGripAttached = true
            } catch (_: Exception) {
                isDragGripAttached = false
            }
            container.animate()
                .alpha(1f)
                .setDuration(TickerAnimationConfig.FADE_TRANSITION_DURATION_MS)
                .start()
            startBackgroundAnimations()
        } catch (_: Exception) {
            isAttached = false
        }
    }

    private fun resolvePassthroughWindowAlpha(): Float {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val im = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
            val maxAllowed = im?.maximumObscuringOpacityForTouch ?: 0.8f
            return (maxAllowed - 0.02f).coerceIn(0.45f, 0.78f)
        }
        return 1.0f
    }

    private fun handleExternalDragDelta(deltaY: Int) {
        val lp = layoutParams ?: return
        val (minY, maxY) = getSafeVerticalBounds(lp.height)
        lp.y = (lp.y + deltaY).coerceIn(minY, maxY)
        try {
            windowManager.updateViewLayout(rootContainer, lp)
        } catch (_: Exception) {}
        syncDragGripOverlayPosition(lp.y)
    }

    private fun syncDragGripOverlayPosition(mainWindowY: Int, visualHeightPx: Int? = null) {
        val gripView = dragGripOverlay ?: return
        val gripLp = dragGripLayoutParams ?: return
        if (!isDragGripAttached) return
        val topPadPx = dpToPx(TickerAnimationConfig.TICKER_SHADOW_TOP_PAD_DP)
        val horizMarginPx = dpToPx(TickerAnimationConfig.TICKER_HORIZONTAL_MARGIN_DP)
        gripLp.x = horizMarginPx + lastLeftCutoutPx
        gripLp.y = mainWindowY + topPadPx
        if (visualHeightPx != null) {
            gripLp.height = visualHeightPx
        }
        try {
            windowManager.updateViewLayout(gripView, gripLp)
        } catch (_: Exception) {}
    }

    private fun persistCurrentDraggedPosition() {
        val lp = layoutParams ?: return
        val screenHeight = getScreenHeightPx()
        val pos = when {
            lp.y < screenHeight * 0.22f -> TickerPosition.TOP
            lp.y > screenHeight * 0.72f -> TickerPosition.BOTTOM
            else -> TickerPosition.CUSTOM
        }
        onPositionDragged(pos, lp.y)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachVerticalDragListener(targetView: View) {
        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        var initialY = 0
        var initialTouchY = 0f
        var dragging = false

        targetView.setOnTouchListener { _, event ->
            val lp = layoutParams ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialY = lp.y
                    initialTouchY = event.rawY
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val deltaY = (event.rawY - initialTouchY).toInt()
                    if (abs(deltaY) > touchSlop) {
                        dragging = true
                    }
                    if (dragging) {
                        val (minY, maxY) = getSafeVerticalBounds(lp.height)
                        lp.y = (initialY + deltaY).coerceIn(minY, maxY)
                        try {
                            windowManager.updateViewLayout(rootContainer, lp)
                        } catch (_: Exception) {}
                        syncDragGripOverlayPosition(lp.y)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (dragging) {
                        persistCurrentDraggedPosition()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun applySettingsToViews(settings: TickerSettings, weather: WeatherState) {
        val lp = layoutParams ?: return
        val root = rootContainer ?: return

        val topPadPx = dpToPx(TickerAnimationConfig.TICKER_SHADOW_TOP_PAD_DP)
        val bottomPadPx = dpToPx(TickerAnimationConfig.TICKER_SHADOW_BOTTOM_PAD_DP)
        val visualHeightPx = dpToPx(settings.tickerHeight.dp)
        val targetWindowHeight = visualHeightPx + topPadPx + bottomPadPx

        lp.width = WindowManager.LayoutParams.MATCH_PARENT
        lp.height = targetWindowHeight
        lp.alpha = resolvePassthroughWindowAlpha()
        lp.y = resolveYPosition(settings, targetWindowHeight)

        tickerCardFrame?.let { card ->
            val cardLp = card.layoutParams as? FrameLayout.LayoutParams
            if (cardLp != null && cardLp.height != visualHeightPx) {
                cardLp.height = visualHeightPx
                card.layoutParams = cardLp
                card.invalidateOutline()
            }
        }

        try {
            windowManager.updateViewLayout(root, lp)
        } catch (_: Exception) {}
        syncDragGripOverlayPosition(lp.y, visualHeightPx)

        val targetPalette = TickerThemeConfig.resolvePalette(
            settings.theme,
            settings.customBgColorHex,
            settings.customTextColorHex
        )

        val opacityFactor = settings.backgroundOpacityPercent.coerceIn(15, 100) / 100f
        backgroundDrawable?.setBackgroundOpacityPercent(settings.backgroundOpacityPercent)
        shadowBackdropDrawable?.setBackgroundOpacityPercent(settings.backgroundOpacityPercent)
        tickerCardFrame?.let { card ->
            card.elevation = dpToPxF(5f * opacityFactor)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                card.outlineAmbientShadowColor = Color.argb((120f * opacityFactor).roundToInt(), 0, 0, 0)
                card.outlineSpotShadowColor = Color.argb((165f * opacityFactor).roundToInt(), 0, 0, 0)
            }
        }

        val oldPalette = activePalette
        if (oldPalette == null) {
            activePalette = targetPalette
            applyPaletteImmediate(targetPalette)
        } else if (oldPalette != targetPalette) {
            animatePaletteTransition(oldPalette, targetPalette)
            activePalette = targetPalette
        }

        // Compact temperature-only display (e.g. 28°C); hide gracefully if unavailable
        if (weather.hasValidTemperature) {
            tempBadgeContainer?.visibility = View.VISIBLE
            tempBadgeTextView?.text = weather.badgeDisplay
        } else {
            tempBadgeContainer?.visibility = View.GONE
        }

        marqueeView?.apply {
            setTextSizeSp(settings.fontSize.sp)
            setSpeedPxPerSec(settings.speed.pxPerSecond)
            setUserPaused(settings.isPaused)
        }
        breakingBannerView?.setTextSize(TypedValue.COMPLEX_UNIT_SP, settings.fontSize.sp)
    }

    private fun applyPaletteImmediate(palette: TickerThemeConfig.ThemePalette) {
        backgroundDrawable?.updateColors(
            palette.gradientStart,
            palette.gradientMid,
            palette.gradientEnd,
            palette.glowBorderColor
        )
        tempBadgeContainer?.background = GradientDrawable().apply {
            cornerRadius = dpToPxF(11f)
            setColor(palette.badgeBg)
        }
        tempBadgeTextView?.setTextColor(palette.badgeText)
        dragHandleView?.setColorFilter(palette.textColor)
        marqueeView?.setTextColor(palette.textColor)
        breakingBannerView?.setTextColor(palette.textColor)
    }

    private fun animatePaletteTransition(
        from: TickerThemeConfig.ThemePalette,
        to: TickerThemeConfig.ThemePalette
    ) {
        themeTransitionAnimator?.cancel()
        themeTransitionAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = TickerAnimationConfig.THEME_TRANSITION_DURATION_MS
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { anim ->
                val f = anim.animatedFraction
                val startC = argbEvaluator.evaluate(f, from.gradientStart, to.gradientStart) as Int
                val midC = argbEvaluator.evaluate(f, from.gradientMid, to.gradientMid) as Int
                val endC = argbEvaluator.evaluate(f, from.gradientEnd, to.gradientEnd) as Int
                val textC = argbEvaluator.evaluate(f, from.textColor, to.textColor) as Int
                val badgeBgC = argbEvaluator.evaluate(f, from.badgeBg, to.badgeBg) as Int
                val badgeFgC = argbEvaluator.evaluate(f, from.badgeText, to.badgeText) as Int
                val glowC = argbEvaluator.evaluate(f, from.glowBorderColor, to.glowBorderColor) as Int

                backgroundDrawable?.updateColors(startC, midC, endC, glowC)
                tempBadgeContainer?.background = GradientDrawable().apply {
                    cornerRadius = dpToPxF(11f)
                    setColor(badgeBgC)
                }
                tempBadgeTextView?.setTextColor(badgeFgC)
                dragHandleView?.setColorFilter(textC)
                marqueeView?.setTextColor(textC)
                breakingBannerView?.setTextColor(textC)
            }
            start()
        }
    }

    private fun startBackgroundAnimations() {
        gradientDriftAnimator?.cancel()
        gradientDriftAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = TickerAnimationConfig.GRADIENT_DRIFT_CYCLE_DURATION_MS
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                backgroundDrawable?.setGradientPhase(anim.animatedValue as Float)
            }
            start()
        }

        borderGlowAnimator?.cancel()
        borderGlowAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = TickerAnimationConfig.BORDER_GLOW_CYCLE_DURATION_MS
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                backgroundDrawable?.setBorderPhase(anim.animatedValue as Float)
            }
            start()
        }

        shineSweepAnimator?.cancel()
        shineSweepAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = TickerAnimationConfig.SHINE_SWEEP_CYCLE_DURATION_MS
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                backgroundDrawable?.setShinePhase(anim.animatedValue as Float)
            }
            start()
        }
    }

    private fun triggerGentleHeadlineFadeIn() {
        marqueeView?.let { view ->
            if (view.visibility != View.VISIBLE) return
            view.animate()?.cancel()
            view.alpha = 0.65f
            view.animate()
                .alpha(1f)
                .setDuration(TickerAnimationConfig.HEADLINE_FADE_IN_DURATION_MS)
                .setInterpolator(AccelerateDecelerateInterpolator())
                .start()
        }
    }

    private fun triggerSubtleNewHeadlineHighlight() {
        highlightAnimator?.cancel()
        highlightAnimator = ValueAnimator.ofFloat(0f, 1f, 0f).apply {
            duration = TickerAnimationConfig.NEW_HEADLINE_HIGHLIGHT_DURATION_MS
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { anim ->
                backgroundDrawable?.setHighlightStrength(anim.animatedValue as Float)
            }
            start()
        }
    }

    private fun resolveYPosition(settings: TickerSettings, windowHeight: Int): Int {
        val screenHeight = getScreenHeightPx()
        val (minY, maxY) = getSafeVerticalBounds(windowHeight)
        return when {
            settings.position == TickerPosition.CUSTOM && settings.customYOffsetPx >= 0 -> {
                settings.customYOffsetPx.coerceIn(minY, maxY)
            }
            settings.position == TickerPosition.TOP -> minY
            settings.position == TickerPosition.MIDDLE -> (screenHeight / 2 - windowHeight / 2).coerceIn(minY, maxY)
            settings.position == TickerPosition.BOTTOM -> maxY
            settings.customYOffsetPx >= 0 -> settings.customYOffsetPx.coerceIn(minY, maxY)
            else -> minY
        }
    }

    private fun getSafeVerticalBounds(windowHeight: Int): Pair<Int, Int> {
        val screenHeight = getScreenHeightPx()
        val topInset = getSafeTopInsetPx()
        val bottomInset = getSafeBottomInsetPx()
        val minY = topInset.coerceIn(0, (screenHeight - windowHeight).coerceAtLeast(0))
        val maxY = (screenHeight - windowHeight - bottomInset).coerceAtLeast(minY)
        return minY to maxY
    }

    private fun getSafeTopInsetPx(): Int {
        val statusBarH = getStatusBarHeightPx()
        var topCutout = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val insets = windowManager.currentWindowMetrics.windowInsets
                .getInsetsIgnoringVisibility(
                    WindowInsets.Type.statusBars() or WindowInsets.Type.displayCutout()
                )
            topCutout = insets.top
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            topCutout = rootContainer?.rootWindowInsets?.displayCutout?.safeInsetTop ?: 0
        }
        return maxOf(statusBarH, topCutout)
    }

    private fun getSafeBottomInsetPx(): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val insets = windowManager.currentWindowMetrics.windowInsets
                .getInsetsIgnoringVisibility(
                    WindowInsets.Type.navigationBars() or WindowInsets.Type.displayCutout()
                )
            return maxOf(insets.bottom, dpToPx(8))
        }
        return dpToPx(24)
    }

    private fun applyHorizontalCutoutPadding(insets: WindowInsets?) {
        val row = expandedRow ?: return
        var leftCutout = 0
        var rightCutout = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val safe = windowManager.currentWindowMetrics.windowInsets
                .getInsetsIgnoringVisibility(WindowInsets.Type.displayCutout())
            leftCutout = safe.left
            rightCutout = safe.right
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && insets != null) {
            val cutout = insets.displayCutout
            if (cutout != null) {
                leftCutout = cutout.safeInsetLeft
                rightCutout = cutout.safeInsetRight
            }
        }
        lastLeftCutoutPx = leftCutout
        row.setPadding(dpToPx(6) + leftCutout, 0, dpToPx(8) + rightCutout, 0)
        layoutParams?.let { syncDragGripOverlayPosition(it.y) }
    }

    private fun repositionAfterOrientationChange() {
        val lp = layoutParams ?: return
        val root = rootContainer ?: return
        applyHorizontalCutoutPadding(root.rootWindowInsets)
        lp.y = resolveYPosition(currentSettings, lp.height)
        try {
            windowManager.updateViewLayout(root, lp)
        } catch (_: Exception) {}
        syncDragGripOverlayPosition(lp.y)
    }

    private fun playBreakingChime() {
        try {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 240)
            mainHandler.postDelayed({ tg.release() }, 400)
        } catch (_: Exception) {}
    }

    private fun removeOverlayInternal() {
        gradientDriftAnimator?.cancel()
        gradientDriftAnimator = null
        borderGlowAnimator?.cancel()
        borderGlowAnimator = null
        shineSweepAnimator?.cancel()
        shineSweepAnimator = null
        themeTransitionAnimator?.cancel()
        themeTransitionAnimator = null
        highlightAnimator?.cancel()
        highlightAnimator = null
        breakingDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        marqueeView?.stop()

        dragGripOverlay?.let {
            if (isDragGripAttached) {
                try {
                    windowManager.removeViewImmediate(it)
                } catch (_: Exception) {}
            }
        }
        dragGripOverlay = null
        dragGripLayoutParams = null
        isDragGripAttached = false

        rootContainer?.let {
            if (isAttached) {
                try {
                    windowManager.removeViewImmediate(it)
                } catch (_: Exception) {}
            }
        }
        rootContainer = null
        tickerCardFrame = null
        layoutParams = null
        expandedRow = null
        dragHandleView = null
        tempBadgeContainer = null
        tempBadgeTextView = null
        marqueeView = null
        breakingBannerView = null
        backgroundDrawable = null
        shadowBackdropDrawable = null
        activePalette = null
        isAttached = false
    }

    private fun getScreenHeightPx(): Int {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getRealMetrics(metrics)
        return metrics.heightPixels
    }

    private fun getStatusBarHeightPx(): Int {
        val resId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) context.resources.getDimensionPixelSize(resId) else dpToPx(24)
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

    private fun dpToPxF(dp: Float): Float {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp,
            context.resources.displayMetrics
        )
    }

    private class OverlayRootFrame(
        context: Context,
        private val onConfigChangedCallback: () -> Unit
    ) : FrameLayout(context) {
        override fun onConfigurationChanged(newConfig: Configuration?) {
            super.onConfigurationChanged(newConfig)
            onConfigChangedCallback()
        }
    }

    /**
     * Soft multi-layered drop shadow rendered strictly beneath the rounded floating pill box
     * so subtle depth is visible across all Android versions and app backgrounds.
     */
    private class SoftShadowBackdropDrawable(
        private val leftInsetPx: Float,
        private val topInsetPx: Float,
        private val rightInsetPx: Float,
        private val bottomInsetPx: Float,
        private val cornerRadiusPx: Float
    ) : Drawable() {
        private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val shadowRect = RectF()
        private var backgroundOpacityPercent: Int = 94

        fun setBackgroundOpacityPercent(percent: Int) {
            val next = percent.coerceIn(15, 100)
            if (backgroundOpacityPercent != next) {
                backgroundOpacityPercent = next
                invalidateSelf()
            }
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            val w = b.width().toFloat()
            val h = b.height().toFloat()
            val cardW = (w - leftInsetPx - rightInsetPx).coerceAtLeast(1f)
            val cardH = (h - topInsetPx - bottomInsetPx).coerceAtLeast(1f)
            val r = min(cornerRadiusPx, cardH / 2f)
            val opacityFactor = backgroundOpacityPercent / 100f

            // Outer ambient diffused shadow
            shadowPaint.color = Color.argb((30f * opacityFactor).roundToInt(), 0, 0, 0)
            shadowRect.set(
                leftInsetPx - 1f,
                topInsetPx + 2.5f,
                leftInsetPx + cardW + 1f,
                topInsetPx + cardH + 5.5f
            )
            canvas.drawRoundRect(shadowRect, r + 1f, r + 1f, shadowPaint)

            // Closer grounding drop shadow directly below the rounded pill
            shadowPaint.color = Color.argb((52f * opacityFactor).roundToInt(), 0, 0, 0)
            shadowRect.set(
                leftInsetPx,
                topInsetPx + 1.5f,
                leftInsetPx + cardW,
                topInsetPx + cardH + 3.0f
            )
            canvas.drawRoundRect(shadowRect, r, r, shadowPaint)
        }

        override fun setAlpha(alpha: Int) {
            shadowPaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {
            shadowPaint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    /**
     * Premium rounded TV-broadcast surface with:
     * 1. Animated rich multi-stop gradient (subtle glass translucency)
     * 2. Top-edge soft glass specular highlight
     * 3. Smooth angled shine sweep moving behind text (never obscuring headlines)
     * 4. Gentle breaking-news luminance highlight
     * 5. Thin glowing animated border hugging all four rounded corners
     */
    private class AnimatedBroadcastGradientDrawable(
        private var startColor: Int,
        private var midColor: Int,
        private var endColor: Int,
        private var glowBorderColor: Int,
        private val cornerRadiusPx: Float,
        private val borderWidthPx: Float
    ) : Drawable() {
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val shinePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val outerGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private val innerRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }

        private val rect = RectF()
        private var gradientPhase = 0f
        private var borderPhase = 0f
        private var shinePhase = 0f
        private var highlightStrength = 0f
        private var backgroundOpacityPercent = 94

        fun updateColors(start: Int, mid: Int, end: Int, glow: Int) {
            startColor = start
            midColor = mid
            endColor = end
            glowBorderColor = glow
            invalidateSelf()
        }

        fun setBackgroundOpacityPercent(percent: Int) {
            val next = percent.coerceIn(15, 100)
            if (backgroundOpacityPercent != next) {
                backgroundOpacityPercent = next
                invalidateSelf()
            }
        }

        fun setGradientPhase(p: Float) {
            gradientPhase = p
            invalidateSelf()
        }

        fun setBorderPhase(p: Float) {
            borderPhase = p
            invalidateSelf()
        }

        fun setShinePhase(p: Float) {
            shinePhase = p
            invalidateSelf()
        }

        fun setHighlightStrength(strength: Float) {
            highlightStrength = strength.coerceIn(0f, 1f)
            invalidateSelf()
        }

        private fun withRichGlassAlpha(color: Int, alpha: Int): Int {
            return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            val w = b.width().toFloat().coerceAtLeast(1f)
            val h = b.height().toFloat().coerceAtLeast(1f)
            val r = min(cornerRadiusPx, h / 2f)
            val opacityFactor = backgroundOpacityPercent / 100f
            val fillAlpha = (255f * opacityFactor).roundToInt().coerceIn(38, 255)
            val midAlpha = (fillAlpha + 2).coerceAtMost(255)
            val borderFactor = 0.45f + 0.55f * opacityFactor

            rect.set(0f, 0f, w, h)

            // 1. Animated rich gradient fill (user-configurable background transparency)
            val shift = (gradientPhase - 0.5f) * w * 0.42f
            bgPaint.shader = LinearGradient(
                shift, 0f, w + shift, 0f,
                intArrayOf(
                    withRichGlassAlpha(startColor, fillAlpha),
                    withRichGlassAlpha(midColor, midAlpha),
                    withRichGlassAlpha(endColor, fillAlpha)
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.MIRROR
            )
            canvas.drawRoundRect(rect, r, r, bgPaint)

            // 2. Soft glass specular reflection along upper half (strictly under text)
            glassPaint.shader = LinearGradient(
                0f, 0f, 0f, h * 0.58f,
                intArrayOf(
                    Color.argb((40f * opacityFactor).roundToInt(), 255, 255, 255),
                    Color.argb((10f * opacityFactor).roundToInt(), 255, 255, 255),
                    Color.argb(0, 255, 255, 255)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(rect, r, r, glassPaint)

            // 3. Subtle diagonal animated shine sweep across the rounded box (0.0 -> 0.52 active window)
            if (shinePhase <= 0.52f) {
                val sweepProgress = shinePhase / 0.52f
                val beamW = w * 0.24f
                val startX = -beamW + sweepProgress * (w + beamW * 2f)
                shinePaint.shader = LinearGradient(
                    startX, 0f, startX + beamW, h * 0.65f,
                    intArrayOf(
                        Color.argb(0, 255, 255, 255),
                        Color.argb((30f * opacityFactor).roundToInt(), 255, 255, 255),
                        Color.argb(0, 255, 255, 255)
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRoundRect(rect, r, r, shinePaint)
            }

            // 4. Gentle highlight boost when breaking/new headline arrives
            if (highlightStrength > 0.01f) {
                val alpha = (highlightStrength * 44f).toInt().coerceIn(0, 48)
                highlightPaint.color = Color.argb(alpha, 255, 255, 255)
                canvas.drawRoundRect(rect, r, r, highlightPaint)
            }

            // 5. Subtle glowing border hugging all 4 rounded corners
            val glowShift = borderPhase * w * 0.7f
            val glowLow = Color.argb(
                ((70 + highlightStrength * 45) * borderFactor).toInt().coerceIn(0, 255),
                Color.red(glowBorderColor),
                Color.green(glowBorderColor),
                Color.blue(glowBorderColor)
            )
            val glowHigh = Color.argb(
                ((195 + highlightStrength * 60) * borderFactor).toInt().coerceIn(0, 255),
                Color.red(glowBorderColor),
                Color.green(glowBorderColor),
                Color.blue(glowBorderColor)
            )

            outerGlowPaint.strokeWidth = borderWidthPx * 2.1f
            outerGlowPaint.shader = LinearGradient(
                glowShift - w * 0.3f, 0f, glowShift + w * 0.7f, h,
                intArrayOf(
                    withRichGlassAlpha(glowBorderColor, (32f * borderFactor).roundToInt()),
                    withRichGlassAlpha(glowBorderColor, (85f * borderFactor).roundToInt()),
                    withRichGlassAlpha(glowBorderColor, (32f * borderFactor).roundToInt())
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.MIRROR
            )
            val glowInset = outerGlowPaint.strokeWidth / 2f
            rect.set(glowInset, glowInset, w - glowInset, h - glowInset)
            canvas.drawRoundRect(rect, (r - glowInset).coerceAtLeast(1f), (r - glowInset).coerceAtLeast(1f), outerGlowPaint)

            borderPaint.strokeWidth = borderWidthPx
            borderPaint.shader = LinearGradient(
                glowShift - w * 0.35f, 0f, glowShift + w * 0.65f, h,
                intArrayOf(glowLow, glowHigh, glowLow),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.MIRROR
            )
            val borderInset = borderWidthPx / 2f
            rect.set(borderInset, borderInset, w - borderInset, h - borderInset)
            canvas.drawRoundRect(rect, (r - borderInset).coerceAtLeast(1f), (r - borderInset).coerceAtLeast(1f), borderPaint)

            // Crisp thin glass inner rim
            innerRimPaint.strokeWidth = 1f
            innerRimPaint.color = Color.argb((50f * opacityFactor).roundToInt(), 255, 255, 255)
            val innerInset = borderWidthPx + 0.5f
            rect.set(innerInset, innerInset, w - innerInset, h - innerInset)
            canvas.drawRoundRect(rect, (r - innerInset).coerceAtLeast(1f), (r - innerInset).coerceAtLeast(1f), innerRimPaint)
        }

        override fun setAlpha(alpha: Int) {
            bgPaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {
            bgPaint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}

/**
 * Custom Choreographer-driven right-to-left Bengali text marquee canvas.
 * Ensures proper vertical centering, zero matra/descender clipping in slim bars,
 * and smooth flicker-free scrolling.
 */
@SuppressLint("ViewConstructor")
class MarqueeTickerCanvasView(
    context: Context,
    private val onVerticalDragDelta: (Int) -> Unit = {},
    private val onVerticalDragFinished: () -> Unit = {}
) : View(context), Choreographer.FrameCallback {

    private data class Segment(
        val article: NewsArticle,
        val displayString: String,
        val widthPx: Float
    )

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        letterSpacing = TickerAnimationConfig.BENGALI_LETTER_SPACING
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            14.5f,
            resources.displayMetrics
        )
    }

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var desiredTextSizePx = textPaint.textSize
    private var segments: List<Segment> = emptyList()
    private var totalStripWidth = 0f
    private var scrollOffsetPx = 0f
    private var speedPxPerSec = 42f
    private var userPaused = false
    private var externalPaused = false
    private var lastFrameNanos = 0L
    private var isRunning = false
    private var downRawY = 0f
    private var lastRawY = 0f
    private var isDraggingVertically = false
    private var lastArticlesSignature: List<String> = emptyList()

    fun setBengaliTypeface(typeface: Typeface) {
        textPaint.typeface = typeface
        fitTextInsideHeight()
        rebuildSegments()
        invalidate()
    }

    fun setTextColor(color: Int) {
        textPaint.color = color
        invalidate()
    }

    fun setTextSizeSp(sp: Float) {
        val nextPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, resources.displayMetrics)
        if (desiredTextSizePx == nextPx) return
        desiredTextSizePx = nextPx
        fitTextInsideHeight()
        rebuildSegments()
        invalidate()
    }

    fun setSpeedPxPerSec(pxPerSec: Float) {
        speedPxPerSec = pxPerSec
    }

    fun setUserPaused(paused: Boolean) {
        userPaused = paused
    }

    fun setExternalPaused(paused: Boolean) {
        externalPaused = paused
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (h > 0) {
            fitTextInsideHeight()
            rebuildSegments()
        }
    }

    /**
     * Prevents cropping of Bengali matras (top) and lower character extensions (bottom)
     * inside compact/slim ticker heights while keeping text as large as comfortably possible.
     */
    private fun fitTextInsideHeight() {
        var candidateSize = desiredTextSizePx
        if (height > 0) {
            val maxAllowedBoxHeight = height * 0.86f
            textPaint.textSize = candidateSize
            var fm = textPaint.fontMetrics
            var lineHeight = fm.bottom - fm.top
            while (lineHeight > maxAllowedBoxHeight && candidateSize > 24f) {
                candidateSize -= 1f
                textPaint.textSize = candidateSize
                fm = textPaint.fontMetrics
                lineHeight = fm.bottom - fm.top
            }
        } else {
            textPaint.textSize = candidateSize
        }
    }

    fun setArticles(articles: List<NewsArticle>) {
        val signature = articles.map { it.id }
        if (signature == lastArticlesSignature && segments.isNotEmpty()) {
            return
        }
        lastArticlesSignature = signature

        val list = if (articles.isEmpty()) {
            listOf(
                NewsArticle(
                    id = "loading",
                    title = "বাংলা লাইভ সংবাদ লোড হচ্ছে...",
                    url = "",
                    sourceId = "system",
                    sourceName = "Live",
                    publishedAtMillis = System.currentTimeMillis(),
                    publishedDisplay = ""
                )
            )
        } else {
            articles
        }

        segments = list.map { article ->
            val formatted = "${article.title}${TickerAnimationConfig.SEPARATOR_TEXT}"
            val w = textPaint.measureText(formatted)
            Segment(article, formatted, w)
        }
        totalStripWidth = segments.sumOf { it.widthPx.toDouble() }.toFloat().coerceAtLeast(1f)
        scrollOffsetPx = if (totalStripWidth > 1f) scrollOffsetPx % totalStripWidth else 0f
        startIfNeeded()
        invalidate()
    }

    private fun rebuildSegments() {
        if (segments.isEmpty()) return
        segments = segments.map { seg ->
            seg.copy(widthPx = textPaint.measureText(seg.displayString))
        }
        totalStripWidth = segments.sumOf { it.widthPx.toDouble() }.toFloat().coerceAtLeast(1f)
    }

    private fun startIfNeeded() {
        if (!isRunning) {
            isRunning = true
            lastFrameNanos = 0L
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    fun stop() {
        isRunning = false
        Choreographer.getInstance().removeFrameCallback(this)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startIfNeeded()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stop()
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!isRunning) return
        if (lastFrameNanos != 0L && !userPaused && !externalPaused && totalStripWidth > 1f) {
            val dtSec = (frameTimeNanos - lastFrameNanos) / 1_000_000_000f
            scrollOffsetPx = (scrollOffsetPx + speedPxPerSec * dtSec) % totalStripWidth
            invalidate()
        }
        lastFrameNanos = frameTimeNanos
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (segments.isEmpty() || width <= 0) return

        val fm = textPaint.fontMetrics
        val baselineY = (height / 2f) - ((fm.top + fm.bottom) / 2f)

        var drawX = -scrollOffsetPx
        var loopGuard = 0
        while (drawX < width && loopGuard < 4) {
            for (seg in segments) {
                if (drawX + seg.widthPx >= 0f && drawX <= width) {
                    canvas.drawText(seg.displayString, drawX, baselineY, textPaint)
                }
                drawX += seg.widthPx
                if (drawX >= width) break
            }
            loopGuard++
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                downRawY = event.rawY
                lastRawY = event.rawY
                isDraggingVertically = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val totalDy = abs(event.rawY - downRawY)
                if (totalDy > touchSlop) {
                    isDraggingVertically = true
                }
                if (isDraggingVertically) {
                    val delta = (event.rawY - lastRawY).toInt()
                    lastRawY = event.rawY
                    if (delta != 0) {
                        onVerticalDragDelta(delta)
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (isDraggingVertically) {
                    onVerticalDragFinished()
                    isDraggingVertically = false
                } else {
                    performClick()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        return super.performClick()
    }
}
