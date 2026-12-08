package com.pestbusterai.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import dji.open.pilot.client.manager.ServerState
import dji.v5.common.error.IDJIError
import dji.v5.common.register.DJISDKInitEvent
import dji.v5.manager.SDKManager
import dji.v5.manager.interfaces.SDKManagerCallback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// PBAI colors (same as the mockup)
private val Ground = Color(0xFFF5F6F1)
private val Ink = Color(0xFF16201A)
private val Muted = Color(0xFF5A665E)
private val Border = Color(0xFFDDE2DA)
private val Green = Color(0xFF1E6B45)
private val GreenLight = Color(0xFFE3EFE7)
private val GrayPill = Color(0xFFEDEFEA)
private val GrayText = Color(0xFF3F4A43)

class MainActivity : ComponentActivity() {
    private var sdkStatus by mutableStateOf("Starting…")
    private var droneStatus by mutableStateOf("Not connected")
    private var uploadStatus by mutableStateOf("")

    // Opens the phone's photo picker; uploads whatever you choose
    private val pickPhoto =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) uploadTestPhoto(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                HomeScreen(
                    sdkStatus = sdkStatus,
                    droneStatus = droneStatus,
                    uploadStatus = uploadStatus,
                    onGetPhotos = { /* Photos screen comes next */ },
                    onTestUpload = {
                        pickPhoto.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            }
        }
        startSdk()
    }

    override fun onResume() {
        super.onResume()
        if (SDKManager.getInstance().isRegistered) {
            sdkStatus = "Registered"
        }
    }

    private fun uploadTestPhoto(uri: Uri) {
        lifecycleScope.launch {
            uploadStatus = "Uploading…"
            try {
                val bytes = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                }
                val name = "phone-test-${System.currentTimeMillis()}.jpg"
                Uploader.upload(bytes, name, flightId = "test")
                uploadStatus = "Uploaded ✓ $name"
            } catch (e: Exception) {
                uploadStatus = "Failed: ${e.message}"
            }
        }
    }

    private fun startSdk() {
        SDKManager.getInstance().init(this, object : SDKManagerCallback {
            override fun onInitProcess(event: DJISDKInitEvent, totalProcess: Int) {
                if (!SDKManager.getInstance().isRegistered) {
                    runOnUiThread { sdkStatus = "Init: $event" }
                }
                if (event == DJISDKInitEvent.INITIALIZE_COMPLETE) {
                    SDKManager.getInstance().registerApp()
                }
            }
            override fun onRegisterSuccess() { runOnUiThread { sdkStatus = "Registered" } }
            override fun onRegisterFailure(error: IDJIError) {
                runOnUiThread { sdkStatus = "Failed: ${error.description()}" }
            }
            override fun onProductConnect(productId: Int) { runOnUiThread { droneStatus = "Connected" } }
            override fun onProductDisconnect(productId: Int) { runOnUiThread { droneStatus = "Not connected" } }
            override fun onProductChanged(productId: Int) {}
            override fun onDatabaseDownloadProgress(current: Long, total: Long) {}
            override fun onRemoteServerStateUpdated(serverState: ServerState?) {}
            override fun onRemoteServerCompatibleError(error: IDJIError?) {}
        })
    }
}

// ---------- Home screen design ----------

@Composable
fun HomeScreen(
    sdkStatus: String,
    droneStatus: String,
    uploadStatus: String,
    onGetPhotos: () -> Unit,
    onTestUpload: () -> Unit
) {
    val connected = droneStatus == "Connected"
    Column(
        Modifier
            .fillMaxSize()
            .background(Ground)
            .systemBarsPadding()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text("PESTBUSTERAI", color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp)
            Text("Field check", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
        }

        InfoCard("STATUS") {
            StatusRow("DJI SDK", "App key", sdkStatus, good = sdkStatus == "Registered")
            StatusRow("Drone", "DJI Mini 3", droneStatus, good = connected)
        }

        InfoCard("LAST FLIGHT") {
            Text("[Vineyard name]", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Text("[Date] · [#] photos on drone", color = Muted, fontSize = 14.sp)
        }

        Spacer(Modifier.weight(1f))

        // Temporary test button: upload a photo from the phone to raw/test/
        OutlinedButton(
            onClick = onTestUpload,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Test upload to cloud", color = Ink, fontWeight = FontWeight.SemiBold)
        }
        if (uploadStatus.isNotEmpty()) {
            Text(uploadStatus, color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }

        Button(
            onClick = onGetPhotos,
            enabled = connected,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Green)
        ) {
            Text("Get photos from drone", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(
            "Plug your phone into the controller and turn on the drone first.",
            color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun InfoCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color.White, RoundedCornerShape(16.dp))
            .border(1.dp, Border, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(title, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.7.sp)
        content()
    }
}

@Composable
private fun StatusRow(label: String, detail: String, status: String, good: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(if (good) Green else Color(0xFFB8BFB6), CircleShape))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(detail, color = Muted, fontSize = 13.sp)
        }
        Text(
            status,
            color = if (good) Green else GrayText,
            fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .background(if (good) GreenLight else GrayPill, RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}