package com.ducmanh.ultra11x.display

import android.annotation.SuppressLint
import android.app.Presentation
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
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
import com.ducmanh.ultra11x.data.RearBatteryState
import com.ducmanh.ultra11x.data.RearHubConfig
import com.ducmanh.ultra11x.data.RearMediaState
import com.ducmanh.ultra11x.data.RearNotificationItem
import com.ducmanh.ultra11x.data.RearPage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Bright, minimal light-themed Presentation projected onto the Mi 11 Ultra 126x294 rear display.
 */
@SuppressLint("SetTextI18n")
class RearSubscreenPresentation(
    outerContext: Context,
    display: Display,
    private val callbacks: Callbacks
) : Presentation(outerContext, display) {

    interface Callbacks {
        fun onSwipeNextPage()
        fun onSwipePrevPage()
        fun onPlayPause()
        fun onNextTrack()
        fun onPrevTrack()
        fun onDismissNotification(key: String?)
        fun onToggleTorch()
        fun onTogglePomodoro()
        fun onResetPomodoro()
        fun onUserInteractionWake()
    }

    private lateinit var rootContainer: FrameLayout
    private lateinit var bgImageView: ImageView
    private lateinit var bgScrimView: View
    private lateinit var contentColumn: LinearLayout
    private lateinit var pageIndicatorRow: LinearLayout
    private val dotViews = mutableListOf<View>()

    private lateinit var clockContainer: LinearLayout
    private lateinit var clockTimeText: TextView
    private lateinit var clockDateText: TextView
    private lateinit var clockTaglineText: TextView
    private lateinit var clockBatteryText: TextView

    private lateinit var notifContainer: LinearLayout
    private lateinit var notifAppText: TextView
    private lateinit var notifTitleText: TextView
    private lateinit var notifBodyText: TextView
    private lateinit var notifDismissBtn: TextView

    private lateinit var mediaContainer: LinearLayout
    private lateinit var mediaTitleText: TextView
    private lateinit var mediaArtistText: TextView
    private lateinit var mediaPlayPauseBtn: TextView

    private lateinit var toolsContainer: LinearLayout
    private lateinit var toolsBatteryText: TextView
    private lateinit var toolsWattTempText: TextView
    private lateinit var toolsTorchBtn: TextView
    private lateinit var toolsPomodoroBtn: TextView

    private var currentNotifKey: String? = null
    private var lastDotsPage: RearPage? = null
    private var lastDotsAccent: Int? = null
    private var lastLandscapeMode: Boolean? = null
    private var lastBgImagePath: String? = "__INIT__"

    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("EEE dd/MM", Locale.getDefault())

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window?.apply {
            if (Settings.canDrawOverlays(context)) {
                setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
            }
            @Suppress("DEPRECATION")
            addFlags(
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
            )
        }

        val gestureDetector = GestureDetector(
            context,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onFling(
                    e1: MotionEvent?,
                    e2: MotionEvent,
                    velocityX: Float,
                    velocityY: Float
                ): Boolean {
                    val dx = e2.x - (e1?.x ?: e2.x)
                    val dy = e2.y - (e1?.y ?: e2.y)
                    if (abs(dx) > abs(dy) && abs(dx) > 20f) {
                        if (dx < 0) callbacks.onSwipeNextPage() else callbacks.onSwipePrevPage()
                        callbacks.onUserInteractionWake()
                        return true
                    }
                    return false
                }
            }
        )

        rootContainer = FrameLayout(context).apply {
            setBackgroundColor(Color.WHITE)
            setOnTouchListener { _, event ->
                callbacks.onUserInteractionWake()
                gestureDetector.onTouchEvent(event)
                false
            }
        }

        bgImageView = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            visibility = View.GONE
        }
        bgScrimView = View(context).apply {
            setBackgroundColor(0xB8FFFFFF.toInt())
            visibility = View.GONE
        }
        rootContainer.addView(
            bgImageView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        rootContainer.addView(
            bgScrimView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        contentColumn = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(8, 10, 8, 8)
        }

        pageIndicatorRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 6)
        }
        repeat(RearPage.entries.size) {
            val dot = View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(0xFFCBD5E1.toInt())
                }
            }
            dotViews.add(dot)
            pageIndicatorRow.addView(
                dot,
                LinearLayout.LayoutParams(6, 6).apply {
                    marginStart = 4
                    marginEnd = 4
                }
            )
        }
        contentColumn.addView(
            pageIndicatorRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        buildClockPage()
        buildNotificationPage()
        buildMediaPage()
        buildToolsPage()

        contentColumn.addView(clockContainer, matchWeightParams())
        contentColumn.addView(notifContainer, matchWeightParams())
        contentColumn.addView(mediaContainer, matchWeightParams())
        contentColumn.addView(toolsContainer, matchWeightParams())

        val navRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 0)
        }
        val prevNav = createPillButton("◀", 0xFFE2E8F0.toInt(), 0xFF0F172A.toInt()) {
            callbacks.onSwipePrevPage()
            callbacks.onUserInteractionWake()
        }
        val nextNav = createPillButton("▶", 0xFFE2E8F0.toInt(), 0xFF0F172A.toInt()) {
            callbacks.onSwipeNextPage()
            callbacks.onUserInteractionWake()
        }
        navRow.addView(prevNav, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = 4
        })
        navRow.addView(nextNav, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = 4
        })
        contentColumn.addView(
            navRow,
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

    private fun buildClockPage() {
        clockContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        clockTimeText = TextView(context).apply {
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF0F172A.toInt())
            gravity = Gravity.CENTER
        }
        clockDateText = TextView(context).apply {
            textSize = 11f
            setTextColor(0xFF64748B.toInt())
            gravity = Gravity.CENTER
        }
        clockTaglineText = TextView(context).apply {
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF0284C7.toInt())
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, 8, 0, 8)
        }
        clockBatteryText = TextView(context).apply {
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF059669.toInt())
            gravity = Gravity.CENTER
        }
        clockContainer.addView(clockTimeText)
        clockContainer.addView(clockDateText)
        clockContainer.addView(clockTaglineText)
        clockContainer.addView(clockBatteryText)
    }

    private fun buildNotificationPage() {
        notifContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        notifAppText = TextView(context).apply {
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF0284C7.toInt())
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        notifTitleText = TextView(context).apply {
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF0F172A.toInt())
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, 4, 0, 4)
        }
        notifBodyText = TextView(context).apply {
            textSize = 11f
            setTextColor(0xFF475569.toInt())
            gravity = Gravity.CENTER
            maxLines = 4
            ellipsize = TextUtils.TruncateAt.END
        }
        notifDismissBtn = createPillButton("Xóa TB", 0xFFFEE2E2.toInt(), 0xFFB91C1C.toInt()) {
            callbacks.onDismissNotification(currentNotifKey)
            callbacks.onUserInteractionWake()
        }
        notifContainer.addView(notifAppText)
        notifContainer.addView(notifTitleText)
        notifContainer.addView(
            notifBodyText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )
        notifContainer.addView(notifDismissBtn)
    }

    private fun buildMediaPage() {
        mediaContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        mediaTitleText = TextView(context).apply {
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF0F172A.toInt())
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.MARQUEE
            isSelected = true
        }
        mediaArtistText = TextView(context).apply {
            textSize = 10f
            setTextColor(0xFF64748B.toInt())
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, 2, 0, 10)
        }
        mediaPlayPauseBtn = createPillButton("▶ / ❚❚", 0xFF0284C7.toInt(), Color.WHITE) {
            callbacks.onPlayPause()
            callbacks.onUserInteractionWake()
        }
        val skipRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 6, 0, 0)
        }
        val prevBtn = createPillButton("⏮", 0xFFE2E8F0.toInt(), 0xFF0F172A.toInt()) {
            callbacks.onPrevTrack()
            callbacks.onUserInteractionWake()
        }
        val nextBtn = createPillButton("⏭", 0xFFE2E8F0.toInt(), 0xFF0F172A.toInt()) {
            callbacks.onNextTrack()
            callbacks.onUserInteractionWake()
        }
        skipRow.addView(prevBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = 3
        })
        skipRow.addView(nextBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = 3
        })

        mediaContainer.addView(mediaTitleText)
        mediaContainer.addView(mediaArtistText)
        mediaContainer.addView(
            mediaPlayPauseBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        mediaContainer.addView(
            skipRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
    }

    private fun buildToolsPage() {
        toolsContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        toolsBatteryText = TextView(context).apply {
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF059669.toInt())
            gravity = Gravity.CENTER
        }
        toolsWattTempText = TextView(context).apply {
            textSize = 10f
            setTextColor(0xFF64748B.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 2, 0, 8)
        }
        toolsTorchBtn = createPillButton("Đèn: TẮT", 0xFFE2E8F0.toInt(), 0xFF0F172A.toInt()) {
            callbacks.onToggleTorch()
            callbacks.onUserInteractionWake()
        }
        toolsPomodoroBtn = createPillButton("25:00", 0xFFE0F2FE.toInt(), 0xFF0369A1.toInt()) {
            callbacks.onTogglePomodoro()
            callbacks.onUserInteractionWake()
        }.apply {
            setOnLongClickListener {
                callbacks.onResetPomodoro()
                true
            }
        }

        toolsContainer.addView(toolsBatteryText)
        toolsContainer.addView(toolsWattTempText)
        toolsContainer.addView(
            toolsTorchBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 6 }
        )
        toolsContainer.addView(
            toolsPomodoroBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
    }

    fun render(
        config: RearHubConfig,
        notif: RearNotificationItem?,
        media: RearMediaState,
        battery: RearBatteryState,
        torchOn: Boolean,
        pomodoroSec: Int,
        pomodoroRunning: Boolean,
        shiftX: Float,
        shiftY: Float
    ) {
        if (!::rootContainer.isInitialized) return

        val accent = config.accentColorHex.toInt()
        applyBackgroundIfChanged(config.bgImagePath)
        contentColumn.translationX = if (config.burnInProtection) shiftX else 0f
        contentColumn.translationY = if (config.burnInProtection) shiftY else 0f
        applyOrientationIfChanged(config.landscapeMode)
        updatePageDotsIfChanged(config.selectedPage, accent)

        clockContainer.visibility = if (config.selectedPage == RearPage.CLOCK) View.VISIBLE else View.GONE
        notifContainer.visibility = if (config.selectedPage == RearPage.NOTIFICATION) View.VISIBLE else View.GONE
        mediaContainer.visibility = if (config.selectedPage == RearPage.MEDIA) View.VISIBLE else View.GONE
        toolsContainer.visibility = if (config.selectedPage == RearPage.BATTERY_TOOLS) View.VISIBLE else View.GONE

        val now = Date()
        clockTimeText.text = timeFormat.format(now)
        clockDateText.text = dateFormat.format(now).uppercase(Locale.getDefault())
        clockTaglineText.text = config.customAodTagline.ifBlank { "11ultra-X" }
        clockTaglineText.setTextColor(accent)
        val chargeTag = if (battery.isCharging) " ⚡${String.format(Locale.US, "%.1fW", battery.wattageWatts)}" else ""
        clockBatteryText.text = "${battery.levelPercent}%$chargeTag"

        currentNotifKey = notif?.key
        if (notif == null) {
            notifAppText.text = "THÔNG BÁO"
            notifTitleText.text = "Không có tin mới"
            notifBodyText.text = "Tin nhắn sẽ hiện tại đây"
            notifDismissBtn.visibility = View.GONE
        } else {
            notifAppText.text = notif.appName
            notifAppText.setTextColor(accent)
            notifTitleText.text = notif.title
            notifBodyText.text = notif.text
            notifDismissBtn.visibility = View.VISIBLE
        }

        mediaTitleText.text = media.title
        mediaArtistText.text = media.artist
        mediaPlayPauseBtn.text = if (media.isPlaying) "❚❚ Tạm dừng" else "▶ Phát nhạc"

        toolsBatteryText.text = "${battery.levelPercent}%"
        val chargeSign = if (battery.isCharging) "Sạc" else "Xả"
        toolsWattTempText.text = String.format(
            Locale.US,
            "%s %.1fW • %.1f°C",
            chargeSign,
            battery.wattageWatts,
            battery.tempCelsius
        )
        toolsTorchBtn.text = if (torchOn) "Đèn: BẬT" else "Đèn: TẮT"
        (toolsTorchBtn.background as? GradientDrawable)?.setColor(
            if (torchOn) 0xFFFEF3C7.toInt() else 0xFFE2E8F0.toInt()
        )
        toolsTorchBtn.setTextColor(if (torchOn) 0xFFB45309.toInt() else 0xFF0F172A.toInt())

        val mins = pomodoroSec / 60
        val secs = pomodoroSec % 60
        val prefix = if (pomodoroRunning) "⏳ " else "▶ "
        toolsPomodoroBtn.text = String.format(Locale.US, "%s%02d:%02d", prefix, mins, secs)
    }

    private fun applyBackgroundIfChanged(path: String?) {
        if (lastBgImagePath == path) return
        lastBgImagePath = path
        if (path.isNullOrBlank()) {
            bgImageView.setImageDrawable(null)
            bgImageView.visibility = View.GONE
            bgScrimView.visibility = View.GONE
            return
        }
        val bmp = try {
            BitmapFactory.decodeFile(path)
        } catch (_: Exception) {
            null
        }
        if (bmp != null) {
            bgImageView.setImageBitmap(bmp)
            bgImageView.visibility = View.VISIBLE
            bgScrimView.visibility = View.VISIBLE
        } else {
            bgImageView.visibility = View.GONE
            bgScrimView.visibility = View.GONE
        }
    }

    private fun applyOrientationIfChanged(landscape: Boolean) {
        if (lastLandscapeMode == landscape) return
        lastLandscapeMode = landscape
        rootContainer.post {
            val w = rootContainer.width
            val h = rootContainer.height
            if (w <= 0 || h <= 0) return@post
            val lp = contentColumn.layoutParams as FrameLayout.LayoutParams
            if (landscape) {
                lp.width = h
                lp.height = w
                contentColumn.rotation = 90f
            } else {
                lp.width = FrameLayout.LayoutParams.MATCH_PARENT
                lp.height = FrameLayout.LayoutParams.MATCH_PARENT
                contentColumn.rotation = 0f
            }
            contentColumn.layoutParams = lp
        }
    }

    private fun updatePageDotsIfChanged(activePage: RearPage, accent: Int) {
        if (lastDotsPage == activePage && lastDotsAccent == accent) return
        lastDotsPage = activePage
        lastDotsAccent = accent
        RearPage.entries.forEachIndexed { index, page ->
            val dot = dotViews.getOrNull(index) ?: return@forEachIndexed
            val active = page == activePage
            (dot.background as? GradientDrawable)?.setColor(
                if (active) accent else 0xFFCBD5E1.toInt()
            )
            val size = if (active) 10 else 6
            val lp = dot.layoutParams as LinearLayout.LayoutParams
            if (lp.width != size) {
                lp.width = size
                lp.height = size
                dot.layoutParams = lp
            }
        }
    }

    private fun createPillButton(
        label: String,
        bgColor: Int,
        textColor: Int,
        onClick: () -> Unit
    ): TextView {
        return TextView(context).apply {
            text = label
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(textColor)
            gravity = Gravity.CENTER
            setPadding(8, 8, 8, 8)
            background = GradientDrawable().apply {
                cornerRadius = 14f
                setColor(bgColor)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun matchWeightParams() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        0,
        1f
    )
}
