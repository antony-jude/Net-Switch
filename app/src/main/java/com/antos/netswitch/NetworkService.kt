package com.antos.netswitch

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.Toast
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

internal val Context.store by preferencesDataStore("phone_zero")
internal val last = stringPreferencesKey("verified")
internal val previous = stringPreferencesKey("previous")
internal data class Status(val busy: Boolean = false, val text: String = "")
internal object Session {
    val state = MutableStateFlow(Status())
    val connected = MutableStateFlow(false)
    var service: NetworkService? = null
    fun start(activity: Activity, target: String) {
        val instance = service
        val issue = SwitchRun.preflight(instance != null, state.value.busy)
        if (issue != null) {
            if (!state.value.busy) state.value = Status(text = issue)
            Toast.makeText(activity, issue, Toast.LENGTH_SHORT).show()
            return
        }
        instance?.begin(activity, target)
    }
}

class NetworkService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var run: SwitchRun? = null
    private var scan = Scan()
    private var windowClass = ""
    private var radioPackage: String? = null
    private var visited = false
    private var cancelButton: Button? = null
    private val wm get() = requireNotNull(getSystemService(WindowManager::class.java))
    private val poll = object : Runnable {
        override fun run() {
            val op = this@NetworkService.run ?: return
            val root = rootInActiveWindow
            val pkg = root?.packageName?.toString()
            if (getSystemService(KeyguardManager::class.java)?.isKeyguardLocked != false) {
                stop("Phone locked. Switch cancelled.", false)
                return
            }
            if (pkg != null && pkg !in systemPackages && visited) {
                stop("Left Phone information. Switch cancelled.", false)
                return
            }
            val screen = Screen(root?.takeIf { pkg in systemPackages }, windowClass, scan)
            if (screen.radio()) {
                if (radioPackage != null && radioPackage != pkg) {
                    stop("Phone information changed. Switch cancelled.")
                    return
                }
                radioPackage = pkg
            }
            if (screen.radio() || screen.testing()) visited = true
            if (op.step in setOf(SwitchRun.Step.PHONE_LIST, SwitchRun.Step.MODE_LIST) && pkg != null && pkg != radioPackage) {
                stop("The selector belongs to a different window.")
                return
            }
            op.tick(screen, SystemClock.elapsedRealtime())
            if (op.step == SwitchRun.Step.DONE) finishRun(op)
            else {
                Session.state.value = Status(true, op.message)
                handler.postDelayed(this, 400)
            }
        }
    }
    override fun onServiceConnected() {
        super.onServiceConnected()
        Session.service = this
        Session.connected.value = true
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (run != null && event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            windowClass = event.className?.toString().orEmpty()
        }
    }
    internal fun begin(activity: Activity, target: String) {
        if (run != null) return
        val op = SwitchRun(target, SystemClock.elapsedRealtime())
        run = op
        visited = false
        scan = Scan()
        windowClass = ""
        radioPackage = null
        Session.state.value = Status(true, op.message)
        val intents = listOf(
            Intent("android.settings.TESTING_SETTINGS").setPackage("com.android.settings"),
            Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.Settings\$TestingSettingsActivity")),
            Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.TestingSettings")),
            Intent().setComponent(ComponentName("com.android.phone", "com.android.phone.settings.RadioInfo")),
            Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.RadioInfo"))
        )
        val opened = intents.any { intent ->
            val info = intent.resolveActivityInfo(packageManager, 0)
            info != null && info.exported && info.packageName in systemPackages &&
                (info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                runCatching { activity.startActivity(intent); true }.getOrDefault(false)
        }
        if (!opened) { stop("Android did not expose Testing or Phone information to NetSwitch."); return }
        val button = Button(this).apply {
            text = "Cancel switch"
            setOnClickListener { stop("Cancelled. Any change already applied by Android may remain.") }
        }
        val params = WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.END
        }
        if (runCatching { wm.addView(button, params) }.isFailure) {
            stop("Could not show the Cancel control.")
            return
        }
        cancelButton = button
        handler.postDelayed(poll, 350)
    }
    internal fun stop(reason: String, returnHome: Boolean = true) {
        val op = run ?: return
        op.stop(reason)
        finishRun(op, returnHome)
    }
    private fun finishRun(op: SwitchRun, returnHome: Boolean = true) {
        handler.removeCallbacks(poll)
        cancelButton?.let { runCatching { wm.removeViewImmediate(it) } }
        cancelButton = null
        run = null
        scope.launch {
            var result = op.message
            if (op.verified) {
                try {
                    store.edit { p ->
                        p[last] = op.target
                        if (op.original != op.target) p[previous] = op.original
                    }
                } catch (_: java.io.IOException) { result += ". Could not save history." }
            }
            Session.state.value = Status(text = result)
            Toast.makeText(this@NetworkService, result, Toast.LENGTH_LONG).show()
            if (returnHome) runCatching {
                startActivity(Intent(this@NetworkService, MainActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            }
        }
    }
    override fun onInterrupt() = stop("Accessibility interrupted the switch.")
    override fun onDestroy() {
        stop("Accessibility service disconnected.", false)
        if (Session.service === this) {
            Session.service = null
            Session.connected.value = false
        }
        super.onDestroy()
    }
}
