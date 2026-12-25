package com.iamathuls.bonvoyage

import android.os.Bundle
import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Navy = Color(0xFF0B1724)
private val Panel = Color(0xFF14283A)
private val Muted = Color(0xFFB7C8D8)
private val Cyan = Color(0xFF59C8E8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                BonVoyageDashboard()
            }
        }
    }
}

@Composable
private fun BonVoyageDashboard() {
    val context = LocalContext.current
    val securePrefs = remember(context) { runCatching { createSecurePreferences(context) }.getOrNull() }
    var showSettings by remember { mutableStateOf(false) }
    var imo by remember { mutableStateOf(securePrefs?.getString("vessel_imo", "") ?: "") }
    var configuredImo by remember { mutableStateOf(securePrefs?.getString("vessel_imo", "") ?: "") }
    var apiKey by remember { mutableStateOf(securePrefs?.getString("vessel_api_key", "") ?: "") }
    var configuredApiKey by remember { mutableStateOf(securePrefs?.getString("vessel_api_key", "") ?: "") }
    var showApiKey by remember { mutableStateOf(false) }
    var settingsError by remember { mutableStateOf("") }

    Surface(modifier = Modifier.fillMaxSize(), color = Navy) {
        Column(modifier = Modifier.fillMaxSize().padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = if (configuredImo.isBlank()) "BONVOYAGE" else "VESSEL TRACKER",
                        color = Color.White,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                    Text(
                        text = if (configuredImo.isBlank()) "Your voyage, at a glance" else "IMO $configuredImo",
                        color = Muted,
                        fontSize = 14.sp
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { /* AIS refresh will be connected in a later stage. */ }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Color.White)
                    }
                    IconButton(onClick = {
                        imo = configuredImo
                        apiKey = configuredApiKey
                        settingsError = ""
                        showSettings = true
                    }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF203B50), Color(0xFF102337), Color(0xFF0D1D2D))
                        ),
                        RoundedCornerShape(22.dp)
                    )
                    .padding(22.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = if (configuredImo.isBlank()) "VESSEL NOT CONFIGURED" else "VESSEL PROFILE SAVED",
                        color = Cyan,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (configuredImo.isBlank()) "Add an IMO number in Settings" else "Vessel lookup will be connected next",
                        color = Color.White,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Ship photograph and live voyage information will appear here.",
                        color = Muted,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PortCard(
                    title = "LAST PORT",
                    port = "Awaiting data",
                    detail = "Departure not available",
                    modifier = Modifier.weight(1f)
                )
                Column(
                    modifier = Modifier.weight(1.15f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("VESSEL STATUS", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Spacer(Modifier.height(5.dp))
                    Text("AWAITING AIS DATA", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Box(
                        Modifier.fillMaxWidth().height(7.dp)
                            .background(Color(0xFF34495B), RoundedCornerShape(50))
                    )
                    Spacer(Modifier.height(5.dp))
                    Text("Voyage progress unavailable", color = Muted, fontSize = 11.sp)
                }
                PortCard(
                    title = "NEXT PORT",
                    port = "Awaiting data",
                    detail = "ETA not available",
                    modifier = Modifier.weight(1f),
                    alignEnd = true
                )
            }
        }
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            containerColor = Panel,
            title = { Text("Vessel settings", color = Color.White) },
            text = {
                Column {
                    Text("Vessel identity and VesselAPI credentials. Update the API key here whenever it expires.", color = Muted)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(value = imo, onValueChange = { value -> imo = value.filter(Char::isDigit).take(7) }, label = { Text("Vessel IMO number") }, singleLine = true)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(value = apiKey, onValueChange = { apiKey = it }, label = { Text("VesselAPI API key") }, singleLine = true, visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(), trailingIcon = { TextButton(onClick = { showApiKey = !showApiKey }) { Text(if (showApiKey) "Hide" else "Show", color = Cyan) } })
                    Spacer(Modifier.height(6.dp))
                    Text(if (configuredApiKey.isNotBlank()) "API key saved on this tablet" else "No API key saved yet", color = Muted, fontSize = 12.sp)
                    if (settingsError.isNotBlank()) { Text(settingsError, color = Color(0xFFFF8A80), fontSize = 12.sp) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val saved = runCatching { val prefs = securePrefs ?: createSecurePreferences(context); prefs.edit().putString("vessel_imo", imo).putString("vessel_api_key", apiKey.trim()).commit() }.getOrDefault(false)
                        if (saved) { configuredImo = imo; configuredApiKey = apiKey.trim(); settingsError = ""; showSettings = false } else { settingsError = "Could not securely save settings. Please try again." }
                    },
                    enabled = imo.length == 7,
                    colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Navy)
                ) { Text("Save IMO") }
            },
            dismissButton = {
                TextButton(onClick = { showSettings = false }) {
                    Text("Cancel", color = Muted)
                }
            }
        )
    }
}

private fun createSecurePreferences(context: Context) = EncryptedSharedPreferences.create(context, "bonvoyage_secure_settings", MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(), EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV, EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)

@Composable
private fun PortCard(
    title: String,
    port: String,
    detail: String,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = false
) {
    Column(
        modifier = modifier
            .background(Panel, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
    ) {
        Text(title, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        Spacer(Modifier.height(5.dp))
        Text(port, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(detail, color = Muted, fontSize = 12.sp)
    }
}
