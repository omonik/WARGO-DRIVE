package com.wargomery.wargodrive

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.BatteryManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val Background = Color(0xFF080E14)
private val Panel = Color(0xFF111C26)
private val Panel2 = Color(0xFF172633)
private val Blue = Color(0xFF58B8F5)
private val Cyan = Color(0xFF77D8E8)
private val Green = Color(0xFF69D6A0)
private val Muted = Color(0xFF91A4B3)

class MainActivity : ComponentActivity() {
    private val locationPermission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) recreate()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                background = Background, surface = Panel, primary = Blue,
                onBackground = Color.White, onSurface = Color.White
            )) {
                DriveDashboard(
                    context = this,
                    onRequestLocation = {
                        locationPermission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                    }
                )
            }
        }
    }
}

@Composable
private fun DriveDashboard(context: Context, onRequestLocation: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var battery by remember { mutableIntStateOf(0) }
    var charging by remember { mutableStateOf(false) }
    var weather by remember { mutableStateOf("Погода не загружена") }
    var weatherDescription by remember { mutableStateOf("Разреши доступ к местоположению") }
    var weatherLoading by remember { mutableStateOf(false) }
    var weatherRefresh by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            battery = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
            val intent = context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            delay(1000)
        }
    }

    suspend fun loadWeather() {
        weatherLoading = true
        try {
            val loc = withContext(Dispatchers.IO) { getLastKnownLocation(context) }
            if (loc == null) {
                weather = "Нет данных"
                weatherDescription = "Проверь разрешение геолокации и включи GPS"
            } else {
                val result = withContext(Dispatchers.IO) { fetchWeather(loc) }
                weather = "${result.first}°C"
                weatherDescription = result.second
            }
        } catch (_: Exception) {
            weather = "Недоступна"
            weatherDescription = "Не удалось получить прогноз. Проверь интернет"
        } finally { weatherLoading = false }
    }

    LaunchedEffect(weatherRefresh) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (granted) loadWeather()
    }

    val date = remember(now) { SimpleDateFormat("EEEE, d MMMM", Locale("ru")).format(Date(now)).replaceFirstChar { it.uppercase() } }
    val time = remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now)) }
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.45f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulseAlpha"
    )

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF101D29), Background, Color(0xFF070B10))))) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("WARGO", fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp, color = Color.White)
                    Text("DRIVE  /  PERSONAL VEHICLE SYSTEM", fontSize = 9.sp, letterSpacing = 1.5.sp, color = Muted)
                }
                Box(Modifier.clip(CircleShape).background(Color(0x222FCB83)).border(1.dp, Color(0x554BD69A), CircleShape).padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(7.dp).alpha(pulse).background(Green, CircleShape))
                        Text("STANDBY", color = Green, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("LOCAL TIME", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                    Spacer(Modifier.height(2.dp))
                    AnimatedContent(time, label = "clock") { value ->
                        Text(value, fontSize = 64.sp, fontWeight = FontWeight.Light, letterSpacing = (-2).sp, color = Color.White)
                    }
                    Text(date, color = Muted, fontSize = 14.sp)
                    Spacer(Modifier.height(18.dp))
                    HorizontalDivider(color = Color(0xFF293946))
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(Icons.Rounded.Cloud, contentDescription = null, tint = Cyan, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(weather, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
                            Text(weatherDescription, color = Muted, fontSize = 11.sp)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = {
                        val hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (hasPermission) weatherRefresh++ else onRequestLocation()
                    }) { Text("ПОГОДА · ГЕОЛОКАЦИЯ", color = Blue, fontSize = 10.sp, letterSpacing = 1.sp) }
                }
            }

            Text("БЫСТРЫЙ ДОСТУП", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                ActionTile("НАВИГАЦИЯ", "2ГИС", Icons.Rounded.Navigation, Modifier.weight(1f))
                ActionTile("МЕДИА", "VK X", Icons.Rounded.MusicNote, Modifier.weight(1f))
            }

            Card(colors = CardDefaults.cardColors(containerColor = Panel2), shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Text("СОСТОЯНИЕ УСТРОЙСТВА", color = Muted, fontSize = 10.sp, letterSpacing = 1.3.sp)
                            Spacer(Modifier.height(5.dp))
                            Text("Аккумулятор", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        }
                        Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = if (charging) Green else Blue, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("$battery%", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Light)
                        Text(if (charging) "ЗАРЯДКА ПОДКЛЮЧЕНА" else "РАБОТА ОТ АККУМУЛЯТОРА", color = if (charging) Green else Muted, fontSize = 9.sp, letterSpacing = 0.8.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(Color(0xFF30414E))) {
                        Box(Modifier.fillMaxWidth(battery / 100f).fillMaxHeight().clip(CircleShape).background(Brush.horizontalGradient(listOf(Blue, Green))))
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(17.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Color(0x223A9CD9)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, tint = Blue, modifier = Modifier.size(22.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text("ГОЛОСОВОЙ ПОМОЩНИК", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("Модуль готовится к запуску", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text("Системный голос Android · версия 0.2", color = Muted, fontSize = 10.sp)
                    }
                    Icon(Icons.Rounded.Waves, contentDescription = null, tint = Blue.copy(alpha = 0.8f))
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text("WARGO SYSTEMS", color = Color(0xFF607483), fontSize = 9.sp, letterSpacing = 2.sp)
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(3.dp).background(Blue, CircleShape))
                Spacer(Modifier.width(8.dp))
                Text("BUILD 0.1.0", color = Color(0xFF607483), fontSize = 9.sp, letterSpacing = 1.sp)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ActionTile(label: String, app: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) {
    Card(modifier = modifier.height(112.dp), colors = CardDefaults.cardColors(containerColor = Panel2), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(icon, contentDescription = null, tint = Blue, modifier = Modifier.size(25.dp))
            Column {
                Text(app, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(label, color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
            }
        }
    }
}

private fun getLastKnownLocation(context: Context): Location? {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    if (!fine && !coarse) return null
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val providers = manager.getProviders(true)
    return providers.mapNotNull { provider -> try { manager.getLastKnownLocation(provider) } catch (_: SecurityException) { null } }
        .maxByOrNull { it.time }
}

private fun fetchWeather(location: Location): Pair<Int, String> {
    val url = URL("https://api.open-meteo.com/v1/forecast?latitude=${location.latitude}&longitude=${location.longitude}&current=temperature_2m,weather_code&timezone=auto")
    val connection = (url.openConnection() as HttpURLConnection).apply { connectTimeout = 8000; readTimeout = 8000; requestMethod = "GET" }
    try {
        val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        val current = json.getJSONObject("current")
        val temp = current.getDouble("temperature_2m").roundToInt()
        val code = current.getInt("weather_code")
        return temp to weatherText(code)
    } finally { connection.disconnect() }
}

private fun weatherText(code: Int): String = when (code) {
    0 -> "Ясно"
    1, 2 -> "Переменная облачность"
    3 -> "Пасмурно"
    45, 48 -> "Туман"
    51, 53, 55, 56, 57 -> "Морось"
    61, 63, 65, 66, 67 -> "Дождь"
    71, 73, 75, 77 -> "Снег"
    80, 81, 82 -> "Ливень"
    85, 86 -> "Снегопад"
    95, 96, 99 -> "Гроза"
    else -> "Погодные условия"
}
