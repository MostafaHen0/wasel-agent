package com.dmteam.waselagent.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dmteam.waselagent.call.WaselCallRouter
import com.dmteam.waselagent.core.*
import com.dmteam.waselagent.service.WaselOverlayService

class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(needed.toTypedArray())

        setContent {
            WaselTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF040714), Color(0xFF0B1128), Color(0xFF050812))
                            )
                        )
                        .safeDrawingPadding()
                ) {
                    WaselV4Shell()
                }
            }
        }
    }
}

private enum class Tab(val label: String) {
    HOME("Orb"),
    ACTIONS("تحكم"),
    SETTINGS("إعدادات")
}

@Composable
private fun WaselV4Shell() {
    val ctx = LocalContext.current
    var tab by remember { mutableStateOf(Tab.HOME) }
    var showAbout by remember { mutableStateOf(false) }

    val status by AgentState.status.collectAsState()
    val transcript by AgentState.lastTranscript.collectAsState()
    val overlayOn by AgentState.overlayRunning.collectAsState()
    val pending by AgentState.pendingConfirmation.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        // Clean spaced top header (never overlaps status bar!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("WASEL", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = NeonCyan, letterSpacing = 2.sp)
                Text("v4.0 • 3D Motion", fontSize = 11.sp, color = Color(0xFF94A3B8))
            }
            Surface(
                color = Color(0x2200E5FF),
                shape = RoundedCornerShape(50.dp),
                border = BorderStroke(1.dp, Color(0x5500E5FF)),
                modifier = Modifier.clickable { showAbout = true }
            ) {
                Text(
                    "DM Team",
                    color = NeonCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }

        // Animated tab body
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "tabSwitch"
            ) { current ->
                when (current) {
                    Tab.HOME -> HomeOrbScreen(
                        status = status,
                        transcript = transcript,
                        overlayOn = overlayOn,
                        onToggleOrb = {
                            val i = Intent(ctx, WaselOverlayService::class.java).apply {
                                action = WaselOverlayService.ACTION_TOGGLE_LIVE
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i)
                            else ctx.startService(i)
                        }
                    )
                    Tab.ACTIONS -> QuickControlScreen()
                    Tab.SETTINGS -> SettingsHubScreen()
                }
            }
        }

        // Sleek floating glass bottom navigation bar
        Surface(
            color = Color(0xCC0D152B),
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, Color(0x33FFFFFF)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                NavPill("Orb", Icons.Rounded.AutoAwesome, tab == Tab.HOME) { tab = Tab.HOME }
                NavPill("تحكم", Icons.Rounded.Bolt, tab == Tab.ACTIONS) { tab = Tab.ACTIONS }
                NavPill("إعدادات", Icons.Rounded.Settings, tab == Tab.SETTINGS) { tab = Tab.SETTINGS }
            }
        }
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            containerColor = Color(0xFF0E162B),
            title = { Text(DeveloperProfile.TEAM_NAME, color = NeonCyan) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(DeveloperProfile.OWNER_DUA, color = Color.White, fontWeight = FontWeight.Bold)
                    Text(DeveloperProfile.WEBSITE_URL, color = Color(0xFF94A3B8), fontSize = 12.sp)
                    Text(DeveloperProfile.GITHUB_URL, color = Color(0xFF94A3B8), fontSize = 12.sp)
                }
            },
            confirmButton = {
                Button(onClick = {
                    AgentState.setTranscript(WaselCallRouter.callDeveloper(ctx))
                    showAbout = false
                }) { Text("اتصال بالمطور") }
            },
            dismissButton = { TextButton(onClick = { showAbout = false }) { Text("إغلاق") } }
        )
    }

    pending?.let { conf ->
        AlertDialog(
            onDismissRequest = {
                conf.onCancel()
                AgentState.clearConfirmation()
            },
            containerColor = Color(0xFF0E162B),
            title = { Text(conf.title, color = WarnAmber) },
            text = { Text(conf.detail, color = Color.White) },
            confirmButton = {
                Button(onClick = {
                    AgentState.addLog("SAFE", conf.onApprove())
                    AgentState.clearConfirmation()
                }) { Text("تأكيد") }
            },
            dismissButton = {
                TextButton(onClick = {
                    conf.onCancel()
                    AgentState.clearConfirmation()
                }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun NavPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) Color(0x3300E5FF) else Color.Transparent,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = if (selected) NeonCyan else Color(0xFF94A3B8), modifier = Modifier.size(18.dp))
            Text(label, color = if (selected) Color.White else Color(0xFF94A3B8), fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
        }
    }
}

@Composable
private fun HomeOrbScreen(
    status: OrbStatus,
    transcript: String,
    overlayOn: Boolean,
    onToggleOrb: () -> Unit
) {
    val ctx = LocalContext.current
    var cmd by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(Modifier.height(4.dp))

        // Huge Interactive 3D Plasma Orb
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Wasel3DOrb(status = status, onClick = onToggleOrb, size = 230.dp)
            Spacer(Modifier.height(6.dp))
            Text(
                text = when (status) {
                    OrbStatus.IDLE -> "اضغط على الكرة للبدء"
                    OrbStatus.LISTENING -> "سامعك دلوقتي..."
                    OrbStatus.THINKING -> "بفكّر..."
                    OrbStatus.ACTING -> "بنفّذ الأمر..."
                    OrbStatus.NEEDS_CONFIRMATION -> "مستني تأكيدك"
                    OrbStatus.ERROR -> "راجع الإعدادات أو المفتاح"
                },
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            Surface(
                color = Color(0xAA0F172A),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Color(0x28FFFFFF)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = transcript,
                    color = Color(0xFFE2E8F0),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    maxLines = 3
                )
            }
        }

        // Quick macro pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("مذاكرة", "جيم", "نوم", "طريق").forEach { m ->
                Surface(
                    color = Color(0x228B5CF6),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0x558B5CF6)),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            AgentState.setTranscript(VoiceMacros.run(ctx, m))
                        }
                ) {
                    Text(
                        m,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                }
            }
        }

        // Sleek instant command bar
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = cmd,
                onValueChange = { cmd = it },
                placeholder = { Text("اكتب أمر فوري (يوتيوب / الكشاف)...", fontSize = 12.sp, color = Color(0xFF94A3B8)) },
                singleLine = true,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.weight(1f)
            )
            FloatingActionButton(
                onClick = {
                    val res = LocalFastRouter.tryExecute(ctx, cmd) ?: "شغّل الكرة الصوتية للأوامر الذكية."
                    AgentState.setTranscript(res)
                    cmd = ""
                },
                containerColor = NeonCyan,
                contentColor = BgDark,
                modifier = Modifier.size(50.dp)
            ) {
                Icon(Icons.Rounded.Send, contentDescription = "Send")
            }
        }
    }
}

private data class QuickTile(val title: String, val sub: String, val cmd: String, val accent: Color)

@Composable
private fun QuickControlScreen() {
    val ctx = LocalContext.current
    val tiles = remember {
        listOf(
            QuickTile("يوتيوب", "فتح فوري", "افتح يوتيوب", Color(0xFFFF3B5C)),
            QuickTile("سبوتيفاي", "تشغيل الموسيقى", "افتح سبوتيفاي", Color(0xFF1DB954)),
            QuickTile("واتساب", "إشعارات ورد", "اقرأ رسايل الواتس", Color(0xFF25D366)),
            QuickTile("الكشاف", "تشغيل سريع", "شغل الكشاف", Color(0xFFFFB703)),
            QuickTile("صامت", "تغيير الرنين", "صامت", Color(0xFF8B5CF6)),
            QuickTile("البطارية", "حالة الجهاز", "البطارية كام", Color(0xFF00E5FF)),
            QuickTile("احفظ الشاشة", "ذاكرة WASEL", "احفظ ده", Color(0xFF00F5A0)),
            QuickTile("كلم المطور", "WASEL Call", "اكلم المطور", Color(0xFF38BDF8))
        )
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Text("التحكم الفوري", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text("أوامر محلية بأقل من 200ms بدون استهلاك API", color = Color(0xFF94A3B8), fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(tiles) { tile ->
                Surface(
                    color = Color(0xBB101930),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, tile.accent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(98.dp)
                        .clickable {
                            val res = LocalFastRouter.tryExecute(ctx, tile.cmd) ?: "تم"
                            AgentState.setTranscript(res)
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(tile.title, color = tile.accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(tile.sub, color = Color(0xFFCBD5E1), fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsHubScreen() {
    val ctx = LocalContext.current
    val accOn by AgentState.accessibilityEnabled.collectAsState()
    val notifOn by AgentState.notificationEnabled.collectAsState()
    val overlayOn = Settings.canDrawOverlays(ctx)
    val logs by AgentState.logs.collectAsState()
    val mode by AgentState.mode.collectAsState()
    val visionOn by AgentState.visionEnabled.collectAsState()

    var geminiKey by remember { mutableStateOf(ConfigStore.getGeminiKey(ctx)) }
    var bearer by remember { mutableStateOf(ConfigStore.getBearerToken(ctx)) }
    var model by remember { mutableStateOf(ConfigStore.getModel(ctx)) }
    var styleDraft by remember { mutableStateOf(StyleProfile.getStyle(ctx)) }
    var sosWord by remember { mutableStateOf(SosEmergencyManager.getSecretWord(ctx)) }
    var sosPhone by remember { mutableStateOf(SosEmergencyManager.getEmergencyPhone(ctx)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("الاتصال والموديل", color = NeonCyan, fontWeight = FontWeight.Bold, fontSize = 15.sp)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AgentMode.entries.forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { AgentState.setMode(m) },
                    label = { Text(m.label, fontSize = 10.sp) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        OutlinedTextField(
            value = geminiKey,
            onValueChange = { geminiKey = it },
            label = { Text("Gemini API Key (مباشر بدون 401)") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = bearer,
            onValueChange = { bearer = it },
            label = { Text("WASEL Bearer Token (لو هتستخدم Backend)") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = model == ConfigStore.MODEL_LIVE_1,
                onClick = { model = ConfigStore.MODEL_LIVE_1 },
                label = { Text("gemini-live-1", fontSize = 11.sp) }
            )
            FilterChip(
                selected = model == ConfigStore.MODEL_GEMINI_4_LIVE,
                onClick = { model = ConfigStore.MODEL_GEMINI_4_LIVE },
                label = { Text("gemini-4-live", fontSize = 11.sp) }
            )
            FilterChip(
                selected = visionOn,
                onClick = { AgentState.setVisionEnabled(!visionOn) },
                label = { Text(if (visionOn) "Vision ON" else "Vision OFF", fontSize = 11.sp) }
            )
        }

        Text("الصلاحيات", color = NeonCyan, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        PermissionRow("Accessibility + Screenshot", accOn) { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        PermissionRow("Notification Access + Media", notifOn) { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        PermissionRow("Floating Orb + Tap Ripple", overlayOn) {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
        }

        Text("أسلوبك والطوارئ (v3/v4)", color = NeonViolet, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        OutlinedTextField(
            value = styleDraft,
            onValueChange = { styleDraft = it },
            label = { Text("أسلوب ردك الشخصي") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = sosWord,
                onValueChange = { sosWord = it },
                label = { Text("كلمة SOS") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = sosPhone,
                onValueChange = { sosPhone = it },
                label = { Text("رقم الطوارئ") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Button(
            onClick = {
                ConfigStore.setGeminiKey(ctx, geminiKey)
                ConfigStore.setBearerToken(ctx, bearer)
                ConfigStore.setModel(ctx, model)
                StyleProfile.setStyle(ctx, styleDraft)
                SosEmergencyManager.saveConfig(ctx, sosWord, sosPhone)
                AgentState.setTranscript("تم حفظ كل الإعدادات بنجاح!")
            },
            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("حفظ الإعدادات", color = BgDark, fontWeight = FontWeight.Bold)
        }

        Text("آخر السجلات (${logs.size})", color = Color(0xFF94A3B8), fontSize = 12.sp)
        logs.take(12).forEach { log ->
            Text("[${log.time}] ${log.tag}: ${log.message}", color = Color(0xFFCBD5E1), fontSize = 11.sp)
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun PermissionRow(label: String, granted: Boolean, onClick: () -> Unit) {
    Surface(
        color = Color(0xBB101930),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (granted) SafeGreen.copy(0.5f) else Color(0x28FFFFFF)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(if (granted) "✓ $label" else "• $label", color = if (granted) SafeGreen else Color.White, fontSize = 12.sp)
            TextButton(onClick = onClick) { Text(if (granted) "مفعّل" else "تفعيل", color = NeonCyan, fontSize = 12.sp) }
        }
    }
}
