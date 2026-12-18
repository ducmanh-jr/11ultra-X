package com.ducmanh.ultra11x.display

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.TextUtils
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.ducmanh.ultra11x.data.RearHubRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Displays the opened app's icon briefly (3s/5s/8s) on the Mi 11 Ultra rear display (displayId != 0).
 * Never calls setTurnScreenOn(true), never alters window.attributes.screenBrightness, and closes
 * immediately if HyperOS redirects it to the default main display (displayId == 0).
 */
@SuppressLint("SetTextI18n")
class RearAppIconActivity : ComponentActivity() {

    companion object {
        const val EXTRA_TARGET_PKG = "target_pkg"
        const val EXTRA_DURATION_MS = "duration_ms"
        const val EXTRA_SESSION_ID = "session_id"
        const val EXTRA_IS_HOME = "is_home"
    }

    private var actualDisplayId: Int = Display.DEFAULT_DISPLAY
    private var rejectedDefaultDisplay = false

    private lateinit var rootContainer: FrameLayout
    private lateinit var contentColumn: LinearLayout
    private lateinit var iconView: ImageView
    private lateinit var labelText: TextView
    private lateinit var progressFill: View
    private lateinit var durationText: TextView

    private var autoCloseJob: Job? = null
    private var progressAnimator: ValueAnimator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RearHubRepository.init(applicationContext)

        actualDisplayId = display?.displayId ?: Display.DEFAULT_DISPLAY
        if (actualDisplayId == Display.DEFAULT_DISPLAY) {
            rejectedDefaultDisplay = true
            RearHubRepository.setStatusLog(
                "HyperOS đẩy icon về màn chính (displayId=0) — đã tự đóng để không che màn chính."
            )
            finish()
            return
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        buildContentView()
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
            finish()
            return
        }
        actualDisplayId = currentDisplayId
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
            finish()
        }
    }

    override fun onDestroy() {
        autoCloseJob?.cancel()
        progressAnimator?.cancel()
        super.onDestroy()
    }

    private fun buildContentView() {
        rootContainer = FrameLayout(this).apply {
            setBackgroundColor(Color.WHITE)
        }

        contentColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(10, 10, 10, 10)
        }

        val iconCard = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = 24f
                setColor(0xFFF8FAFC.toInt())
                setStroke(1, 0xFFE2E8F0.toInt())
            }
            setPadding(8, 8, 8, 8)
        }
        iconView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        iconCard.addView(
            iconView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
            )
        )

        labelText = TextView(this).apply {
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF0F172A.toInt())
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setPadding(2, 12, 2, 14)
        }

        val track = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = 6f
                setColor(0xFFE2E8F0.toInt())
            }
        }
        progressFill = View(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = 6f
                setColor(0xFF0284C7.toInt())
            }
            pivotX = 0f
        }
        track.addView(
            progressFill,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        durationText = TextView(this).apply {
            textSize = 9f
            setTextColor(0xFF64748B.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 6, 0, 0)
        }

        contentColumn.addView(iconCard, LinearLayout.LayoutParams(76, 76))
        contentColumn.addView(
            labelText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        contentColumn.addView(
            track,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                6
            ).apply {
                marginStart = 12
                marginEnd = 12
            }
        )
        contentColumn.addView(
            durationText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        rootContainer.addView(
            contentColumn,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
            )
        )
        setContentView(rootContainer)
    }

    private fun applyIntent(intent: Intent?) {
        autoCloseJob?.cancel()
        progressAnimator?.cancel()

        val targetPkg = intent?.getStringExtra(EXTRA_TARGET_PKG)?.takeIf { it.isNotBlank() }
            ?: packageName
        val durationMs = (intent?.getLongExtra(EXTRA_DURATION_MS, 5000L) ?: 5000L)
            .coerceIn(1000L, 30_000L)
        val isHome = intent?.getBooleanExtra(EXTRA_IS_HOME, false) ?: false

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

        val label = if (isHome) {
            "Màn hình chính"
        } else {
            try {
                val info = packageManager.getApplicationInfo(targetPkg, 0)
                packageManager.getApplicationLabel(info).toString()
            } catch (_: Exception) {
                targetPkg
            }
        }
        labelText.text = label
        durationText.text = "${durationMs / 1000L}s"

        contentColumn.animate().cancel()
        contentColumn.alpha = 0f
        contentColumn.scaleX = 0.85f
        contentColumn.scaleY = 0.85f
        contentColumn.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(180L)
            .start()

        progressFill.scaleX = 1f
        progressAnimator = ValueAnimator.ofFloat(1f, 0f).apply {
            duration = durationMs
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                progressFill.scaleX = anim.animatedValue as Float
            }
            start()
        }

        RearHubRepository.setStatusLog(
            "Đang hiện icon $label trên màn phụ (ID=$actualDisplayId) trong ${durationMs / 1000L}s."
        )

        autoCloseJob = lifecycleScope.launch {
            delay(durationMs)
            contentColumn.animate()
                .alpha(0f)
                .setDuration(180L)
                .withEndAction { finish() }
                .start()
        }
    }
}
