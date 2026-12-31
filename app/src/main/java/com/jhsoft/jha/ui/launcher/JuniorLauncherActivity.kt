package com.jhsoft.jha.ui.launcher

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.graphics.Canvas as AndroidCanvas
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.provider.Settings
import android.service.notification.StatusBarNotification
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jhsoft.jha.MikaApp
import com.jhsoft.jha.cap.phone.PhoneServices
import com.jhsoft.jha.cap.phone.a11y.ScreenAccessibility
import com.jhsoft.jha.core.model.Author
import com.jhsoft.jha.core.model.KeyPoolManager
import com.jhsoft.jha.core.model.Message
import com.jhsoft.jha.core.model.ModelRole
import com.jhsoft.jha.core.model.Part
import com.jhsoft.jha.core.model.Role
import com.jhsoft.jha.hotword.HotwordService
import com.jhsoft.jha.i18n.AppLanguage
import com.jhsoft.jha.settings.ProviderConfig
import com.jhsoft.jha.settings.ProviderStore
import com.jhsoft.jha.settings.VoiceSettings
import com.jhsoft.jha.settings.VoiceSettingsState
import com.jhsoft.jha.proactive.NoticeListenerService
import com.jhsoft.jha.voice.SpeechEvent
import com.jhsoft.jha.voice.SpeechSession
import com.jhsoft.jha.settings.Prerequisites
import com.jhsoft.jha.settings.SystemStatusMonitor
import com.jhsoft.jha.settings.modelFor
import com.jhsoft.jha.settings.providerKeys
import com.jhsoft.jha.ui.MainActivity
import com.jhsoft.jha.ui.components.MikaSwitch
import com.jhsoft.jha.ui.theme.MikaIcons
import com.jhsoft.jha.ui.theme.MikaRadius
import com.jhsoft.jha.ui.theme.MikaShapes
import com.jhsoft.jha.ui.theme.MikaTheme
import com.jhsoft.jha.ui.theme.MikaType
import com.jhsoft.jha.ui.theme.animationsOff
import com.jhsoft.jha.ui.theme.appearanceDark
import com.jhsoft.jha.ui.theme.systemBarsFor
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import kotlinx.serialization.json.contentOrNull
import org.json.JSONObject

/** JUNIOR OS launcher: Home intent surface over the existing JHA agent app. */
class JuniorLauncherActivity : ComponentActivity() {
    private var homeSignal by mutableIntStateOf(0)
    private var listenSignal by mutableIntStateOf(0)
    private lateinit var widgetHost: AppWidgetHost

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onResume() {
        super.onResume()
        foreground = true
    }

    override fun onPause() {
        foreground = false
        super.onPause()
    }

    override fun onStart() {
        super.onStart()
        if (::widgetHost.isInitialized) widgetHost.startListening()
    }

    override fun onStop() {
        if (::widgetHost.isInitialized) widgetHost.stopListening()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        widgetHost = AppWidgetHost(this, HOST_ID)
        super.onCreate(savedInstanceState)
        // Crash-loop guard: fresh starts landing within 15s of each other
        // count as a streak; surviving 4s clears it. A streak of 3 shows a
        // plain fallback screen instead of the full launcher, so a broken
        // build can never trap the Home button.
        val safety = getSharedPreferences("junior_launcher_safety", MODE_PRIVATE)
        val nowMs = System.currentTimeMillis()
        val lastStart = safety.getLong("last_start", 0)
        var streak = safety.getInt("streak", 0)
        if (nowMs - lastStart > 15_000 || nowMs < lastStart) streak = 0
        streak += 1
        safety.edit().putInt("streak", streak).putLong("last_start", nowMs).apply()
        Handler(Looper.getMainLooper()).postDelayed({
            if (!isDestroyed) safety.edit().putInt("streak", 0).apply()
        }, 4_000)
        if (streak >= 3) {
            setContent { LauncherFallbackScreen(safety) }
            return
        }
        if (intent.action == Intent.ACTION_MAIN) homeSignal++
        if (intent.getBooleanExtra(EXTRA_LISTEN_FROM_HOTWORD, false)) listenSignal++
        setContent {
            var darkOverride by remember { mutableStateOf<Boolean?>(null) }
            val systemDark = appearanceDark()
            val dark = darkOverride ?: systemDark
            LaunchedEffect(dark) { systemBarsFor(dark) }
            MikaTheme(dark = dark, reduceMotion = animationsOff(this)) {
                JuniorLauncherScreen(
                    dark = dark,
                    onSetDark = { darkOverride = it },
                    homeSignal = homeSignal,
                    listenSignal = listenSignal,
                    widgetHost = widgetHost,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == Intent.ACTION_MAIN) homeSignal++
        if (intent.getBooleanExtra(EXTRA_LISTEN_FROM_HOTWORD, false)) listenSignal++
    }

    companion object {
        const val EXTRA_LISTEN_FROM_HOTWORD = "junior_listen_from_hotword"
        private const val HOST_ID = 1024

        /** True while this home surface is the resumed activity (hotword routing). */
        @Volatile var foreground: Boolean = false
    }
}

enum class JuniorExpression { Idle, Listening, Thinking, Running, Clicking, Happy, Speaking }

enum class LauncherCategory { Social, AiDev, Media, System }

enum class LauncherIconShape { Squircle, Circle, GlassTile, Hexagon }

data class LauncherApp(
    val label: String,
    val packageName: String,
    val className: String,
    val category: LauncherCategory,
    val icon: ImageBitmap?,
)

data class IconOverride(
    val label: String = "",
    val glyph: String = "",
    val shape: LauncherIconShape = LauncherIconShape.Squircle,
    val colors: List<Color> = listOf(Color(0xFF38BDF8), Color(0xFF2563EB)),
)

private data class GeminiHub(
    val providers: Int,
    val keys: Int,
    val active: Int,
    val hasMain: Boolean,
    val groups: Int,
)

data class HubSummary(
    val geminiProviders: Int = 0,
    val geminiKeys: Int = 0,
    val geminiActiveKeys: Int = 0,
    val hasMainModel: Boolean = false,
    val modelGroups: Int = 0,
    val providerLines: List<Pair<String, String>> = emptyList(),
    val cacheBytes: Long = 0,
)

sealed interface LauncherPlan {
    data class SetTheme(val dark: Boolean) : LauncherPlan
    data class GoPanel(val page: Int) : LauncherPlan
    data object OpenShade : LauncherPlan
    data object OpenVoice : LauncherPlan
    data class OpenDraft(val text: String) : LauncherPlan
    data class OpenApp(val app: LauncherApp) : LauncherPlan
    data class DeviceControl(val kind: String) : LauncherPlan
    data class SpeakReply(val text: String) : LauncherPlan
}

/** Greetings/small talk: answered in words, never falls through to app matching. */
internal fun smallTalkReply(low: String, text: String): String? {
    val bn = containsBengali(text)
    val howAreYou = listOf("how are you", "কেমন আছো", "কেমন আছেন", "কেমনাছো")
    val who = listOf("who are you", "your name", "তোমার নাম", "তুমি কে")
    val thanks = listOf("thank you", "thanks", "ধন্যবাদ", "শুকরিয়া")
    val bye = listOf("goodbye", "bye", "বিদায়", "আল্লাহ হাফেজ")
    val greeting = listOf("hello", "hi", "hey junior", "হ্যালো", "হাই", "হে জুনিয়র", "সালাম", "আসসালামু আলাইকুম")
    return when {
        howAreYou.any { it in low || it in text } ->
            if (bn) "আমি ভালো আছি, ধন্যবাদ! তুমি কেমন আছো?" else "I'm doing great, thanks! How are you?"
        who.any { it in low || it in text } ->
            if (bn) "আমি জুনিয়র, তোমার JUNIOR OS assistant।" else "I'm Junior, your JUNIOR OS assistant."
        thanks.any { it in low || it in text } ->
            if (bn) "স্বাগতম!" else "You're welcome!"
        bye.any { it == low || it in text } ->
            if (bn) "বিদায়! আবার ডাকলেই আসবো।" else "Goodbye! Call me anytime."
        greeting.any { it == low || low.startsWith("$it ") || it in text && text.length < 24 } ->
            if (bn) "হ্যালো! বলো, কী করতে পারি?" else "Hello! What can I do for you?"
        else -> null
    }
}

internal fun planLauncherCommand(raw: String, apps: List<LauncherApp>, dark: Boolean): LauncherPlan? {
    val text = raw.trim()
    if (text.isEmpty()) return null
    val low = text.lowercase(Locale.ROOT)
    if ("dark" in low || "ডার্ক" in low) return LauncherPlan.SetTheme(true)
    if ("light" in low || "লাইট" in low) return LauncherPlan.SetTheme(false)
    if ("hub" in low || "হাব" in low) return LauncherPlan.GoPanel(0)
    if ("notification" in low || "notifications" in low || "নোটিফিকেশন" in low || "বিজ্ঞপ্তি" in low) {
        return LauncherPlan.OpenShade
    }
    if ("voice" in low || "ভয়েস" in low || "কথা বলো" in low) return LauncherPlan.OpenVoice
    // Greetings are conversation, never app commands ("কেমন আছো" must not
    // fall through to a phonetic app-name match like "camera").
    smallTalkReply(low, text)?.let { return LauncherPlan.SpeakReply(it) }
    if ("flashlight" in low || "টর্চ" in text) return LauncherPlan.DeviceControl("flashlight")
    if ("volume" in low || "ভলিউম" in text || "আওয়াজ" in text) {
        if ("up" in low || "বাড়াও" in text) return LauncherPlan.DeviceControl("volume_up")
        if ("down" in low || "কমাও" in text) return LauncherPlan.DeviceControl("volume_down")
    }
    if ("screenshot" in low || "স্ক্রিনশট" in text) return LauncherPlan.DeviceControl("screenshot")
    if (low == "lock" || "lock screen" in low || "লক করো" in text || "স্ক্রিন লক" in text) {
        return LauncherPlan.DeviceControl("lock")
    }

    // Strict app matching: an exact name always opens; a name mentioned
    // inside a longer sentence only opens with an open-verb, so stray
    // phonetic fragments ("...camera...") can't launch random apps.
    val hasOpenVerb = listOf("open", "launch", "start", "kholo", "khulo", "খোলো", "খুলো", "চালু করো", "নিয়ে আসো")
        .any { it in low || it in text }
    val found = apps.firstOrNull { app ->
        val label = app.label.lowercase(Locale.ROOT)
        val pkg = app.packageName.lowercase(Locale.ROOT)
        label == low || low == pkg ||
            (hasOpenVerb && label.length >= 3 && label in low)
    } ?: apps.firstOrNull { app ->
        val label = app.label.lowercase(Locale.ROOT)
        hasOpenVerb && label.length >= 4 && low in label
    }
    if (found != null) return LauncherPlan.OpenApp(found)
    if ("apps" in low || "অ্যাপ" in low || "অ্যাপস" in low) return LauncherPlan.GoPanel(2)
    return LauncherPlan.OpenDraft(text)
}

data class GeminiStep(
    val action: String,
    val target: String = "",
    val appId: String = "",
    val payloadText: String = "",
    val expression: String = "",
)

data class GeminiPlan(val reply: String, val steps: List<GeminiStep>)

/** Parses the planner JSON from the JUNIOR OS blueprint; null when it isn't a usable plan. */
internal fun parseGeminiPlan(jsonText: String): GeminiPlan? {
    val cleaned = jsonText.trim()
        .removePrefix("```json")
        .removePrefix("```")
        .removeSuffix("```")
        .trim()
    val root = runCatching { kotlinx.serialization.json.Json.parseToJsonElement(cleaned) }
        .getOrNull() ?: return null
    val obj = root as? kotlinx.serialization.json.JsonObject ?: return null
    val arr = obj["steps"] as? kotlinx.serialization.json.JsonArray ?: return null
    if (arr.isEmpty()) return null
    fun stringField(o: kotlinx.serialization.json.JsonObject, key: String): String =
        (o[key] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull ?: ""
    val reply = stringField(obj, "reply_bn")
        .ifBlank { stringField(obj, "reply_en") }
        .ifBlank { stringField(obj, "reply") }
    val steps = buildList {
        for (element in arr) {
            val step = element as? kotlinx.serialization.json.JsonObject ?: continue
            val payload = step["payload"] as? kotlinx.serialization.json.JsonObject
            val payloadText = payload?.let {
                stringField(it, "text").ifBlank { stringField(it, "message") }
            } ?: ""
            add(
                GeminiStep(
                    action = stringField(step, "action").trim(),
                    target = stringField(step, "target").trim(),
                    appId = stringField(step, "app_id").ifBlank { stringField(step, "appId") }.trim(),
                    payloadText = payloadText,
                    expression = stringField(step, "value").trim(),
                ),
            )
        }
    }.filter { it.action.isNotEmpty() }
    return if (steps.isEmpty()) null else GeminiPlan(reply, steps)
}

internal fun classifyLauncherCategory(
    packageName: String,
    applicationCategory: Int,
    isSystem: Boolean,
): LauncherCategory {
    val pkg = packageName.lowercase(Locale.ROOT)
    val social = listOf("whatsapp", "telegram", "facebook", "instagram", "twitter", "snapchat", "discord")
    val media = listOf("youtube", "spotify", "netflix", "camera", "gallery", "photo", "music", "video")
    val dev = listOf("termux", "github", "vscode", "androidide", "gemini", "chatgpt", "claude", "codeassist")
    return when {
        social.any { it in pkg } -> LauncherCategory.Social
        dev.any { it in pkg } -> LauncherCategory.AiDev
        media.any { it in pkg } -> LauncherCategory.Media
        applicationCategory == ApplicationInfo.CATEGORY_SOCIAL -> LauncherCategory.Social
        applicationCategory == ApplicationInfo.CATEGORY_IMAGE ||
            applicationCategory == ApplicationInfo.CATEGORY_AUDIO ||
            applicationCategory == ApplicationInfo.CATEGORY_VIDEO -> LauncherCategory.Media
        applicationCategory == ApplicationInfo.CATEGORY_PRODUCTIVITY -> LauncherCategory.AiDev
        isSystem -> LauncherCategory.System
        else -> LauncherCategory.System
    }
}

/**
 * Shown only after repeated fresh-start crashes: keeps the Home button usable
 * (open JHA, change the default Home app, or retry the launcher) instead of
 * looping on a broken build.
 */
@Composable
private fun ComponentActivity.LauncherFallbackScreen(safety: android.content.SharedPreferences) {
    val context = LocalContext.current
    MaterialTheme {
        Column(
            Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "JUNIOR OS বারবার বন্ধ হয়ে যাচ্ছে",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Launcher আবার চালু হলে আগের সমস্যা আবার আসতে পারে। JHA খুলে update check করো, অথবা অন্য Home app বেছে নাও।",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            Button(onClick = {
                safety.edit().putInt("streak", 0).apply()
                runCatching {
                    context.startActivity(
                        Intent(context, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
                finish()
            }) {
                Text("JHA খুলুন")
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = {
                safety.edit().putInt("streak", 0).apply()
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                }.onFailure {
                    runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                }
            }) {
                Text("Default Home settings")
            }
            TextButton(onClick = {
                safety.edit().putInt("streak", 0).apply()
                recreate()
            }) {
                Text("আবার JUNIOR OS চালু করো")
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun JuniorLauncherScreen(
    dark: Boolean,
    onSetDark: (Boolean) -> Unit,
    homeSignal: Int,
    listenSignal: Int = 0,
    widgetHost: AppWidgetHost? = null,
) {
    val context = LocalContext.current
    val c = MikaTheme.colors
    val reduceMotion = MikaTheme.reduceMotion
    val pagerState = rememberPagerState(initialPage = 1) { 3 }
    val scope = rememberCoroutineScope()

    var expression by remember { mutableStateOf(JuniorExpression.Idle) }
    var islandText by remember { mutableStateOf("JUNIOR OS") }
    var replyText by remember { mutableStateOf("") }
    var islandExpanded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var shadeOpen by remember { mutableStateOf(false) }
    var command by remember { mutableStateOf("") }
    var editingApp by remember { mutableStateOf<LauncherApp?>(null) }
    var menuApp by remember { mutableStateOf<LauncherApp?>(null) }
    var folderForApp by remember { mutableStateOf<LauncherApp?>(null) }
    var foldersVersion by remember { mutableIntStateOf(0) }
    val folders by produceState(initialValue = emptyMap<String, List<String>>(), foldersVersion) {
        value = withContext(Dispatchers.IO) { loadFolders(context) }
    }
    val folderColors by produceState(initialValue = emptyMap<String, Color>(), foldersVersion) {
        value = withContext(Dispatchers.IO) { loadFolderColors(context) }
    }
    var manageFolder by remember { mutableStateOf<String?>(null) }
    val widgetManager = remember(context) { AppWidgetManager.getInstance(context) }
    var widgetId by remember {
        mutableIntStateOf(launcherPrefs(context).getInt("widget_id", -1))
    }
    var widgetSizeDp by remember {
        mutableIntStateOf(launcherPrefs(context).getInt("widget_size_dp", 300))
    }
    var showWidgetPicker by remember { mutableStateOf(false) }
    var showWidgetMenu by remember { mutableStateOf(false) }
    var pendingWidgetId by remember { mutableIntStateOf(-1) }
    var pendingWidgetProvider by remember { mutableStateOf<AppWidgetProviderInfo?>(null) }
    val widgetInfo = remember(widgetId) {
        if (widgetId >= 0) runCatching { widgetManager.getAppWidgetInfo(widgetId) }.getOrNull() else null
    }

    fun saveWidget(id: Int, provider: AppWidgetProviderInfo) {
        val oldId = widgetId
        widgetId = id
        launcherPrefs(context).edit()
            .putInt("widget_id", id)
            .putString("widget_component", provider.provider.flattenToShortString())
            .putInt("widget_size_dp", widgetSizeDp)
            .apply()
        val heightDp = (widgetSizeDp * 0.45f).toInt().coerceAtLeast(110)
        val opts = android.os.Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widgetSizeDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widgetSizeDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
        }
        runCatching { widgetManager.updateAppWidgetOptions(id, opts) }
        if (oldId >= 0 && oldId != id) {
            runCatching { widgetHost?.deleteAppWidgetId(oldId) }
        }
        pendingWidgetId = -1
        pendingWidgetProvider = null
    }

    fun removeWidget() {
        val id = widgetId
        if (id >= 0) runCatching { widgetHost?.deleteAppWidgetId(id) }
        widgetId = -1
        launcherPrefs(context).edit()
            .remove("widget_id")
            .remove("widget_component")
            .apply()
    }

    fun launchWidgetConfigure(
        launcher: androidx.activity.compose.ManagedActivityResultLauncher<Intent, androidx.activity.result.ActivityResult>,
        id: Int,
        provider: AppWidgetProviderInfo,
    ) {
        val configure = provider.configure ?: run {
            saveWidget(id, provider)
            return
        }
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
            .setComponent(configure)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        runCatching { launcher.launch(intent) }
            .onFailure {
                saveWidget(id, provider)
            }
    }

    val configureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val id = pendingWidgetId
        val provider = pendingWidgetProvider
        if (result.resultCode == Activity.RESULT_OK && id >= 0 && provider != null) {
            saveWidget(id, provider)
        } else if (id >= 0) {
            runCatching { widgetHost?.deleteAppWidgetId(id) }
            pendingWidgetId = -1
            pendingWidgetProvider = null
        }
    }

    val bindLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val id = pendingWidgetId
        val provider = pendingWidgetProvider
        if (result.resultCode == Activity.RESULT_OK && id >= 0 && provider != null) {
            launchWidgetConfigure(configureLauncher, id, provider)
        } else if (id >= 0) {
            runCatching { widgetHost?.deleteAppWidgetId(id) }
            pendingWidgetId = -1
            pendingWidgetProvider = null
        }
    }

    fun pickWidget(provider: AppWidgetProviderInfo) {
        val host = widgetHost ?: return
        showWidgetPicker = false
        val id = host.allocateAppWidgetId()
        pendingWidgetId = id
        pendingWidgetProvider = provider
        val allowed = runCatching {
            widgetManager.bindAppWidgetIdIfAllowed(id, provider.provider)
        }.getOrDefault(false)
        if (allowed) {
            launchWidgetConfigure(configureLauncher, id, provider)
        } else {
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
            runCatching { bindLauncher.launch(intent) }
                .onFailure {
                    runCatching { host.deleteAppWidgetId(id) }
                    pendingWidgetId = -1
                    pendingWidgetProvider = null
                    Toast.makeText(context, "Couldn't add widget", Toast.LENGTH_SHORT).show()
                }
        }
    }
    var pinnedPkgs by remember { mutableStateOf(loadPinned(context)) }
    var hiddenPkgs by remember { mutableStateOf(loadHidden(context)) }
    var startPanel by remember {
        mutableStateOf(launcherPrefs(context).getString("start_panel", "auto") ?: "auto")
    }
    var robotAnimOn by remember {
        mutableStateOf(launcherPrefs(context).getBoolean("robot_animation", true))
    }
    var recentPkgs by remember { mutableStateOf(loadRecents(context)) }
    var resumeTick by remember { mutableIntStateOf(0) }
    var activityResumed by remember { mutableStateOf(true) }
    val notifCounts by produceState(initialValue = emptyMap<String, Int>(), resumeTick) {
        value = withContext(Dispatchers.IO) {
            NoticeListenerService.current?.activeOrNull()
                ?.groupingBy { it.packageName }?.eachCount() ?: emptyMap()
        }
    }
    val latestNotifApp by produceState(initialValue = "", resumeTick) {
        value = withContext(Dispatchers.IO) {
            NoticeListenerService.current?.activeOrNull()
                ?.maxByOrNull { it.postTime }
                ?.let { notifAppLabel(context, it.packageName) } ?: ""
        }
    }
    var swipeUpAction by remember {
        mutableStateOf(launcherPrefs(context).getString("gesture_swipe_up", "drawer") ?: "drawer")
    }
    var doubleTapAction by remember {
        mutableStateOf(launcherPrefs(context).getString("double_tap", "none") ?: "none")
    }
    var navStyle by remember {
        mutableStateOf(launcherPrefs(context).getString("nav_style", "auto") ?: "auto")
    }
    val density = LocalDensity.current
    val gestureDetected = WindowInsets.navigationBars.getBottom(density) < with(density) { 28.dp.roundToPx() }
    val effectiveGestures = when (navStyle) {
        "buttons" -> false
        "gestures" -> true
        else -> gestureDetected
    }

    val apps by produceState(initialValue = emptyList<LauncherApp>(), context) {
        val loaded = withContext(Dispatchers.IO) { loadLauncherApps(context) }
        value = loaded
        // Warm the icon cache off the scroll path so drawer scrolling stays smooth.
        launch(Dispatchers.IO) { loaded.forEach { LauncherIconCache.load(context, it.packageName) } }
    }
    val overrides by produceState(initialValue = emptyMap<String, IconOverride>(), context) {
        value = withContext(Dispatchers.IO) { loadIconOverrides(context) }
    }
    var iconOverrides by remember(overrides) { mutableStateOf(overrides) }
    val hubSummary by produceState(initialValue = HubSummary(), context) {
        value = withContext(Dispatchers.IO) { loadHubSummary(context) }
    }

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            now = LocalDateTime.now()
        }
    }

    LaunchedEffect(homeSignal) {
        if (homeSignal > 0 && pagerState.currentPage != 1 && !busy) {
            pagerState.animateScrollToPage(1)
        }
        if (homeSignal > 0) shadeOpen = false
    }

    var startPanelApplied by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!startPanelApplied) {
            startPanelApplied = true
            val target = when (startPanel) {
                "hub" -> 0
                "apps" -> 2
                else -> 1
            }
            if (target != pagerState.currentPage) pagerState.scrollToPage(target)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        activityResumed = false
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        // Returning from another app (or the chat) always clears a stuck state.
        activityResumed = true
        resumeTick++
        swipeUpAction = launcherPrefs(context).getString("gesture_swipe_up", "drawer") ?: "drawer"
        doubleTapAction = launcherPrefs(context).getString("double_tap", "none") ?: "none"
        navStyle = launcherPrefs(context).getString("nav_style", "auto") ?: "auto"
        startPanel = launcherPrefs(context).getString("start_panel", "auto") ?: "auto"
        robotAnimOn = launcherPrefs(context).getBoolean("robot_animation", true)
        pinnedPkgs = loadPinned(context)
        hiddenPkgs = loadHidden(context)
        expression = JuniorExpression.Idle
        islandText = "JUNIOR OS"
        islandExpanded = false
        busy = false
    }

    BackHandler(enabled = pagerState.currentPage != 1 || shadeOpen) {
        if (shadeOpen) shadeOpen = false
        else scope.launch { pagerState.animateScrollToPage(1) }
    }

    fun pulseIsland(text: String, expanded: Boolean = true) {
        islandText = text
        islandExpanded = expanded
    }

    fun resetJunior() {
        expression = JuniorExpression.Idle
        islandText = "JUNIOR OS"
        islandExpanded = false
        busy = false
    }

    fun openAppNow(app: LauncherApp) {
        openLauncherApp(context, app)
        recordRecent(context, app.packageName)
        recentPkgs = loadRecents(context)
    }

    val speaker = remember(context) { JuniorSpeaker(context) }
    DisposableEffect(speaker) {
        onDispose { speaker.shutdown() }
    }

    /** Speaks through the app's own voice stack when a TTS model is configured; system TTS otherwise. */
    fun speakReply(text: String) {
        val clean = text.trim().take(240)
        if (clean.isEmpty()) return
        scope.launch {
            val app = context.applicationContext as? MikaApp
            val hasStackVoice = app != null && runCatching {
                val env = com.jhsoft.jha.voice.model.VoiceModelEnvironment.get(context)
                if (env.tts.migrated) {
                    env.tts.current() != null
                } else {
                    VoiceSettings.get(context).state.value.choice != null
                }
            }.getOrDefault(false)
            if (hasStackVoice && app != null) {
                runCatching { app.speak(clean) }
            } else {
                speaker.speak(clean)
            }
        }
    }

    val appForVoice = remember(context) { context.applicationContext as? MikaApp }
    LaunchedEffect(appForVoice) {
        appForVoice?.voicePlayer?.state?.collect { playback ->
            when (playback) {
                is com.jhsoft.jha.voice.VoicePlayback.Playing -> {
                    if (expression != JuniorExpression.Listening) expression = JuniorExpression.Speaking
                }
                is com.jhsoft.jha.voice.VoicePlayback.Idle -> {
                    if (expression == JuniorExpression.Speaking) expression = JuniorExpression.Idle
                }
                else -> Unit
            }
        }
    }
    var handledEnded by remember { mutableStateOf<Set<String>>(emptySet()) }
    var endedInit by remember { mutableStateOf(false) }
    val endedFlow = remember(appForVoice) {
        appForVoice?.taskState?.endedRunIds
            ?: kotlinx.coroutines.flow.MutableStateFlow(emptyMap<String, String?>())
    }
    val endedRuns by endedFlow.collectAsState()
    LaunchedEffect(endedRuns) {
        if (!endedInit) {
            handledEnded = endedRuns.keys
            endedInit = true
            return@LaunchedEffect
        }
        val fresh = endedRuns.keys - handledEnded
        if (fresh.isNotEmpty()) {
            handledEnded = endedRuns.keys
            val summary = fresh.firstNotNullOfOrNull { endedRuns[it] }?.trim().orEmpty()
            if (summary.isNotEmpty()) {
                replyText = summary.take(160)
                pulseIsland(summary.take(48))
                speakReply(summary.take(160))
            }
        }
    }
    val statusTextNow = when {
        islandText.isNotBlank() && islandText != "JUNIOR OS" -> islandText
        replyText.isNotBlank() -> replyText
        else -> ""
    }

    fun findPlannerApp(appId: String): LauncherApp? {
        val q = appId.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return null
        return apps.firstOrNull { it.label.equals(q, ignoreCase = true) || it.packageName.equals(q, ignoreCase = true) }
            ?: apps.firstOrNull { it.packageName.contains(q) || it.label.lowercase(Locale.ROOT).contains(q) }
            ?: apps.firstOrNull { it.label.equals(q.replace("_", " "), ignoreCase = true) }
    }

    /** Gemini planner for commands the local rules don't cover. Returns false to fall back. */
    suspend fun runGeminiPlan(raw: String): Boolean {
        val store = runCatching { ProviderStore.get(context) }.getOrNull() ?: return false
        val model = store.modelFor(ModelRole.Main) ?: store.modelFor(ModelRole.Light) ?: return false
        busy = true
        expression = JuniorExpression.Thinking
        pulseIsland("Thinking...")
        val appHint = apps.take(40).joinToString(", ") { "${it.label} [${it.packageName}]" }
        val system = "You are Junior, the autonomous AI assistant inside JUNIOR OS. " +
            "Convert the user's Bengali or English command into a concise JSON action plan. " +
            "Available panels: \"hub\", \"home\", \"apps\". " +
            "Available actions: switch_panel (target hub/home/apps), toggle_theme, open_notifications, " +
            "fly_to_app (app_id), tap_animation, execute_app (app_id, optional payload text), " +
            "set_expression (value idle/listening/thinking/happy), return_home. " +
            "Always include a short friendly reply in the same language the user used. " +
            "Reply with ONLY JSON like {\"intent\":\"open_and_message\",\"reply_bn\":\"...\",\"steps\":[" +
            "{\"action\":\"set_expression\",\"value\":\"thinking\"}," +
            "{\"action\":\"switch_panel\",\"target\":\"apps\"}," +
            "{\"action\":\"fly_to_app\",\"app_id\":\"whatsapp\"}," +
            "{\"action\":\"tap_animation\"}," +
            "{\"action\":\"execute_app\",\"app_id\":\"whatsapp\",\"payload\":{\"text\":\"...\"}}," +
            "{\"action\":\"set_expression\",\"value\":\"happy\"},{\"action\":\"return_home\"}]}. " +
            "Installed apps: $appHint"
        val reply = runCatching {
            withTimeoutOrNull(25_000) {
                withContext(Dispatchers.IO) {
                    model.complete(
                        system,
                        listOf(Message(Role.User, listOf(Part.Text(raw)), Author.User)),
                        emptyList(),
                    )
                }
            }
        }.getOrNull() ?: run {
            resetJunior()
            return false
        }
        val text = reply.parts.filterIsInstance<Part.Text>().joinToString("") { it.text }
        val plan = parseGeminiPlan(text) ?: run {
            resetJunior()
            return false
        }
        if (plan.reply.isNotBlank()) {
            replyText = plan.reply.take(160)
            pulseIsland(plan.reply.take(48))
            speakReply(plan.reply)
        }
        for (step in plan.steps.take(8)) {
            when (step.action) {
                "set_expression" -> expression = when (step.expression.lowercase(Locale.ROOT)) {
                    "listening" -> JuniorExpression.Listening
                    "thinking" -> JuniorExpression.Thinking
                    "happy", "done" -> JuniorExpression.Happy
                    "running", "flying" -> JuniorExpression.Running
                    "clicking", "tapping" -> JuniorExpression.Clicking
                    else -> JuniorExpression.Idle
                }
                "switch_panel" -> {
                    val page = when (step.target.lowercase(Locale.ROOT)) {
                        "hub", "ecosystem_hub", "0" -> 0
                        "apps", "app_drawer", "drawer", "2" -> 2
                        else -> 1
                    }
                    pagerState.animateScrollToPage(page)
                }
                "toggle_theme" -> onSetDark(!dark)
                "open_notifications" -> shadeOpen = true
                "fly_to_app" -> {
                    val app = findPlannerApp(step.appId) ?: continue
                    expression = JuniorExpression.Running
                    pulseIsland("Flying to ${app.label}...")
                    if (pagerState.currentPage != 2) pagerState.animateScrollToPage(2)
                    delay(450)
                }
                "tap_animation" -> {
                    expression = JuniorExpression.Clicking
                    delay(350)
                }
                "execute_app" -> {
                    val app = findPlannerApp(step.appId) ?: continue
                    expression = JuniorExpression.Clicking
                    pulseIsland("Opening ${app.label}...")
                    delay(350)
                    if (step.payloadText.isNotBlank()) {
                        // Hand the text to the real agent first: it runs on
                        // its virtual screen while this launcher stays put.
                        // Confirmation guardrails still apply inside the agent.
                        val sent = dispatchToAgent(context, step.payloadText)
                        openAppNow(app)
                        if (sent) {
                            speakReply("Junior is working on it")
                        } else {
                            openMainAgent(context, draftText = step.payloadText)
                        }
                        resetJunior()
                        return true
                    }
                    openAppNow(app)
                }
                "return_home" -> pagerState.animateScrollToPage(1)
            }
            delay(260)
        }
        expression = JuniorExpression.Happy
        delay(500)
        resetJunior()
        return true
    }

    // Voice requests from submit() go through this counter; the actual
    // listener starts in the LaunchedEffect below (local funs can't be
    // called before their declaration point).
    var listenRequest by remember { mutableIntStateOf(0) }

    fun submit(rawOverride: String? = null) {
        val raw = (rawOverride ?: command).trim()
        if (raw.isEmpty() || busy) return
        command = ""
        replyText = ""
        when (val plan = planLauncherCommand(raw, apps, dark)) {
            null -> Unit
            is LauncherPlan.SetTheme -> {
                busy = true
                expression = JuniorExpression.Thinking
                pulseIsland(if (plan.dark) "Dark Mode On" else "Light Mode On")
                scope.launch {
                    delay(420)
                    onSetDark(plan.dark)
                    expression = JuniorExpression.Happy
                    delay(750)
                    resetJunior()
                }
            }
            is LauncherPlan.GoPanel -> {
                busy = true
                expression = JuniorExpression.Thinking
                pulseIsland(if (plan.page == 0) "Ecosystem Hub" else "App Drawer")
                scope.launch {
                    pagerState.animateScrollToPage(plan.page)
                    delay(250)
                    resetJunior()
                }
            }
            is LauncherPlan.OpenShade -> shadeOpen = true
            is LauncherPlan.OpenVoice -> listenRequest++
            is LauncherPlan.OpenDraft -> {
                pulseIsland("Working on it...")
                speakReply(if (containsBengali(raw)) "ঠিক আছে, দেখছি।" else "Got it, working on it.")
                scope.launch {
                    // Unseen commands first go through the Gemini planner,
                    // then straight to the real agent; a chat draft is only
                    // the fallback when dispatch isn't possible.
                    if (!runGeminiPlan(plan.text)) {
                        val sent = dispatchToAgent(context, plan.text)
                        if (sent) {
                            expression = JuniorExpression.Happy
                            pulseIsland("Junior is working on it")
                            speakReply("Junior is working on it")
                            delay(900)
                            resetJunior()
                        } else {
                            resetJunior()
                            openMainAgent(context, draftText = plan.text)
                        }
                    }
                }
            }
            is LauncherPlan.SpeakReply -> {
                replyText = plan.text
                pulseIsland(plan.text.take(48))
                speakReply(plan.text)
                expression = JuniorExpression.Happy
                scope.launch {
                    delay(800)
                    resetJunior()
                }
            }
            is LauncherPlan.DeviceControl -> {
                busy = true
                expression = JuniorExpression.Clicking
                val reply = executeDeviceControl(context, plan.kind)
                val message = if (containsBengali(raw)) reply.second else reply.first
                replyText = message
                pulseIsland(message)
                speakReply(message)
                scope.launch {
                    delay(500)
                    expression = JuniorExpression.Happy
                    delay(600)
                    resetJunior()
                }
            }
            is LauncherPlan.OpenApp -> {
                busy = true
                val app = plan.app
                scope.launch {
                    expression = JuniorExpression.Thinking
                    pulseIsland("Planning · ${app.label}")
                    delay(380)
                    if (pagerState.currentPage != 2) pagerState.animateScrollToPage(2)
                    delay(420)
                    expression = JuniorExpression.Clicking
                    pulseIsland("Opening ${app.label}...")
                    delay(460)
                    openAppNow(app)
                    expression = JuniorExpression.Happy
                    pulseIsland("Opened ${app.label}")
                    delay(650)
                    busy = false
                }
            }
        }
    }

    // In-place listening: the robot/mic hears here on the home screen.
    // The full voice-call screen is only a fallback when this phone has
    // no speech recognizer at all.
    var listenSession by remember { mutableStateOf<SpeechSession?>(null) }

    fun startListeningNow() {
        val app = context.applicationContext as? MikaApp ?: run {
            resetJunior()
            return
        }
        expression = JuniorExpression.Listening
        pulseIsland("Listening...")
        val session = runCatching { app.voice.start(null) }.getOrNull() ?: run {
            resetJunior()
            Toast.makeText(context, "Voice engine unavailable", Toast.LENGTH_SHORT).show()
            return
        }
        listenSession = session
        var finished = false
        scope.launch {
            delay(9_000)
            if (!finished) runCatching { session.release() }
        }
        scope.launch {
            try {
                session.events.collect { event ->
                    when (event) {
                        is SpeechEvent.Partial -> {
                            val partial = (event.stable + event.tail).trim()
                            if (partial.isNotEmpty()) pulseIsland(partial.take(30))
                        }
                        is SpeechEvent.Final -> {
                            finished = true
                            val transcript = event.text.trim()
                            if (listenSession === session) listenSession = null
                            if (transcript.isNotEmpty()) {
                                pulseIsland("You said: " + transcript.take(24))
                                submit(transcript)
                            } else {
                                resetJunior()
                                speakReply("আবার বলো — শুনতে পাইনি।")
                                Toast.makeText(context, "Didn't hear that — say again", Toast.LENGTH_SHORT).show()
                            }
                        }
                        is SpeechEvent.Failed -> {
                            finished = true
                            if (listenSession === session) listenSession = null
                            resetJunior()
                            Toast.makeText(context, "Listening failed — try again", Toast.LENGTH_SHORT).show()
                        }
                        else -> Unit
                    }
                }
            } finally {
                if (listenSession === session) listenSession = null
            }
        }
    }

    val listenPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            startListeningNow()
        } else {
            resetJunior()
            Toast.makeText(context, "Microphone permission needed for voice", Toast.LENGTH_SHORT).show()
        }
    }

    fun startListening() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            startListeningNow()
        } else {
            listenPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(listenRequest) {
        if (listenRequest > 0) startListening()
    }
    LaunchedEffect(listenSignal) {
        if (listenSignal > 0) startListening()
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(c.bg),
    ) {
        // Soft ambient colour fields behind the frosted glass UI.
        Box(
            Modifier
                .fillMaxSize()
                .drawAmbientBlobs(dark),
        )

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding(),
        ) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 0,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { page ->
                when (page) {
                    0 -> HubPanel(
                        summary = hubSummary,
                        dark = dark,
                        onToggleTheme = { onSetDark(!dark) },
                        onOpenModels = { openMainAgent(context, openModels = true) },
                        onOpenAgent = { openMainAgent(context) },
                        onOpenSettings = { openMainAgent(context, openLauncherSettings = true) },
                        onAddWidget = { showWidgetPicker = true },
                        onOpenDialer = { openMainAgent(context, openDialer = true) },
                        onCleanCache = {
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    runCatching {
                                        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                                    }
                                }
                                busy = true
                                expression = JuniorExpression.Happy
                                pulseIsland("Cache cleaned")
                                delay(900)
                                resetJunior()
                            }
                        },
                    )
                    1 -> HomePanel(
                        now = now,
                        expression = expression,
                        animationsActive = pagerState.currentPage == 1 && activityResumed && robotAnimOn,
                        dockApps = pinnedPkgs.mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg } },
                        dockOverrides = iconOverrides,
                        onOpenDockApp = { app -> openAppNow(app) },
                        widgetSlot = if (widgetId >= 0 && widgetInfo != null && widgetHost != null) {
                            {
                                val info = widgetInfo!!
                                val heightDp = (widgetSizeDp * 0.45f).toInt().coerceIn(110, 260)
                                AndroidView(
                                    factory = { ctx ->
                                        runCatching {
                                            widgetHost.createView(ctx, widgetId, info)
                                        }.getOrElse {
                                            android.widget.TextView(ctx).apply {
                                                text = "Widget unavailable"
                                                setTextColor(android.graphics.Color.GRAY)
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(heightDp.dp)
                                        .clip(RoundedCornerShape(20.dp)),
                                )
                            }
                        } else {
                            null
                        },
                        onWidgetLongPress = { showWidgetMenu = true },
                        notifCount = notifCounts.values.sum(),
                        notifLatestApp = latestNotifApp,
                        onNotifTap = { shadeOpen = true },
                        onSwipeUp = {
                            when (swipeUpAction) {
                                "shade" -> shadeOpen = true
                                "none" -> Unit
                                else -> scope.launch { pagerState.animateScrollToPage(2) }
                            }
                        },
                        onDoubleTap = {
                            when (doubleTapAction) {
                                "chat" -> openMainAgent(context)
                                "voice" -> startListening()
                                "lock" -> runCatching {
                                    ScreenAccessibility.instance.value
                                        ?.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
                                }
                            }
                        },
                        statusText = statusTextNow,
                        onWake = {
                            if (expression == JuniorExpression.Listening) {
                                runCatching { listenSession?.cancel() }
                                resetJunior()
                            } else {
                                startListening()
                            }
                        },
                    )
                    else -> AppsPanel(
                        apps = apps,
                        overrides = iconOverrides,
                        recents = recentPkgs.mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg } },
                        notifCounts = notifCounts,
                        folders = folders,
                        folderColors = folderColors,
                        hiddenPkgs = hiddenPkgs,
                        onFolderManage = { manageFolder = it },
                        onMenu = { menuApp = it },
                        onOpen = { app ->
                            // App taps are never gated: a tap always opens the app now.
                            expression = JuniorExpression.Clicking
                            pulseIsland("Opening ${app.label}...")
                            scope.launch {
                                delay(180)
                                openAppNow(app)
                                expression = JuniorExpression.Happy
                                delay(400)
                                resetJunior()
                            }
                        },
                        onCustomize = { editingApp = it },
                    )
                }
            }

            // Panel dots + gesture pill (no text tabs, per JUNIOR OS design).
            Column(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in 0..2) {
                        val active = pagerState.currentPage == i
                        val dotWidthF by animateFloatAsState(
                            targetValue = if (active) 22f else 7f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 500f),
                            label = "pager-dot",
                        )
                        val dotWidth = dotWidthF.dp
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { scope.launch { pagerState.animateScrollToPage(i) } }
                                .semantics { contentDescription = "Panel ${i + 1}" }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .size(dotWidth, 7.dp)
                                    .clip(MikaShapes.Pill)
                                    .background(if (active) c.accent else c.ink3.copy(alpha = 0.35f)),
                            )
                        }
                    }
                }
                if (!effectiveGestures) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(14.dp))
                        .clickable { scope.launch { pagerState.animateScrollToPage(1) } }
                        .semantics { contentDescription = "Home panel" }
                        .padding(horizontal = 18.dp, vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(132.dp, 5.dp)
                            .clip(MikaShapes.Pill)
                            .background(c.ink.copy(alpha = 0.28f)),
                    )
                    }
                }
            }
        }

        // Pull-down shade strip overlays the top edge instead of taking
        // layout space, so the drawer search stays right at the top.
        var dragTotal by remember { mutableStateOf(0f) }
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .height(18.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dragTotal > 42f) shadeOpen = true
                            dragTotal = 0f
                        },
                        onDragCancel = { dragTotal = 0f },
                    ) { change, amount ->
                        change.consume()
                        dragTotal += amount
                    }
                },
        )

        if (shadeOpen) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.18f))
                    .clickable { shadeOpen = false },
            )
        }
        AnimatedVisibility(
            visible = shadeOpen,
            enter = fadeIn() + slideInVertically(initialOffsetY = { -it / 3 }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { -it / 3 }),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            ControlShade(
                dark = dark,
                summary = hubSummary,
                onClose = { shadeOpen = false },
                onToggleTheme = { onSetDark(!dark) },
                onOpenWifi = { openSettings(context, Intent(Settings.ACTION_WIFI_SETTINGS)) },
                onOpenBluetooth = { openSettings(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
                onOpenDnd = {
                    openSettings(
                        context,
                        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
                        Intent(Settings.ACTION_SOUND_SETTINGS),
                    )
                },
            )
        }

        menuApp?.let { app ->
            AppActionDialog(
                app = app,
                onDismiss = { menuApp = null },
                onOpenNow = {
                    menuApp = null
                    openAppNow(app)
                },
                onCustomizeNow = {
                    menuApp = null
                    editingApp = app
                },
                onFolderNow = {
                    menuApp = null
                    folderForApp = app
                },
                pinned = app.packageName in pinnedPkgs,
                hidden = app.packageName in hiddenPkgs,
                onPinNow = {
                    menuApp = null
                    pinnedPkgs = toggleStringPref(context, "pinned_pkgs", app.packageName)
                    expression = JuniorExpression.Happy
                    pulseIsland(if (app.packageName in pinnedPkgs) "Pinned to Home" else "Unpinned")
                    scope.launch {
                        delay(800)
                        resetJunior()
                    }
                },
                onHideNow = {
                    menuApp = null
                    hiddenPkgs = toggleStringPref(context, "hidden_pkgs", app.packageName).toSet()
                    expression = JuniorExpression.Happy
                    pulseIsland(if (app.packageName in hiddenPkgs) "App hidden" else "App visible")
                    scope.launch {
                        delay(800)
                        resetJunior()
                    }
                },
            )
        }

        if (showWidgetPicker) {
            WidgetPickerDialog(
                manager = widgetManager,
                onDismiss = { showWidgetPicker = false },
                onPick = { provider -> pickWidget(provider) },
            )
        }

        if (showWidgetMenu) {
            WidgetMenuDialog(
                onDismiss = { showWidgetMenu = false },
                onResize = {
                    showWidgetMenu = false
                    val sizes = listOf(240, 300, 360)
                    val next = sizes[(sizes.indexOf(widgetSizeDp).coerceAtLeast(0) + 1) % sizes.size]
                    widgetSizeDp = next
                    launcherPrefs(context).edit().putInt("widget_size_dp", next).apply()
                    val id = widgetId
                    if (id >= 0) {
                        val heightDp = (next * 0.45f).toInt().coerceAtLeast(110)
                        val opts = android.os.Bundle().apply {
                            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, next)
                            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
                            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, next)
                            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
                        }
                        runCatching { widgetManager.updateAppWidgetOptions(id, opts) }
                    }
                },
                onReplace = {
                    showWidgetMenu = false
                    showWidgetPicker = true
                },
                onRemove = {
                    showWidgetMenu = false
                    removeWidget()
                },
            )
        }

        manageFolder?.let { folderName ->
            val members = folders[folderName].orEmpty()
                .mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg } }
            FolderManageDialog(
                folderName = folderName,
                members = members,
                overrides = iconOverrides,
                color = folderColors[folderName],
                onDismiss = { manageFolder = null },
                onRename = { newName ->
                    renameFolder(context, folderName, newName)
                    foldersVersion++
                    manageFolder = newName
                },
                onDelete = {
                    deleteFolder(context, folderName)
                    foldersVersion++
                    manageFolder = null
                },
                onRemoveApp = { member ->
                    removeFromFolder(context, folderName, member.packageName)
                    foldersVersion++
                },
                onColor = { picked ->
                    setFolderColor(context, folderName, picked)
                    foldersVersion++
                },
            )
        }

        folderForApp?.let { app ->
            FolderDialog(
                app = app,
                existing = folders.keys.toList(),
                onDismiss = { folderForApp = null },
                onSave = { folderName ->
                    recordFolder(context, folderName, app.packageName)
                    foldersVersion++
                    folderForApp = null
                    expression = JuniorExpression.Happy
                    pulseIsland("Added to $folderName")
                    scope.launch {
                        delay(900)
                        resetJunior()
                    }
                },
            )
        }

        editingApp?.let { app ->
            IconStudioDialog(
                app = app,
                current = iconOverrides[app.packageName] ?: IconOverride(),
                onDismiss = { editingApp = null },
                onApply = { override ->
                    iconOverrides = iconOverrides + (app.packageName to override)
                    editingApp = null
                    scope.launch(Dispatchers.IO) { saveIconOverride(context, app.packageName, override) }
                    busy = true
                    expression = JuniorExpression.Happy
                    pulseIsland("Icon updated")
                    scope.launch {
                        delay(900)
                        resetJunior()
                    }
                },
            )
        }
    }
}

private fun Modifier.drawAmbientBlobs(dark: Boolean): Modifier = drawBehind {
    val cyan = if (dark) Color(0xFF164E63) else Color(0xFFBFDBFE)
    val indigo = if (dark) Color(0xFF312E81) else Color(0xFFE0E7FF)
    drawCircle(
        brush = Brush.radialGradient(listOf(cyan.copy(alpha = 0.55f), Color.Transparent)),
        radius = size.minDimension * 0.52f,
        center = Offset(size.width * 0.82f, size.height * 0.04f),
    )
    drawCircle(
        brush = Brush.radialGradient(listOf(indigo.copy(alpha = 0.5f), Color.Transparent)),
        radius = size.minDimension * 0.5f,
        center = Offset(size.width * 0.08f, size.height * 0.92f),
    )
}

@Composable
private fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val c = MikaTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = c.glass,
        border = BorderStroke(1.dp, c.glassEdge),
        shadowElevation = 2.dp,
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
private fun HubPanel(
    summary: HubSummary,
    dark: Boolean,
    onToggleTheme: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenAgent: () -> Unit,
    onOpenSettings: () -> Unit,
    onCleanCache: () -> Unit,
    onAddWidget: () -> Unit = {},
    onOpenDialer: () -> Unit = {},
) {
    val c = MikaTheme.colors
    val context = LocalContext.current
    val voiceSettings = remember(context) { runCatching { VoiceSettings.get(context) }.getOrNull() }
    val voiceFlow = remember(voiceSettings) { voiceSettings?.state ?: kotlinx.coroutines.flow.MutableStateFlow(VoiceSettingsState()) }
    val voiceState by voiceFlow.collectAsState()
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            voiceSettings?.setHotwordEnabled(true)
            HotwordService.start(context)
        }
    }
    fun setHotword(on: Boolean) {
        if (!on) {
            voiceSettings?.setHotwordEnabled(false)
            HotwordService.stop(context)
        } else if (
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            voiceSettings?.setHotwordEnabled(true)
            HotwordService.start(context)
        } else {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("Ecosystem Hub", style = MikaType.Title, color = c.ink, fontSize = 20.sp)
                Text("Live API quotas & controls", style = MikaType.Caption, color = c.ink3)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleTheme, modifier = Modifier.size(42.dp)) {
                    Icon(if (dark) MikaIcons.Sun else MikaIcons.Moon, contentDescription = "Toggle theme", tint = c.ink2)
                }
                IconButton(onClick = onOpenSettings, modifier = Modifier.size(42.dp)) {
                    Icon(MikaIcons.Gear, contentDescription = "Launcher settings", tint = c.ink2)
                }
            }
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("AI API Quotas", style = MikaType.BodyStrong, color = c.ink)
                Text(
                    "Live",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(MikaShapes.Pill).background(c.ok).padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            QuotaRow(
                label = "Gemini API",
                value = "${summary.geminiActiveKeys}/${summary.geminiKeys} active",
                fraction = if (summary.geminiKeys > 0) {
                    summary.geminiActiveKeys / summary.geminiKeys.toFloat()
                } else {
                    0f
                },
                brush = Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFF6366F1))),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                when {
                    summary.geminiKeys >= 5 && summary.geminiActiveKeys > 0 ->
                        "5-key rotation ready — quota শেষ হলে পরের key-এ shift হবে।"
                    summary.geminiKeys > 0 ->
                        "Add at least 5 Gemini keys for automatic rotation. Tap Manage keys."
                    else -> "No Gemini key found yet. Tap Manage keys to connect at least 5."
                },
                style = MikaType.Caption,
                color = c.ink2,
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (summary.hasMainModel) "Main model ready" else "Main model not configured",
                    style = MikaType.Caption,
                    color = if (summary.hasMainModel) c.ok else c.warn,
                )
                Text(
                    "Manage keys",
                    color = c.accent,
                    style = MikaType.Caption.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier
                        .clip(MikaShapes.Pill)
                        .clickable(onClick = onOpenModels)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                )
            }
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Text("Active Services", style = MikaType.BodyStrong, color = c.ink)
            Spacer(Modifier.height(10.dp))
            ServiceRow(
                label = "Hey Junior Wake",
                checked = voiceState.hotwordEnabled,
                onCheckedChange = ::setHotword,
            )
            ServiceRow(label = "Autonomous Agent", checked = true, onCheckedChange = { if (it) onOpenAgent() })
            ServiceRow(label = "Model Groups", checked = summary.modelGroups > 0, onCheckedChange = { if (it) onOpenModels() }, enabled = summary.modelGroups > 0)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenDialer)
                    .padding(vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Phone", style = MikaType.Body, color = c.ink)
                Text("JHA dialer", style = MikaType.Caption, color = c.accent, fontWeight = FontWeight.Bold)
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onAddWidget)
                    .padding(vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Widgets", style = MikaType.Body, color = c.ink)
                Text("Add / replace", style = MikaType.Caption, color = c.accent, fontWeight = FontWeight.Bold)
            }
        }

                if (summary.providerLines.isNotEmpty()) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("Providers", style = MikaType.BodyStrong, color = c.ink)
                Spacer(Modifier.height(8.dp))
                summary.providerLines.forEach { (name, value) ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(name, style = MikaType.Caption, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(value, style = MikaType.Caption.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
                    }
                }
            }
        }

GlassCard(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("AI Cache", style = MikaType.BodyStrong, color = c.ink, fontSize = 13.sp)
                    Text("${formatBytes(summary.cacheBytes)} reclaimable", style = MikaType.Caption, color = c.ink3)
                }
                Text(
                    "Clean",
                    color = Color.White,
                    style = MikaType.Caption.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier
                        .clip(MikaShapes.Pill)
                        .background(c.accent)
                        .clickable(onClick = onCleanCache)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun QuotaRow(label: String, value: String, fraction: Float, brush: Brush) {
    val c = MikaTheme.colors
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MikaType.Caption, color = c.ink2)
            Text(value, style = MikaType.Caption.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
        }
        Spacer(Modifier.height(5.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(MikaShapes.Pill)
                .background(c.fill),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                    .height(6.dp)
                    .clip(MikaShapes.Pill)
                    .background(brush),
            )
        }
    }
}

@Composable
private fun ServiceRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    val c = MikaTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MikaType.Body, color = c.ink)
        MikaSwitch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomePanel(
    now: LocalDateTime,
    expression: JuniorExpression,
    statusText: String = "",
    onWake: () -> Unit,
    onSwipeUp: () -> Unit = {},
    onDoubleTap: () -> Unit = {},
    notifCount: Int = 0,
    notifLatestApp: String = "",
    onNotifTap: () -> Unit = {},
    animationsActive: Boolean = true,
    dockApps: List<LauncherApp> = emptyList(),
    dockOverrides: Map<String, IconOverride> = emptyMap(),
    onOpenDockApp: (LauncherApp) -> Unit = {},
    widgetSlot: (@Composable () -> Unit)? = null,
    onWidgetLongPress: () -> Unit = {},
) {
    val c = MikaTheme.colors
    val locale = LocalContext.current.resources.configuration.locales.get(0) ?: Locale.getDefault()
    val timeText = remember(now, locale) { now.format(DateTimeFormatter.ofPattern("HH:mm", locale)) }
    val dateText = remember(now, locale) {
        now.format(DateTimeFormatter.ofPattern("EEEE, d MMM yyyy", locale))
    }
    var eyeTarget by remember { mutableStateOf(Offset.Zero) }
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(10.dp))
        Text(timeText, color = c.ink, fontSize = 52.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(dateText, color = c.ink3, fontSize = 13.sp, maxLines = 1)

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = {
                            if (total < -70f) onSwipeUp()
                            total = 0f
                        },
                        onDragCancel = { total = 0f },
                    ) { change, amount ->
                        total += amount
                        val p = change.position
                        eyeTarget = Offset(
                            ((p.x - size.width / 2f) / size.width.toFloat().coerceAtLeast(1f)).coerceIn(-1f, 1f),
                            ((p.y - size.height / 2f) / size.height.toFloat().coerceAtLeast(1f)).coerceIn(-1f, 1f),
                        )
                        change.consume()
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { onDoubleTap() })
                },
            contentAlignment = Alignment.Center,
        ) {
            AmbientHalo(expression = expression, animationsActive = animationsActive)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                JuniorRobot(expression = expression, onClick = onWake, animationsActive = animationsActive, eyeOffset = eyeTarget)
                if (expression != JuniorExpression.Idle || statusText.isNotBlank()) {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier
                            .clip(MikaShapes.Pill)
                            .background(c.glass)
                            .border(1.dp, c.glassEdge, MikaShapes.Pill)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(c.accent),
                        )
                        Text(
                            statusText.ifBlank {
                                when (expression) {
                                    JuniorExpression.Listening -> "Listening..."
                                    JuniorExpression.Thinking -> "Planning..."
                                    JuniorExpression.Running -> "Flying..."
                                    JuniorExpression.Clicking -> "Opening..."
                                    JuniorExpression.Happy -> "Done!"
                                    JuniorExpression.Speaking -> "Speaking..."
                                    JuniorExpression.Idle -> ""
                                }
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = c.ink2,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                if (notifCount > 0) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier
                            .clip(MikaShapes.Pill)
                            .background(c.glass)
                            .border(1.dp, c.glassEdge, MikaShapes.Pill)
                            .clickable(onClick = onNotifTap)
                            .semantics { contentDescription = "Open notifications" }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE5483D)),
                        )
                        Text(
                            "$notifCount notification${if (notifCount == 1) "" else "s"}" +
                                if (notifLatestApp.isNotBlank()) " · $notifLatestApp" else "",
                            color = c.ink2,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        if (widgetSlot != null) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = onWidgetLongPress,
                    )
                    .semantics { contentDescription = "Home widget, long press for options" },
            ) {
                widgetSlot()
            }
            Spacer(Modifier.height(10.dp))
        }

        if (dockApps.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = c.glass,
                    border = BorderStroke(1.dp, c.glassEdge),
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        dockApps.take(4).forEach { app ->
                            val override = dockOverrides[app.packageName]
                            val label = override?.label?.takeIf { it.isNotBlank() } ?: app.label
                            Column(
                                Modifier
                                    .clickable { onOpenDockApp(app) }
                                    .semantics { contentDescription = label },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                LauncherIcon(app = app, override = override, size = 46.dp)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    label,
                                    color = c.ink2,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun AmbientHalo(expression: JuniorExpression, animationsActive: Boolean = true) {
    val c = MikaTheme.colors
    val transition = rememberInfiniteTransition(label = "halo")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (animationsActive) 360f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (expression == JuniorExpression.Listening) 5200 else 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "halo-rotation",
    )
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (animationsActive) (2 * PI).toFloat() else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "halo-pulse",
    )
    Box(Modifier.size(290.dp), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2, size.height / 2)
            val baseRadius = size.minDimension * 0.34f
            val dots = 42
            for (i in 0 until dots) {
                val angle = (i.toDouble() / dots) * 2 * PI + rotation * PI / 180.0
                val radius = baseRadius + sin(pulse + i * 0.7) * 5f
                val dotSize = (1.4f + (i % 3) * 0.55f).dp.toPx()
                val alpha = (0.32f + 0.25f * (0.5f + 0.5f * sin(pulse + i).toFloat())).coerceIn(0.12f, 0.65f)
                drawCircle(
                    color = c.accent.copy(alpha = alpha),
                    radius = dotSize,
                    center = Offset(
                        center.x + (cos(angle) * radius).toFloat(),
                        center.y + (sin(angle) * radius).toFloat(),
                    ),
                )
            }
        }
    }
}

@Composable
private fun JuniorRobot(
    expression: JuniorExpression,
    onClick: () -> Unit,
    animationsActive: Boolean = true,
    eyeOffset: Offset = Offset.Zero,
) {
    val c = MikaTheme.colors
    val reduceMotion = MikaTheme.reduceMotion
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var blink by remember { mutableStateOf(false) }
    LaunchedEffect(expression) {
        while (true) {
            if ((expression == JuniorExpression.Idle || expression == JuniorExpression.Listening) && !reduceMotion && animationsActive) {
                blink = true
                delay(140)
                blink = false
                delay(3_400)
            } else {
                blink = false
                delay(400)
            }
        }
    }
    val floatTransition = rememberInfiniteTransition(label = "junior-float")
    val floatOffset by floatTransition.animateFloat(
        initialValue = if (animationsActive) -5f else 0f,
        targetValue = if (animationsActive) 5f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (expression == JuniorExpression.Clicking) 340 else 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "junior-float-offset",
    )
    val targetScale = when (expression) {
        JuniorExpression.Listening, JuniorExpression.Thinking, JuniorExpression.Speaking -> 1.12f
        JuniorExpression.Running -> 0.72f
        JuniorExpression.Clicking -> 0.92f
        else -> 1f
    }
    val scale by animateFloatAsState(
        targetValue = targetScale * if (pressed && !reduceMotion) 0.92f else 1f,
        animationSpec = if (reduceMotion) tween(1) else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 260f),
        label = "junior-scale",
    )
    val waveTime by floatTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (animationsActive) (2 * PI).toFloat() else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "junior-wave",
    )

    Box(
        Modifier
            .size(210.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = if (reduceMotion) 0f else floatOffset
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics { contentDescription = "Junior AI companion" },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val headCenter = Offset(w * 0.5f, h * 0.36f)
            val headSize = Size(w * 0.54f, h * 0.38f)
            val torsoCenter = Offset(w * 0.5f, h * 0.70f)

            // Hover glow / shadow
            drawOval(
                color = c.accent.copy(alpha = 0.24f),
                topLeft = Offset(w * 0.34f, h * 0.90f),
                size = Size(w * 0.32f, h * 0.055f),
            )

            // Floating hands
            val leftHand = when (expression) {
                JuniorExpression.Listening -> Offset(w * 0.20f, h * 0.56f)
                else -> Offset(w * 0.22f, h * 0.64f)
            }
            val rightHand = when (expression) {
                JuniorExpression.Thinking -> Offset(w * 0.78f, h * 0.52f)
                JuniorExpression.Listening -> Offset(w * 0.80f, h * 0.56f)
                else -> Offset(w * 0.78f, h * 0.64f)
            }
            val handRadius = w * 0.055f
            drawCircle(color = c.surface, radius = handRadius, center = leftHand)
            drawCircle(color = c.glassEdge, radius = handRadius, center = leftHand, style = Stroke(width = 1.2.dp.toPx()))
            drawCircle(color = c.accent.copy(alpha = 0.35f), radius = handRadius * 0.38f, center = leftHand)
            drawCircle(color = c.surface, radius = handRadius, center = rightHand)
            drawCircle(color = c.glassEdge, radius = handRadius, center = rightHand, style = Stroke(width = 1.2.dp.toPx()))
            drawCircle(color = c.accent.copy(alpha = 0.35f), radius = handRadius * 0.38f, center = rightHand)

            // Torso capsule
            drawOval(
                color = c.surface,
                topLeft = Offset(torsoCenter.x - w * 0.16f, torsoCenter.y - h * 0.15f),
                size = Size(w * 0.32f, h * 0.30f),
            )
            drawOval(
                color = c.glassEdge,
                topLeft = Offset(torsoCenter.x - w * 0.16f, torsoCenter.y - h * 0.15f),
                size = Size(w * 0.32f, h * 0.30f),
                style = Stroke(width = 1.2.dp.toPx()),
            )
            drawCircle(
                color = c.accent,
                radius = w * 0.045f,
                center = torsoCenter,
                style = Stroke(width = 3.dp.toPx()),
            )
            drawCircle(color = c.accent.copy(alpha = 0.8f), radius = w * 0.018f, center = torsoCenter)

            // Head shell
            drawOval(
                color = c.surface,
                topLeft = Offset(headCenter.x - headSize.width / 2, headCenter.y - headSize.height / 2),
                size = headSize,
            )
            drawOval(
                color = c.glassEdge,
                topLeft = Offset(headCenter.x - headSize.width / 2, headCenter.y - headSize.height / 2),
                size = headSize,
                style = Stroke(width = 1.2.dp.toPx()),
            )
            // Dark visor
            val visorSize = Size(headSize.width * 0.78f, headSize.height * 0.72f)
            drawOval(
                color = Color(0xFF05070D),
                topLeft = Offset(headCenter.x - visorSize.width / 2, headCenter.y - visorSize.height / 2),
                size = visorSize,
            )

            val eyeY = headCenter.y - h * 0.035f + eyeOffset.y * 4.dp.toPx()
            val leftEyeX = headCenter.x - w * 0.085f + eyeOffset.x * 6.dp.toPx()
            val rightEyeX = headCenter.x + w * 0.085f + eyeOffset.x * 6.dp.toPx()
            val eyeColor = Color(0xFF38E1FF)
            when (expression) {
                JuniorExpression.Happy -> {
                    drawArc(
                        color = eyeColor,
                        startAngle = 200f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(leftEyeX - w * 0.035f, eyeY - h * 0.025f),
                        size = Size(w * 0.07f, h * 0.05f),
                        style = Stroke(width = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                    )
                    drawArc(
                        color = eyeColor,
                        startAngle = 200f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(rightEyeX - w * 0.035f, eyeY - h * 0.025f),
                        size = Size(w * 0.07f, h * 0.05f),
                        style = Stroke(width = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                    )
                }
                JuniorExpression.Thinking -> {
                    drawRoundRect(
                        color = eyeColor,
                        topLeft = Offset(leftEyeX - w * 0.035f, eyeY - 2.dp.toPx()),
                        size = Size(w * 0.07f, 4.dp.toPx()),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(99.dp.toPx(), 99.dp.toPx()),
                    )
                    drawRoundRect(
                        color = eyeColor,
                        topLeft = Offset(rightEyeX - w * 0.035f, eyeY - 2.dp.toPx()),
                        size = Size(w * 0.07f, 4.dp.toPx()),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(99.dp.toPx(), 99.dp.toPx()),
                    )
                }
                else -> {
                    val eyeHeight = if (blink) h * 0.012f else if (expression == JuniorExpression.Listening || expression == JuniorExpression.Speaking) h * 0.055f else h * 0.045f
                    drawOval(
                        color = eyeColor,
                        topLeft = Offset(leftEyeX - w * 0.028f, eyeY - eyeHeight / 2),
                        size = Size(w * 0.056f, eyeHeight),
                    )
                    drawOval(
                        color = eyeColor,
                        topLeft = Offset(rightEyeX - w * 0.028f, eyeY - eyeHeight / 2),
                        size = Size(w * 0.056f, eyeHeight),
                    )
                }
            }

            val mouthY = headCenter.y + h * 0.075f
            when (expression) {
                JuniorExpression.Listening, JuniorExpression.Speaking -> {
                    for (i in 0..3) {
                        val barHeight = h * (0.018f + 0.014f * (0.5f + 0.5f * sin(waveTime + i * 1.4f)))
                        val x = headCenter.x + (i - 1.5f) * w * 0.035f
                        drawRoundRect(
                            color = eyeColor,
                            topLeft = Offset(x - w * 0.008f, mouthY - barHeight / 2),
                            size = Size(w * 0.016f, barHeight),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(99.dp.toPx(), 99.dp.toPx()),
                        )
                    }
                }
                JuniorExpression.Happy -> {
                    drawArc(
                        color = eyeColor,
                        startAngle = 20f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(headCenter.x - w * 0.045f, mouthY - h * 0.035f),
                        size = Size(w * 0.09f, h * 0.055f),
                        style = Stroke(width = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                    )
                }
                JuniorExpression.Thinking -> {
                    drawLine(
                        color = eyeColor,
                        start = Offset(headCenter.x - w * 0.03f, mouthY),
                        end = Offset(headCenter.x + w * 0.03f, mouthY),
                        strokeWidth = 3.dp.toPx(),
                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    )
                }
                else -> {
                    drawLine(
                        color = eyeColor,
                        start = Offset(headCenter.x - w * 0.025f, mouthY),
                        end = Offset(headCenter.x + w * 0.025f, mouthY),
                        strokeWidth = 3.dp.toPx(),
                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    )
                }
            }

            if (expression == JuniorExpression.Thinking) {
                drawArc(
                    color = c.accent.copy(alpha = 0.75f),
                    startAngle = -60f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(headCenter.x - headSize.width * 0.58f, headCenter.y - headSize.height * 0.78f),
                    size = Size(headSize.width * 1.16f, headSize.height * 0.42f),
                    style = Stroke(width = 2.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppsPanel(
    apps: List<LauncherApp>,
    overrides: Map<String, IconOverride>,
    recents: List<LauncherApp> = emptyList(),
    notifCounts: Map<String, Int> = emptyMap(),
    folders: Map<String, List<String>> = emptyMap(),
    folderColors: Map<String, Color> = emptyMap(),
    hiddenPkgs: Set<String> = emptySet(),
    onFolderManage: (String) -> Unit = {},
    onOpen: (LauncherApp) -> Unit,
    onCustomize: (LauncherApp) -> Unit,
    onMenu: (LauncherApp) -> Unit = {},
) {
    val c = MikaTheme.colors
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<String>("All") }
    val categories = listOf("All", "Social", "AI & Dev", "Media", "System")
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var showHidden by remember { mutableStateOf(false) }
    val drawerContext = LocalContext.current
    var sortMode by remember {
        mutableStateOf(launcherPrefs(drawerContext).getString("drawer_sort", "name") ?: "name")
    }
    val listState = rememberLazyListState()
    val drawerScope = rememberCoroutineScope()
    var contactsTick by remember { mutableIntStateOf(0) }
    val contactsPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { contactsTick++ }
    val hasContactsPerm = ContextCompat.checkSelfPermission(
        drawerContext, Manifest.permission.READ_CONTACTS,
    ) == PackageManager.PERMISSION_GRANTED
    val contactHits by produceState(
        initialValue = emptyList<ContactHit>(),
        query, hasContactsPerm, contactsTick,
    ) {
        value = if (hasContactsPerm && query.trim().length >= 2) {
            delay(250)
            withContext(Dispatchers.IO) { loadContacts(drawerContext, query) }
        } else {
            emptyList()
        }
    }
    val settingHits = remember(query) { searchSettingsHits(query) }
    val filtered = remember(apps, overrides, query, category, selectedFolder, folders, hiddenPkgs, showHidden, sortMode, recents) {
        val recentIndex = recents.mapIndexed { index, app -> app.packageName to index }.toMap()
        val q = query.trim().lowercase(Locale.ROOT)
        val folderPkgs = selectedFolder?.let { folders[it].orEmpty().toSet() }
        apps.filter { app ->
            val label = overrides[app.packageName]?.label?.takeIf { it.isNotBlank() } ?: app.label
            val categoryMatches = when (category) {
                "All" -> true
                "Social" -> app.category == LauncherCategory.Social
                "AI & Dev" -> app.category == LauncherCategory.AiDev
                "Media" -> app.category == LauncherCategory.Media
                else -> app.category == LauncherCategory.System
            }
            val folderMatches = folderPkgs == null || app.packageName in folderPkgs
            val hiddenMatches = showHidden || app.packageName !in hiddenPkgs
            folderMatches && categoryMatches && hiddenMatches &&
                (q.isEmpty() || label.lowercase(Locale.ROOT).contains(q) || app.packageName.contains(q))
        }.let { list ->
            when (sortMode) {
                "recent" -> list.sortedWith(
                    compareBy(
                        { recentIndex[it.packageName] ?: Int.MAX_VALUE },
                        { it.label.lowercase(Locale.ROOT) },
                    ),
                )
                else -> list.sortedBy {
                    (overrides[it.packageName]?.label?.takeIf { label -> label.isNotBlank() } ?: it.label)
                        .lowercase(Locale.ROOT)
                }
            }
        }
    }

    val scrubLetters = remember(filtered) {
        filtered.mapNotNull { app ->
            val label = overrides[app.packageName]?.label?.takeIf { it.isNotBlank() } ?: app.label
            label.firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' }?.toString() ?: "#"
        }.distinct().sorted()
    }

    fun scrollToLetter(letter: String) {
        val index = filtered.indexOfFirst { app ->
            val label = overrides[app.packageName]?.label?.takeIf { it.isNotBlank() } ?: app.label
            (label.firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' }?.toString() ?: "#") == letter
        }
        if (index < 0) return
        val target = 1 + index / 4
        drawerScope.launch {
            runCatching { listState.animateScrollToItem(target) }
        }
    }

    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Apps", style = MikaType.Title, color = c.ink, fontSize = 17.sp)
                    Spacer(Modifier.width(6.dp))
                    Text("(${filtered.size})", style = MikaType.Caption, color = c.ink3)
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = { if (filtered.isNotEmpty()) onCustomize(filtered.first()) },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(MikaIcons.Spark, contentDescription = "Icon Studio", tint = c.accent, modifier = Modifier.size(19.dp))
                    }
                }

                Spacer(Modifier.height(3.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = c.glass,
                    border = BorderStroke(1.dp, c.glassEdge),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(MikaIcons.Search, contentDescription = null, tint = c.ink3, modifier = Modifier.size(16.dp))
                        TextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier
                                .weight(1f)
                                .semantics { contentDescription = "Search apps" },
                            placeholder = { Text("Search apps...", color = c.ink3) },
                            singleLine = true,
                            textStyle = MikaType.Body.copy(color = c.ink, fontSize = 14.sp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                disabledContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                disabledIndicatorColor = Color.Transparent,
                                cursorColor = c.accent,
                            ),
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    categories.forEach { item ->
                        val selected = category == item
                        Text(
                            item,
                            color = if (selected) Color.White else c.ink2,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(MikaShapes.Pill)
                                .background(if (selected) c.accent else c.glass)
                                .border(1.dp, if (selected) Color.Transparent else c.glassEdge, MikaShapes.Pill)
                                .clickable {
                                    category = item
                                    selectedFolder = null
                                }
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            maxLines = 1,
                        )
                    }
                    folders.keys.forEach { folderName ->
                        val selected = selectedFolder == folderName
                        val folderColor = folderColors[folderName]
                        Text(
                            folderName,
                            color = if (selected) Color.White else c.ink2,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(MikaShapes.Pill)
                                .background(
                                    when {
                                        selected -> c.accent
                                        folderColor != null -> folderColor.copy(alpha = 0.28f)
                                        else -> c.accentSoft
                                    },
                                )
                                .border(1.dp, if (selected) Color.Transparent else c.glassEdge, MikaShapes.Pill)
                                .combinedClickable(
                                    onClick = { selectedFolder = if (selected) null else folderName },
                                    onLongClick = { onFolderManage(folderName) },
                                )
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            maxLines = 1,
                        )
                    }
                    Text(
                        if (sortMode == "recent") "Sort: Recent" else "Sort: A–Z",
                        color = c.ink2,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(MikaShapes.Pill)
                            .background(c.glass)
                            .border(1.dp, c.glassEdge, MikaShapes.Pill)
                            .clickable {
                                sortMode = if (sortMode == "recent") "name" else "recent"
                                launcherPrefs(drawerContext).edit()
                                    .putString("drawer_sort", sortMode).apply()
                            }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        maxLines = 1,
                    )
                    if (hiddenPkgs.isNotEmpty()) {
                        Text(
                            "Hidden (${hiddenPkgs.size})",
                            color = if (showHidden) Color.White else c.ink2,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(MikaShapes.Pill)
                                .background(if (showHidden) c.accent else c.glass)
                                .border(1.dp, if (showHidden) Color.Transparent else c.glassEdge, MikaShapes.Pill)
                                .clickable { showHidden = !showHidden }
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            maxLines = 1,
                        )
                    }
                }

                if (query.isNotBlank()) {
                    if (contactHits.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("Contacts", style = MikaType.Label, color = c.ink3)
                        Spacer(Modifier.height(4.dp))
                        contactHits.forEach { hit ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        openSettings(
                                            drawerContext,
                                            Intent(Intent.ACTION_DIAL, Uri.parse("tel:${hit.number}")),
                                        )
                                    }
                                    .semantics { contentDescription = "Call ${hit.name}" }
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(MikaIcons.Handset, contentDescription = null, tint = c.accent, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(hit.name, style = MikaType.Body, color = c.ink, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(hit.number, style = MikaType.Caption, color = c.ink3, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                    } else if (!hasContactsPerm && query.trim().length >= 2) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Allow contacts to search people",
                            color = c.accent,
                            style = MikaType.Caption.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier
                                .clip(MikaShapes.Pill)
                                .clickable { contactsPermission.launch(Manifest.permission.READ_CONTACTS) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                        )
                    }
                    if (settingHits.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("Settings", style = MikaType.Label, color = c.ink3)
                        Spacer(Modifier.height(4.dp))
                        settingHits.forEach { hit ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val intent = Intent(hit.action)
                                        if (hit.data.isNotBlank()) intent.data = Uri.parse(hit.data)
                                        openSettings(drawerContext, intent)
                                    }
                                    .semantics { contentDescription = hit.label }
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(MikaIcons.Gear, contentDescription = null, tint = c.accent, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(hit.label, style = MikaType.Body, color = c.ink, fontSize = 13.sp, maxLines = 1)
                            }
                        }
                    }
                }

                if (category == "All" && query.isBlank() && selectedFolder == null && recents.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("Recent", style = MikaType.Label, color = c.ink3)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        recents.take(8).forEach { app ->
                            val override = overrides[app.packageName]
                            val label = override?.label?.takeIf { it.isNotBlank() } ?: app.label
                            Column(
                                Modifier
                                    .clickable { onOpen(app) }
                                    .semantics { contentDescription = label },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                LauncherIcon(app = app, override = override, size = 40.dp)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    label,
                                    color = c.ink,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
            }
        }

        if (apps.isEmpty()) {
            item {
                Text("Loading apps...", color = c.ink3, style = MikaType.Caption)
            }
        } else if (filtered.isEmpty()) {
            item {
                Text("No apps match your search.", color = c.ink3, style = MikaType.Caption)
            }
        } else {
            lazyItems(
                items = filtered.chunked(4),
                key = { row -> row.joinToString("|") { it.packageName } },
            ) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { app ->
                        val override = overrides[app.packageName]
                        val label = override?.label?.takeIf { it.isNotBlank() } ?: app.label
                        Column(
                            Modifier
                                .weight(1f)
                                .combinedClickable(
                                    onClick = { onOpen(app) },
                                    onLongClick = { onMenu(app) },
                                )
                                .semantics { contentDescription = label },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            LauncherIcon(app = app, override = override, badge = notifCounts[app.packageName] ?: 0)
                            Spacer(Modifier.height(5.dp))
                            Text(
                                label,
                                color = c.ink,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }

    if (scrubLetters.isNotEmpty() && query.isBlank()) {
        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 3.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(c.glass)
                .border(1.dp, c.glassEdge, RoundedCornerShape(14.dp))
                .pointerInput(scrubLetters) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            val fraction = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val index = (fraction * scrubLetters.size).toInt().coerceIn(0, scrubLetters.lastIndex)
                            scrollToLetter(scrubLetters[index])
                        },
                        onDragCancel = {},
                    ) { change, _ ->
                        val fraction = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val index = (fraction * scrubLetters.size).toInt().coerceIn(0, scrubLetters.lastIndex)
                        scrollToLetter(scrubLetters[index])
                        change.consume()
                    }
                }
                .padding(horizontal = 5.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            scrubLetters.forEach { letter ->
                Text(
                    letter,
                    color = c.ink2,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { scrollToLetter(letter) }
                        .padding(horizontal = 2.dp, vertical = 1.dp)
                        .semantics { contentDescription = "Jump to $letter" },
                )
            }
        }
    }
    }
}

@Composable
private fun LauncherIcon(app: LauncherApp, override: IconOverride?, size: Dp = 58.dp, badge: Int = 0) {
    val context = LocalContext.current
    var bitmap by remember(app.packageName) { mutableStateOf(app.icon) }
    LaunchedEffect(app.packageName) {
        if (bitmap == null) {
            bitmap = withContext(Dispatchers.IO) { LauncherIconCache.load(context, app.packageName) }
        }
    }
    val shape = iconShape(override?.shape ?: LauncherIconShape.Squircle)
    val glyph = override?.glyph?.trim().orEmpty()
    Box(Modifier.size(size)) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(shape),
            contentAlignment = Alignment.Center,
        ) {
            if (override != null && (glyph.isNotEmpty() || override.colors.isNotEmpty())) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            if (override.shape == LauncherIconShape.GlassTile) {
                                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.10f)))
                            } else {
                                Brush.linearGradient(colors = override.colors.ifEmpty { listOf(Color(0xFF38BDF8), Color(0xFF2563EB)) })
                            },
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent)),
                            shape = shape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        glyph.ifBlank { app.label.firstOrNull()?.uppercase() ?: "?" },
                        color = Color.White,
                        fontSize = if (glyph.length > 2) 18.sp else 24.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            } else if (bitmap != null) {
                Image(bitmap = bitmap!!, contentDescription = null, modifier = Modifier.fillMaxSize())
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF2563EB)))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(app.label.firstOrNull()?.uppercase() ?: "?", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (badge > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 3.dp, y = (-3).dp)
                    .size(if (badge > 9) 22.dp else 18.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE5483D))
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    badge.coerceAtMost(99).toString(),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun iconShape(shape: LauncherIconShape): Shape = when (shape) {
    LauncherIconShape.Squircle -> RoundedCornerShape(28)
    LauncherIconShape.Circle -> CircleShape
    LauncherIconShape.GlassTile -> RoundedCornerShape(18.dp)
    LauncherIconShape.Hexagon -> GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        moveTo(w * 0.25f, 0f)
        lineTo(w * 0.75f, 0f)
        lineTo(w, h * 0.5f)
        lineTo(w * 0.75f, h)
        lineTo(w * 0.25f, h)
        lineTo(0f, h * 0.5f)
        close()
    }
}

@Composable
private fun AppActionRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    val c = MikaTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = c.ink2, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MikaType.Body, color = c.ink)
    }
}

@Composable
private fun AppActionDialog(
    app: LauncherApp,
    onDismiss: () -> Unit,
    onOpenNow: () -> Unit,
    onCustomizeNow: () -> Unit,
    onFolderNow: () -> Unit = {},
    pinned: Boolean = false,
    hidden: Boolean = false,
    onPinNow: () -> Unit = {},
    onHideNow: () -> Unit = {},
) {
    val c = MikaTheme.colors
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = c.surface) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LauncherIcon(app = app, override = null)
                    Column(Modifier.weight(1f)) {
                        Text(app.label, style = MikaType.BodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(app.packageName, style = MikaType.Caption, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(MikaIcons.Close, contentDescription = "Close", tint = c.ink3)
                    }
                }
                AppActionRow("Open", MikaIcons.Forward) { onOpenNow() }
                AppActionRow("Icon Studio", MikaIcons.Spark) { onCustomizeNow() }
                AppActionRow("Add to folder…", MikaIcons.Folder) { onFolderNow() }
                AppActionRow(if (pinned) "Unpin from Home" else "Pin to Home", MikaIcons.Pin) { onPinNow() }
                AppActionRow(if (hidden) "Unhide app" else "Hide app", MikaIcons.EyeOff) { onHideNow() }
                AppActionRow("App info", MikaIcons.Info) {
                    openSettings(
                        context,
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}")),
                    )
                    onDismiss()
                }
                AppActionRow("Uninstall", MikaIcons.Trash) {
                    openSettings(
                        context,
                        Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}")),
                    )
                    onDismiss()
                }
            }
        }
    }
}

@Composable
private fun FolderDialog(
    app: LauncherApp,
    existing: List<String>,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val c = MikaTheme.colors
    var name by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = c.surface) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Add ${app.label} to folder", style = MikaType.Title, color = c.ink)
                    IconButton(onClick = onDismiss) {
                        Icon(MikaIcons.Close, contentDescription = "Close", tint = c.ink3)
                    }
                }
                StudioField(name, { name = it }, "Folder name")
                if (existing.isNotEmpty()) {
                    Text("Existing folders", style = MikaType.Label, color = c.ink3)
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        existing.forEach { folderName ->
                            Text(
                                folderName,
                                color = c.ink2,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(MikaShapes.Pill)
                                    .background(c.accentSoft)
                                    .clickable { onSave(folderName) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                maxLines = 1,
                            )
                        }
                    }
                }
                Text(
                    "Save to folder",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.accent)
                        .clickable {
                            val trimmed = name.trim()
                            if (trimmed.isNotEmpty()) onSave(trimmed)
                        }
                        .padding(vertical = 13.dp),
                )
            }
        }
    }
}

@Composable
private fun WidgetPickerDialog(
    manager: AppWidgetManager,
    onDismiss: () -> Unit,
    onPick: (AppWidgetProviderInfo) -> Unit,
) {
    val c = MikaTheme.colors
    val context = LocalContext.current
    val providers by produceState(initialValue = emptyList<AppWidgetProviderInfo>(), manager) {
        value = withContext(Dispatchers.IO) {
            runCatching { manager.installedProviders }
                .getOrDefault(emptyList())
                .sortedBy { it.loadLabel(context.packageManager) }
        }
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = c.surface) {
            Column(
                Modifier
                    .padding(18.dp)
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Add widget", style = MikaType.Title, color = c.ink)
                    IconButton(onClick = onDismiss) {
                        Icon(MikaIcons.Close, contentDescription = "Close", tint = c.ink3)
                    }
                }
                if (providers.isEmpty()) {
                    Text("Loading widgets…", style = MikaType.Caption, color = c.ink3)
                } else {
                    providers.forEach { provider ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onPick(provider) }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    provider.loadLabel(context.packageManager),
                                    style = MikaType.Body,
                                    color = c.ink,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    provider.provider.flattenToShortString(),
                                    style = MikaType.Caption,
                                    color = c.ink3,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(MikaIcons.Forward, contentDescription = null, tint = c.ink3, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetMenuDialog(
    onDismiss: () -> Unit,
    onResize: () -> Unit,
    onReplace: () -> Unit,
    onRemove: () -> Unit,
) {
    val c = MikaTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = c.surface) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Widget", style = MikaType.Title, color = c.ink)
                    IconButton(onClick = onDismiss) {
                        Icon(MikaIcons.Close, contentDescription = "Close", tint = c.ink3)
                    }
                }
                AppActionRow("Resize", MikaIcons.Apps) { onResize() }
                AppActionRow("Replace widget", MikaIcons.Refresh) { onReplace() }
                AppActionRow("Remove widget", MikaIcons.Trash) { onRemove() }
            }
        }
    }
}

@Composable
private fun FolderManageDialog(
    folderName: String,
    members: List<LauncherApp>,
    overrides: Map<String, IconOverride>,
    color: Color?,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onRemoveApp: (LauncherApp) -> Unit,
    onColor: (Color?) -> Unit,
) {
    val c = MikaTheme.colors
    var name by remember(folderName) { mutableStateOf(folderName) }
    val swatches = remember {
        listOf(
            Color(0xFF38BDF8), Color(0xFF34D399), Color(0xFFA78BFA),
            Color(0xFFFB7185), Color(0xFFFBBF24), Color(0xFF64748B),
        )
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = c.surface) {
            Column(
                Modifier
                    .padding(18.dp)
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Folder · $folderName", style = MikaType.Title, color = c.ink)
                    IconButton(onClick = onDismiss) {
                        Icon(MikaIcons.Close, contentDescription = "Close", tint = c.ink3)
                    }
                }
                StudioField(name, { name = it }, "Folder name")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Rename",
                        color = if (name.trim().isNotEmpty() && name.trim() != folderName) Color.White else c.ink3,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (name.trim().isNotEmpty() && name.trim() != folderName) c.accent else c.fill)
                            .clickable(enabled = name.trim().isNotEmpty() && name.trim() != folderName) {
                                onRename(name.trim())
                            }
                            .padding(vertical = 11.dp),
                    )
                    Text(
                        "Delete folder",
                        color = Color(0xFFE5483D),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.badSoft)
                            .clickable(onClick = onDelete)
                            .padding(vertical = 11.dp),
                    )
                }
                Text("Folder colour", style = MikaType.Label, color = c.ink2)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(c.fill)
                            .border(1.dp, c.glassEdge, CircleShape)
                            .clickable { onColor(null) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(MikaIcons.Close, contentDescription = "No colour", tint = c.ink3, modifier = Modifier.size(14.dp))
                    }
                    swatches.forEach { swatch ->
                        Box(
                            Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    width = if (color == swatch) 2.dp else 0.dp,
                                    color = if (color == swatch) c.ink else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable { onColor(swatch) },
                        )
                    }
                }
                Text("Apps in folder (${members.size})", style = MikaType.Label, color = c.ink2)
                if (members.isEmpty()) {
                    Text("No apps yet — add some from an app's long-press menu.", style = MikaType.Caption, color = c.ink3)
                } else {
                    members.forEach { app ->
                        val override = overrides[app.packageName]
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LauncherIcon(app = app, override = override, size = 36.dp)
                            Text(
                                override?.label?.takeIf { it.isNotBlank() } ?: app.label,
                                style = MikaType.Body,
                                color = c.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { onRemoveApp(app) }, modifier = Modifier.size(36.dp)) {
                                Icon(MikaIcons.Close, contentDescription = "Remove from folder", tint = c.ink3)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IconStudioDialog(
    app: LauncherApp,
    current: IconOverride,
    onDismiss: () -> Unit,
    onApply: (IconOverride) -> Unit,
) {
    val c = MikaTheme.colors
    var label by remember(app.packageName) { mutableStateOf(current.label.ifBlank { app.label }) }
    var glyph by remember(app.packageName) { mutableStateOf(current.glyph) }
    var shape by remember(app.packageName) { mutableStateOf(current.shape) }
    var colorIndex by remember(app.packageName) { mutableIntStateOf(0) }
    val gradients = remember {
        listOf(
            Color(0xFF34D399) to Color(0xFF059669),
            Color(0xFF38BDF8) to Color(0xFF2563EB),
            Color(0xFFA78BFA) to Color(0xFF4F46E5),
            Color(0xFFFB7185) to Color(0xFFE11D48),
            Color(0xFFFBBF24) to Color(0xFFEA580C),
            Color(0xFF475569) to Color(0xFF0F172A),
        )
    }
    val selected = gradients[colorIndex]

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = c.surface) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Custom Icon Studio", style = MikaType.Title, color = c.ink)
                    IconButton(onClick = onDismiss) {
                        Icon(MikaIcons.Close, contentDescription = "Close", tint = c.ink3)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        Modifier
                            .size(72.dp)
                            .clip(iconShape(shape))
                            .background(Brush.linearGradient(listOf(selected.first, selected.second))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            glyph.ifBlank { label.firstOrNull()?.uppercase() ?: "?" },
                            color = Color.White,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudioField(label, { label = it }, "App label")
                        StudioField(glyph, { glyph = it }, "Emoji / Icon")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LauncherIconShape.entries.forEach { item ->
                        val selectedShape = shape == item
                        Text(
                            item.name,
                            color = if (selectedShape) Color.White else c.ink2,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(MikaShapes.Pill)
                                .background(if (selectedShape) c.accent else c.fill)
                                .clickable { shape = item }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    gradients.forEachIndexed { index, pair ->
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(pair.first, pair.second)))
                                .border(
                                    width = if (index == colorIndex) 2.dp else 0.dp,
                                    color = if (index == colorIndex) c.ink else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable { colorIndex = index },
                        )
                    }
                }
                Text(
                    "Apply Icon",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.accent)
                        .clickable {
                            onApply(
                                IconOverride(
                                    label = label.trim().ifBlank { app.label },
                                    glyph = glyph.trim(),
                                    shape = shape,
                                    colors = listOf(selected.first, selected.second),
                                ),
                            )
                        }
                        .padding(vertical = 13.dp),
                )
            }
        }
    }
}

@Composable
private fun StudioField(value: String, onChange: (String) -> Unit, placeholder: String) {
    val c = MikaTheme.colors
    TextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(placeholder, color = c.ink3) },
        singleLine = true,
        textStyle = MikaType.Body.copy(color = c.ink),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = c.fill,
            unfocusedContainerColor = c.fill,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = c.accent,
        ),
    )
}

@Composable
private fun ControlShade(
    dark: Boolean,
    summary: HubSummary,
    onClose: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenDnd: () -> Unit,
) {
    val c = MikaTheme.colors
    val context = LocalContext.current
    var brightness by remember {
        mutableFloatStateOf(brightnessFraction(context))
    }
    var volume by remember {
        mutableFloatStateOf(volumeFraction(context))
    }
    val wifiOn = remember(context) { wifiEnabled(context) }
    val btOn = remember(context) { bluetoothEnabled(context) }
    val dndOn = remember(context) { dndEnabled(context) }
    val notifs by produceState(initialValue = emptyList<StatusBarNotification>(), context) {
        value = withContext(Dispatchers.IO) {
            NoticeListenerService.current?.activeOrNull()?.toList().orEmpty()
                .sortedByDescending { it.postTime }
                .take(6)
        }
    }
    val listenerOn = NoticeListenerService.current != null
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 640.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .statusBarsPadding(),
        shape = RoundedCornerShape(26.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.glassEdge),
        shadowElevation = 10.dp,
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Control Center", style = MikaType.Title, color = c.ink, fontSize = 18.sp)
                IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                    Icon(MikaIcons.Close, contentDescription = "Close controls", tint = c.ink3)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ToggleTile("Wi-Fi", "((•))", wifiOn, Modifier.weight(1f), onOpenWifi)
                ToggleTile("BT", "B", btOn, Modifier.weight(1f), onOpenBluetooth)
                ToggleTile("Theme", if (dark) "☾" else "☀", dark, Modifier.weight(1f), onToggleTheme)
                ToggleTile("DND", "☾", dndOn, Modifier.weight(1f), onOpenDnd)
                ToggleTile("Lock", "🔒", false, Modifier.weight(1f)) {
                    runCatching {
                        ScreenAccessibility.instance.value?.performGlobalAction(
                            android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN,
                        )
                    }
                    onClose()
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("☀", color = c.ink2, fontSize = 16.sp)
                Slider(
                    value = brightness,
                    onValueChange = { brightness = it },
                    onValueChangeFinished = { setBrightness(context, brightness) },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("♪", color = c.ink2, fontSize = 16.sp)
                Slider(
                    value = volume,
                    onValueChange = { volume = it },
                    onValueChangeFinished = { setVolume(context, volume) },
                    modifier = Modifier.weight(1f),
                )
            }
            Surface(shape = RoundedCornerShape(18.dp), color = c.surface.copy(alpha = 0.55f)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Junior AI Summary", style = MikaType.BodyStrong, color = c.ink, fontSize = 13.sp)
                    Text(
                        when {
                            !listenerOn ->
                                "Notification access is off — Junior can't summarize notifications yet."
                            notifs.isEmpty() -> "All clear — no active notifications right now."
                            else ->
                                "${notifs.size} active notification${if (notifs.size == 1) "" else "s"}. " +
                                    "Latest from ${notifAppLabel(context, notifs.first().packageName)}."
                        },
                        style = MikaType.Caption,
                        color = c.ink2,
                    )
                    if (!listenerOn) {
                        Text(
                            "Open notification access",
                            color = c.accent,
                            style = MikaType.Caption.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier
                                .clip(MikaShapes.Pill)
                                .clickable {
                                    openSettings(
                                        context,
                                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
                                        Intent(Settings.ACTION_SETTINGS),
                                    )
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                        )
                    }
                }
            }

            notifs.forEach { sbn ->
                val extras = sbn.notification.extras
                val title = extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString().orEmpty()
                val body = extras.getCharSequence(android.app.Notification.EXTRA_TEXT)?.toString().orEmpty()
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = c.surface.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            runCatching { sbn.notification.contentIntent?.send() }
                            onClose()
                        },
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                notifAppLabel(context, sbn.packageName),
                                style = MikaType.BodyStrong,
                                color = c.ink,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(notifTime(sbn.postTime), style = MikaType.Caption, color = c.ink3)
                        }
                        if (title.isNotBlank()) {
                            Text(title, style = MikaType.Caption, color = c.ink2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        if (body.isNotBlank()) {
                            Text(body, style = MikaType.Caption, color = c.ink3, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleTile(label: String, symbol: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = MikaTheme.colors
    Surface(
        modifier = modifier.height(62.dp),
        shape = RoundedCornerShape(18.dp),
        color = if (on) c.accent else c.surface.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, c.glassEdge),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .clickable(onClick = onClick)
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(symbol, color = if (on) Color.White else c.ink2, fontSize = if (symbol.length > 2) 15.sp else 18.sp, fontWeight = FontWeight.Bold)
            Text(label, color = if (on) Color.White else c.ink2, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun wifiEnabled(context: Context): Boolean = runCatching {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val network = cm?.activeNetwork ?: return false
    cm.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
}.getOrDefault(false)

private fun bluetoothEnabled(context: Context): Boolean = runCatching {
    context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true
}.getOrDefault(false)

private fun dndEnabled(context: Context): Boolean = runCatching {
    val nm = context.getSystemService(NotificationManager::class.java)
    nm != null && nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
}.getOrDefault(false)

private fun notifAppLabel(context: Context, pkg: String): String = runCatching {
    val pm = context.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
}.getOrDefault(pkg)

private fun notifTime(postTime: Long): String =
    java.text.SimpleDateFormat("HH:mm", Locale.getDefault()).format(java.util.Date(postTime))

private fun brightnessFraction(context: Context): Float {
    val value = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
    }.getOrDefault(128)
    return (value / 255f).coerceIn(0.08f, 1f)
}

private fun volumeFraction(context: Context): Float {
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0.5f
    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
    return current / max.toFloat()
}

private fun setBrightness(context: Context, fraction: Float) {
    if (!Settings.System.canWrite(context)) {
        openSettings(
            context,
            Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, android.net.Uri.parse("package:${context.packageName}")),
        )
        return
    }
    runCatching {
        Settings.System.putInt(
            context.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
        )
        Settings.System.putInt(
            context.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS,
            (fraction.coerceIn(0f, 1f) * 255).roundToInt().coerceIn(1, 255),
        )
    }
}

private fun setVolume(context: Context, fraction: Float) {
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    runCatching {
        audio.setStreamVolume(
            AudioManager.STREAM_MUSIC,
            (fraction.coerceIn(0f, 1f) * max).roundToInt(),
            0,
        )
    }
}

private fun loadLauncherApps(context: Context): List<LauncherApp> {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val resolves = runCatching { pm.queryIntentActivities(intent, 0) }.getOrDefault(emptyList())
    val seen = mutableSetOf<String>()
    return resolves.mapNotNull { resolve ->
        val info = resolve.activityInfo ?: return@mapNotNull null
        // One drawer entry per package; its icon is decoded lazily in LauncherIconCache.
        if (!seen.add(info.packageName)) return@mapNotNull null
        val appInfo = info.applicationInfo
        val label = runCatching { resolve.loadLabel(pm).toString() }
            .getOrDefault(info.packageName)
            .ifBlank { info.packageName }
        val category = classifyLauncherCategory(
            packageName = info.packageName,
            applicationCategory = appInfo?.category ?: ApplicationInfo.CATEGORY_UNDEFINED,
            isSystem = (appInfo?.flags ?: 0) and ApplicationInfo.FLAG_SYSTEM != 0,
        )
        LauncherApp(
            label = label,
            packageName = info.packageName,
            className = info.name,
            category = category,
            icon = null,
        )
    }.sortedBy { it.label.lowercase(Locale.ROOT) }
}

private object LauncherIconCache {
    private val cache = mutableMapOf<String, ImageBitmap?>()

    fun load(context: Context, packageName: String): ImageBitmap? {
        synchronized(cache) {
            if (cache.containsKey(packageName)) return cache[packageName]
        }
        val bitmap = runCatching {
            drawableToImageBitmap(context.packageManager.getApplicationIcon(packageName))
        }.getOrNull()
        synchronized(cache) { cache[packageName] = bitmap }
        return bitmap
    }
}

private fun drawableToImageBitmap(
    drawable: android.graphics.drawable.Drawable?,
    size: Int = 96,
): ImageBitmap? {
    if (drawable == null) return null
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    drawable.setBounds(0, 0, size, size)
    drawable.draw(canvas)
    return bitmap.asImageBitmap()
}

private fun loadHubSummary(context: Context): HubSummary {
    val gemini = runCatching {
        val store = ProviderStore.get(context)
        val providers = store.providers.value.filter { it.kind == ProviderConfig.Kind.Gemini }
        val keys = providers.sumOf { store.providerKeys(it.id).size }
        val active = providers.sumOf { KeyPoolManager.shared.activeKeyCount(it.id) }
        GeminiHub(providers.size, keys, active, store.roles.value.hasMain, store.groups.value.size)
    }.getOrNull()
    val providerLines = runCatching {
        val store = ProviderStore.get(context)
        store.providers.value.map { provider ->
            val total = store.providerKeys(provider.id).size
            val active = KeyPoolManager.shared.activeKeyCount(provider.id)
            provider.name to if (total > 0) "$active/$total keys" else "no key"
        }
    }.getOrDefault(emptyList())
    return HubSummary(
        geminiProviders = gemini?.providers ?: 0,
        geminiKeys = gemini?.keys ?: 0,
        geminiActiveKeys = gemini?.active ?: 0,
        hasMainModel = gemini?.hasMain ?: false,
        modelGroups = gemini?.groups ?: 0,
        providerLines = providerLines,
        cacheBytes = dirSize(context.cacheDir),
    )
}

private fun dirSize(file: File?): Long {
    if (file == null || !file.exists()) return 0
    return if (file.isDirectory) {
        file.listFiles()?.sumOf { dirSize(it) } ?: 0
    } else {
        file.length()
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    bytes < 1024 * 1024 * 1024 -> "${bytes * 10 / (1024 * 1024) / 10.0} MB"
    else -> "${bytes * 10 / (1024 * 1024 * 1024) / 10.0} GB"
}

internal fun containsBengali(text: String): Boolean = text.any { it.code in 0x0980..0x09FF }

/** System TTS for short launcher replies; honours the app's voice on/off setting. */
private class JuniorSpeaker(context: Context) {
    private val appContext = context.applicationContext
    private var pending: String? = null
    private var tts: TextToSpeech? = TextToSpeech(appContext) { status ->
        if (status == TextToSpeech.SUCCESS) {
            pending?.let { speakNow(it) }
            pending = null
        }
    }

    fun speak(text: String) {
        val clean = text.trim().take(240)
        if (clean.isEmpty()) return
        val settings = runCatching { VoiceSettings.get(appContext).state.value }.getOrNull()
        if (settings != null && !settings.enabled) return
        if (tts == null) {
            pending = clean
            return
        }
        speakNow(clean)
    }

    private fun speakNow(text: String) {
        val engine = tts ?: return
        val locale = if (containsBengali(text)) Locale("bn", "BD") else Locale.getDefault()
        runCatching { engine.setLanguage(locale) }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "junior-launcher")
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        pending = null
    }
}

/** Hands a free command to the real agent (chat front desk → task), or false to fall back to a draft. */
private fun dispatchToAgent(context: Context, text: String): Boolean {
    val app = context.applicationContext as? MikaApp ?: return false
    val store = runCatching { ProviderStore.get(context) }.getOrNull() ?: return false
    val monitor = SystemStatusMonitor(context, PhoneServices.of(context).shellControl)
    val check = Prerequisites.check(monitor.status.value, store.roles.value.hasMain)
    if (app.chat.ui.value.conversationId.isNullOrBlank()) {
        runCatching { app.chat.claimConversation() }
    }
    return runCatching { app.chat.send(text, check) }.getOrDefault(false)
}

private var flashlightOn = false

private fun toggleFlashlight(context: Context): Boolean {
    val cm = context.getSystemService(CameraManager::class.java) ?: return false
    val id = cm.cameraIdList.firstOrNull { cameraId ->
        runCatching {
            cm.getCameraCharacteristics(cameraId)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }.getOrDefault(false)
    } ?: return false
    flashlightOn = !flashlightOn
    runCatching { cm.setTorchMode(id, flashlightOn) }
    return flashlightOn
}

private fun adjustVolume(context: Context, up: Boolean) {
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
    val next = if (up) current + 1 else current - 1
    runCatching {
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, next.coerceIn(0, max), AudioManager.FLAG_SHOW_UI)
    }
}

/** Small instant device controls. Returns (english, bengali) confirmation text. */
private fun executeDeviceControl(context: Context, kind: String): Pair<String, String> = when (kind) {
    "flashlight" -> if (toggleFlashlight(context)) {
        "Flashlight on" to "টর্চ চালু করলাম"
    } else {
        "Flashlight off" to "টর্চ বন্ধ করলাম"
    }
    "volume_up" -> {
        adjustVolume(context, true)
        "Volume up" to "আওয়াজ বাড়ালাম"
    }
    "volume_down" -> {
        adjustVolume(context, false)
        "Volume down" to "আওয়াজ কমালাম"
    }
    "lock" -> {
        val ok = runCatching {
            ScreenAccessibility.instance.value?.performGlobalAction(
                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN,
            ) == true
        }.getOrDefault(false)
        if (ok) "Locking screen" to "স্ক্রিন লক করছি"
        else "Accessibility needed to lock the screen" to "লকের জন্য accessibility চালু লাগবে"
    }
    "screenshot" -> {
        val ok = android.os.Build.VERSION.SDK_INT >= 30 && runCatching {
            ScreenAccessibility.instance.value?.performGlobalAction(
                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT,
            ) == true
        }.getOrDefault(false)
        if (ok) "Screenshot taken" to "স্ক্রিনশট তুললাম"
        else "Screenshot needs Android 11 or newer" to "স্ক্রিনশটের জন্য Android 11+ লাগবে"
    }
    else -> "Done" to "হয়ে গেছে"
}

private fun openLauncherApp(context: Context, app: LauncherApp) {
    val intent = Intent(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_LAUNCHER)
        .setComponent(ComponentName(app.packageName, app.className))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, "Couldn't open ${app.label}", Toast.LENGTH_SHORT).show() }
}

private fun openMainAgent(
    context: Context,
    draftText: String? = null,
    voiceCall: Boolean = false,
    openModels: Boolean = false,
    openLauncherSettings: Boolean = false,
    openDialer: Boolean = false,
) {
    val intent = Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    draftText?.let { intent.putExtra(MainActivity.EXTRA_DRAFT_TEXT, it) }
    if (voiceCall) intent.putExtra(MainActivity.EXTRA_OPEN_VOICE_CALL, true)
    if (openModels) intent.putExtra(MainActivity.EXTRA_OPEN_MODELS, true)
    if (openLauncherSettings) intent.putExtra(MainActivity.EXTRA_OPEN_LAUNCHER_SETTINGS, true)
    if (openDialer) intent.putExtra(MainActivity.EXTRA_OPEN_DIALER, true)
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, "Couldn't open Junior", Toast.LENGTH_SHORT).show() }
}

private fun openSettings(context: Context, vararg candidates: Intent) {
    for (candidate in candidates) {
        candidate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(candidate) }.isSuccess) return
    }
}

private fun loadIconOverrides(context: Context): Map<String, IconOverride> {
    val prefs = context.getSharedPreferences("junior_launcher_icons", Context.MODE_PRIVATE)
    val result = mutableMapOf<String, IconOverride>()
    prefs.all.forEach { (pkg, value) ->
        val text = value as? String ?: return@forEach
        runCatching {
            val obj = JSONObject(text)
            val colorsArray = obj.optJSONArray("colors") ?: JSONArray()
            val colors = mutableListOf<Color>()
            for (i in 0 until colorsArray.length()) colors += Color(colorsArray.optLong(i, 0xFF38BDF8))
            result[pkg] = IconOverride(
                label = obj.optString("label"),
                glyph = obj.optString("glyph"),
                shape = runCatching {
                    LauncherIconShape.valueOf(obj.optString("shape", LauncherIconShape.Squircle.name))
                }.getOrDefault(LauncherIconShape.Squircle),
                colors = colors.ifEmpty { listOf(Color(0xFF38BDF8), Color(0xFF2563EB)) },
            )
        }
    }
    return result
}

private fun launcherPrefs(context: Context) =
    context.getSharedPreferences("junior_launcher", Context.MODE_PRIVATE)

private fun loadStringListPref(context: Context, key: String): List<String> {
    val raw = launcherPrefs(context).getString(key, null) ?: return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
    }.getOrDefault(emptyList())
}

private fun saveStringListPref(context: Context, key: String, values: List<String>) {
    launcherPrefs(context).edit().putString(key, JSONArray(values).toString()).apply()
}

/** Toggles a package in a string-list pref; returns the new list. */
private fun toggleStringPref(context: Context, key: String, packageName: String): List<String> {
    val current = loadStringListPref(context, key)
    val next = if (packageName in current) current - packageName else listOf(packageName) + current
    saveStringListPref(context, key, next)
    return next
}

private fun loadPinned(context: Context): List<String> =
    loadStringListPref(context, "pinned_pkgs").take(4)

private fun loadHidden(context: Context): Set<String> =
    loadStringListPref(context, "hidden_pkgs").toSet()

private fun loadFolderColors(context: Context): Map<String, Color> {
    val raw = launcherPrefs(context).getString("folder_colors", null) ?: return emptyMap()
    return runCatching {
        val obj = JSONObject(raw)
        buildMap {
            obj.keys().forEach { name -> put(name, Color(obj.optLong(name))) }
        }
    }.getOrDefault(emptyMap())
}

private fun setFolderColor(context: Context, folderName: String, color: Color?) {
    val colors = loadFolderColors(context).toMutableMap()
    if (color == null) colors.remove(folderName) else colors[folderName] = color
    val obj = JSONObject()
    colors.forEach { (name, argb) -> obj.put(name, argb.value.toLong()) }
    launcherPrefs(context).edit().putString("folder_colors", obj.toString()).apply()
}

private fun renameFolder(context: Context, oldName: String, newName: String) {
    val folders = loadFolders(context).toMutableMap()
    val members = folders.remove(oldName) ?: return
    folders[newName] = members
    val obj = JSONObject()
    folders.forEach { (name, pkgs) -> obj.put(name, JSONArray(pkgs)) }
    launcherPrefs(context).edit().putString("folders", obj.toString()).apply()
    val colors = loadFolderColors(context).toMutableMap()
    colors.remove(oldName)?.let { colors[newName] = it }
    val colorObj = JSONObject()
    colors.forEach { (name, argb) -> colorObj.put(name, argb.value.toLong()) }
    launcherPrefs(context).edit().putString("folder_colors", colorObj.toString()).apply()
}

private fun deleteFolder(context: Context, folderName: String) {
    val folders = loadFolders(context).toMutableMap()
    folders.remove(folderName)
    val obj = JSONObject()
    folders.forEach { (name, pkgs) -> obj.put(name, JSONArray(pkgs)) }
    launcherPrefs(context).edit().putString("folders", obj.toString()).apply()
    setFolderColor(context, folderName, null)
}

private fun removeFromFolder(context: Context, folderName: String, packageName: String) {
    val folders = loadFolders(context).toMutableMap()
    val members = folders[folderName]?.filter { it != packageName } ?: return
    if (members.isEmpty()) folders.remove(folderName) else folders[folderName] = members
    val obj = JSONObject()
    folders.forEach { (name, pkgs) -> obj.put(name, JSONArray(pkgs)) }
    launcherPrefs(context).edit().putString("folders", obj.toString()).apply()
}

data class ContactHit(val name: String, val number: String)

private fun loadContacts(context: Context, query: String): List<ContactHit> {
    val q = query.trim()
    if (q.length < 2) return emptyList()
    val projection = arrayOf(
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
        ContactsContract.CommonDataKinds.Phone.NUMBER,
    )
    val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
    val args = arrayOf("%$q%")
    val sort = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
    return runCatching {
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection, selection, args, sort,
        )?.use { cursor ->
            val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numberIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val seen = mutableSetOf<String>()
            val out = mutableListOf<ContactHit>()
            while (cursor.moveToNext() && out.size < 5) {
                val name = cursor.getString(nameIdx).orEmpty()
                val number = cursor.getString(numberIdx).orEmpty()
                if (name.isNotBlank() && number.isNotBlank() && seen.add(name + number)) {
                    out += ContactHit(name, number)
                }
            }
            out
        }.orEmpty()
    }.getOrDefault(emptyList())
}

data class SettingHit(val label: String, val action: String, val data: String = "")

private val SETTING_HITS = listOf(
    SettingHit("Wi-Fi settings", Settings.ACTION_WIFI_SETTINGS),
    SettingHit("Bluetooth settings", Settings.ACTION_BLUETOOTH_SETTINGS),
    SettingHit("Display settings", Settings.ACTION_DISPLAY_SETTINGS),
    SettingHit("Sound settings", Settings.ACTION_SOUND_SETTINGS),
    SettingHit("Apps settings", Settings.ACTION_APPLICATION_SETTINGS),
    SettingHit("Battery settings", Settings.ACTION_BATTERY_SAVER_SETTINGS),
    SettingHit("Accessibility settings", Settings.ACTION_ACCESSIBILITY_SETTINGS),
    SettingHit("Date and time", Settings.ACTION_DATE_SETTINGS),
    SettingHit("Language settings", Settings.ACTION_LOCALE_SETTINGS),
    SettingHit("Security settings", Settings.ACTION_SECURITY_SETTINGS),
    SettingHit("Home app settings", Settings.ACTION_HOME_SETTINGS),
    SettingHit("About phone", Settings.ACTION_DEVICE_INFO_SETTINGS),
)

private fun searchSettingsHits(query: String): List<SettingHit> {
    val q = query.trim().lowercase(Locale.ROOT)
    if (q.length < 2) return emptyList()
    return SETTING_HITS.filter { it.label.lowercase(Locale.ROOT).contains(q) }.take(4)
}

private fun loadRecents(context: Context): List<String> {
    val raw = context.getSharedPreferences("junior_launcher", Context.MODE_PRIVATE)
        .getString("recent_pkgs", null) ?: return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
    }.getOrDefault(emptyList())
}

private fun recordRecent(context: Context, packageName: String) {
    val next = (listOf(packageName) + loadRecents(context)).distinct().take(12)
    context.getSharedPreferences("junior_launcher", Context.MODE_PRIVATE)
        .edit()
        .putString("recent_pkgs", JSONArray(next).toString())
        .apply()
}

private fun loadFolders(context: Context): Map<String, List<String>> {
    val raw = launcherPrefs(context).getString("folders", null) ?: return emptyMap()
    return runCatching {
        val obj = JSONObject(raw)
        buildMap {
            obj.keys().forEach { name ->
                val arr = obj.optJSONArray(name) ?: JSONArray()
                put(name, List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() })
            }
        }
    }.getOrDefault(emptyMap())
}

private fun recordFolder(context: Context, name: String, packageName: String) {
    val folders = loadFolders(context).toMutableMap()
    val current = folders[name].orEmpty()
    if (packageName !in current) folders[name] = current + packageName
    val obj = JSONObject()
    folders.forEach { (folderName, pkgs) -> obj.put(folderName, JSONArray(pkgs)) }
    launcherPrefs(context).edit().putString("folders", obj.toString()).apply()
}

private fun saveIconOverride(context: Context, packageName: String, override: IconOverride) {
    val colors = JSONArray()
    override.colors.forEach { colors.put(it.value.toLong()) }
    val obj = JSONObject()
        .put("label", override.label)
        .put("glyph", override.glyph)
        .put("shape", override.shape.name)
        .put("colors", colors)
    context.getSharedPreferences("junior_launcher_icons", Context.MODE_PRIVATE)
        .edit()
        .putString(packageName, obj.toString())
        .apply()
}
