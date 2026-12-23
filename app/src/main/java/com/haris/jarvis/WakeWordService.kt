package com.haris.jarvis

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class WakeWordService : Service(), RecognitionListener, TextToSpeech.OnInitListener {
    companion object {
        const val ACTION_START = "com.haris.jarvis.START_WAKE"
        private const val CHANNEL_ID = "jarvis_wake_channel"
        private const val NOTIFICATION_ID = 4107
        private const val COMMAND_TIMEOUT_MS = 9000L
    }

    private enum class ListenMode { WAKE, COMMAND }

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var listening = false
    private var mode = ListenMode.WAKE
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var switchingMode = false

    override fun onCreate() {
        super.onCreate()
        createChannel()
        tts = TextToSpeech(this, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            val result = tts?.setLanguage(Locale("ur", "PK"))
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.language = Locale.ENGLISH
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != ACTION_START) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(NOTIFICATION_ID, buildNotification("Wake phrase ke liye sun raha hoon"))
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            updateNotification("Is phone par speech recognition available nahi")
            stopSelf()
            return START_NOT_STICKY
        }
        mode = ListenMode.WAKE
        startRecognition()
        return START_STICKY
    }

    private fun startRecognition() {
        if (listening) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return
        try {
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(this).also {
                it.setRecognitionListener(this)
            }
            val commandMode = mode == ListenMode.COMMAND
            val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (commandMode) "ur-PK" else "en-US")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, if (commandMode) "ur-PK" else "en-US")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            }
            listening = true
            recognizer?.startListening(speechIntent)
            if (commandMode) {
                updateNotification("Hey JARVIS — ab apni command boliye")
                handler.postDelayed({
                    if (mode == ListenMode.COMMAND && listening) {
                        speak("Command sunai nahi di. Dobara Hey JARVIS kahiye.")
                        returnToWakeMode()
                    }
                }, COMMAND_TIMEOUT_MS)
            } else {
                updateNotification("Hey JARVIS ke liye background listening ON")
            }
        } catch (_: Exception) {
            listening = false
            scheduleRestart(1800)
        }
    }

    override fun onPartialResults(results: Bundle?) {
        if (mode == ListenMode.WAKE && containsWakePhrase(results)) {
            beginCommandListening()
        }
    }

    override fun onResults(results: Bundle?) {
        listening = false
        if (mode == ListenMode.WAKE) {
            if (containsWakePhrase(results)) beginCommandListening() else scheduleRestart()
            return
        }
        handler.removeCallbacksAndMessages(null)
        val phrase = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (phrase.isNullOrBlank()) {
            speak("Command samajh nahi aayi. Dobara Hey JARVIS kahiye.")
        } else {
            executeCommand(phrase)
        }
        returnToWakeMode(2200)
    }

    private fun containsWakePhrase(bundle: Bundle?): Boolean {
        val phrases = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: return false
        return phrases.any {
            val value = it.lowercase(Locale.ROOT).replace(Regex("[^a-z ]"), " ").trim()
            value.contains("hey jarvis") || value.contains("hey java") || value.contains("a jarvis")
        }
    }

    private fun beginCommandListening() {
        if (mode == ListenMode.COMMAND || switchingMode) return
        switchingMode = true
        handler.removeCallbacksAndMessages(null)
        mode = ListenMode.COMMAND
        listening = false
        try { recognizer?.cancel() } catch (_: Exception) { }
        recognizer?.destroy()
        recognizer = null
        updateNotification("Hey JARVIS detected — ab command boliye")
        speak("Ji, boliye.")
        handler.postDelayed({
            switchingMode = false
            if (mode == ListenMode.COMMAND) startRecognition()
        }, 650)
    }

    private fun executeCommand(raw: String) {
        val q = raw.lowercase(Locale.ROOT).trim()
        val number = Regex("""\\+?[0-9][0-9\\s-]{6,}""").find(q)?.value?.replace(Regex("\\s|-"), "")
        val reply = try {
            when {
                ("call" in q || "phone karo" in q || "call karo" in q) && number != null ->
                    openIntent(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")), "Dialer khol raha hoon. Call karne se pehle number check karein.")
                listOf("wifi", "wi-fi", "internet", "wi fi").any { it in q } ->
                    openIntent(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY), "Wi-Fi aur internet panel khol raha hoon.")
                "bluetooth" in q -> openIntent(Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "Bluetooth settings khol raha hoon.")
                listOf("mobile data", "mobile network", "network settings").any { it in q } ->
                    openIntent(Intent(Settings.ACTION_WIRELESS_SETTINGS), "Mobile network settings khol raha hoon.")
                listOf("whatsapp", "واٹس ایپ").any { it in q } -> openApp("com.whatsapp", "WhatsApp")
                "youtube" in q -> openApp("com.google.android.youtube", "YouTube")
                "chrome" in q || "browser" in q -> openApp("com.android.chrome", "Chrome")
                "maps" in q || "google maps" in q -> openApp("com.google.android.apps.maps", "Google Maps")
                "camera" in q -> openIntent(Intent("android.media.action.IMAGE_CAPTURE"), "Camera khol raha hoon.")
                "gallery" in q || "photos" in q -> openIntent(Intent(Intent.ACTION_VIEW).setType("image/*"), "Gallery khol raha hoon.")
                "dialer" in q || "phone kholo" in q -> openIntent(Intent(Intent.ACTION_DIAL), "Phone dialer khol raha hoon.")
                "messages" in q || "sms" in q -> openIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING), "Messages khol raha hoon.")
                "contacts" in q -> openIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CONTACTS), "Contacts khol raha hoon.")
                "alarm" in q || "clock" in q -> openIntent(Intent(AlarmClock.ACTION_SHOW_ALARMS), "Alarms khol raha hoon.")
                "calendar" in q -> openIntent(Intent(Intent.ACTION_VIEW).setData(CalendarContract.CONTENT_URI), "Calendar khol raha hoon.")
                "time" in q || "waqt" in q || "kitne baje" in q ->
                    "Abhi waqt " + SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date()) + " hai."
                "date" in q || "tareekh" in q || "aaj ki date" in q ->
                    "Aaj " + SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date()) + " hai."
                "settings" in q -> openIntent(Intent(Settings.ACTION_SETTINGS), "Phone settings khol raha hoon.")
                else -> "Yeh command abhi supported nahi. WhatsApp, YouTube, Chrome, Camera, Maps, Wi-Fi, Bluetooth, time ya date try karein."
            }
        } catch (_: Exception) {
            "Command execute nahi ho saki. Phone ne background app launch block kiya ho sakta hai."
        }
        speak(reply)
        updateNotification(reply)
    }

    private fun openApp(packageName: String, label: String): String {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
            ?: return "$label phone mein install nahi hai."
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(launch)
        return "$label khol raha hoon."
    }

    private fun openIntent(intent: Intent, success: String): String {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            startActivity(intent)
            success
        } catch (_: ActivityNotFoundException) {
            "Is kaam ke liye compatible app nahi mili."
        } catch (_: Exception) {
            "Android ne background se yeh screen kholne ki ijazat nahi di."
        }
    }

    private fun speak(message: String) {
        if (ttsReady) tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_service")
    }

    private fun returnToWakeMode(delay: Long = 1600) {
        handler.removeCallbacksAndMessages(null)
        mode = ListenMode.WAKE
        listening = false
        try { recognizer?.cancel() } catch (_: Exception) { }
        recognizer?.destroy()
        recognizer = null
        handler.postDelayed({ startRecognition() }, delay)
    }

    private fun scheduleRestart(delay: Long = 1200) {
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({
            if (mode == ListenMode.WAKE || mode == ListenMode.COMMAND) startRecognition()
        }, delay)
    }

    override fun onError(error: Int) {
        listening = false
        if (mode == ListenMode.COMMAND) {
            handler.removeCallbacksAndMessages(null)
            speak("Command clear nahi mili. Dobara Hey JARVIS kahiye.")
            returnToWakeMode(1800)
        } else {
            scheduleRestart(1800)
        }
    }

    override fun onReadyForSpeech(params: Bundle?) { }
    override fun onBeginningOfSpeech() { }
    override fun onRmsChanged(rmsdB: Float) { }
    override fun onBufferReceived(buffer: ByteArray?) { }
    override fun onEndOfSpeech() { }
    override fun onEvent(eventType: Int, params: Bundle?) { }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "JARVIS background listening", NotificationManager.IMPORTANCE_LOW)
            channel.description = "Shows when JARVIS is listening and when it detects a command."
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(message: String): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("JARVIS is active")
            .setContentText(message)
            .setContentIntent(open)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun updateNotification(message: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(message))
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        listening = false
        try { recognizer?.cancel() } catch (_: Exception) { }
        recognizer?.destroy()
        recognizer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
