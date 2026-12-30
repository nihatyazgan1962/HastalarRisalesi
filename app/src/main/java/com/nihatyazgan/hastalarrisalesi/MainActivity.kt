package com.nihatyazgan.hastalarrisalesi

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.ClickableText
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextLayoutResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var pendingAutoPlaySectionId by mutableStateOf<String?>(null)
    private var pendingAutoPlayTrigger by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AudioController.consumeReminderFinished()
        Notifier.ensureChannel(this)
        val prefs = Prefs(this)
        prefs.pendingDailyAutoPlay = false
        if (prefs.notif) {
            Notifier.scheduleAll(this, prefs)
        }

        handleIntent(intent, prefs)
        setContent {
            App(
                prefs = prefs,
                autoPlaySectionId = pendingAutoPlaySectionId,
                autoPlayTrigger = pendingAutoPlayTrigger,
                onAutoPlayHandled = { pendingAutoPlaySectionId = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent, Prefs(this))
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            val km = getSystemService(KeyguardManager::class.java)
            val pm = getSystemService(PowerManager::class.java)
            val screenLockedOrOff = (km?.isKeyguardLocked == true) || (pm?.isInteractive == false)
            if (!screenLockedOrOff && AudioController.isPlaying && !AudioController.startedFromReminder) {
                AudioController.pause(this)
            }
        }
    }

    private fun handleIntent(intent: Intent?, prefs: Prefs) {
        val fromHistory = ((intent?.flags ?: 0) and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
        if (!fromHistory && intent?.getBooleanExtra("auto_play", false) == true) {
            val secId = intent.getStringExtra("open_daily_id") ?: todaySection().id
            if (intent.getBooleanExtra("from_reminder", false)) {
                AudioController.startedFromReminder = true
                intent.removeExtra("from_reminder")
            }
            prefs.pendingDailyAutoPlay = false
            pendingAutoPlaySectionId = secId
            pendingAutoPlayTrigger++
            intent.removeExtra("auto_play")
        }
    }
}

private val tabs = listOf("Bugün", "Devâlar", "Lügatçe", "Dua")
private val icons = listOf("☀", "📖", "📚", "🤲")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(
    prefs: Prefs,
    autoPlaySectionId: String? = null,
    autoPlayTrigger: Int = 0,
    onAutoPlayHandled: () -> Unit = {}
) {
    val ctx = LocalContext.current
    var dark by remember { mutableStateOf(prefs.dark) }
    var font by remember { mutableFloatStateOf(prefs.fontSize) }
    var tab by remember { mutableIntStateOf(0) }
    var open by remember { mutableStateOf<Section?>(null) }
    var lastSection by remember {
        mutableStateOf(sections.find { it.id == prefs.lastSectionId } ?: todaySection())
    }
    var shouldAutoPlay by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var notif by remember { mutableStateOf(prefs.notif) }
    var reminderVersion by remember { mutableIntStateOf(0) }
    var rate by remember { mutableFloatStateOf(prefs.speechRate) }

    var showFihrist by remember { mutableStateOf(false) }
    var showSplash by remember { mutableStateOf(true) }

    fun openSection(sec: Section, autoPlay: Boolean = false) {
        lastSection = sec
        prefs.lastSectionId = sec.id
        shouldAutoPlay = autoPlay
        open = sec
    }

    LaunchedEffect(autoPlayTrigger) {
        if (autoPlayTrigger > 0 && autoPlaySectionId != null) {
            val sec = sections.find { it.id == autoPlaySectionId } ?: todaySection()
            if (AudioController.startedFromReminder) {
                showSplash = false
            }
            openSection(sec, autoPlay = true)
            onAutoPlayHandled()
        }
    }

    // Kilitli ekranda veya arka planda sesli okuma zaten başlamışsa okunan devayı doğrudan aç
    LaunchedEffect(AudioController.isPlaying, AudioController.loadedResId) {
        if (AudioController.isPlaying && AudioController.loadedResId != 0) {
            val playingSec = sections.find {
                rawResIdByName(ctx, it.audioRes) == AudioController.loadedResId
            } ?: sections.find { it.id == prefs.lastSectionId }
            if (playingSec != null && (open == null || (AudioController.startedFromReminder && open?.id != playingSec.id))) {
                showSplash = false
                openSection(playingSec, autoPlay = false)
            }
        }
    }

    // Teselli bildirimi seslendirmesi bitince okuma ekranını kapat ve uygulamayı kapat
    LaunchedEffect(AudioController.reminderFinishedTrigger) {
        if (AudioController.reminderFinishedTrigger > 0) {
            AudioController.consumeReminderFinished()
            shouldAutoPlay = false
            open = null
            (ctx as? Activity)?.finishAndRemoveTask()
        }
    }

    fun closeReader() {
        AudioController.stop(ctx)
        shouldAutoPlay = false
        open = null
    }

    BackHandler(enabled = open != null) { closeReader() }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notif = granted
        prefs.notif = granted
        if (granted) Notifier.scheduleAll(ctx, prefs)
    }

    fun setNotif(on: Boolean) {
        if (on) {
            Notifier.ensureChannel(ctx)
            val needsPerm = Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            if (needsPerm) {
                permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                notif = true; prefs.notif = true; Notifier.scheduleAll(ctx, prefs)
            }
        } else {
            notif = false; prefs.notif = false; Notifier.cancel(ctx)
        }
    }

    val rootView = LocalView.current
    val isFullScreenReading = !showSplash && open != null
    LaunchedEffect(isFullScreenReading) {
        val window = (ctx as? Activity)?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, rootView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (isFullScreenReading) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
        if (showSplash) {
            WelcomeSplashScreen(
                onFinish = { showSplash = false }
            )
            return@MaterialTheme
        }

        Scaffold(
            topBar = {
                if (open == null) {
                    TopAppBar(
                        title = {
                            Text(
                                text = "Hastalar Risalesi",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        },
                        actions = {
                            TextButton(
                                onClick = { showFihrist = true },
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Text("📑 Fihrist", fontWeight = FontWeight.Bold)
                            }
                            IconButton(onClick = { showSettings = true }) { Text("⚙", fontSize = 18.sp) }
                            IconButton(onClick = { dark = !dark; prefs.dark = dark }) {
                                Text(if (dark) "☀" else "🌙", fontSize = 18.sp)
                            }
                        }
                    )
                }
            },
            bottomBar = {
                if (open == null) {
                    NavigationBar {
                        tabs.forEachIndexed { i, t ->
                            NavigationBarItem(
                                selected = tab == i,
                                onClick = { tab = i; closeReader() },
                                icon = { Text(icons[i]) },
                                label = { Text(t) }
                            )
                        }
                    }
                }
            }
        ) { pad ->
            Box(Modifier.padding(pad).fillMaxSize()) {
                val current = open
                if (current != null) {
                    Reader(
                        section = current,
                        font = font,
                        rate = rate,
                        autoPlay = shouldAutoPlay && !showSplash,
                        onAutoPlayConsumed = { shouldAutoPlay = false },
                        onFont = { font = it.coerceIn(14f, 34f); prefs.fontSize = font },
                        onBack = { closeReader() },
                        onOpenFihrist = { showFihrist = true },
                        onSelectSection = { openSection(it, autoPlay = false) }
                    )
                } else when (tab) {
                    0 -> Today { openSection(it) }
                    1 -> SectionList(sections) { openSection(it) }
                    2 -> LugatScreen()
                    else -> DuaScreen(prefs, lastSection, rate)
                }
            }
        }

        if (showFihrist) {
            FihristDialog(
                currentSection = open,
                onDismiss = { showFihrist = false },
                onSelect = { sec ->
                    openSection(sec)
                    showFihrist = false
                }
            )
        }

        if (showSettings) {
            AlertDialog(
                onDismissRequest = { showSettings = false },
                confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Tamam") } },
                title = { Text("Ayarlar") },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Günlük teselli bildirimi (3 Vakit)", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            Switch(checked = notif, onCheckedChange = { setNotif(it) })
                        }

                        // reminderVersion tetikleyicisi ile saat/dakika güncellemelerini yansıt
                        key(reminderVersion) {
                            for (slot in 1..3) {
                                val enabled = prefs.isReminderEnabled(slot)
                                val h = prefs.getReminderHour(slot)
                                val m = prefs.getReminderMinute(slot)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("$slot. Hatırlatma", Modifier.weight(1f))
                                    OutlinedButton(
                                        onClick = {
                                            TimePickerDialog(
                                                ctx,
                                                { _, selHour, selMin ->
                                                    prefs.setReminderTime(slot, selHour, selMin)
                                                    reminderVersion++
                                                    if (notif) Notifier.scheduleAll(ctx, prefs)
                                                },
                                                h,
                                                m,
                                                true
                                            ).show()
                                        },
                                        enabled = notif
                                    ) {
                                        Text("%02d:%02d".format(h, m))
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Switch(
                                        checked = enabled,
                                        enabled = notif,
                                        onCheckedChange = { checked ->
                                            prefs.setReminderEnabled(slot, checked)
                                            reminderVersion++
                                            if (notif) Notifier.scheduleAll(ctx, prefs)
                                        }
                                    )
                                }
                            }
                        }
                        Column {
                            Text("Robot TTS Okuma Hızı: %.1fx".format(rate))
                            Slider(
                                value = rate,
                                onValueChange = { rate = it; prefs.speechRate = it },
                                valueRange = 0.5f..1.5f
                            )
                        }
                        Text(
                            "Orijinal ses kayıtları Merhum Nazım Gökçek'in seslendirmesidir.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            "Derleyen: Nihat Yazgan",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Today(onOpen: (Section) -> Unit) {
    val s = remember { todaySection() }
    var selectedCat by remember { mutableStateOf<String?>(null) }
    
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF007A4D))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Risale-i Nur Külliyatından",
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                        fontSize = 15.sp,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Hastalar\nRisalesi",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp,
                        lineHeight = 38.sp,
                        letterSpacing = 1.sp,
                        textAlign = TextAlign.Center,
                        color = Color.White
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "MADDİ VE MANEVİ HASTALARA TESELLİ DEVALARI",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Senin vücudun taştan, demirden değildir. Belki daima ayrılmaya müsaid muhtelif maddelerden terkib edilmiştir. Gururu bırak, aczini anla, mâlikini tanı, vazifeni bil, dünyaya ne için geldiğini öğren.",
                        fontFamily = FontFamily.Serif,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        textAlign = TextAlign.Center,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF005635))
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Müellifi",
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic,
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Text(
                            text = "Bediüzzaman Said Nursi",
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }

        Text("Ruh Halinize & İhtiyacınıza Göre Devâlar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedCat == cat.id,
                    onClick = { selectedCat = if (selectedCat == cat.id) null else cat.id },
                    label = { Text("${cat.icon} ${cat.name}") }
                )
            }
        }

        selectedCat?.let { catId ->
            val cat = categories.find { it.id == catId }
            if (cat != null) {
                Text(
                    cat.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val matched = sections.filter { it.categoryId == catId }
                matched.forEach { sec ->
                    Card(Modifier.fillMaxWidth().clickable { onOpen(sec) }) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(sec.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                if (sec.audioRes != null) {
                                    Text("🎙️", fontSize = 14.sp)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                sec.profile,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(sec.profileDesc, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        Text("Günün Teselli Notu", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Card(
            Modifier.fillMaxWidth().clickable { onOpen(s) },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (s.audioRes != null) {
                        SuggestionChip(onClick = { onOpen(s) }, label = { Text("🎙️ Nazım Gökçek") })
                    }
                }
                if (s.profile.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(s.profile, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(8.dp))
                Text("Okumak ve sesli dinlemek için dokunun →", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }

        Text(
            "Bu uygulama manevi bir reçete ve teselli amaçlıdır; tıbbi tedavi yerine geçmez.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun SectionList(
    list: List<Section>,
    empty: String = "",
    onOpen: (Section) -> Unit
) {
    if (list.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(empty) }
        return
    }
    LazyColumn(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Spacer(Modifier.height(6.dp)) }
        items(list, key = { it.id }) { s ->
            Card(Modifier.fillMaxWidth().clickable { onOpen(s) }) {
                Column(Modifier.padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(s.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (s.audioRes != null) {
                            Text("🎙️ ", fontSize = 14.sp)
                        }
                    }
                    if (s.profile.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            s.profile,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (s.profileDesc.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            s.profileDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(6.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Reader(
    section: Section,
    font: Float,
    rate: Float,
    autoPlay: Boolean = false,
    onAutoPlayConsumed: () -> Unit = {},
    onFont: (Float) -> Unit,
    onBack: () -> Unit,
    onOpenFihrist: () -> Unit,
    onSelectSection: (Section) -> Unit
) {
    var selectedWordEntry by remember { mutableStateOf<LugatEntry?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val currentIndex = remember(section) { sections.indexOfFirst { it.id == section.id } }
    val prevSection = if (currentIndex > 0) sections[currentIndex - 1] else null
    val nextSection = if (currentIndex >= 0 && currentIndex < sections.size - 1) sections[currentIndex + 1] else null

    val scrollState = rememberScrollState()
    var isAutoScrollEnabled by remember { mutableStateOf(false) }
    var scrollSpeed by remember { mutableFloatStateOf(1f) } // 1x, 1.5x, 2x

    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val view = LocalView.current
    var isTtsSpeaking by remember(section.id) { mutableStateOf(false) }
    var activeSegmentIndex by remember(section.id) { mutableIntStateOf(-1) }
    var containerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val (blocks, segments) = remember(section.id, section.body) {
        parseBodyToBlocksAndSegments(section.body)
    }
    val blockCoordsMap = remember(section.id) { mutableMapOf<Int, LayoutCoordinates>() }
    val blockLayoutsMap = remember(section.id) { mutableMapOf<Int, TextLayoutResult>() }

    val keepScreenAwake = true
    DisposableEffect(Unit) {
        view.keepScreenOn = keepScreenAwake
        onDispose {
            view.keepScreenOn = false
        }
    }

    LaunchedEffect(section.id) {
        scrollState.scrollTo(0)
        isAutoScrollEnabled = false
        activeSegmentIndex = -1
    }

    // Ses veya TTS durduğunda ok işaretini temizle
    LaunchedEffect(AudioController.isPlaying, isTtsSpeaking) {
        if (!AudioController.isPlaying && !isTtsSpeaking) {
            activeSegmentIndex = -1
        }
    }

    // Aktif okunan satıra yumuşak otomatik kaydırma
    LaunchedEffect(activeSegmentIndex) {
        if (activeSegmentIndex !in segments.indices) return@LaunchedEffect
        val seg = segments[activeSegmentIndex]
        val cCoords = containerCoords ?: return@LaunchedEffect
        val bCoords = blockCoordsMap[seg.blockIndex] ?: return@LaunchedEffect
        if (!cCoords.isAttached || !bCoords.isAttached) return@LaunchedEffect

        val viewportHeight = cCoords.size.height.toFloat()
        val blockTopOnScreen = bCoords.positionInRoot().y - cCoords.positionInRoot().y
        val lineOffsetPx = if (!seg.isArabic) {
            val layout = blockLayoutsMap[seg.blockIndex]
            val blockTextLen = blocks.getOrNull(seg.blockIndex)?.text?.length ?: 0
            if (layout != null && blockTextLen > 0) {
                val safeOffset = seg.startInBlock.coerceIn(0, blockTextLen - 1)
                layout.getLineTop(layout.getLineForOffset(safeOffset))
            } else 0f
        } else 0f

        val activeLineY = blockTopOnScreen + lineOffsetPx
        val topThreshold = viewportHeight * 0.16f
        val bottomThreshold = viewportHeight * 0.68f
        if (activeLineY > bottomThreshold || activeLineY < topThreshold) {
            val desiredY = viewportHeight * 0.34f
            val delta = (activeLineY - desiredY).toInt()
            val target = (scrollState.value + delta).coerceIn(0, scrollState.maxValue)
            if (kotlin.math.abs(target - scrollState.value) > 12) {
                scrollState.animateScrollTo(
                    target,
                    animationSpec = tween(durationMillis = 360, easing = LinearEasing)
                )
            }
        }
    }

    // Otomatik sürekli yavaşça yukarı kaydırma döngüsü (Auto-Scroll)
    LaunchedEffect(isAutoScrollEnabled, scrollSpeed) {
        while (isAutoScrollEnabled) {
            val step = (2 * scrollSpeed).toInt().coerceAtLeast(1)
            if (scrollState.value < scrollState.maxValue) {
                scrollState.scrollBy(step.toFloat())
            } else {
                isAutoScrollEnabled = false
            }
            delay(40) // ~25 FPS akıcı ve göz yormayan kaydırma
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { containerCoords = it }
    ) {
    Column(Modifier.verticalScroll(scrollState).padding(20.dp)) {
        // Üst Hızlı Gezinme Çubuğu: Geri Çık, Başlık, Fihrist Aç
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(onClick = onBack) {
                Text("← Geri")
            }
            Text(
                text = section.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                textAlign = TextAlign.Center
            )
            Button(onClick = onOpenFihrist) {
                Text("📑 Fihrist")
            }
        }

        Spacer(Modifier.height(10.dp))

        if (section.profile.isNotEmpty()) {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        section.profile,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        section.profileDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        // Seslendirme çubuğu (Nazım Gökçek stüdyo kaydı veya TTS)
        AudioPlayerBar(
            sectionId = section.id,
            audioResName = section.audioRes,
            title = section.title,
            segments = segments,
            rate = rate,
            autoPlay = autoPlay,
            onAutoPlayConsumed = onAutoPlayConsumed,
            onTtsSpeakingChange = { isTtsSpeaking = it },
            onActiveSegmentChange = { segIdx -> activeSegmentIndex = segIdx },
            onProgress = { fraction ->
                if (!isTtsSpeaking && segments.isNotEmpty()) {
                    val totalChars = segments.last().charEnd.coerceAtLeast(1)
                    val charPos = (fraction * totalChars).toInt().coerceIn(0, totalChars)
                    val matched = segments.firstOrNull { charPos < it.charEnd } ?: segments.last()
                    if (activeSegmentIndex != matched.globalIndex) {
                        activeSegmentIndex = matched.globalIndex
                    }
                }
            }
        )
        
        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onFont(font - 2f) }) { Text("A−") }
            OutlinedButton(onClick = { onFont(font + 2f) }) { Text("A+") }
            
            // Otomatik Kaydırma (Auto-Scroll) Aç/Kapa Düğmesi
            FilledTonalButton(
                onClick = { isAutoScrollEnabled = !isAutoScrollEnabled }
            ) {
                Text(if (isAutoScrollEnabled) "⏸ Kaymayı Durdur" else "📜 Otomatik Kaydır")
            }
        }

        if (isAutoScrollEnabled) {
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Kaydırma Hızı:", style = MaterialTheme.typography.labelMedium)
                listOf(0.5f to "Yavaş", 1f to "Normal", 1.8f to "Hızlı").forEach { (speed, label) ->
                    FilterChip(
                        selected = scrollSpeed == speed,
                        onClick = { scrollSpeed = speed },
                        label = { Text(label) }
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // İnteraktif lügatçeli metin + Arapça RTL bloklar + okunurken ok göstergesi (➤)
        val activeSeg = segments.getOrNull(activeSegmentIndex)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            blocks.forEach { block ->
                val isBlockActive = activeSeg != null && activeSeg.blockIndex == block.index
                if (block.isArabic) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { blockCoordsMap[block.index] = it },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isBlockActive) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(
                            width = if (isBlockActive) 2.dp else 1.dp,
                            color = if (isBlockActive) {
                                Color(0xFFC02222)
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.width(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isBlockActive) {
                                    Text(
                                        text = "➤",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFC02222)
                                    )
                                }
                            }
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                Text(
                                    text = block.text,
                                    modifier = Modifier.weight(1f),
                                    style = TextStyle(
                                        fontSize = (font + 6f).sp,
                                        lineHeight = ((font + 6f) * 1.9f).sp,
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        hyphens = Hyphens.None,
                                        lineBreak = LineBreak.Paragraph
                                    )
                                )
                            }
                        }
                    }
                } else {
                    var blockLayout by remember(section.id, block.index) { mutableStateOf<TextLayoutResult?>(null) }
                    val arrowOffsetDp = remember(blockLayout, isBlockActive, activeSeg?.startInBlock) {
                        val layout = blockLayout
                        if (isBlockActive && layout != null && block.text.isNotEmpty()) {
                            val safeOffset = activeSeg!!.startInBlock.coerceIn(0, block.text.length - 1)
                            val line = layout.getLineForOffset(safeOffset)
                            with(density) { layout.getLineTop(line).toDp() }
                        } else 0.dp
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { blockCoordsMap[block.index] = it }
                    ) {
                        if (isBlockActive) {
                            Text(
                                text = "➤",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFC02222),
                                modifier = Modifier
                                    .width(24.dp)
                                    .offset(y = arrowOffsetDp)
                            )
                        }
                        Box(modifier = Modifier.padding(start = 24.dp).fillMaxWidth()) {
                            LugatInteractiveText(
                                text = block.text,
                                fontSize = if (block.isHeader) font + 2f else font,
                                isHeader = block.isHeader,
                                highlightRange = if (isBlockActive) {
                                    activeSeg!!.startInBlock until activeSeg.endInBlock
                                } else null,
                                onTextLayout = {
                                    blockLayout = it
                                    blockLayoutsMap[block.index] = it
                                },
                                onWordClick = { entry ->
                                    selectedWordEntry = entry
                                }
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(16.dp))

        // Alt Devalar Arası Geçiş Düğmeleri (Önceki Deva - Fihrist - Sonraki Deva)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (prevSection != null) {
                OutlinedButton(
                    onClick = { onSelectSection(prevSection) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("← Önceki", maxLines = 1)
                }
            } else {
                Spacer(Modifier.weight(1f))
            }

            Spacer(Modifier.width(8.dp))

            Button(
                onClick = onOpenFihrist,
                modifier = Modifier.weight(1.1f)
            ) {
                Text("📑 Fihrist", maxLines = 1)
            }

            Spacer(Modifier.width(8.dp))

            if (nextSection != null) {
                OutlinedButton(
                    onClick = { onSelectSection(nextSection) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Sonraki →", maxLines = 1)
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(16.dp))
    }
    }

    // Kelimeye basıldığında açılan lügat alt kartı (BottomSheet)
    selectedWordEntry?.let { entry ->
        ModalBottomSheet(
            onDismissRequest = { selectedWordEntry = null },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = entry.word,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    entry.origin?.let {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(12.dp))

                Text(
                    text = "Lügat Manası:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.outline
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = entry.meaning,
                    style = MaterialTheme.typography.bodyLarge,
                    lineHeight = 24.sp
                )

                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = { selectedWordEntry = null },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Tamam")
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/**
 * Fihrist Diyaloğu: Kullanıcının paylaştığı resimdeki gibi (1. Deva, 2. Deva, 3. Deva...)
 * şık bir liste halinde devaları sıralar ve tıklandığında anında o devaya geçişi sağlar.
 */
@Composable
fun FihristDialog(
    currentSection: Section?,
    onDismiss: () -> Unit,
    onSelect: (Section) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.82f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Fihrist Başlığı (Resimdeki gibi koyu başlık alanı ve vurgu çizgisi)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, bottom = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Fihrist",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .width(60.dp)
                                .height(3.dp)
                                .background(MaterialTheme.colorScheme.primary, shape = MaterialTheme.shapes.small)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Devalar Listesi (1. Deva, 2. Deva, 3. Deva...)
                val fihristList = remember {
                    sections.map { sec ->
                        val displayTitle = when {
                            sec.title.startsWith("Mukaddeme") -> "Mukaddeme"
                            sec.title.contains("Devâ") -> {
                                val num = when {
                                    sec.title.startsWith("Birinci") -> "1"
                                    sec.title.startsWith("İkinci") -> "2"
                                    sec.title.startsWith("Üçüncü") -> "3"
                                    sec.title.startsWith("Dördüncü") -> "4"
                                    sec.title.startsWith("Beşinci") -> "5"
                                    sec.title.startsWith("Altıncı") -> "6"
                                    sec.title.startsWith("Yedinci") -> "7"
                                    sec.title.startsWith("Sekizinci") -> "8"
                                    sec.title.startsWith("Dokuzuncu") -> "9"
                                    sec.title.startsWith("Onuncu") -> "10"
                                    sec.title.startsWith("Onbirinci") -> "11"
                                    sec.title.startsWith("Onikinci") -> "12"
                                    sec.title.startsWith("Onüçüncü") -> "13"
                                    sec.title.startsWith("Ondördüncü") -> "14"
                                    sec.title.startsWith("Onbeşinci") -> "15"
                                    sec.title.startsWith("Onaltıncı") -> "16"
                                    sec.title.startsWith("Onyedinci") -> "17"
                                    sec.title.startsWith("Onsekizinci") -> "18"
                                    sec.title.startsWith("Ondokuzuncu") -> "19"
                                    sec.title.startsWith("Yirminci") -> "20"
                                    sec.title.startsWith("Yirmibirinci") -> "21"
                                    sec.title.startsWith("Yirmiikinci") -> "22"
                                    sec.title.startsWith("Yirmiüçüncü") -> "23"
                                    sec.title.startsWith("Yirmidördüncü") -> "24"
                                    sec.title.startsWith("Yirmibeşinci") -> "25"
                                    else -> ""
                                }
                                if (num.isNotEmpty()) "$num. Deva" else sec.title
                            }
                            sec.title.contains("Zeyl") -> "Zeyl"
                            else -> sec.title
                        }
                        Pair(sec, displayTitle)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    items(fihristList) { (sec, label) ->
                        val isSelected = currentSection?.id == sec.id
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(sec) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 18.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Color(0xFFC02222) else MaterialTheme.colorScheme.onSurface
                                )
                                if (isSelected) {
                                    Text(
                                        "● Şu Anki",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFC02222)
                                    )
                                }
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                thickness = 0.8.dp
                            )
                        }
                    }
                }

                // Kapat Butonu
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Kapat", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Metindeki kelimeleri tahlil edip lügatçede varsa hafif altı çizili/vurgulu gösteren
 * ve tıklandığında lügat karşılığını tetikleyen bileşen.
 */
@Composable
fun LugatInteractiveText(
    text: String,
    fontSize: Float,
    modifier: Modifier = Modifier,
    isHeader: Boolean = false,
    highlightRange: IntRange? = null,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    onWordClick: (LugatEntry) -> Unit
) {
    val highlightColor = MaterialTheme.colorScheme.primary
    val textColor = MaterialTheme.colorScheme.onBackground
    val readingBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)

    // Kelime parçalarına ayırıp AnnotatedString oluştur (tireli tamlamaları bölmeden)
    val (annotatedString, wordMap) = remember(text, highlightColor, textColor, highlightRange, readingBg) {
        val map = mutableListOf<Pair<IntRange, LugatEntry>>()
        val annotated = buildAnnotatedString {
            val pattern = java.util.regex.Pattern.compile("([\\p{L}\\p{M}\\-‑’']+)|([^\\p{L}\\p{M}\\-‑’']+)")
            val matcher = pattern.matcher(text)

            while (matcher.find()) {
                val token = matcher.group() ?: continue
                val start = length
                val entry = if (!containsArabic(token)) findLugatEntry(token) else null

                if (entry != null) {
                    pushStringAnnotation(tag = "LUGAT", annotation = entry.word)
                    withStyle(
                        SpanStyle(
                            color = highlightColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    ) {
                        append(token)
                    }
                    pop()
                    map.add(Pair(start until (start + token.length), entry))
                } else {
                    append(token)
                }
            }
            if (highlightRange != null && text.isNotEmpty()) {
                val s = highlightRange.first.coerceIn(0, length)
                val e = (highlightRange.last + 1).coerceIn(s, length)
                if (e > s) {
                    addStyle(SpanStyle(background = readingBg), s, e)
                }
            }
        }
        Pair(annotated, map)
    }

    ClickableText(
        text = annotatedString,
        modifier = modifier.fillMaxWidth(),
        style = TextStyle(
            fontSize = fontSize.sp,
            lineHeight = (fontLineHeight(fontSize)).sp,
            fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
            color = textColor,
            hyphens = Hyphens.None,
            lineBreak = LineBreak.Paragraph
        ),
        onTextLayout = onTextLayout,
        onClick = { offset ->
            val annotation = annotatedString.getStringAnnotations(tag = "LUGAT", start = offset, end = offset)
                .firstOrNull()
            if (annotation != null) {
                val entry = wordMap.firstOrNull { offset in it.first }?.second
                    ?: findLugatEntry(annotation.item)
                if (entry != null) {
                    onWordClick(entry)
                }
            }
        }
    )
}

private fun fontLineHeight(fontSize: Float): Float = fontSize * 1.65f

@Composable
fun AudioPlayerBar(
    sectionId: String,
    audioResName: String?,
    title: String,
    segments: List<ReadingSegment>,
    rate: Float,
    autoPlay: Boolean = false,
    onAutoPlayConsumed: () -> Unit = {},
    onTtsSpeakingChange: (Boolean) -> Unit = {},
    onActiveSegmentChange: (Int) -> Unit = {},
    onProgress: (Float) -> Unit = {}
) {
    val ctx = LocalContext.current
    var useTts by remember(sectionId) { mutableStateOf(false) }

    val resId = remember(audioResName) {
        rawResIdByName(ctx, audioResName)
    }

    if (resId == 0 || useTts) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(12.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "🤖 Erkek Sesli Okuma (TTS)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (resId != 0) {
                        TextButton(onClick = { useTts = false }) {
                            Text("🎙️ Nazım Gökçek'e Dön")
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                SpeakButton(
                    sectionId = sectionId,
                    segments = segments,
                    rate = rate,
                    autoPlay = autoPlay && resId == 0,
                    onAutoPlayConsumed = onAutoPlayConsumed,
                    onSpeakingChange = onTtsSpeakingChange,
                    onActiveSegmentChange = onActiveSegmentChange
                )
            }
        }
        return
    }

    LaunchedEffect(resId, autoPlay) {
        AudioController.prepare(ctx, resId, title, autoPlay = autoPlay)
        if (autoPlay) {
            onAutoPlayConsumed()
        }
    }

    val isPlaying = AudioController.isPlaying
    val currentPos = AudioController.currentPos
    val duration = AudioController.duration
    val errorMessage = AudioController.errorMessage

    LaunchedEffect(isPlaying, currentPos, duration) {
        if (isPlaying && duration > 0) {
            onProgress(currentPos.toFloat() / duration)
        }
    }

    fun formatMs(ms: Int): String {
        val s = (ms / 1000) % 60
        val m = (ms / (1000 * 60))
        return "%02d:%02d".format(m, s)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🎙️", fontSize = 22.sp)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            "Nazım Gökçek Seslendirmesi",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Orijinal Risale-i Nur Kaydı",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(onClick = {
                    AudioController.pause(ctx)
                    useTts = true
                }) {
                    Text("Robot TTS")
                }
            }

            if (errorMessage != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(6.dp))

            Slider(
                value = if (duration > 0) currentPos.toFloat() / duration else 0f,
                onValueChange = { frac ->
                    val newPos = (frac * duration).toInt()
                    AudioController.seekTo(newPos)
                },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(formatMs(currentPos), style = MaterialTheme.typography.bodySmall)

                Button(
                    onClick = {
                        AudioController.toggle(ctx)
                    }
                ) {
                    Text(if (isPlaying) "⏸ Duraklat" else "▶ Dinle")
                }

                Text(formatMs(duration), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Metni Türkçe ve Arapça erkek cihaz sesiyle okur (TTS) ve okunan cümleyi bildirir. */
@Composable
fun SpeakButton(
    sectionId: String,
    segments: List<ReadingSegment>,
    rate: Float,
    autoPlay: Boolean = false,
    onAutoPlayConsumed: () -> Unit = {},
    onSpeakingChange: (Boolean) -> Unit = {},
    onActiveSegmentChange: (Int) -> Unit = {}
) {
    val ctx = LocalContext.current
    var speaking by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }

    val currentOnSpeakingChange by rememberUpdatedState(onSpeakingChange)
    val currentOnActiveSegmentChange by rememberUpdatedState(onActiveSegmentChange)

    val controller = remember {
        MaleTtsController(
            context = ctx,
            onReadyChange = { ready = it },
            onSpeakingChange = {
                speaking = it
                currentOnSpeakingChange(it)
            },
            onSegmentStart = { segIdx ->
                currentOnActiveSegmentChange(segIdx)
            }
        )
    }

    LaunchedEffect(sectionId) {
        controller.stop()
    }

    DisposableEffect(Unit) {
        onDispose { controller.shutdown() }
    }

    fun startSpeaking() {
        val items = segments.map { seg ->
            MaleTtsController.TtsItem(
                segmentIndex = seg.globalIndex,
                text = seg.rawText,
                isArabic = seg.isArabic,
                phoneticFallback = if (seg.isArabic) arabicPhoneticFor(seg.rawText) else null
            )
        }
        if (items.isEmpty()) return
        controller.speakItems(items, rate)
    }

    LaunchedEffect(ready, autoPlay, sectionId) {
        if (ready && autoPlay && !speaking) {
            startSpeaking()
            onAutoPlayConsumed()
        }
    }

    Button(onClick = {
        if (speaking) {
            controller.stop()
        } else if (!ready) {
            Toast.makeText(
                ctx,
                "Türkçe ses verisi bulunamadı. Telefon ayarlarından 'Metin okuma' için Türkçe sesi indirin.",
                Toast.LENGTH_LONG
            ).show()
        } else {
            startSpeaking()
        }
    }) {
        Text(if (speaking) "⏹ Durdur" else "🔊 TTS ile Dinle")
    }
}

@Composable
fun DuaScreen(prefs: Prefs, activeSection: Section, rate: Float = 1.0f) {
    val ctx = LocalContext.current
    var count by remember { mutableIntStateOf(prefs.zikir) }
    val specificDuas = remember(activeSection.id) { devaDuasFor(activeSection) }

    var ttsReady by remember { mutableStateOf(false) }
    var activeDuaKey by remember { mutableStateOf<String?>(null) }
    var activeDuaPart by remember { mutableIntStateOf(-1) } // 0 = Arapça, 1 = Türkçe açıklama/anlam

    val duaTts = remember {
        MaleTtsController(
            context = ctx,
            onReadyChange = { ttsReady = it },
            onSpeakingChange = { isSpeaking ->
                if (!isSpeaking) {
                    activeDuaKey = null
                    activeDuaPart = -1
                }
            },
            onSegmentStart = { partIdx ->
                activeDuaPart = partIdx
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose { duaTts.shutdown() }
    }

    fun toggleDuaSpeak(key: String, dua: Dua) {
        if (activeDuaKey == key) {
            duaTts.stop()
            return
        }
        if (!ttsReady) {
            Toast.makeText(
                ctx,
                "Türkçe ses verisi bulunamadı. Telefon ayarlarından 'Metin okuma' için Türkçe sesi indirin.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        val items = mutableListOf<MaleTtsController.TtsItem>()
        if (dua.arabic.isNotBlank()) {
            // Okunuşu satırını fallback olarak çıkar
            val okunus = dua.text.substringAfter("Okunuşu:", "")
                .substringBefore("Türkçe Anlamı:")
                .trim()
            items.add(
                MaleTtsController.TtsItem(
                    segmentIndex = 0,
                    text = dua.arabic,
                    isArabic = true,
                    phoneticFallback = okunus.ifBlank { null }
                )
            )
        }
        val meaningPart = dua.text.substringAfter("Türkçe Anlamı", dua.text)
            .removePrefix(" ve Müjdesi:")
            .removePrefix(":")
            .trim()
        if (meaningPart.isNotBlank()) {
            items.add(
                MaleTtsController.TtsItem(
                    segmentIndex = 1,
                    text = meaningPart,
                    isArabic = false
                )
            )
        }
        if (items.isNotEmpty()) {
            activeDuaKey = key
            duaTts.speakItems(items, rate)
        }
    }

    LazyColumn(
        Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "🤲 ${activeSection.title} İçin Kur'an ve Hadis Duaları",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (activeSection.profile.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            activeSection.profile,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
        items(specificDuas) { d ->
            val key = "spec_${d.title}"
            DuaCard(
                dua = d,
                isSecondary = true,
                isSpeaking = activeDuaKey == key,
                activePart = if (activeDuaKey == key) activeDuaPart else -1,
                onToggleSpeak = { toggleDuaSpeak(key, d) }
            )
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Zikirmatik", style = MaterialTheme.typography.titleMedium)
                    Text("$count", fontSize = 56.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = { count++; prefs.zikir = count }) { Text("Say") }
                        OutlinedButton(onClick = { count = 0; prefs.zikir = 0 }) { Text("Sıfırla") }
                    }
                }
            }
        }
        item {
            Text(
                "Genel Şifa Duaları",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        items(duas) { d ->
            val key = "gen_${d.title}"
            DuaCard(
                dua = d,
                isSecondary = false,
                isSpeaking = activeDuaKey == key,
                activePart = if (activeDuaKey == key) activeDuaPart else -1,
                onToggleSpeak = { toggleDuaSpeak(key, d) }
            )
        }
    }
}

@Composable
private fun DuaCard(
    dua: Dua,
    isSecondary: Boolean,
    isSpeaking: Boolean,
    activePart: Int,
    onToggleSpeak: () -> Unit
) {
    val containerColor = if (isSecondary) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = if (isSecondary) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = dua.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onToggleSpeak,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(if (isSpeaking) "⏹ Durdur" else "🔊 Dinle", fontSize = 13.sp)
                }
            }

            if (dua.arabic.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                val isArabicActive = isSpeaking && activePart == 0
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = if (isArabicActive) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                    },
                    border = BorderStroke(
                        width = if (isArabicActive) 2.dp else 1.dp,
                        color = if (isArabicActive) Color(0xFFC02222) else MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isArabicActive) {
                            Text(
                                text = "➤",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFC02222),
                                modifier = Modifier.padding(end = 6.dp)
                            )
                        }
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            Text(
                                text = dua.arabic,
                                modifier = Modifier.weight(1f),
                                style = TextStyle(
                                    fontSize = 23.sp,
                                    lineHeight = 42.sp,
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    hyphens = Hyphens.None,
                                    lineBreak = LineBreak.Paragraph
                                )
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                if (isSpeaking && activePart == 1) {
                    Text(
                        text = "➤",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFC02222),
                        modifier = Modifier.padding(end = 6.dp, top = 2.dp)
                    )
                }
                Text(
                    text = dua.text,
                    modifier = Modifier.weight(1f),
                    style = TextStyle(
                        fontSize = 17.sp,
                        lineHeight = 27.sp,
                        color = contentColor,
                        hyphens = Hyphens.None,
                        lineBreak = LineBreak.Paragraph
                    )
                )
            }
        }
    }
}

/**
 * Hastalar Risalesi Lügatçe Ekranı.
 * Arama, kelime kökeni ve anlamlarını listeleyen müstakil bölüm.
 */
@Composable
fun LugatScreen() {
    var searchQuery by remember { mutableStateOf("") }
    val filteredEntries = remember(searchQuery) {
        if (searchQuery.isBlank()) {
            hastalarLugat.sortedBy { it.word.lowercase() }
        } else {
            val q = searchQuery.trim().lowercase()
            hastalarLugat.filter {
                it.word.lowercase().contains(q) ||
                it.root.lowercase().contains(q) ||
                it.meaning.lowercase().contains(q)
            }.sortedBy { it.word.lowercase() }
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Lügatçede kelime veya mana ara...") },
            singleLine = true,
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Text("✕")
                    }
                }
            }
        )

        Spacer(Modifier.height(8.dp))
        Text(
            text = "Toplam ${filteredEntries.size} kelime listeleniyor",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.outline
        )
        Spacer(Modifier.height(8.dp))

        if (filteredEntries.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Eşleşen kelime bulunamadı.")
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filteredEntries) { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = item.word,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                item.origin?.let { orig ->
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = orig,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = item.meaning,
                                style = MaterialTheme.typography.bodyMedium,
                                lineHeight = 22.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Uygulama açılışında tam ekran görünen karşılama ekranı.
 * Tamamlandığında ana ekrana (ve varsa teselli notu seslendirmesine) geçer.
 */
@Composable
fun WelcomeSplashScreen(onFinish: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(1800)
        onFinish()
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .clickable { onFinish() },
        color = Color(0xFF007A4D)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(48.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Risale-i Nur Külliyatından",
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontSize = 20.sp,
                    textAlign = TextAlign.Center,
                    color = Color.White.copy(alpha = 0.95f)
                )
                Spacer(Modifier.height(28.dp))
                Text(
                    text = "Hastalar\nRisalesi",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 46.sp,
                    lineHeight = 54.sp,
                    letterSpacing = 1.5.sp,
                    textAlign = TextAlign.Center,
                    color = Color.White
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    text = "MADDİ VE MANEVİ HASTALARA TESELLİ DEVALARI",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    color = Color.White.copy(alpha = 0.9f)
                )
                Spacer(Modifier.height(28.dp))
                Text(
                    text = "Senin vücudun taştan, demirden değildir. Belki daima ayrılmaya müsaid muhtelif maddelerden terkib edilmiştir. Gururu bırak, aczini anla, mâlikini tanı, vazifeni bil, dünyaya ne için geldiğini öğren.",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp,
                    lineHeight = 24.sp,
                    textAlign = TextAlign.Center,
                    color = Color.White
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF005635))
                    .padding(vertical = 26.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Müellifi",
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                        fontSize = 16.sp,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Bediüzzaman\nSaid Nursi",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        lineHeight = 28.sp,
                        textAlign = TextAlign.Center,
                        color = Color.White
                    )
                }
            }
        }
    }
}
