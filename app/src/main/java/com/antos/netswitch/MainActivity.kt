package com.antos.netswitch

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.telephony.TelephonyManager
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*

private val green = Color(0xff83edaf)
private val blue = Color(0xff9ccaff)
class DashboardModel(app: Application) : AndroidViewModel(app) {
    internal val preferences = app.store.data.catch { if (it is java.io.IOException) emit(emptyPreferences()) else throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyPreferences())
    internal val connection = MutableStateFlow("Unavailable")
    fun refresh() {
        val ctx = getApplication<Application>()
        connection.value = if (ctx.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED)
            "Phone permission optional"
        else runCatching {
            val tm = ctx.getSystemService(TelephonyManager::class.java)
            when (val rat = tm?.dataNetworkType ?: TelephonyManager.NETWORK_TYPE_UNKNOWN) {
                TelephonyManager.NETWORK_TYPE_NR -> "5G NR"
                TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
                TelephonyManager.NETWORK_TYPE_UNKNOWN -> "Unavailable"
                else -> "Radio type $rat"
            }
        }.getOrDefault("Unavailable")
    }
    fun request(activity: Activity, mode: String) = Session.start(activity, mode)
}

class MainActivity : ComponentActivity() {
    private val model by viewModels<DashboardModel>()
    private var foreground by mutableStateOf(false)
    private val phonePermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { model.refresh() }
    override fun onResume() { super.onResume(); foreground = true; model.refresh() }
    override fun onPause() { foreground = false; super.onPause() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val state by Session.state.collectAsState()
            val ready by Session.connected.collectAsState()
            val pref by model.preferences.collectAsState()
            val rat by model.connection.collectAsState()
            LaunchedEffect(foreground) { while (foreground) { model.refresh(); delay(3000) } }
            val activate: (String) -> Unit = { mode ->
                window.decorView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                model.request(this, mode)
            }
            MaterialTheme(colorScheme = darkColorScheme(primary = green, background = Color.Black, surface = Color(0xff141917))) {
                Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding().verticalScroll(rememberScrollState())
                    .padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("NetSwitch", style = MaterialTheme.typography.displaySmall, color = Color.White)
                    Text("Phone 0  ·  Preferred network", color = green)
                    Surface(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Last verified preference", style = MaterialTheme.typography.labelLarge)
                            Text(pref[last] ?: "Unknown", style = MaterialTheme.typography.headlineSmall)
                            Text("Default data connection  ·  $rat")
                            Text("Accessibility  ·  " + if (ready) "Connected" else "Disabled or connecting")
                        }
                    }
                    ModeButton("5G Mode", "NR only", green, !state.busy) { activate(SwitchRun.NR) }
                    ModeButton("4G Mode", "NR/LTE  ·  allows 4G and 5G", blue, !state.busy) { activate(SwitchRun.AUTO) }
                    if (state.busy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        OutlinedButton(onClick = { Session.service?.stop("Cancelled by user.") }) { Text("Cancel switch") }
                    }
                    if (state.text.isNotBlank()) Text(state.text, color = Color.White)
                    val restore = pref[previous]
                    OutlinedButton(onClick = { restore?.let(activate) }, enabled = restore != null && !state.busy) {
                        Text("Restore previous preference" + (restore?.let { " · $it" } ?: ""))
                    }
                    HorizontalDivider()
                    if (!ready) {
                        Text("Set up one-tap switching", style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text("Open Accessibility, choose NetSwitch and enable Use NetSwitch. The service reads the Phone 0 selectors only during a switch.", color = Color.LightGray)
                    }
                    TextButton(onClick = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("Accessibility settings") }
                    if (rat == "Phone permission optional") TextButton(onClick = { phonePermission.launch(Manifest.permission.READ_PHONE_STATE) }) {
                        Text("Allow connected network display")
                    }
                }
            }
        }
    }
}
@Composable
private fun ModeButton(title: String, subtitle: String, accent: Color, enabled: Boolean, click: () -> Unit) {
    Button(onClick = click, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp),
        shape = RoundedCornerShape(20.dp), colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
