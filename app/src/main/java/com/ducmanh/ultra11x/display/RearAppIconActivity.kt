package com.ducmanh.ultra11x.display

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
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
    }

    private var actualDisplayId: Int = Display.DEFAULT_DISPLAY
    private var rejectedDefaultDisplay = false
    private var isClosing = false

    private lateinit var rootContainer: FrameLayout
    private lateinit var iconView: ImageView
    private var autoCloseJob: Job? = null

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
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !rejectedDefaultDisplay) {
            applyImmersiveFullscreen()
        }
    }

    override fun onDestroy() {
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
        iconView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        rootContainer.addView(
            iconView,
            FrameLayout.LayoutParams(86, 86, Gravity.CENTER)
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

        iconView.animate().withEndAction(null).cancel()
        iconView.alpha = 0f
        iconView.translationY = 24f
        iconView.scaleX = 0.88f
        iconView.scaleY = 0.88f
        iconView.animate()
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

    private fun dismissSmoothly() {
        if (isClosing || isFinishing) return
        isClosing = true
        autoCloseJob?.cancel()
        if (!::iconView.isInitialized) {
            closeWithoutTransition()
            return
        }
        iconView.animate().cancel()
        iconView.animate()
            .alpha(0f)
            .translationY(-18f)
            .scaleX(0.88f)
            .scaleY(0.88f)
            .setDuration(200L)
            .withEndAction { closeWithoutTransition() }
            .start()
    }

    private fun closeWithoutTransition() {
        finishAndRemoveTask()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        }
    }
}
