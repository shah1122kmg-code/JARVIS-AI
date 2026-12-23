package com.haris.jarvis

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        setContent { JarvisScreen(::speak, ::handleCommand) }
    }
    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts?.language = Locale("ur", "PK")
    }
    private fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis")
    }
    private fun handleCommand(command: String): String {
        val q = command.lowercase(Locale.ROOT)
        return when {
            "wifi" in q || "wi-fi" in q || "internet" in q -> {
                startActivity(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
                "Internet settings khol raha hoon."
            }
            "bluetooth" in q -> {
                startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                "Bluetooth settings khol raha hoon."
            }
            "mobile data" in q || "network" in q || "sim" in q -> {
                startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                "Network settings khol raha hoon."
            }
            "settings" in q -> {
                startActivity(Intent(Settings.ACTION_SETTINGS))
                "Phone settings khol raha hoon."
            }
            "time" in q || "waqt" in q -> {
                "Abhi waqt " + SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date()) + " hai."
            }
            else -> "Abhi basic commands available hain: Wi-Fi, Bluetooth, network, settings aur time."
        }
    }
    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun JarvisScreen(speak: (String) -> Unit, handle: (String) -> String) {
    val context = LocalContext.current
    var heard by remember { mutableStateOf("Assalam-o-alaikum! Main JARVIS hoon.") }
    var status by remember { mutableStateOf("Ready") }
    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val phrase = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (phrase != null) {
            heard = phrase
            val reply = handle(phrase)
            status = reply
            speak(reply)
        } else {
            status = "Awaaz samajh nahi aayi. Dobara try karein."
            speak(status)
        }
    }
    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF35D6E8))) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF07111D), Color(0xFF102B3A)))
            ).padding(24.dp)
        ) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("J.A.R.V.I.S", color = Color(0xFF55E6F2), fontSize = 30.sp)
                    Text("PERSONAL AI ASSISTANT", color = Color.LightGray, fontSize = 11.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(190.dp).background(
                        Brush.radialGradient(listOf(Color(0xFF17677A), Color(0xFF0B1B2B))), CircleShape
                    ), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Mic, contentDescription = "Microphone",
                            tint = Color(0xFF75F4FF), modifier = Modifier.size(76.dp))
                    }
                    Spacer(Modifier.height(26.dp))
                    Text(heard, color = Color.White, fontSize = 18.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(status, color = Color(0xFF8ADCE5), fontSize = 14.sp)
                }
                Button(onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ur-PK")
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "JARVIS ko command dein")
                    }
                    try { speechLauncher.launch(intent) }
                    catch (_: Exception) { status = "Speech service available nahi hai." }
                }, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    Icon(Icons.Default.Mic, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text("TAP TO TALK")
                }
                Text("Voice recognition phone ki speech service par depend karti hai.",
                    color = Color.Gray, fontSize = 10.sp)
            }
        }
    }
}
