package com.solarmonitor.tv

import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var refreshRunnable: Runnable? = null
    private lateinit var prefs: SharedPreferences

    private companion object {
        const val PREFS_NAME = "solarmonitor_settings"
        const val KEY_TOKEN = "token_id"
        const val KEY_SERIAL = "serial_number"
        const val KEY_LOCATION = "location"
        const val KEY_LATITUDE = "latitude"
        const val KEY_LONGITUDE = "longitude"
        const val KEY_DARK_MODE = "dark_mode"

        const val DEFAULT_LOCATION = "Tišnov"
        const val DEFAULT_LATITUDE = 49.35
        const val DEFAULT_LONGITUDE = 16.42

        const val API_URL = "https://www.solaxcloud.com:9443/proxy/api/getRealtimeInfo.do"
        const val REFRESH_INTERVAL = 30000L
    }

    // Views
    private lateinit var loadingView: LinearLayout
    private lateinit var dashboardView: LinearLayout
    private lateinit var loadingStatus: TextView

    private lateinit var yieldToday: TextView
    private lateinit var yieldTotal: TextView
    private lateinit var gridPower: TextView
    private lateinit var gridStatus: TextView
    private lateinit var batterySoc: TextView
    private lateinit var batteryPower: TextView
    private lateinit var consumption: TextView
    private lateinit var lastUpdate: TextView
    private lateinit var inverterStatusValue: TextView
    private lateinit var sunArcView: SunArcView
    private lateinit var applianceIndicators: ApplianceIndicatorsView

    override fun onCreate(savedInstanceState: Bundle?) {
        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        applyDarkMode()

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        initViews()

        // Initialize sun arc immediately
        updateSunArc()

        // Show settings on first launch if no credentials
        if (getToken().isEmpty() || getSerial().isEmpty()) {
            showSettingsDialog()
        } else {
            startDataRefresh()
        }
    }

    private fun applyDarkMode() {
        val isDark = prefs.getBoolean(KEY_DARK_MODE, false)
        AppCompatDelegate.setDefaultNightMode(
            if (isDark) AppCompatDelegate.MODE_NIGHT_YES
            else AppCompatDelegate.MODE_NIGHT_NO
        )
    }

    private fun initViews() {
        loadingView = findViewById(R.id.loading_view)
        dashboardView = findViewById(R.id.dashboard_view)
        loadingStatus = findViewById(R.id.loading_status)

        yieldToday = findViewById(R.id.yield_today)
        yieldTotal = findViewById(R.id.yield_total)
        gridPower = findViewById(R.id.grid_power)
        gridStatus = findViewById(R.id.grid_status)
        batterySoc = findViewById(R.id.battery_soc)
        batteryPower = findViewById(R.id.battery_power)
        consumption = findViewById(R.id.consumption)
        lastUpdate = findViewById(R.id.last_update)
        inverterStatusValue = findViewById(R.id.inverter_status_value)
        sunArcView = findViewById(R.id.sun_arc)
        applianceIndicators = findViewById(R.id.appliance_indicators)
    }

    // Settings accessors
    private fun getToken(): String = prefs.getString(KEY_TOKEN, "") ?: ""
    private fun getSerial(): String = prefs.getString(KEY_SERIAL, "") ?: ""
    private fun getLocation(): String = prefs.getString(KEY_LOCATION, DEFAULT_LOCATION) ?: DEFAULT_LOCATION
    private fun getLatitude(): Double = prefs.getFloat(KEY_LATITUDE, DEFAULT_LATITUDE.toFloat()).toDouble()
    private fun getLongitude(): Double = prefs.getFloat(KEY_LONGITUDE, DEFAULT_LONGITUDE.toFloat()).toDouble()

    private fun saveSettings(token: String, serial: String, location: String, onComplete: () -> Unit) {
        prefs.edit().apply {
            putString(KEY_TOKEN, token)
            putString(KEY_SERIAL, serial)
            putString(KEY_LOCATION, location)
            apply()
        }
        // Geocode location in background, then save coordinates
        thread {
            val coords = geocodeLocation(location)
            prefs.edit().apply {
                putFloat(KEY_LATITUDE, coords.first.toFloat())
                putFloat(KEY_LONGITUDE, coords.second.toFloat())
                apply()
            }
            handler.post { onComplete() }
        }
    }

    private fun geocodeLocation(location: String): Pair<Double, Double> {
        return try {
            val encoded = java.net.URLEncoder.encode(location.trim(), "UTF-8")
            val url = URL("https://nominatim.openstreetmap.org/search?q=$encoded&format=json&limit=1")
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", "SolarMonitor-AndroidTV/1.0")
            connection.connectTimeout = 10000
            connection.readTimeout = 10000

            val response = connection.inputStream.bufferedReader().readText()
            val results = org.json.JSONArray(response)
            if (results.length() > 0) {
                val first = results.getJSONObject(0)
                Pair(first.getDouble("lat"), first.getDouble("lon"))
            } else {
                Pair(DEFAULT_LATITUDE, DEFAULT_LONGITUDE)
            }
        } catch (e: Exception) {
            Pair(DEFAULT_LATITUDE, DEFAULT_LONGITUDE)
        }
    }

    private fun showSettingsDialog() {
        stopDataRefresh()

        val dialogView = layoutInflater.inflate(R.layout.dialog_settings, null)
        val editToken = dialogView.findViewById<EditText>(R.id.edit_token)
        val editSerial = dialogView.findViewById<EditText>(R.id.edit_serial)
        val editLocation = dialogView.findViewById<EditText>(R.id.edit_location)
        val switchDarkMode = dialogView.findViewById<Switch>(R.id.switch_dark_mode)
        val btnSave = dialogView.findViewById<Button>(R.id.btn_save)
        val btnCancel = dialogView.findViewById<Button>(R.id.btn_cancel)

        editToken.setText(getToken())
        editSerial.setText(getSerial())
        editLocation.setText(getLocation())
        switchDarkMode.isChecked = prefs.getBoolean(KEY_DARK_MODE, false)

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(false)
            .create()

        btnSave.setOnClickListener {
            val token = editToken.text.toString().trim()
            val serial = editSerial.text.toString().trim()
            val location = editLocation.text.toString().trim().ifEmpty { DEFAULT_LOCATION }

            if (token.isEmpty() || serial.isEmpty()) {
                Toast.makeText(this, R.string.settings_error_empty, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val darkModeChanged = switchDarkMode.isChecked != prefs.getBoolean(KEY_DARK_MODE, false)
            prefs.edit().putBoolean(KEY_DARK_MODE, switchDarkMode.isChecked).apply()
            dialog.dismiss()

            saveSettings(token, serial, location) {
                if (darkModeChanged) {
                    applyDarkMode()
                    recreate()
                } else {
                    updateSunArc()
                    startDataRefresh()
                }
            }
        }

        btnCancel.setOnClickListener {
            if (getToken().isNotEmpty() && getSerial().isNotEmpty()) {
                dialog.dismiss()
                startDataRefresh()
            } else {
                Toast.makeText(this, R.string.settings_error_empty, Toast.LENGTH_SHORT).show()
            }
        }

        dialog.show()

        if (editToken.text.isEmpty()) {
            editToken.requestFocus()
        } else if (editSerial.text.isEmpty()) {
            editSerial.requestFocus()
        } else {
            btnSave.requestFocus()
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU ||
            (keyCode == KeyEvent.KEYCODE_DPAD_CENTER && event?.isLongPress == true)) {
            showSettingsDialog()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyLongPress(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
            showSettingsDialog()
            return true
        }
        return super.onKeyLongPress(keyCode, event)
    }

    private fun startDataRefresh() {
        refreshRunnable = object : Runnable {
            override fun run() {
                fetchData()
                handler.postDelayed(this, REFRESH_INTERVAL)
            }
        }
        handler.post(refreshRunnable!!)
    }

    private fun fetchData() {
        val token = getToken()
        val serial = getSerial()

        if (token.isEmpty() || serial.isEmpty()) {
            showSettingsDialog()
            return
        }

        thread {
            try {
                val url = URL("$API_URL?tokenId=$token&sn=$serial")
                val connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 15000
                connection.readTimeout = 15000

                val response = connection.inputStream.bufferedReader().readText()
                val json = JSONObject(response)

                handler.post {
                    if (json.optBoolean("success", false)) {
                        updateDashboard(json.getJSONObject("result"))
                        showDashboard()
                    } else {
                        showError(json.optString("exception", "Chyba API"))
                    }
                }
            } catch (e: Exception) {
                handler.post {
                    if (loadingView.visibility == View.VISIBLE) {
                        showError("Připojování...")
                    }
                }
            }
        }
    }

    private fun showDashboard() {
        loadingView.visibility = View.GONE
        dashboardView.visibility = View.VISIBLE
    }

    private fun showError(message: String) {
        loadingStatus.text = message
    }

    private fun updateDashboard(data: JSONObject) {
        // Solar power
        val acPower = maxOf(0, data.optInt("acpower", 0))

        // Yields
        val today = data.optDouble("yieldtoday", 0.0)
        val total = data.optDouble("yieldtotal", 0.0)
        yieldToday.text = String.format("%.1f kWh", today).replace('.', ',')
        yieldTotal.text = String.format("%.0f kWh", total)

        // Grid (positive = export/sell, negative = import/buy)
        val feedIn = data.optInt("feedinpower", 0)
        gridPower.text = formatPower(kotlin.math.abs(feedIn))
        when {
            feedIn > 0 -> {
                gridStatus.text = getString(R.string.selling)
                gridStatus.setTextColor(ContextCompat.getColor(this, R.color.status_ok))
            }
            feedIn < 0 -> {
                gridStatus.text = getString(R.string.buying)
                gridStatus.setTextColor(ContextCompat.getColor(this, R.color.status_warning))
            }
            else -> {
                gridStatus.text = "—"
                gridStatus.setTextColor(ContextCompat.getColor(this, R.color.text_hint))
            }
        }

        // Battery
        val soc = data.optInt("soc", 0)
        val batPwr = data.optInt("batPower", 0)
        batterySoc.text = "$soc%"
        batteryPower.text = when {
            batPwr > 0 -> "+${formatPower(batPwr)}"
            batPwr < 0 -> formatPower(batPwr)
            else -> "—"
        }

        // Consumption
        val cons = maxOf(0, acPower - feedIn - batPwr)
        consumption.text = formatPower(cons)

        // Time
        val time = data.optString("uploadTime", "").takeLast(8)
        lastUpdate.text = time

        // Inverter status
        val status = data.optString("inverterStatus", "").let {
            if (it == "null") "" else it
        }
        inverterStatusValue.text = getInverterStatusText(status)
        inverterStatusValue.setTextColor(ContextCompat.getColor(this, getInverterStatusColor(status)))

        // Update sun arc with power value
        updateSunArc()
        sunArcView.updatePower(formatPower(acPower))

        // Update appliance indicators based on current solar production
        applianceIndicators.updateAvailablePower(acPower)
    }

    private fun updateSunArc() {
        val position = SunCalculator.getSunPosition(getLatitude(), getLongitude())
        sunArcView.updateSunPosition(position)
    }

    private fun formatPower(watts: Int): String {
        return when {
            kotlin.math.abs(watts) >= 1000 -> String.format("%.1f kW", watts / 1000.0).replace('.', ',')
            else -> "$watts W"
        }
    }

    private fun getInverterStatusText(code: String): String {
        return when (code) {
            "100" -> "Čeká"
            "101" -> "Test"
            "102" -> "Normální"
            "103" -> "Porucha"
            "104" -> "Porucha!"
            "105" -> "Aktualizace"
            "107" -> "Off-grid"
            "109" -> "Spánek"
            "110" -> "Standby"
            "111" -> "PV buzení"
            "113" -> "Generátor"
            "131" -> "TOU vlastní"
            "132" -> "TOU nabíjení"
            "133" -> "TOU vybíjení"
            "150" -> "Vlastní spotř."
            "151" -> "Časový tarif"
            "152" -> "Záloha"
            "153" -> "Priorita výkup"
            else -> if (code.isEmpty()) "—" else "Kód $code"
        }
    }

    private fun getInverterStatusColor(code: String): Int {
        return when (code) {
            "102", "150", "151", "153" -> R.color.status_ok
            "103" -> R.color.status_warning
            "104" -> R.color.status_error
            "109", "110", "100" -> R.color.text_hint
            else -> R.color.text_primary
        }
    }

    private fun stopDataRefresh() {
        refreshRunnable?.let { handler.removeCallbacks(it) }
    }

    override fun onPause() {
        super.onPause()
        stopDataRefresh()
    }

    override fun onResume() {
        super.onResume()
        if (getToken().isNotEmpty() && getSerial().isNotEmpty()) {
            startDataRefresh()
        }
    }

    override fun onDestroy() {
        stopDataRefresh()
        super.onDestroy()
    }
}
