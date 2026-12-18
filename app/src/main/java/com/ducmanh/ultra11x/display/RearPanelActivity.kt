package com.ducmanh.ultra11x.display

import android.annotation.SuppressLint
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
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
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.ducmanh.ultra11x.data.RearAlert
import com.ducmanh.ultra11x.data.RearBatteryState
import com.ducmanh.ultra11x.data.RearHubConfig
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.data.RearPage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

/**
 * Dedicated Activity launched directly onto the Mi 11 Ultra 126x294 rear display.
 * Avoids anchoring a Dialog/Presentation to MainActivity (displayId=0) and never
 * alters window.attributes.screenBrightness.
 */
@SuppressLint("SetTextI18n")
class RearPanelActivity : ComponentActivity() {

    companion object {
        const val EXTRA_EXPECTED_DISPLAY_ID = "expected_display_id"
    }

    private var actualDisplayId: Int = Display.DEFAULT_DISPLAY
    private var rejectedDefaultDisplay = false
    private lateinit var gestureDetector: GestureDetector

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
    private var shiftX = 0f
    private var shiftY = 0f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RearHubRepository.init(applicationContext)

        actualDisplayId = display?.displayId ?: Display.DEFAULT_DISPLAY
        if (actualDisplayId == Display.DEFAULT_DISPLAY) {
            rejectedDefaultDisplay = true
            RearHubRepository.setPanelActive(false)
            RearHubRepository.setPresentationAttached(false)
            RearHubRepository.setStatusLog(
                "HyperOS đưa cửa sổ về màn chính (displayId=0) thay vì màn phụ — đã tự đóng để không che màn chính."
            )
            finish()
            return
        }

        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        gestureDetector = GestureDetector(
            this,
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
                        if (dx < 0) {
                            RearHubRepository.nextPage()
                        } else {
                            RearHubRepository.prevPage()
                        }
                        RearHubRepository.notifyUserInteraction()
                        return true
                    }
                    return false
                }
            }
        )

        buildContentView()
        observeState()
        startBurnInTicker()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (::gestureDetector.isInitialized) {
            gestureDetector.onTouchEvent(ev)
        }
        if (ev.actionMasked == MotionEvent.ACTION_DOWN || ev.actionMasked == MotionEvent.ACTION_UP) {
            RearHubRepository.notifyUserInteraction()
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onResume() {
        super.onResume()
        if (rejectedDefaultDisplay) return
        val currentDisplayId = display?.displayId ?: Display.DEFAULT_DISPLAY
        if (currentDisplayId == Display.DEFAULT_DISPLAY) {
            rejectedDefaultDisplay = true
            RearHubRepository.setPanelActive(false)
            RearHubRepository.setPresentationAttached(false)
            RearHubRepository.setStatusLog(
                "HyperOS đưa cửa sổ về màn chính (displayId=0) thay vì màn phụ — đã tự đóng để không che màn chính."
            )
            finish()
            return
        }
        actualDisplayId = currentDisplayId
        RearHubRepository.setPresentationAttached(true)
        RearHubRepository.setStatusLog("Đang hiển thị trên displayId=$actualDisplayId")
    }

    override fun onDestroy() {
        if (!isChangingConfigurations) {
            RearHubRepository.setPresentationAttached(false)
        }
        super.onDestroy()
    }

    private fun buildContentView() {
        rootContainer = FrameLayout(this).apply {
            setBackgroundColor(Color.WHITE)
        }

        contentColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(8, 8, 8, 8)
        }

        alertBannerText = TextView(this).apply {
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

        pageIndicatorRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 6)
        }
        repeat(RearPage.entries.size) {
            val dot = View(this).apply {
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

        val navRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 0)
        }
        val prevNav = createPillButton("◀", 0xFFE2E8F0.toInt(), 0xFF0F172A.toInt()) {
            RearHubRepository.prevPage()
            RearHubRepository.notifyUserInteraction()
        }
        val nextNav = createPillButton("▶", 0xFFE2E8F0.toInt(), 0xFF0F172A.toInt()) {
            RearHubRepository.nextPage()
            RearHubRepository.notifyUserInteraction()
        }
        navRow.addView(
            prevNav,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 4
            }
        )
        navRow.addView(
            nextNav,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = 4
            }
        )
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
        energyContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        energyRingView = EnergyRingView(this)
        energyWattTempText = TextView(this).apply {
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF0F172A.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 6, 0, 2)
        }
        energyStatusText = TextView(this).apply {
            textSize = 10f
            setTextColor(0xFF64748B.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 8)
        }
        energyTorchBtn = createPillButton("Đèn pin", 0xFFE2E8F0.toInt(), 0xFF0F172A.toInt()) {
            RearHubRepository.requestToggleTorch()
            RearHubRepository.notifyUserInteraction()
        }

        energyContainer.addView(energyRingView, LinearLayout.LayoutParams(92, 92))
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
        qrContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.WHITE)
        }
        qrImageView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.WHITE)
            setPadding(4, 4, 4, 4)
        }
        qrCaptionText = TextView(this).apply {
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
        fillLightContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        fillLightTitleText = TextView(this).apply {
            text = "ĐÈN TRỢ SÁNG"
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF475569.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 14)
        }
        fillLightToneBtn = createPillButton("Tông: Trắng", 0xFFE2E8F0.toInt(), 0xFF0F172A.toInt()) {
            RearHubRepository.cycleFillLightTone()
            RearHubRepository.notifyUserInteraction()
        }
        fillLightFlashBtn = createPillButton("Đèn Flash: TẮT", 0xFFE2E8F0.toInt(), 0xFF0F172A.toInt()) {
            RearHubRepository.requestToggleTorch()
            RearHubRepository.notifyUserInteraction()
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

    private fun observeState() {
        lifecycleScope.launch {
            RearHubRepository.panelActive.collect { active ->
                if (!active) {
                    finish()
                }
            }
        }

        lifecycleScope.launch {
            combine(
                RearHubRepository.config,
                RearHubRepository.activePage,
                RearHubRepository.batteryState,
                RearHubRepository.torchEnabled,
                RearHubRepository.alert
            ) { config, page, battery, torch, alert ->
                PanelSnapshot(config, page, battery, torch, alert)
            }.collect { snap ->
                render(
                    config = snap.config,
                    page = snap.page,
                    battery = snap.battery,
                    torchOn = snap.torch,
                    alert = snap.alert
                )
            }
        }
    }

    private fun startBurnInTicker() {
        lifecycleScope.launch {
            var tick = 0
            while (true) {
                delay(1000L)
                tick++
                if (tick % 45 == 0) {
                    shiftX = listOf(-3f, 0f, 3f, 0f)[(tick / 45) % 4]
                    shiftY = listOf(0f, -3f, 0f, 3f)[(tick / 45) % 4]
                    applyPixelShift(
                        RearHubRepository.config.value,
                        RearHubRepository.activePage.value
                    )
                }
            }
        }
    }

    private fun applyPixelShift(config: RearHubConfig, page: RearPage) {
        if (!::contentColumn.isInitialized) return
        val enabled = config.burnInProtection && page != RearPage.FILL_LIGHT
        contentColumn.translationX = if (enabled) shiftX else 0f
        contentColumn.translationY = if (enabled) shiftY else 0f
    }

    private fun render(
        config: RearHubConfig,
        page: RearPage,
        battery: RearBatteryState,
        torchOn: Boolean,
        alert: RearAlert?
    ) {
        if (!::rootContainer.isInitialized) return

        val accent = config.accentColorHex.toInt()
        val isFillLight = page == RearPage.FILL_LIGHT
        applyPixelShift(config, page)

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
        return TextView(this).apply {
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

    private data class PanelSnapshot(
        val config: RearHubConfig,
        val page: RearPage,
        val battery: RearBatteryState,
        val torch: Boolean,
        val alert: RearAlert?
    )
}
