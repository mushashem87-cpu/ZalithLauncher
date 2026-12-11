package com.movtery.zalithlauncher.ui.subassembly.view

import android.app.Activity
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.view.View
import android.widget.TextView
import com.getkeepsafe.taptargetview.TapTargetView
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.feature.hud.NetStats
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.task.TaskExecutors
import com.movtery.zalithlauncher.utils.NewbieGuideUtils
import com.movtery.zalithlauncher.utils.file.FileTools.Companion.formatFileSize
import com.movtery.zalithlauncher.utils.platform.MemoryUtils
import com.petterp.floatingx.assist.FxGravity
import com.petterp.floatingx.assist.helper.FxScopeHelper
import com.petterp.floatingx.listener.IFxViewLifecycle
import com.petterp.floatingx.listener.control.IFxScopeControl
import com.petterp.floatingx.view.FxViewHolder
import org.lwjgl.glfw.CallbackBridge
import java.util.Timer
import java.util.TimerTask

class GameMenuViewWrapper(
    private val activity: Activity,
    private val listener: View.OnClickListener,
    private val showInfo: Boolean
) {
    companion object {
        private const val TAG = "GameMenuViewWrapper"
    }

    private var timer: Timer? = null
    private val memoryText: String = AllSettings.gameMenuMemoryText.getValue()
    private var showMemory: Boolean = false
    private var showFPS: Boolean = false
    private var showFrameTime: Boolean = false
    private var showTemp: Boolean = false
    private var showPing: Boolean = false
    private var showNet: Boolean = false
    private val netStats = NetStats()
    private var visible: Boolean = false

    private var scopeFx: IFxScopeControl? = null

    init {
        refreshState()
    }

    private fun getWindow(): IFxScopeControl {
        return FxScopeHelper.Builder().apply {
            setLayout(R.layout.view_game_menu_window)
            setOnClickListener(0L, listener)
            setEnableEdgeAdsorption(false)
            addViewLifecycle(object : IFxViewLifecycle {
                override fun initView(holder: FxViewHolder) {
                    holder.view.alpha = AllSettings.gameMenuAlpha.getValue().toFloat() / 100f

                    updateInfoText(holder.view)
                }

                override fun detached(view: View) {
                    cancelInfoTimer()
                }
            })
            setGravity(getCurrentGravity())
        }.build().toControl(activity)
    }

    private fun startNewbieGuide(mainView: View) {
        if (NewbieGuideUtils.showOnlyOne(TAG)) return
        TapTargetView.showFor(
            activity,
            NewbieGuideUtils.getSimpleTarget(activity, mainView,
                activity.getString(R.string.setting_category_game_menu),
                activity.getString(R.string.newbie_guide_game_menu)
            )
        )
    }

    fun setVisibility(visible: Boolean) {
        this.visible = visible
        thinkForVisibility()
    }

    fun refreshSettingsState() {
        refreshState()
        thinkForVisibility()
        scopeFx?.getView()?.alpha = AllSettings.gameMenuAlpha.getValue().toFloat() / 100f
    }

    /**
     * 根据三个条件判断是否显示悬浮窗（是否想要显示、是否展示内存信息、是否展示FPS）
     */
    private fun thinkForVisibility() {
        val v1 = visible || showMemory || showFPS || anyExtraHud()
        if (v1) {
            if (scopeFx != null) {
                updateInfoText()
            } else {
                scopeFx = getWindow().apply {
                    updateInfoText()
                    show()
                    getView()?.let { startNewbieGuide(it) }
                }
            }
        } else {
            scopeFx?.cancel()
            scopeFx = null
            cancelInfoTimer()
        }
    }

    private fun refreshState() {
        showMemory = AllSettings.gameMenuShowMemory.getValue()
        showFPS = AllSettings.gameMenuShowFPS.getValue()
        showFrameTime = AllSettings.hudShowFrameTime.getValue()
        showTemp = AllSettings.hudShowTemp.getValue()
        showPing = AllSettings.hudShowPing.getValue()
        showNet = AllSettings.hudShowNet.getValue()
    }

    private fun anyExtraHud() = showFrameTime || showTemp || showPing || showNet

    private fun updateInfoText() {
        scopeFx?.getView()?.apply {
            updateInfoText(this)
        }
    }

    private fun updateInfoText(view: View) {
        cancelInfoTimer()

        val memoryText: TextView = view.findViewById(R.id.memory_text)
        val fpsText: TextView = view.findViewById(R.id.fps_text)
        val frameTimeText: TextView = view.findViewById(R.id.frametime_text)
        val tempText: TextView = view.findViewById(R.id.temp_text)
        val pingText: TextView = view.findViewById(R.id.ping_text)
        val netText: TextView = view.findViewById(R.id.net_text)

        // Only touch the UI when a text really changed, and read slow things (RAM, battery) at most every 2 s.
        var lastMem = ""
        var lastFps = ""
        var lastFrame = ""
        var lastTemp = ""
        var lastPing = ""
        var lastNet = ""
        var memCache = ""
        var tempCache = ""
        var heavyAt = 0L

        fun setIfChanged(view: TextView, text: String, last: String): String {
            if (text != last) TaskExecutors.runInUIThread { view.text = text }
            return text
        }

        fun updateInfoText() {
            val now = System.currentTimeMillis()
            val heavyDue = now - heavyAt >= 2000L
            if (heavyDue) heavyAt = now
            if (showMemory) {
                if (heavyDue || memCache.isEmpty()) {
                    memCache = "${this@GameMenuViewWrapper.memoryText} ${getUsedDeviceMemory()}/${getTotalDeviceMemory()}".let { string ->
                        if (string.length > 40) return@let string.take(40)
                        string
                    }
                }
                lastMem = setIfChanged(memoryText, memCache, lastMem)
            }
            if (showFPS || showFrameTime) {
                val fps = CallbackBridge.getCurrentFps()
                val fpsString = "FPS: $fps"
                val frameString = "Frame: " + (if (fps > 0) String.format(java.util.Locale.US, "%.1f", 1000f / fps) else "-") + " ms"
                lastFps = setIfChanged(fpsText, fpsString, lastFps)
                lastFrame = setIfChanged(frameTimeText, frameString, lastFrame)
            }
            if (showTemp) {
                if (heavyDue || tempCache.isEmpty()) tempCache = getBatteryTempText()
                lastTemp = setIfChanged(tempText, tempCache, lastTemp)
            }
            if (showPing) {
                lastPing = setIfChanged(pingText, netStats.pingText(), lastPing)
            }
            if (showNet) {
                lastNet = setIfChanged(netText, netStats.speedText(), lastNet)
            }
        }

        updateInfoText()

        if (showInfo) {
            memoryText.visibility = if (showMemory) View.VISIBLE else View.GONE
            fpsText.visibility = if (showFPS) View.VISIBLE else View.GONE
            frameTimeText.visibility = if (showFrameTime) View.VISIBLE else View.GONE
            tempText.visibility = if (showTemp) View.VISIBLE else View.GONE
            pingText.visibility = if (showPing) View.VISIBLE else View.GONE
            netText.visibility = if (showNet) View.VISIBLE else View.GONE

            if (showPing) netStats.startPing()

            if (showMemory || showFPS || anyExtraHud()) {
                timer = Timer().apply {
                    schedule(object : TimerTask() {
                        override fun run() {
                            updateInfoText()
                        }
                    }, 0, maxOf(500L, AllSettings.gameMenuInfoRefreshRate.getValue().toLong()))
                }
            }
        }
    }

    /** Battery temperature (a good sign of phone heat). Empty when the phone does not report it. */
    private fun getBatteryTempText(): String {
        return try {
            val intent: Intent? = activity.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
            if (tenths > 0) "Temp: " + String.format(java.util.Locale.US, "%.1f", tenths / 10f) + " C" else "Temp: n/a"
        } catch (e: Exception) {
            "Temp: n/a"
        }
    }

    private fun getUsedDeviceMemory(): String = formatFileSize(MemoryUtils.getUsedDeviceMemory(activity))

    private fun getTotalDeviceMemory(): String = formatFileSize(MemoryUtils.getTotalDeviceMemory(activity))

    private fun cancelInfoTimer() {
        netStats.stopPing()
        timer?.cancel()
        timer = null
    }

    private fun getCurrentGravity(): FxGravity {
        return when(AllSettings.gameMenuLocation.getValue()) {
            "left_or_top" -> FxGravity.LEFT_OR_TOP
            "left_or_bottom" -> FxGravity.LEFT_OR_BOTTOM
            "right_or_top" -> FxGravity.RIGHT_OR_TOP
            "right_or_bottom" -> FxGravity.RIGHT_OR_BOTTOM
            "top_or_center" -> FxGravity.TOP_OR_CENTER
            "bottom_or_center" -> FxGravity.BOTTOM_OR_CENTER
            "center" -> FxGravity.CENTER
            else -> FxGravity.CENTER
        }
    }
}