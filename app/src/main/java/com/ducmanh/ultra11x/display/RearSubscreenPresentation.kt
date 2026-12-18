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
import com.ducmanh.ultra11x.data.RearAlert
import com.ducmanh.ultra11x.data.RearBatteryState
import com.ducmanh.ultra11x.data.RearCallState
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
        fun onUserInteractionWake()
    }

    private lateinit var rootContainer: FrameLayout
    private lateinit var bgImageView: ImageView
    private lateinit var bgScrimView: View
    private lateinit var contentColumn: LinearLayout
    private lateinit var alertBannerText: TextView
    private lateinit var pageIndicatorRow: LinearLayout
    private lateinit var navRow: LinearLayout
    private val dotViews = mutableListOf<View>()

    private lateinit var clockContainer: LinearLayout
    private lateinit var clockTimeText: TextView
    private lateinit var clockDateText: TextView
    private lateinit var clockTaglineText: TextView
    private lateinit var clockBatteryText: TextView

    private lateinit var energyContainer: LinearLayout
    private lateinit var energyRingView: EnergyRingView
    private lateinit var energyWattTempText: TextView
    private lateinit var energyStatusText: TextView
    private lateinit var energyTorchBtn: TextView

    private lateinit var notifContainer: LinearLayout
    private lateinit var notifAppText: TextView
    private lateinit var notifTitleText: TextView
    private lateinit var notifBodyText: TextView
    private lateinit var notifDismissBtn: TextView

    private lateinit var mediaContainer: LinearLayout
    private lateinit var mediaTitleText: TextView
    private lateinit var mediaArtistText: TextView
    private lateinit var mediaPlayPauseBtn: TextView

    private lateinit var qrContainer: LinearLayout
    private lateinit var qrImageView: ImageView
    private lateinit var qrCaptionText: TextView

    private lateinit var callContainer: LinearLayout
    private lateinit var callAppText: TextView
    private lateinit var callCallerText: TextView
    private lateinit var callStatusText: TextView
    private lateinit var callTimerText: TextView

    private var currentNotifKey: String? = null
    private var lastDotsPage: RearPage? = null
    private var lastDotsAccent: Int? = null
    private var lastLandscapeMode: Boolean? = null
    private var lastBgImagePath: String? = "__INIT__"
    private var lastQrImagePath: String? = "__INIT__"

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
            setPadding(8, 8, 8, 8)
        }

        alertBannerText = TextView(context).apply {
            textSize = 9f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setPadding(8, 4, 8, 4)
            background = GradientDrawable().apply {
                cornerRadius = 12f
                setColor(0xFFFFEDD5.toInt())
            }
            visibility = View.GONE
        }
        contentColumn.addView(
            alertBannerText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 4 }
        )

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
                    marginStart = 3
                    marginEnd = 3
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
        buildEnergyPage()
        buildNotificationPage()
        buildMediaPage()
        buildQrPage()
        buildCallView()

        contentColumn.addView(clockContainer, matchWeightParams())
        contentColumn.addView(energyContainer, matchWeightParams())
        contentColumn.addView(notifContainer, matchWeightParams())
        contentColumn.addView(mediaContainer, matchWeightParams())
        contentColumn.addView(qrContainer, matchWeightParams())
        contentColumn.addView(callContainer, matchWeightParams())

        navRow = LinearLayout(context).apply {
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

    private fun buildEnergyPage() {
        energyContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        energyRingView = EnergyRingView(context)
        energyWattTempText = TextView(context).apply {
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF0F172A.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 2)
        }
        energyStatusText = TextView(context).apply {
            textSize = 10f
            setTextColor(0xFF64748B.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 8)
        }
        energyTorchBtn = createPillButton("Đèn pin", 0xFFE2E8F0.toInt(), 0xFF0F172A.toInt()) {
            callbacks.onToggleTorch()
            callbacks.onUserInteractionWake()
        }

        energyContainer.addView(
            energyRingView,
            LinearLayout.LayoutParams(92, 92)
        )
        energyContainer.addView(energyWattTempText)
        energyContainer.addView(energyStatusText)
        energyContainer.addView(
            energyTorchBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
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

    private fun buildQrPage() {
        qrContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.WHITE)
        }
        qrImageView = ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.WHITE)
            setPadding(4, 4, 4, 4)
        }
        qrCaptionText = TextView(context).apply {
            textSize = 9f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF475569.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 6, 0, 0)
        }
        qrContainer.addView(
            qrImageView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )
        qrContainer.addView(qrCaptionText)
    }

    private fun buildCallView() {
        callContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        callAppText = TextView(context).apply {
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        callCallerText = TextView(context).apply {
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF0F172A.toInt())
            gravity = Gravity.CENTER
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, 8, 0, 6)
        }
        callStatusText = TextView(context).apply {
            textSize = 11f
            setTextColor(0xFF475569.toInt())
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        callTimerText = TextView(context).apply {
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF059669.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 0)
        }
        callContainer.addView(callAppText)
        callContainer.addView(callCallerText)
        callContainer.addView(callStatusText)
        callContainer.addView(callTimerText)
    }

    fun render(
        config: RearHubConfig,
        page: RearPage,
        notif: RearNotificationItem?,
        media: RearMediaState,
        battery: RearBatteryState,
        torchOn: Boolean,
        call: RearCallState?,
        alert: RearAlert?,
        shiftX: Float,
        shiftY: Float
    ) {
        if (!::rootContainer.isInitialized) return

        val accent = config.accentColorHex.toInt()
        applyBackgroundIfChanged(config.bgImagePath)
        contentColumn.translationX = if (config.burnInProtection) shiftX else 0f
        contentColumn.translationY = if (config.burnInProtection) shiftY else 0f
        applyOrientationIfChanged(config.landscapeMode)

        // Alert banner
        if (alert != null) {
            alertBannerText.text = alert.text
            alertBannerText.setTextColor(
                if (alert.isWarning) 0xFFC2410C.toInt() else 0xFF15803D.toInt()
            )
            (alertBannerText.background as? GradientDrawable)?.setColor(
                if (alert.isWarning) 0xFFFFEDD5.toInt() else 0xFFDCFCE7.toInt()
            )
            alertBannerText.visibility = View.VISIBLE
        } else {
            alertBannerText.visibility = View.GONE
        }

        // Incoming / active call overrides all pages
        if (call != null) {
            pageIndicatorRow.visibility = View.GONE
            navRow.visibility = View.GONE
            clockContainer.visibility = View.GONE
            energyContainer.visibility = View.GONE
            notifContainer.visibility = View.GONE
            mediaContainer.visibility = View.GONE
            qrContainer.visibility = View.GONE
            callContainer.visibility = View.VISIBLE

            callAppText.text = call.appName
            callAppText.setTextColor(accent)
            callCallerText.text = call.callerName
            callStatusText.text = call.statusText.ifBlank { "Cuộc gọi" }
            val elapsedSec = ((System.currentTimeMillis() - call.startedAtMs).coerceAtLeast(0L) / 1000L)
            callTimerText.text = String.format(Locale.US, "%02d:%02d", elapsedSec / 60, elapsedSec % 60)
            return
        }

        callContainer.visibility = View.GONE
        pageIndicatorRow.visibility = View.VISIBLE
        navRow.visibility = View.VISIBLE
        updatePageDotsIfChanged(page, accent)

        clockContainer.visibility = if (page == RearPage.CLOCK) View.VISIBLE else View.GONE
        energyContainer.visibility = if (page == RearPage.ENERGY) View.VISIBLE else View.GONE
        notifContainer.visibility = if (page == RearPage.NOTIFICATION) View.VISIBLE else View.GONE
        mediaContainer.visibility = if (page == RearPage.MEDIA) View.VISIBLE else View.GONE
        qrContainer.visibility = if (page == RearPage.QR) View.VISIBLE else View.GONE

        // 1. Clock
        val now = Date()
        clockTimeText.text = timeFormat.format(now)
        clockDateText.text = dateFormat.format(now).uppercase(Locale.getDefault())
        clockTaglineText.text = config.customAodTagline.ifBlank { "11ultra-X" }
        clockTaglineText.setTextColor(accent)
        val chargeTag = if (battery.isCharging) " ⚡${String.format(Locale.US, "%.1fW", battery.wattageWatts)}" else ""
        clockBatteryText.text = "${battery.levelPercent}%$chargeTag"

        // 2. Energy
        energyRingView.setLevel(battery.levelPercent)
        energyWattTempText.text = String.format(
            Locale.US,
            "⚡ %.1fW • %.1f°C",
            battery.wattageWatts,
            battery.tempCelsius
        )
        energyStatusText.text = when {
            battery.isCharging && battery.wattageWatts >= 20f -> "Sạc nhanh"
            battery.isCharging -> "Đang sạc"
            else -> "Đang xả"
        }
        energyTorchBtn.text = if (torchOn) "Đèn pin: BẬT" else "Đèn pin: TẮT"
        (energyTorchBtn.background as? GradientDrawable)?.setColor(
            if (torchOn) 0xFFFEF3C7.toInt() else 0xFFE2E8F0.toInt()
        )
        energyTorchBtn.setTextColor(if (torchOn) 0xFFB45309.toInt() else 0xFF0F172A.toInt())

        // 3. Notification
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

        // 4. Media
        mediaTitleText.text = media.title
        mediaArtistText.text = media.artist
        mediaPlayPauseBtn.text = if (media.isPlaying) "❚❚ Tạm dừng" else "▶ Phát nhạc"

        // 5. QR
        applyQrIfChanged(config.qrImagePath)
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

    private fun applyQrIfChanged(path: String?) {
        if (lastQrImagePath == path) return
        lastQrImagePath = path
        if (path.isNullOrBlank()) {
            qrImageView.setImageDrawable(null)
            qrImageView.visibility = View.GONE
            qrCaptionText.text = "Chưa chọn mã QR"
            return
        }
        val bmp = try {
            BitmapFactory.decodeFile(path)
        } catch (_: Exception) {
            null
        }
        if (bmp != null) {
            qrImageView.setImageBitmap(bmp)
            qrImageView.visibility = View.VISIBLE
            qrCaptionText.text = "Quét để chuyển khoản"
        } else {
            qrImageView.visibility = View.GONE
            qrCaptionText.text = "Chưa chọn mã QR"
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
