package com.dmteam.waselagent.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dmteam.waselagent.core.AgentMode
import com.dmteam.waselagent.core.AgentState
import com.dmteam.waselagent.call.WaselCallRouter
import com.dmteam.waselagent.core.DeveloperProfile
import com.dmteam.waselagent.core.LocalFastRouter
import com.dmteam.waselagent.service.WaselOverlayService

class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(needed.toTypedArray())

        setContent {
            WaselTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = BgDark) {
                    WaselHomeScreen()
                }
            }
        }
    }
}

@Composable
fun WaselHomeScreen() {
    val ctx = LocalContext.current
    val status by AgentState.status.collectAsState()
    val mode by AgentState.mode.collectAsState()
    val visionOn by AgentState.visionEnabled.collectAsState()
    val transcript by AgentState.lastTranscript.collectAsState()
    val accOn by AgentState.accessibilityEnabled.collectAsState()
    val notifOn by AgentState.notificationEnabled.collectAsState()
    val overlayOn by AgentState.overlayRunning.collectAsState()
    val pending by AgentState.pendingConfirmation.collectAsState()
    val logs by AgentState.logs.collectAsState()

    var optionalKey by remember { mutableStateOf("") }
    var fastCmd by remember { mutableStateOf("") }
    var showAbout by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("WASEL Agent v2", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = NeonCyan)
                TextButton(onClick = { showAbout = true }, contentPadding = PaddingValues(0.dp)) { Text("© DM Team • تواصل مع المطور", fontSize = 11.sp, color = NeonCyan) }
            }
            AssistChip(
                onClick = { AgentState.setVisionEnabled(!visionOn) },
                label = { Text(if (visionOn) "Vision ON" else "Vision OFF", fontSize = 11.sp) }
            )
        }

        // Mode switcher
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AgentMode.entries.forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { AgentState.setMode(m) },
                    label = { Text(m.label, fontSize = 11.sp) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("الحالة: $status", color = SafeGreen, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                Text(transcript, color = Color.White, fontSize = 13.sp)
            }
        }

        // Zero-latency local command tester
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = fastCmd,
                onValueChange = { fastCmd = it },
                placeholder = { Text("جرّب أمر فوري: افتح يوتيوب / شغل الكشاف", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val res = LocalFastRouter.tryExecute(ctx, fastCmd)
                        ?: "الأمر محتاج Gemini Live — شغّل WASEL Orb!"
                    AgentState.setTranscript(res)
                    fastCmd = ""
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonViolet)
            ) {
                Text("نفّذ", color = Color.White)
            }
        }

        PermissionRow("1. Accessibility + Silent Screenshot", accOn) {
            ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        PermissionRow("2. قراءة والرد (WhatsApp / Telegram / Messenger)", notifOn) {
            ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        PermissionRow("3. الأيقونة العائمة + Tap Ripple", Settings.canDrawOverlays(ctx)) {
            ctx.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
            )
        }

        if (mode == AgentMode.DIRECT_KEY) {
            OutlinedTextField(
                value = optionalKey,
                onValueChange = { optionalKey = it },
                label = { Text("Gemini API Key") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Button(
            onClick = {
                val i = Intent(ctx, WaselOverlayService::class.java).apply {
                    action = WaselOverlayService.ACTION_TOGGLE_LIVE
                    if (optionalKey.isNotBlank()) putExtra(WaselOverlayService.EXTRA_GEMINI_KEY, optionalKey.trim())
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ctx.startForegroundService(i)
                } else {
                    ctx.startService(i)
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = if (overlayOn) WarnAmber else NeonCyan),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(
                text = if (overlayOn) "تبديل / إيقاف WASEL Orb" else "تشغيل WASEL Orb v2 في الخلفية",
                color = BgDark,
                fontWeight = FontWeight.Bold
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(CardDark, RoundedCornerShape(12.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(logs) { log ->
                Text("[${log.time}] ${log.tag}: ${log.message}", color = Color(0xFFE2E8F0), fontSize = 11.sp)
            }
        }
    }


    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("عن المطور — ${DeveloperProfile.TEAM_NAME}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(DeveloperProfile.OWNER_DUA, fontWeight = FontWeight.Bold)
                    Text("الموقع: ${DeveloperProfile.WEBSITE_URL}", fontSize = 12.sp)
                    Text("GitHub: ${DeveloperProfile.GITHUB_URL}", fontSize = 12.sp)
                    Text("ملاحظة: ضيف رقمك/إيميلك/إنستجرامك في ملف DeveloperProfile.kt قبل النشر.", fontSize = 11.sp, color = Color(0xFF94A3B8))
                }
            },
            confirmButton = {
                Button(onClick = {
                    val res = WaselCallRouter.callDeveloper(ctx)
                    AgentState.setTranscript(res)
                    showAbout = false
                }) { Text("اتصال بالمطور") }
            },
            dismissButton = {
                TextButton(onClick = { showAbout = false }) { Text("إغلاق") }
            }
        )
    }

    pending?.let { conf ->
        AlertDialog(
            onDismissRequest = {
                conf.onCancel()
                AgentState.clearConfirmation()
            },
            title = { Text(conf.title) },
            text = { Text(conf.detail) },
            confirmButton = {
                Button(onClick = {
                    val res = conf.onApprove()
                    AgentState.addLog("SAFE", res)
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
private fun PermissionRow(label: String, granted: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CardDark, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (granted) "✓ $label" else "• $label",
            color = if (granted) SafeGreen else Color.White,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onClick) {
            Text(if (granted) "تم" else "تفعيل", color = NeonCyan, fontSize = 12.sp)
        }
    }
}
