package com.iamathuls.bonvoyage

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private val Navy = Color(0xFF0B1724)
private val Panel = Color(0xFF14283A)
private val Muted = Color(0xFFB7C8D8)
private val Cyan = Color(0xFF59C8E8)

private data class VesselSnapshot(
    val name: String = "",
    val latitude: String = "",
    val longitude: String = "",
    val speed: String = "",
    val course: String = "",
    val status: String = "",
    val destination: String = "",
    val eta: String = "",
    val reportTime: String = "",
    val fetchedTime: String = "",
    val lastPort: String = "",
    val lastPortEvent: String = "",
    val lastPortTimestamp: String = "",
    val lastPortFetchedAt: Long = 0L,
    val warning: String = ""
) {
    fun toJson() = JSONObject().apply {
        put("name", name); put("latitude", latitude); put("longitude", longitude)
        put("speed", speed); put("course", course); put("status", status)
        put("destination", destination); put("eta", eta); put("reportTime", reportTime)
        put("fetchedTime", fetchedTime); put("lastPort", lastPort)
        put("lastPortEvent", lastPortEvent); put("lastPortTimestamp", lastPortTimestamp)
        put("lastPortFetchedAt", lastPortFetchedAt)
    }

    companion object {
        fun fromJson(json: JSONObject) = VesselSnapshot(
            name = json.optString("name"), latitude = json.optString("latitude"),
            longitude = json.optString("longitude"), speed = json.optString("speed"),
            course = json.optString("course"), status = json.optString("status"),
            destination = json.optString("destination"), eta = json.optString("eta"),
            reportTime = json.optString("reportTime"), fetchedTime = json.optString("fetchedTime"),
            lastPort = json.optString("lastPort"), lastPortEvent = json.optString("lastPortEvent"),
            lastPortTimestamp = json.optString("lastPortTimestamp"), lastPortFetchedAt = json.optLong("lastPortFetchedAt")
        )
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { BonVoyageDashboard() } }
    }
}

@Composable
private fun BonVoyageDashboard() {
    val context = LocalContext.current
    val securePrefs = remember(context) { runCatching { createSecurePreferences(context) }.getOrNull() }
    val scope = rememberCoroutineScope()
    var showSettings by remember { mutableStateOf(false) }
    var imo by remember { mutableStateOf(securePrefs?.getString("vessel_imo", "") ?: "") }
    var configuredImo by remember { mutableStateOf(imo) }
    var apiKey by remember { mutableStateOf(securePrefs?.getString("vessel_api_key", "") ?: "") }
    var configuredApiKey by remember { mutableStateOf(apiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var settingsError by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var shipImageUrl by remember { mutableStateOf(if (securePrefs?.getString("ship_image_imo", "") == imo) securePrefs?.getString("ship_image_url", "").orEmpty() else "") }
    var shipImageCredit by remember { mutableStateOf(if (securePrefs?.getString("ship_image_imo", "") == imo) securePrefs?.getString("ship_image_credit", "").orEmpty() else "") }
    var shipImagePageUrl by remember { mutableStateOf(if (securePrefs?.getString("ship_image_imo", "") == imo) securePrefs?.getString("ship_image_page_url", "").orEmpty() else "") }
    var imageLookupInProgress by remember { mutableStateOf(false) }
    var snapshot by remember {
        mutableStateOf(runCatching {
            securePrefs?.getString("last_vessel_snapshot", null)?.let { VesselSnapshot.fromJson(JSONObject(it)) }
        }.getOrNull())
    }

    fun searchAndCacheVesselImage(vesselImo: String, vesselName: String) {
        val cachedImo = securePrefs?.getString("ship_image_imo", "").orEmpty()
        val cachedUrl = securePrefs?.getString("ship_image_url", "").orEmpty()
        if (cachedImo == vesselImo && cachedUrl.isNotBlank()) return
        if (imageLookupInProgress || vesselName.isBlank()) return
        scope.launch {
            imageLookupInProgress = true
            val found = withContext(Dispatchers.IO) {
                runCatching { findVesselImage(vesselImo, vesselName) }.getOrNull()
            }
            if (configuredImo == vesselImo) {
                if (found != null) {
                    shipImageUrl = found.imageUrl
                    shipImageCredit = found.credit
                    shipImagePageUrl = found.pageUrl
                    securePrefs?.edit()
                        ?.putString("ship_image_imo", vesselImo)
                        ?.putString("ship_image_url", found.imageUrl)
                        ?.putString("ship_image_credit", found.credit)
                        ?.putString("ship_image_page_url", found.pageUrl)
                        ?.apply()
                } else {
                    shipImageUrl = ""
                    shipImageCredit = ""
                    shipImagePageUrl = ""
                    securePrefs?.edit()
                        ?.remove("ship_image_imo")?.remove("ship_image_url")
                        ?.remove("ship_image_credit")?.remove("ship_image_page_url")?.apply()
                }
            }
            imageLookupInProgress = false
        }
    }

    fun refreshVessel() {
        if (loading) return
        val key = configuredApiKey.trim()
        val vesselImo = configuredImo.trim()
        if (key.isBlank() || vesselImo.length != 7) {
            message = "Add your IMO and VesselAPI key in Settings."
            return
        }
        val previousSnapshot = snapshot
        val previousLastPortImo = securePrefs?.getString("last_port_imo", "").orEmpty()
        scope.launch {
            loading = true
            message = "Contacting VesselAPI…"
            try {
                val refreshResult = withContext(Dispatchers.IO) {
                    val position = fetchVesselPosition(vesselImo, key)
                    val previous = previousSnapshot
                    val sameVessel = previousLastPortImo == vesselImo
                    val now = System.currentTimeMillis()
                    val refreshLastPort = !sameVessel || previous == null || now - previous.lastPortFetchedAt >= 24L * 60L * 60L * 1000L
                    if (refreshLastPort) {
                        val portEvent = runCatching { fetchLastPortEvent(vesselImo, key) }.getOrNull()
                        if (portEvent != null) {
                            position.copy(
                                lastPort = portEvent.port,
                                lastPortEvent = portEvent.event,
                                lastPortTimestamp = portEvent.timestamp,
                                lastPortFetchedAt = now
                            ) to true
                        } else {
                            position.copy(
                                lastPort = if (sameVessel) previous?.lastPort.orEmpty() else "",
                                lastPortEvent = if (sameVessel) previous?.lastPortEvent.orEmpty() else "",
                                lastPortTimestamp = if (sameVessel) previous?.lastPortTimestamp.orEmpty() else "",
                                lastPortFetchedAt = if (sameVessel) previous?.lastPortFetchedAt ?: 0L else 0L
                            ) to false
                        }
                    } else {
                        position.copy(
                            lastPort = previous?.lastPort.orEmpty(),
                            lastPortEvent = previous?.lastPortEvent.orEmpty(),
                            lastPortTimestamp = previous?.lastPortTimestamp.orEmpty(),
                            lastPortFetchedAt = previous?.lastPortFetchedAt ?: 0L
                        ) to false
                    }
                }
                val result = refreshResult.first
                if (refreshResult.second) securePrefs?.edit()?.putString("last_port_imo", vesselImo)?.apply()
                snapshot = result
                searchAndCacheVesselImage(vesselImo, result.name)
                securePrefs?.edit()?.putString("last_vessel_snapshot", result.toJson().toString())?.apply()
                message = "Updated from VesselAPI"
            } catch (e: Exception) {
                message = e.message ?: "Could not retrieve vessel data."
            } finally {
                loading = false
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Navy) {
        Column(modifier = Modifier.fillMaxSize().padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(if (snapshot?.name?.isNotBlank() == true) snapshot!!.name else "BONVOYAGE", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text(if (configuredImo.isBlank()) "Your voyage, at a glance" else "IMO $configuredImo  •  AIS VESSEL TRACKING", color = Muted, fontSize = 14.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (loading) CircularProgressIndicator(modifier = Modifier.width(24.dp).height(24.dp), color = Cyan, strokeWidth = 2.dp)
                    IconButton(onClick = { refreshVessel() }, enabled = !loading) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh vessel data", tint = Color.White)
                    }
                    IconButton(onClick = {
                        imo = configuredImo; apiKey = configuredApiKey
                        settingsError = ""; showSettings = true
                    }) { Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White) }
                }
            }

            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(22.dp))
            ) {
                if (shipImageUrl.isNotBlank()) {
                    AsyncImage(
                        model = shipImageUrl,
                        contentDescription = snapshot?.name?.let { "$it vessel photograph" } ?: "Vessel photograph",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                Box(Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color(0xCC0B1724), Color(0xB30B1724), Color(0xE60B1724)))
                ))
                Column(Modifier.fillMaxSize().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(if (snapshot == null) "VESSEL TRACKING" else "LATEST POSITION", color = Cyan, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = snapshot?.let { vesselMovementText(it.status, displayDestination(it.destination), it.lastPort) }
                            ?: if (configuredImo.isBlank()) "Vessel not configured" else "Ready to connect",
                        color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = snapshot?.takeIf { !isBerthedStatus(it.status) }?.eta?.takeIf(String::isNotBlank)?.let { "Arriving: ${formatEtaDate(it)}" }
                            ?: if (snapshot?.let { isBerthedStatus(it.status) } == true) "" else "Arrival date unavailable",
                        color = Color.White, fontSize = 18.sp, textAlign = TextAlign.Center
                    )
                    if (message.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(message, color = if (message.startsWith("Updated")) Cyan else Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
                    }
                    if (snapshot?.warning?.isNotBlank() == true) {
                        Text(snapshot!!.warning, color = Color(0xFFFFCC80), fontSize = 12.sp)
                    }
                }
                if (shipImageCredit.isNotBlank()) {
                    Text(
                        text = "Photo: $shipImageCredit · Wikimedia Commons",
                        modifier = Modifier.align(Alignment.BottomStart).padding(12.dp).clickable {
                            if (shipImagePageUrl.isNotBlank()) {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(shipImagePageUrl))) }
                            }
                        },
                        color = Color.White.copy(alpha = 0.82f),
                        fontSize = 10.sp
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                PortCard(
                    "LAST PORT", snapshot?.lastPort?.ifBlank { "Not reported" } ?: "Awaiting data",
                    listOfNotNull(
                        snapshot?.lastPortEvent?.takeIf(String::isNotBlank),
                        snapshot?.lastPortTimestamp?.takeIf(String::isNotBlank)
                    ).joinToString(" • ").ifBlank { "Port call data" }, Modifier.weight(1f)
                )
                Column(Modifier.weight(1.15f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("VESSEL STATUS", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Spacer(Modifier.height(5.dp))
                    Text(snapshot?.status?.ifBlank { "UNKNOWN" } ?: "AWAITING AIS", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(4.dp))
                    Text(snapshot?.speed?.takeIf(String::isNotBlank)?.let { "Speed: ${formatSpeed(it)}" } ?: "Speed: unavailable", color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(7.dp))
                    Text("Source: VesselAPI", color = Muted, fontSize = 11.sp)
                    Text("Voyage progress unavailable", color = Muted, fontSize = 11.sp)
                }
                PortCard("NEXT PORT", snapshot?.destination?.takeIf(String::isNotBlank)?.let { displayDestination(it) } ?: "Awaiting data", snapshot?.eta?.takeIf(String::isNotBlank)?.let { "Arriving ${formatEtaDate(it)}" } ?: "Arrival date unavailable", Modifier.weight(1f), true)
            }
        }
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false }, containerColor = Panel,
            title = { Text("Vessel settings", color = Color.White) },
            text = {
                Column {
                    Text("Vessel identity and VesselAPI credentials. Your API key remains stored securely on this tablet.", color = Muted)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(value = imo, onValueChange = { imo = it.filter(Char::isDigit).take(7) }, label = { Text("Vessel IMO number") }, singleLine = true)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(value = apiKey, onValueChange = { apiKey = it }, label = { Text("VesselAPI API key") }, singleLine = true, visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(), trailingIcon = { TextButton(onClick = { showApiKey = !showApiKey }) { Text(if (showApiKey) "Hide" else "Show", color = Cyan) } })
                    Spacer(Modifier.height(6.dp))
                    Text(if (configuredApiKey.isNotBlank()) "API key saved on this tablet" else "No API key saved yet", color = Muted, fontSize = 12.sp)
                    if (settingsError.isNotBlank()) Text(settingsError, color = Color(0xFFFF8A80), fontSize = 12.sp)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val saved = runCatching {
                        val prefs = securePrefs ?: createSecurePreferences(context)
                        prefs.edit().putString("vessel_imo", imo).putString("vessel_api_key", apiKey.trim()).commit()
                    }.getOrDefault(false)
                    if (saved) {
                        val imoChanged = configuredImo != imo
                        configuredImo = imo; configuredApiKey = apiKey.trim()
                        if (imoChanged) {
                            shipImageUrl = ""; shipImageCredit = ""; shipImagePageUrl = ""
                            securePrefs?.edit()?.remove("ship_image_imo")?.remove("ship_image_url")
                                ?.remove("ship_image_credit")?.remove("ship_image_page_url")?.apply()
                        }
                        settingsError = ""; showSettings = false
                        message = "Settings saved. Tap refresh to load AIS data."
                    } else settingsError = "Could not securely save settings. Please try again."
                }, enabled = imo.length == 7, colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Navy)) { Text("Save settings") }
            },
            dismissButton = { TextButton(onClick = { showSettings = false }) { Text("Cancel", color = Muted) } }
        )
    }
}

private fun vesselMovementText(status: String, destination: String, lastPort: String): String {
    val movement = when (status.lowercase()) {
        "under way", "en route" -> "En route"
        "at anchor", "anchored" -> "Anchored"
        "moored", "berthed" -> if (lastPort.isNotBlank()) "Berthed at $lastPort" else "Berthed at port"
        else -> status.ifBlank { "Position status unavailable" }
    }
    return if (movement == "En route" && destination.isNotBlank()) "$movement to $destination" else movement
}

private fun isBerthedStatus(status: String): Boolean =
    status.trim().equals("berthed", ignoreCase = true) || status.trim().equals("moored", ignoreCase = true)

private fun displayDestination(value: String): String = when (value.trim().uppercase()) {
    "CAMTR" -> "Montreal, Canada"
    else -> value
}

private fun formatSpeed(value: String): String {
    val speed = value.toDoubleOrNull() ?: return "$value kn"
    return String.format(java.util.Locale.getDefault(), "%.1f kn", speed)
}

private fun formatEtaDate(value: String): String {
    val datePart = value.trim().take(10)
    return runCatching {
        java.time.LocalDate.parse(datePart).format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy", java.util.Locale.getDefault()))
    }.getOrDefault(datePart.ifBlank { value })
}

private data class VesselLastPort(val port: String, val event: String, val timestamp: String)

private fun fetchLastPortEvent(imo: String, apiKey: String): VesselLastPort {
    val encodedImo = URLEncoder.encode(imo, "UTF-8")
    val url = URL("https://api.vesselapi.com/v1/portevents/vessel/$encodedImo/last?filter.idType=imo")
    val connection = (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 15000
        readTimeout = 20000
        setRequestProperty("Authorization", "Bearer $apiKey")
        setRequestProperty("Accept", "application/json")
    }
    try {
        val code = connection.responseCode
        if (code == 404) return VesselLastPort("", "", "")
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) throw IllegalStateException("Last port lookup failed (HTTP $code).")
        val event = JSONObject(body).optJSONObject("portEvent")
            ?: return VesselLastPort("", "", "")
        val port = event.optJSONObject("port")
        return VesselLastPort(
            port = port?.optString("name")?.takeIf { !it.isNullOrBlank() }.orEmpty(),
            event = event.optString("event"),
            timestamp = event.optString("timestamp")
        )
    } finally {
        connection.disconnect()
    }
}

private fun fetchVesselPosition(imo: String, apiKey: String): VesselSnapshot {
    val encodedImo = URLEncoder.encode(imo, "UTF-8")
    val url = URL("https://api.vesselapi.com/v1/vessel/$encodedImo/position?filter.idType=imo")
    val connection = (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 15000
        readTimeout = 20000
        setRequestProperty("Authorization", "Bearer $apiKey")
        setRequestProperty("Accept", "application/json")
    }
    try {
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) {
            val apiMessage = runCatching {
                val error = JSONObject(body).optJSONObject("error")
                error?.optString("message")?.takeIf(String::isNotBlank)
            }.getOrNull()
            throw IllegalStateException(when (code) {
                401 -> "VesselAPI rejected the key. Check or replace it in Settings."
                403 -> "VesselAPI access is forbidden for this key or plan."
                404 -> "No AIS position found within VesselAPI's 80-hour position window."
                429 -> "VesselAPI quota or rate limit reached. Please wait for the limit to reset."
                else -> apiMessage ?: "VesselAPI request failed (HTTP $code)."
            })
        }
        val root = JSONObject(body)
        val position = root.optJSONObject("vesselPosition") ?: throw IllegalStateException("VesselAPI returned no vesselPosition data.")
        val eta = root.optJSONObject("vesselEta")
        val vessel = root.optJSONObject("vessel")
        val navStatus = when (position.optInt("nav_status", -1)) {
            0 -> "En route"
            1 -> "Anchored"
            5 -> "Berthed"
            2 -> "Not under command"
            3 -> "Restricted manoeuvrability"
            4 -> "Constrained by draught"
            6 -> "Aground"
            7 -> "Fishing"
            8 -> "Under way (sailing)"
            else -> ""
        }
        val fetched = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'local'", java.util.Locale.getDefault()).format(java.util.Date())
        val warning = if (position.optBoolean("suspected_glitch", false)) "Warning: VesselAPI flagged this position as potentially unreliable." else ""
        return VesselSnapshot(
            name = vessel?.optString("name")?.takeIf { !it.isNullOrBlank() } ?: position.optString("vessel_name"),
            latitude = position.opt("latitude").takeUnless { it == null || it == JSONObject.NULL }?.toString().orEmpty(),
            longitude = position.opt("longitude").takeUnless { it == null || it == JSONObject.NULL }?.toString().orEmpty(),
            speed = position.opt("sog").takeUnless { it == null || it == JSONObject.NULL }?.toString().orEmpty(),
            course = position.opt("cog").takeUnless { it == null || it == JSONObject.NULL }?.toString().orEmpty(),
            status = navStatus,
            destination = eta?.optString("destination")?.takeIf { !it.isNullOrBlank() }.orEmpty(),
            eta = eta?.optString("eta")?.takeIf { !it.isNullOrBlank() }.orEmpty(),
            reportTime = position.optString("timestamp"),
            fetchedTime = fetched,
            warning = warning
        )
    } finally {
        connection.disconnect()
    }
}

private fun createSecurePreferences(context: Context) = EncryptedSharedPreferences.create(
    context, "bonvoyage_secure_settings",
    MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
)

@Composable
private fun PortCard(title: String, port: String, detail: String, modifier: Modifier = Modifier, alignEnd: Boolean = false) {
    Column(
        modifier = modifier.background(Panel, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
    ) {
        Text(title, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        Spacer(Modifier.height(5.dp))
        Text(port, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(detail, color = Muted, fontSize = 12.sp)
    }
}
