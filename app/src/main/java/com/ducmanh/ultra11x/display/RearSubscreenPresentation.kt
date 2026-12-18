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
import com.ducmanh.ultra11x.data.RearHubConfig
import com.ducmanh.ultra11x.data.RearPage
import java.util.Locale
import kotlin.math.abs

/**
 * Add-on light Presentation projected onto the Mi 11 Ultra 126x294 rear display.
 * Only provides features missing from the stock Xiaomi subscreen (Energy, QR, Fill Light).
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
        fun onToggleTorch()
        fun onCycleFillLightTone()
        fun onUserInteractionWake()
    }

    private lateinit var rootContainer: FrameLayout
    private lateinit var contentColumn: LinearLayout
    private lateinit var alertBannerText: TextView
    private lateinit var pageIndicatorRow: LinearLayout
    private val dotViews = mutableListOf<View>()

    private lateinit var energyContainer: LinearLayout
    private lateinit var energyRingView: EnergyRingView
    private lateinit var energyWattTempText: TextView
    private lateinit var energyStatusText: TextView
    private lateinit var energyTorchBtn: TextView

    private lateinit var qrContainer: LinearLayout
    private lateinit var qrImageView: ImageView
    private lateinit var qrCaptionText: TextView

    private lateinit var fillLightContainer: LinearLayout
    private lateinit var fillLightTitleText: TextView
    private lateinit var fillLightToneBtn: TextView
    private lateinit var fillLightFlashBtn: TextView

    private var lastDotsPage: RearPage? = null
    private var lastDotsAccent: Int? = null
    private var lastQrImagePath: String? = "__INIT__"
    private var lastBrightnessFillMode: Boolean? = null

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

        buildEnergyPage()
        buildQrPage()
        buildFillLightPage()

        contentColumn.addView(energyContainer, matchWeightParams())
        contentColumn.addView(qrContainer, matchWeightParams())
        contentColumn.addView(fillLightContainer, matchWeightParams())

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
            setPadding(0, 6, 0, 2)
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

    private fun buildFillLightPage() {
        fillLightContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        fillLightTitleText = TextView(context).apply {
            text = "ĐÈN TRỢ SÁNG"
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF475569.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 14)
        }
        fillLightToneBtn = createPillButton("Tông: Trắng", 0xFFE2E8F0.toInt(), 0xFF0F172A.toInt()) {
            callbacks.onCycleFillLightTone()
            callbacks.onUserInteractionWake()
        }
        fillLightFlashBtn = createPillButton("Đèn Flash: TẮT", 0xFFE2E8F0.toInt(), 0xFF0F172A.toInt()) {
            callbacks.onToggleTorch()
            callbacks.onUserInteractionWake()
        }

        fillLightContainer.addView(fillLightTitleText)
        fillLightContainer.addView(
            fillLightToneBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 8 }
        )
        fillLightContainer.addView(
            fillLightFlashBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
    }

    fun render(
        config: RearHubConfig,
        page: RearPage,
        battery: RearBatteryState,
        torchOn: Boolean,
        alert: RearAlert?,
        shiftX: Float,
        shiftY: Float
    ) {
        if (!::rootContainer.isInitialized) return

        val accent = config.accentColorHex.toInt()
        val isFillLight = page == RearPage.FILL_LIGHT
        contentColumn.translationX = if (config.burnInProtection && !isFillLight) shiftX else 0f
        contentColumn.translationY = if (config.burnInProtection && !isFillLight) shiftY else 0f

        updateFillLightBrightness(isFillLight)
        rootContainer.setBackgroundColor(
            if (isFillLight) {
                when (config.fillLightTone) {
                    1 -> 0xFFFFF7ED.toInt()
                    2 -> 0xFFF0F9FF.toInt()
                    else -> Color.WHITE
                }
            } else {
                Color.WHITE
            }
        )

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

        updatePageDotsIfChanged(page, accent)

        energyContainer.visibility = if (page == RearPage.ENERGY) View.VISIBLE else View.GONE
        qrContainer.visibility = if (page == RearPage.QR) View.VISIBLE else View.GONE
        fillLightContainer.visibility = if (page == RearPage.FILL_LIGHT) View.VISIBLE else View.GONE

        // 1. Energy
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

        // 2. QR
        applyQrIfChanged(config.qrImagePath)

        // 3. Fill Light
        val toneLabel = when (config.fillLightTone) {
            1 -> "Tông: Ấm"
            2 -> "Tông: Dịu"
            else -> "Tông: Trắng"
        }
        fillLightToneBtn.text = toneLabel
        fillLightFlashBtn.text = if (torchOn) "Đèn Flash: BẬT" else "Đèn Flash: TẮT"
        (fillLightFlashBtn.background as? GradientDrawable)?.setColor(
            if (torchOn) 0xFFFEF3C7.toInt() else 0xFFE2E8F0.toInt()
        )
        fillLightFlashBtn.setTextColor(if (torchOn) 0xFFB45309.toInt() else 0xFF0F172A.toInt())
    }

    private fun updateFillLightBrightness(fillLight: Boolean) {
        if (lastBrightnessFillMode == fillLight) return
        lastBrightnessFillMode = fillLight
        val win = window ?: return
        val lp = win.attributes
        lp.screenBrightness = if (fillLight) {
            1.0f
        } else {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        win.attributes = lp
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
            qrCaptionText.text = "Quét mã QR"
        } else {
            qrImageView.visibility = View.GONE
            qrCaptionText.text = "Chưa chọn mã QR"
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
