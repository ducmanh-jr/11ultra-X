package com.ducmanh.ultra11x.display

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.util.TypedValue
import android.view.Display
import android.view.GestureDetector
import android.view.Gravity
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
import com.ducmanh.ultra11x.data.RearHubRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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

        @Volatile
        var isShowingOnRear: Boolean = false
    }

    private var actualDisplayId: Int = Display.DEFAULT_DISPLAY
    private var rejectedDefaultDisplay = false
    private var isClosing = false
    private var returnToStockOnClose = false
    private var handledSwipeRestore = false

    private lateinit var rootContainer: FrameLayout
    private lateinit var contentColumn: LinearLayout
    private lateinit var iconView: ImageView
    private lateinit var titleView: TextView
    private lateinit var textView: TextView
    private var autoCloseJob: Job? = null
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
                dismissSmoothly()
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
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !rejectedDefaultDisplay) {
            applyImmersiveFullscreen()
        }
    }

    override fun onDestroy() {
        isShowingOnRear = false
        autoCloseJob?.cancel()
        super.onDestroy()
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
                    extendDisplayTimeout()
                    return true
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    extendDisplayTimeout()
                    return true
                }

                override fun onFling(
                    e1: MotionEvent?,
                    e2: MotionEvent,
                    velocityX: Float,
                    velocityY: Float
                ): Boolean {
                    val startY = e1?.y ?: return false
                    val diffY = e2.y - startY
                    if (diffY < -28f && velocityY < -150f) {
                        dismissToStockSubscreen()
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
        val swipeHint = ImageView(this).apply {
            setImageResource(R.drawable.ic_rear_swipe_up)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = null
        }
        rootContainer.addView(
            swipeHint,
            FrameLayout.LayoutParams(
                36,
                18,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply {
                bottomMargin = 10
            }
        )
        setContentView(rootContainer)
    }

    private fun applyIntent(intent: Intent?) {
        autoCloseJob?.cancel()
        isClosing = false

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

    private fun closeWithoutTransition() {
        isShowingOnRear = false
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
