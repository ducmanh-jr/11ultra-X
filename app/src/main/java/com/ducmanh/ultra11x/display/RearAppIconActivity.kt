package com.ducmanh.ultra11x.display

import android.content.Intent
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Typeface
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.util.TypedValue
import android.view.Display
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.ducmanh.ultra11x.R
import com.ducmanh.ultra11x.data.GifClockPosition
import com.ducmanh.ultra11x.data.GifScaleMode
import com.ducmanh.ultra11x.data.RearHubRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Displays ONLY the opened app's icon briefly (3s/5s/8s) on the Mi 11 Ultra rear AMOLED display
 * (displayId != 0) over a pure black fullscreen canvas with zero bars/edges/text.
 */
class RearAppIconActivity : ComponentActivity() {

    companion object {
        const val EXTRA_TARGET_PKG = "target_pkg"
        const val EXTRA_DURATION_MS = "duration_ms"
        const val EXTRA_SESSION_ID = "session_id"
        const val EXTRA_IS_HOME = "is_home"
        const val EXTRA_NOTIF_TITLE = "notif_title"
        const val EXTRA_NOTIF_TEXT = "notif_text"
        const val EXTRA_RETURN_TO_STOCK = "return_to_stock"
        const val EXTRA_GIF_PATH = "gif_path"
        const val EXTRA_GIF_SCALE = "gif_scale"
        const val EXTRA_GIF_CLOCK = "gif_clock"
        const val EXTRA_GIF_HAPTIC = "gif_haptic"

        @Volatile
        var isShowingOnRear: Boolean = false

        @Volatile
        var isShowingGifOnRear: Boolean = false
    }

    private var actualDisplayId: Int = Display.DEFAULT_DISPLAY
    private var rejectedDefaultDisplay = false
    private var isClosing = false
    private var returnToStockOnClose = false
    private var handledSwipeRestore = false
    private var isGifMode = false
    private var gifHapticEnabled = true

    private lateinit var rootContainer: FrameLayout
    private lateinit var gifView: ImageView
    private lateinit var clockContainer: LinearLayout
    private lateinit var clockTimeView: TextView
    private lateinit var clockDateView: TextView
    private lateinit var contentColumn: LinearLayout
    private lateinit var iconView: ImageView
    private lateinit var titleView: TextView
    private lateinit var textView: TextView
    private lateinit var swipeHint: ImageView
    private var autoCloseJob: Job? = null
    private var clockTickJob: Job? = null
    private var currentDurationMs: Long = 5000L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RearHubRepository.init(applicationContext)

        actualDisplayId = display?.displayId ?: Display.DEFAULT_DISPLAY
        if (actualDisplayId == Display.DEFAULT_DISPLAY) {
            rejectedDefaultDisplay = true
            RearHubRepository.setStatusLog(
                "HyperOS đẩy icon về màn chính (displayId=0) — đã tự đóng để không che màn chính."
            )
            closeWithoutTransition()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applyImmersiveFullscreen()
        buildContentView()

        lifecycleScope.launch {
            RearHubRepository.dismissIconEvents.collect {
                if (isGifMode && display?.state != Display.STATE_ON) {
                    handledSwipeRestore = true
                    autoCloseJob?.cancel()
                    clockTickJob?.cancel()
                    closeWithoutTransition()
                } else {
                    dismissSmoothly()
                }
            }
        }

        applyIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (rejectedDefaultDisplay) return
        val currentDisplayId = display?.displayId ?: Display.DEFAULT_DISPLAY
        if (currentDisplayId == Display.DEFAULT_DISPLAY) {
            rejectedDefaultDisplay = true
            RearHubRepository.setStatusLog(
                "HyperOS đẩy icon về màn chính (displayId=0) — đã tự đóng để không che màn chính."
            )
            closeWithoutTransition()
            return
        }
        actualDisplayId = currentDisplayId
        isClosing = false
        applyImmersiveFullscreen()
        applyIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        if (rejectedDefaultDisplay) return
        val currentDisplayId = display?.displayId ?: Display.DEFAULT_DISPLAY
        if (currentDisplayId == Display.DEFAULT_DISPLAY) {
            rejectedDefaultDisplay = true
            RearHubRepository.setStatusLog(
                "HyperOS đẩy icon về màn chính (displayId=0) — đã tự đóng để không che màn chính."
            )
            closeWithoutTransition()
            return
        }
        applyImmersiveFullscreen()
        isShowingOnRear = true
        if (isGifMode && ::gifView.isInitialized) {
            (gifView.drawable as? AnimatedImageDrawable)?.start()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !rejectedDefaultDisplay) {
            applyImmersiveFullscreen()
        }
    }

    override fun onStop() {
        stopActiveGif()
        super.onStop()
    }

    override fun onDestroy() {
        clockTickJob?.cancel()
        stopActiveGif()
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        isShowingOnRear = false
        isShowingGifOnRear = false
        autoCloseJob?.cancel()
        super.onDestroy()
    }

    private fun stopActiveGif() {
        if (::gifView.isInitialized) {
            (gifView.drawable as? AnimatedImageDrawable)?.stop()
        }
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun triggerHaptic() {
        if (gifHapticEnabled && ::rootContainer.isInitialized) {
            rootContainer.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
    }

    private fun applyImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun buildContentView() {
        rootContainer = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }
        val gestureDetector = GestureDetector(
            this,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDown(e: MotionEvent): Boolean = true

                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    if (!isGifMode) extendDisplayTimeout()
                    return true
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    if (isGifMode) {
                        triggerHaptic()
                        sleepRearFromGifDoubleTap()
                    } else {
                        extendDisplayTimeout()
                    }
                    return true
                }

                override fun onFling(
                    e1: MotionEvent?,
                    e2: MotionEvent,
                    velocityX: Float,
                    velocityY: Float
                ): Boolean {
                    if (isClosing || isFinishing) return false
                    val startX = e1?.x ?: return false
                    val startY = e1.y
                    val diffX = e2.x - startX
                    val diffY = e2.y - startY
                    if (isGifMode &&
                        kotlin.math.abs(diffX) > 24f &&
                        kotlin.math.abs(diffX) > kotlin.math.abs(diffY) &&
                        kotlin.math.abs(velocityX) > 120f
                    ) {
                        triggerHaptic()
                        switchIconToRandomGif()
                        return true
                    }
                    if (diffY < -28f && velocityY < -150f) {
                        triggerHaptic()
                        if (!isGifMode && RearHubRepository.config.value.gifModeEnabled &&
                            RearHubRepository.gifItems.value.any { it.enabled }
                        ) {
                            switchIconToRandomGif()
                        } else {
                            dismissToStockSubscreen()
                        }
                        return true
                    }
                    return false
                }
            }
        )
        rootContainer.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            true
        }
        gifView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            visibility = View.GONE
        }
        rootContainer.addView(
            gifView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        clockContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(8, 12, 8, 12)
            visibility = View.GONE
        }
        clockTimeView = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(4f, 0f, 1.5f, Color.argb(180, 0, 0, 0))
            gravity = Gravity.CENTER_HORIZONTAL
        }
        clockDateView = TextView(this).apply {
            setTextColor(Color.parseColor("#E2E8F0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            setShadowLayer(3f, 0f, 1f, Color.argb(180, 0, 0, 0))
            gravity = Gravity.CENTER_HORIZONTAL
        }
        clockContainer.addView(clockTimeView)
        clockContainer.addView(clockDateView)
        rootContainer.addView(
            clockContainer,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.CENTER_HORIZONTAL
            )
        )
        contentColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(12, 18, 12, 18)
        }
        iconView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        titleView = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER_HORIZONTAL
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            visibility = View.GONE
        }
        textView = TextView(this).apply {
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            gravity = Gravity.CENTER_HORIZONTAL
            maxLines = 4
            ellipsize = TextUtils.TruncateAt.END
            visibility = View.GONE
        }
        contentColumn.addView(
            iconView,
            LinearLayout.LayoutParams(76, 76).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
        )
        contentColumn.addView(
            titleView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 14
            }
        )
        contentColumn.addView(
            textView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 8
            }
        )
        rootContainer.addView(
            contentColumn,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )
        swipeHint = ImageView(this).apply {
            setImageResource(R.drawable.ic_rear_swipe_up)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(10, 4, 10, 4)
            background = GradientDrawable().apply {
                setColor(Color.argb(100, 0, 0, 0))
                cornerRadius = 18f
            }
            contentDescription = null
        }
        rootContainer.addView(
            swipeHint,
            FrameLayout.LayoutParams(
                44,
                22,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply {
                bottomMargin = 10
            }
        )
        setContentView(rootContainer)
    }

    private fun applyIntent(intent: Intent?) {
        autoCloseJob?.cancel()
        stopActiveGif()
        isClosing = false
        gifHapticEnabled = intent?.getBooleanExtra(EXTRA_GIF_HAPTIC, true) ?: true

        val gifPath = intent?.getStringExtra(EXTRA_GIF_PATH)?.takeIf { it.isNotBlank() }
        if (gifPath != null && showGifContent(
                gifPath = gifPath,
                scaleName = intent.getStringExtra(EXTRA_GIF_SCALE),
                clockName = intent.getStringExtra(EXTRA_GIF_CLOCK),
                durationMs = intent.getLongExtra(EXTRA_DURATION_MS, 60_000L)
            )
        ) {
            return
        }

        isGifMode = false
        isShowingGifOnRear = false
        gifView.visibility = View.GONE
        clockContainer.visibility = View.GONE
        contentColumn.visibility = View.VISIBLE
        swipeHint.visibility = View.VISIBLE

        val targetPkg = intent?.getStringExtra(EXTRA_TARGET_PKG)?.takeIf { it.isNotBlank() }
            ?: packageName
        val durationMs = (intent?.getLongExtra(EXTRA_DURATION_MS, 5000L) ?: 5000L)
            .coerceIn(1000L, 30_000L)
        currentDurationMs = durationMs
        val notifTitle = intent?.getStringExtra(EXTRA_NOTIF_TITLE)?.trim().orEmpty()
        val notifText = intent?.getStringExtra(EXTRA_NOTIF_TEXT)?.trim().orEmpty()
        returnToStockOnClose = intent?.getBooleanExtra(EXTRA_RETURN_TO_STOCK, false) ?: false
        handledSwipeRestore = false
        val isNotifMode = notifTitle.isNotEmpty() || notifText.isNotEmpty()

        val iconParams = iconView.layoutParams as LinearLayout.LayoutParams
        val iconSize = if (isNotifMode) 64 else 86
        iconParams.width = iconSize
        iconParams.height = iconSize
        iconView.layoutParams = iconParams

        if (isNotifMode) {
            titleView.text = notifTitle
            titleView.visibility = if (notifTitle.isNotEmpty()) View.VISIBLE else View.GONE
            textView.text = notifText
            textView.visibility = if (notifText.isNotEmpty()) View.VISIBLE else View.GONE
        } else {
            titleView.visibility = View.GONE
            textView.visibility = View.GONE
        }

        val iconDrawable = try {
            packageManager.getApplicationIcon(targetPkg)
        } catch (_: Exception) {
            try {
                applicationInfo.loadIcon(packageManager)
            } catch (_: Exception) {
                null
            }
        }
        iconView.setImageDrawable(iconDrawable)

        val label = try {
            val info = packageManager.getApplicationInfo(targetPkg, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            targetPkg
        }

        contentColumn.animate().withEndAction(null).cancel()
        contentColumn.alpha = 0f
        contentColumn.translationY = 24f
        contentColumn.scaleX = 0.88f
        contentColumn.scaleY = 0.88f
        contentColumn.animate()
            .withEndAction(null)
            .alpha(1f)
            .translationY(0f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(220L)
            .start()

        RearHubRepository.setStatusLog(
            "Đang hiện icon $label trên màn phụ (ID=$actualDisplayId) trong ${durationMs / 1000L}s."
        )

        autoCloseJob = lifecycleScope.launch {
            delay(durationMs)
            dismissSmoothly()
        }
    }

    private fun extendDisplayTimeout() {
        if (isClosing || isFinishing) return
        autoCloseJob?.cancel()
        val extraMs = (currentDurationMs + 15_000L).coerceAtMost(30_000L)
        contentColumn.animate()
            .scaleX(1.06f)
            .scaleY(1.06f)
            .setDuration(110L)
            .withEndAction {
                contentColumn.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(140L)
                    .start()
            }
            .start()
        RearHubRepository.setStatusLog("Đã gia hạn sáng màn phụ thêm ${extraMs / 1000L}s khi chạm đúp.")
        autoCloseJob = lifecycleScope.launch {
            delay(extraMs)
            dismissSmoothly()
        }
    }

    private fun dismissToStockSubscreen() {
        if (isClosing || isFinishing) return
        isClosing = true
        handledSwipeRestore = true
        autoCloseJob?.cancel()
        RearDisplayEngine.restoreStockSubscreenAsync()
        if (!::contentColumn.isInitialized) {
            closeWithoutTransition()
            return
        }
        contentColumn.animate().cancel()
        contentColumn.animate()
            .alpha(0f)
            .translationY(-180f)
            .scaleX(0.92f)
            .scaleY(0.92f)
            .setDuration(240L)
            .withEndAction { closeWithoutTransition() }
            .start()
    }

    private fun dismissSmoothly() {
        if (isClosing || isFinishing) return
        isClosing = true
        autoCloseJob?.cancel()
        clockTickJob?.cancel()
        if (isGifMode && ::gifView.isInitialized) {
            gifView.animate().cancel()
            if (::clockContainer.isInitialized && clockContainer.visibility == View.VISIBLE) {
                clockContainer.animate().alpha(0f).setDuration(200L).start()
            }
            gifView.animate()
                .alpha(0f)
                .setDuration(200L)
                .withEndAction {
                    handledSwipeRestore = true
                    if (actualDisplayId > Display.DEFAULT_DISPLAY &&
                        RearHubRepository.config.value.masterEnabled
                    ) {
                        RearDisplayEngine.sleepRearFromGifDoubleTap(actualDisplayId)
                    }
                    closeWithoutTransition()
                }
                .start()
            return
        }
        if (!RearHubRepository.config.value.masterEnabled || !::contentColumn.isInitialized) {
            closeWithoutTransition()
            return
        }
        contentColumn.animate().cancel()
        contentColumn.animate()
            .alpha(0f)
            .translationY(-18f)
            .scaleX(0.88f)
            .scaleY(0.88f)
            .setDuration(200L)
            .withEndAction { closeWithoutTransition() }
            .start()
    }

    private fun showGifContent(
        gifPath: String,
        scaleName: String?,
        clockName: String?,
        durationMs: Long
    ): Boolean {
        val file = File(gifPath)
        if (!file.exists() || file.length() < 32L) return false

        val decoded = try {
            val src = ImageDecoder.createSource(file)
            ImageDecoder.decodeDrawable(src) { decoder, _, _ ->
                decoder.setTargetSize(252, 588)
            }
        } catch (_: Exception) {
            null
        } ?: return false

        stopActiveGif()
        clockTickJob?.cancel()
        isGifMode = true
        isShowingGifOnRear = true
        returnToStockOnClose = false
        handledSwipeRestore = false
        contentColumn.visibility = View.GONE
        swipeHint.visibility = View.GONE
        gifView.alpha = 1f
        gifView.visibility = View.VISIBLE

        val scaleMode = GifScaleMode.entries.firstOrNull { it.name == scaleName } ?: GifScaleMode.CROP
        gifView.scaleType = if (scaleMode == GifScaleMode.CROP) {
            ImageView.ScaleType.CENTER_CROP
        } else {
            ImageView.ScaleType.FIT_CENTER
        }
        gifView.setImageDrawable(decoded)
        (decoded as? AnimatedImageDrawable)?.start()

        val clockPos = GifClockPosition.entries.firstOrNull { it.name == clockName } ?: GifClockPosition.HIDDEN
        if (clockPos == GifClockPosition.HIDDEN) {
            clockContainer.visibility = View.GONE
        } else {
            val gravity = when (clockPos) {
                GifClockPosition.TOP -> Gravity.TOP or Gravity.CENTER_HORIZONTAL
                GifClockPosition.CENTER -> Gravity.CENTER
                GifClockPosition.BOTTOM -> Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                GifClockPosition.HIDDEN -> Gravity.TOP
            }
            clockContainer.layoutParams = (clockContainer.layoutParams as FrameLayout.LayoutParams).apply {
                this.gravity = gravity
            }
            clockContainer.alpha = 1f
            clockContainer.visibility = View.VISIBLE
            updateClockViews()
            clockTickJob = lifecycleScope.launch {
                while (isGifMode && !isClosing && !isFinishing) {
                    val waitMs = 60_000L - (System.currentTimeMillis() % 60_000L) + 50L
                    delay(waitMs)
                    if (isGifMode && !isClosing && !isFinishing) {
                        updateClockViews()
                    }
                }
            }
        }

        val safeMs = durationMs.coerceIn(5_000L, 86_400_000L)
        currentDurationMs = safeMs
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        RearHubRepository.setStatusLog("Đang phát GIF ngẫu nhiên trên màn phụ (ID=$actualDisplayId)")
        if (durationMs in 1L..3_600_000L) {
            autoCloseJob = lifecycleScope.launch {
                delay(safeMs)
                dismissSmoothly()
            }
        }
        return true
    }

    private fun switchIconToRandomGif() {
        val chosen = RearHubRepository.pickNextRandomGif()
        if (chosen == null) {
            if (isGifMode) sleepRearFromGifDoubleTap() else dismissToStockSubscreen()
            return
        }
        autoCloseJob?.cancel()
        val cfg = RearHubRepository.config.value
        val durMs = if (cfg.timeoutSeconds <= 0) 86_400_000L else cfg.timeoutSeconds * 1000L
        val shown = showGifContent(
            gifPath = chosen.filePath,
            scaleName = cfg.gifScaleMode.name,
            clockName = cfg.gifClockPosition.name,
            durationMs = durMs
        )
        if (!shown) {
            if (isGifMode) sleepRearFromGifDoubleTap() else dismissToStockSubscreen()
        }
    }

    private fun sleepRearFromGifDoubleTap() {
        if (isClosing || isFinishing) return
        isClosing = true
        handledSwipeRestore = true
        autoCloseJob?.cancel()
        stopActiveGif()
        if (actualDisplayId > Display.DEFAULT_DISPLAY) {
            RearDisplayEngine.sleepRearFromGifDoubleTap(actualDisplayId)
        }
        closeWithoutTransition()
    }

    private fun updateClockViews() {
        val now = Date()
        clockTimeView.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
        clockDateView.text = SimpleDateFormat("EEE, dd/MM", Locale("vi", "VN")).format(now)
    }

    private fun closeWithoutTransition() {
        clockTickJob?.cancel()
        stopActiveGif()
        isShowingOnRear = false
        isShowingGifOnRear = false
        if (!rejectedDefaultDisplay &&
            !handledSwipeRestore &&
            actualDisplayId > Display.DEFAULT_DISPLAY &&
            RearHubRepository.config.value.masterEnabled
        ) {
            RearDisplayEngine.onRearIconClosed(actualDisplayId, returnToStockOnClose)
        }
        finishAndRemoveTask()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        }
    }
}
