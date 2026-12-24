package com.headunit.companion

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.net.Inet4Address

data class AppEntry(val label: String, val packageName: String, val icon: ImageBitmap?)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CompanionService.start(this, triggerLaunch = false)
        setContent {
            val darkColors = darkColorScheme(
                primary = Color(0xFF38BDF8),
                secondary = Color(0xFF24A46D),
                background = Color(0xFF0A111E),
                surface = Color(0xFF131E32),
                surfaceVariant = Color(0xFF1B2A44),
                onBackground = Color(0xFFF8FAFC),
                onSurface = Color(0xFFF8FAFC)
            )
            MaterialTheme(colorScheme = darkColors) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    HeadUnitApp()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeadUnitApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var lang by remember { mutableStateOf("RU") }
    var tab by remember { mutableIntStateOf(0) }

    var ipAddress by remember { mutableStateOf("—") }
    var ramText by remember { mutableStateOf("—") }
    var uptimeText by remember { mutableStateOf("—") }

    LaunchedEffect(Unit) {
        while (true) {
            ipAddress = getLocalIp(context)
            ramText = getRamInfo(context)
            val mins = SystemClock.elapsedRealtime() / 60000
            uptimeText = "${mins / 60}h ${mins % 60}m"
            delay(3000)
        }
    }

    fun t(ru: String, en: String, zh: String): String = when (lang) {
        "EN" -> en
        "ZH" -> zh
        else -> ru
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = Color(0xFF38BDF8))
                        Spacer(Modifier.width(10.dp))
                        Text("HeadUnit Companion", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    }
                },
                actions = {
                    listOf("RU", "EN", "ZH").forEach { code ->
                        FilterChip(
                            selected = lang == code,
                            onClick = { lang = code },
                            label = { Text(code, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF0F192B))
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF0F192B)) {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Default.Dashboard, null) },
                    label = { Text(t("Пульт", "Dashboard", "控制台")) }
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Default.RocketLaunch, null) },
                    label = { Text(t("Автозапуск", "Auto-Start", "自启动")) }
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { Icon(Icons.Default.Memory, null) },
                    label = { Text(t("Система", "System", "系统信息")) }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (tab) {
                0 -> DashboardTab(context, ipAddress, ramText, uptimeText, ::t, onTestLaunch = {
                    scope.launch {
                        Toast.makeText(context, t("Запуск списка...", "Launching apps...", "正在启动..."), Toast.LENGTH_SHORT).show()
                        CompanionStorage.launchSavedApps(context)
                    }
                })
                1 -> AutoStartTab(context, ::t)
                2 -> SystemTab(context, ipAddress, ramText, ::t)
            }
        }
    }
}

@Composable
fun DashboardTab(
    context: Context,
    ip: String,
    ram: String,
    uptime: String,
    t: (String, String, String) -> String,
    onTestLaunch: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TelemetryCard(Modifier.weight(1f), "Wi-Fi IP / ADB", "$ip:5555", Color(0xFF38BDF8))
                TelemetryCard(Modifier.weight(1f), t("Память ОЗУ", "Free RAM", "可用内存"), ram, Color(0xFF24A46D))
                TelemetryCard(Modifier.weight(1f), t("Работает", "Uptime", "运行时间"), uptime, Color(0xFFF59E0B))
            }
        }

        item {
            Text(
                t("Быстрые кнопки водителя", "Quick Driver Controls", "快捷驾驶控制"),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF94A3B8)
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigActionButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.PlayArrow,
                    title = t("Запустить автостарт", "Run Auto-Start", "立即执行自启"),
                    subtitle = t("Все выбранные", "All saved apps", "启动已选应用"),
                    accent = Color(0xFF24A46D),
                    onClick = onTestLaunch
                )
                BigActionButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.CleaningServices,
                    title = t("Очистить ОЗУ", "Boost RAM", "清理内存"),
                    subtitle = t("Сброс фона", "Kill background", "释放后台进程"),
                    accent = Color(0xFF38BDF8),
                    onClick = {
                        cleanMemory(context)
                        Toast.makeText(context, t("Память очищена", "Memory boosted", "内存已清理"), Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigActionButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Wifi,
                    title = t("Настройки Wi-Fi", "Wi-Fi Settings", "Wi-Fi 设置"),
                    subtitle = t("Открыть сеть", "Open network", "打开网络面板"),
                    accent = Color(0xFF818CF8),
                    onClick = { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
                )
                BigActionButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Bluetooth,
                    title = t("Настройки Bluetooth", "Bluetooth", "蓝牙设置"),
                    subtitle = t("Подключение", "Pair devices", "连接蓝牙设备"),
                    accent = Color(0xFF60A5FA),
                    onClick = { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigActionButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Brightness6,
                    title = t("Экран и яркость", "Display & Night", "屏幕与亮度"),
                    subtitle = t("Настройка света", "Brightness", "调节显示亮度"),
                    accent = Color(0xFFFBBF24),
                    onClick = { context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS)) }
                )
                BigActionButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.VolumeUp,
title = t("Звук и баланс", "Sound & Audio", "声音设置"),
subtitle = t("Микшер ГУ", "Audio settings", "调整音量通道"),
accent = Color(0xFFF472B6),
onClick = { context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS)) }
)
}
}
}
}
@Composable
fun AutoStartTab(context: Context, t: (String, String, String) -> String) {
var selected by remember { mutableStateOf(CompanionStorage.getAutoStartPackages(context)) }
var delaySec by remember { mutableIntStateOf(CompanionStorage.getDelaySec(context)) }
var wakeEnabled by remember { mutableStateOf(CompanionStorage.isWakeEnabled(context)) }
var search by remember { mutableStateOf("") }
val installedApps = remember {
val pm = context.packageManager
pm.getInstalledApplications(0)
.filter { pm.getLaunchIntentForPackage(it.packageName) != null && it.packageName != context.packageName }
.map {
val bmp = try {
pm.getApplicationIcon(it).toBitmap(72, 72).asImageBitmap()
} catch (_: Exception) {
null
}
AppEntry(pm.getApplicationLabel(it).toString(), it.packageName, bmp)
}
.sortedBy { it.label.lowercase() }
}
val filtered = installedApps.filter {
it.label.contains(search, ignoreCase = true) || it.packageName.contains(search, ignoreCase = true)
}
Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
Card(
colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
shape = RoundedCornerShape(16.dp),
modifier = Modifier.fillMaxWidth()
) {
Column(modifier = Modifier.padding(14.dp)) {
Row(
modifier = Modifier.fillMaxWidth(),
horizontalArrangement = Arrangement.SpaceBetween,
verticalAlignment = Alignment.CenterVertically
) {
Text(
t("Запуск после пробуждения (ACC / Сон)", "Launch after Sleep / Wake", "休眠唤醒后自动启动"),
fontWeight = FontWeight.SemiBold,
fontSize = 16.sp
)
Switch(checked = wakeEnabled, onCheckedChange = {
wakeEnabled = it
CompanionStorage.setWakeEnabled(context, it)
})
}
Spacer(Modifier.height(8.dp))
Text(
t("Задержка запуска: $delaySec сек", "Startup delay: $delaySec sec", "启动延迟: $delaySec 秒"),
color = Color(0xFF38BDF8),
fontWeight = FontWeight.Bold
)
Slider(
value = delaySec.toFloat(),
onValueChange = {
delaySec = it.toInt()
CompanionStorage.setDelaySec(context, delaySec)
},
valueRange = 0f..30f
)
}
}
Spacer(Modifier.height(10.dp))
OutlinedTextField(
value = search,
onValueChange = { search = it },
placeholder = { Text(t("Поиск приложения...", "Search app...", "搜索应用...")) },
modifier = Modifier.fillMaxWidth(),
singleLine = true
)
Spacer(Modifier.height(10.dp))
LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
items(filtered, key = { it.packageName }) { app ->
val isChecked = selected.contains(app.packageName)
Card(
colors = CardDefaults.cardColors(
containerColor = if (isChecked) Color(0xFF16324F) else MaterialTheme.colorScheme.surface
),
shape = RoundedCornerShape(14.dp),
modifier = Modifier.fillMaxWidth().clickable {
val next = if (isChecked) selected - app.packageName else selected + app.packageName
selected = next
CompanionStorage.setAutoStartPackages(context, next)
}
) {
Row(
modifier = Modifier.padding(14.dp),
verticalAlignment = Alignment.CenterVertically
) {
Checkbox(checked = isChecked, onCheckedChange = null)
Spacer(Modifier.width(10.dp))
if (app.icon != null) {
Image(
bitmap = app.icon,
contentDescription = null,
modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp))
)
} else {
Icon(Icons.Default.Apps, contentDescription = null, modifier = Modifier.size(40.dp), tint = Color(0xFF38BDF8))
}
Spacer(Modifier.width(12.dp))
Column(modifier = Modifier.weight(1f)) {
Text(app.label, fontWeight = FontWeight.Bold, fontSize = 16.sp)
Text(app.packageName, fontSize = 12.sp, color = Color(0xFF94A3B8))
}
}
}
}
}
}
}
@Composable
fun SystemTab(context: Context, ip: String, ram: String, t: (String, String, String) -> String) {
val metrics = context.resources.displayMetrics
val infoItems = listOf(
t("Модель устройства", "Device Model", "设备型号") to "${Build.MANUFACTURER} ${Build.MODEL}",
t("Платформа / Плата", "Board / Hardware", "主板平台") to "${Build.BOARD} (${Build.HARDWARE})",
"Android" to "${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
"CPU ABI" to Build.SUPPORTED_ABIS.joinToString(", "),
t("Экран / DPI", "Display / DPI", "屏幕分辨率") to "${metrics.widthPixels}x${metrics.heightPixels} (${metrics.densityDpi} dpi)",
"Wi-Fi ADB Endpoint" to "$ip:5555",
t("Оперативная память", "RAM Status", "内存状态") to ram
)
LazyColumn(
modifier = Modifier.fillMaxSize().padding(16.dp),
verticalArrangement = Arrangement.spacedBy(10.dp)
) {
items(infoItems) { (k, v) ->
Card(
colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
shape = RoundedCornerShape(14.dp),
modifier = Modifier.fillMaxWidth()
) {
Row(
modifier = Modifier.padding(14.dp).fillMaxWidth(),
horizontalArrangement = Arrangement.SpaceBetween
) {
Text(k, color = Color(0xFF94A3B8))
Text(v, fontWeight = FontWeight.Bold, color = Color(0xFFF8FAFC))
}
}
}
item {
Spacer(Modifier.height(8.dp))
Button(
onClick = {
try {
context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
} catch (_: Exception) {
context.startActivity(Intent(Settings.ACTION_SETTINGS))
}
},
modifier = Modifier.fillMaxWidth().height(54.dp),
shape = RoundedCornerShape(14.dp)
) {
Icon(Icons.Default.DeveloperMode, null)
Spacer(Modifier.width(8.dp))
Text(t("Открыть настройки разработчика (ADB)", "Open Developer Options", "打开开发者选项"), fontSize = 16.sp)
}
}
}
}
@Composable
fun TelemetryCard(modifier: Modifier, title: String, value: String, accent: Color) {
Card(
modifier = modifier,
colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
shape = RoundedCornerShape(16.dp)
) {
Column(modifier = Modifier.padding(14.dp)) {
Text(title, fontSize = 12.sp, color = Color(0xFF94A3B8))
Spacer(Modifier.height(4.dp))
Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = accent)
}
}
}
@Composable
fun BigActionButton(
modifier: Modifier,
icon: ImageVector,
title: String,
subtitle: String,
accent: Color,
onClick: () -> Unit
) {
Card(
modifier = modifier.height(104.dp).clickable(onClick = onClick),
colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
shape = RoundedCornerShape(18.dp)
) {
Row(
modifier = Modifier.fillMaxSize().padding(16.dp),
verticalAlignment = Alignment.CenterVertically
) {
Box(
modifier = Modifier.size(48.dp).background(accent.copy(alpha = 0.16f), RoundedCornerShape(14.dp)),
contentAlignment = Alignment.Center
) {
Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
}
Spacer(Modifier.width(14.dp))
Column {
Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
Text(subtitle, fontSize = 12.sp, color = Color(0xFF94A3B8))
}
}
}
}
fun getLocalIp(context: Context): String {
return try {
val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
val lp: LinkProperties? = cm.getLinkProperties(cm.activeNetwork)
lp?.linkAddresses?.firstOrNull { it.address is Inet4Address }?.address?.hostAddress ?: "127.0.0.1"
} catch (_: Exception) {
"127.0.0.1"
}
}
fun getRamInfo(context: Context): String {
return try {
val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
val mi = ActivityManager.MemoryInfo()
am.getMemoryInfo(mi)
val availMb = mi.availMem / (1024 * 1024)
val totalMb = mi.totalMem / (1024 * 1024)
"$availMb / $totalMb MB"
} catch (_: Exception) {
"—"
}
}
fun cleanMemory(context: Context) {
try {
val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
val pm = context.packageManager
pm.getInstalledApplications(0).forEach { app ->
if ((app.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && app.packageName != context.packageName) {
am.killBackgroundProcesses(app.packageName)
}
}
} catch (_: Exception) {
}
}
