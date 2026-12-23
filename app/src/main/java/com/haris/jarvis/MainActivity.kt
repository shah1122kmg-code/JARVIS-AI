package com.haris.jarvis

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.CalendarContract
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
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale("ur", "PK"))
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.language = Locale.ENGLISH
            }
        }
    }

    private fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis")
    }

    private fun openApp(packageName: String, label: String): String {
        return try {
            val launch = packageManager.getLaunchIntentForPackage(packageName)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(launch)
                "$label khol raha hoon."
            } else "$label phone mein install nahi hai."
        } catch (_: Exception) { "$label open nahi ho saka." }
    }

    private fun openIntent(intent: Intent, success: String): String {
        return try {
            startActivity(intent)
            success
        } catch (_: ActivityNotFoundException) {
            "Is kaam ke liye phone mein compatible app nahi mili."
        } catch (_: Exception) { "Yeh action abhi perform nahi ho saka." }
    }

    private fun handleCommand(command: String): String {
        val q = command.lowercase(Locale.ROOT).trim()
        val number = Regex("""\+?[0-9][0-9\s-]{6,}""").find(q)?.value?.replace(Regex("\\s|-"), "")
        if (("call" in q || "phone karo" in q || "call karo" in q) && number != null)
            return openIntent(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")), "Dialer khol raha hoon. Call karne se pehle number check kar lena.")
        return when {
            listOf("wifi", "wi-fi", "internet", "wi fi").any { it in q } -> openIntent(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY), "Internet aur Wi-Fi panel khol raha hoon.")
            "bluetooth" in q -> openIntent(Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "Bluetooth settings khol raha hoon.")
            listOf("mobile data", "sim settings", "mobile network", "network settings").any { it in q } -> openIntent(Intent(Settings.ACTION_WIRELESS_SETTINGS), "Mobile network settings khol raha hoon. Android kuch toggles ko yahan manually change karwata hai.")
            listOf("volume", "sound settings", "awaaz settings").any { it in q } -> openIntent(Intent(Settings.ACTION_SOUND_SETTINGS), "Sound settings khol raha hoon.")
            listOf("display settings", "brightness settings", "screen settings").any { it in q } -> openIntent(Intent(Settings.ACTION_DISPLAY_SETTINGS), "Display settings khol raha hoon.")
            listOf("location settings", "gps settings").any { it in q } -> openIntent(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS), "Location settings khol raha hoon.")
            listOf("settings", "phone settings").any { it == q || q.endsWith(" settings kholo") } -> openIntent(Intent(Settings.ACTION_SETTINGS), "Phone settings khol raha hoon.")
            listOf("whatsapp kholo", "open whatsapp", "whatsapp open").any { it in q } -> openApp("com.whatsapp", "WhatsApp")
            listOf("youtube kholo", "open youtube", "youtube open").any { it in q } -> openApp("com.google.android.youtube", "YouTube")
            listOf("chrome kholo", "open chrome", "chrome open", "browser kholo").any { it in q } -> openApp("com.android.chrome", "Chrome")
            listOf("maps kholo", "google maps", "open maps").any { it in q } -> openApp("com.google.android.apps.maps", "Google Maps")
            listOf("camera kholo", "open camera", "camera open").any { it in q } -> openIntent(Intent("android.media.action.IMAGE_CAPTURE"), "Camera khol raha hoon.")
            listOf("gallery kholo", "open gallery", "photos kholo").any { it in q } -> openIntent(Intent(Intent.ACTION_VIEW).setType("image/*"), "Gallery khol raha hoon.")
            listOf("phone kholo", "dialer kholo", "open phone").any { it in q } -> openIntent(Intent(Intent.ACTION_DIAL), "Phone dialer khol raha hoon.")
            listOf("messages kholo", "sms kholo", "open messages").any { it in q } -> openIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING), "Messages app khol raha hoon.")
            listOf("contacts kholo", "open contacts").any { it in q } -> openIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CONTACTS), "Contacts khol raha hoon.")
            listOf("clock kholo", "open clock", "alarm kholo").any { it in q } -> openIntent(Intent(AlarmClock.ACTION_SHOW_ALARMS), "Clock aur alarms khol raha hoon.")
            listOf("calendar kholo", "open calendar").any { it in q } -> openIntent(Intent(Intent.ACTION_VIEW).setData(CalendarContract.CONTENT_URI), "Calendar khol raha hoon.")
            "time" in q || "waqt" in q || "kitne baje" in q -> "Abhi waqt " + SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date()) + " hai."
            "date" in q || "tareekh" in q || "aaj ki date" in q -> "Aaj " + SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date()) + " hai."
            listOf("help", "commands", "kya kar sakte ho", "madad").any { it in q } -> "Main apps khol sakta hoon, Wi-Fi aur phone settings dikha sakta hoon, dialer khol sakta hoon, aur waqt aur tareekh bata sakta hoon."
            else -> "Yeh command abhi samajh nahi aayi. WhatsApp, YouTube, Chrome, Camera, Maps, Wi-Fi, Bluetooth, Settings, Phone, time ya date try karein."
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
    var status by remember { mutableStateOf("Ready — command bolne ke liye mic dabayein.") }
    var wakeEnabled by remember { mutableStateOf(false) }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val service = Intent(context, WakeWordService::class.java).setAction(WakeWordService.ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(service) else context.startService(service)
            wakeEnabled = true
            status = "Background wake-word ON. Notification mein JARVIS active rahega."
        } else {
            status = "Microphone permission ke baghair wake-word nahi chal sakta."
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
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
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF07111D), Color(0xFF102B3A)))).padding(24.dp)) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("J.A.R.V.I.S", color = Color(0xFF55E6F2), fontSize = 30.sp)
                    Text("PERSONAL VOICE ASSISTANT", color = Color.LightGray, fontSize = 11.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(190.dp).background(Brush.radialGradient(listOf(Color(0xFF17677A), Color(0xFF0B1B2B))), CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Mic, contentDescription = "Microphone", tint = Color(0xFF75F4FF), modifier = Modifier.size(76.dp))
                    }
                    Spacer(Modifier.height(26.dp))
                    Text(heard, color = Color.White, fontSize = 18.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(status, color = Color(0xFF8ADCE5), fontSize = 14.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Button(onClick = {
                        if (wakeEnabled) {
                            context.stopService(Intent(context, WakeWordService::class.java))
                            wakeEnabled = false
                            status = "Background wake-word OFF."
                        } else {
                            micPermission.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().height(52.dp)) {
                        Text(if (wakeEnabled) "STOP BACKGROUND JARVIS" else "START BACKGROUND JARVIS")
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ur-PK")
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ur-PK")
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "JARVIS ko command dein")
                        }
                        try { speechLauncher.launch(intent) } catch (_: Exception) { status = "Speech service available nahi hai." }
                    }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                        Icon(Icons.Default.Mic, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text("TAP TO TALK")
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Wake phrase: Hey JARVIS • Try: WhatsApp kholo • Wi-Fi settings • time batao", color = Color.Gray, fontSize = 10.sp)
                }
            }
        }
    }
}
