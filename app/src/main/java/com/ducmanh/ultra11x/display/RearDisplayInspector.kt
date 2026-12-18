package com.ducmanh.ultra11x.display

import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Display
import com.ducmanh.ultra11x.data.DetectedDisplayInfo

object RearDisplayInspector {

    fun listDisplays(context: Context): List<DetectedDisplayInfo> {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val combined = LinkedHashMap<Int, Display>()
        dm.displays.forEach { combined[it.displayId] = it }
        dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .forEach { combined[it.displayId] = it }

        return combined.values.map { d ->
            val mode = d.mode
            DetectedDisplayInfo(
                displayId = d.displayId,
                name = d.name ?: "Display ${d.displayId}",
                widthPx = mode.physicalWidth,
                heightPx = mode.physicalHeight,
                isDefault = d.displayId == Display.DEFAULT_DISPLAY,
                stateName = displayStateLabel(d.state)
            )
        }.sortedBy { it.displayId }
    }

    fun findTargetRearDisplay(context: Context, overrideId: Int?): Display? {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        if (overrideId != null && overrideId != Display.DEFAULT_DISPLAY) {
            dm.getDisplay(overrideId)?.let { return it }
        }
        val all = LinkedHashMap<Int, Display>()
        dm.displays.forEach { all[it.displayId] = it }
        dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .forEach { all[it.displayId] = it }

        val nonDefault = all.values.filter { it.displayId != Display.DEFAULT_DISPLAY }
        if (nonDefault.isEmpty()) return null

        return nonDefault.firstOrNull { d ->
            val w = d.mode.physicalWidth
            val h = d.mode.physicalHeight
            (w == 126 && h == 294) || (w == 294 && h == 126)
        } ?: nonDefault.minByOrNull { it.mode.physicalWidth * it.mode.physicalHeight }
    }

    private fun displayStateLabel(state: Int): String = when (state) {
        Display.STATE_ON -> "ON"
        Display.STATE_OFF -> "OFF"
        Display.STATE_DOZE -> "DOZE"
        Display.STATE_DOZE_SUSPEND -> "DOZE_SUSPEND"
        Display.STATE_ON_SUSPEND -> "ON_SUSPEND"
        Display.STATE_VR -> "VR"
        else -> "UNKNOWN"
    }
}
