package com.dorfik.ansettings

import android.app.ActivityManager
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.util.DisplayMetrics
import android.view.Display
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.roundToInt

class DeviceInfo(
    val model: String,
    val codename: String,
    val androidLine: String,
    val build: String,
    val soc: String,
    val display: String,
    val battery: String,
    val cameras: String,
    val ramUsed: Long,
    val ramTotal: Long,
    val romUsed: Long,
    val romTotal: Long,
    val patch: String,
    val kernel: String,
    val hardware: String,
    val abis: String,
)

private fun gb(b: Long) = String.format("%.2f %s", b / 1073741824.0, tr("ГБ", "GB"))

/** Reads what the phone says about itself. Every part is optional: when a source is blocked the field shows a dash. */
fun readDeviceInfo(ctx: Context): DeviceInfo {
    fun <T> safe(f: () -> T): T? = try { f() } catch (_: Throwable) { null }

    val soc = safe {
        val name = if (Build.VERSION.SDK_INT >= 31) "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}".trim() else Build.HARDWARE
        val cores = Runtime.getRuntime().availableProcessors()
        val maxKhz = (0 until cores).mapNotNull { safe { File("/sys/devices/system/cpu/cpu$it/cpufreq/cpuinfo_max_freq").readText().trim().toLong() } }.maxOrNull()
        buildString {
            append(name)
            append(" · ").append(cores).append(tr(" ядер", " cores"))
            if (maxKhz != null) append(String.format(" · %.2f GHz", maxKhz / 1_000_000.0))
        }
    } ?: "—"

    val display = safe {
        val d = ctx.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        val m = DisplayMetrics()
        @Suppress("DEPRECATION") d.getRealMetrics(m)
        val hz = d.supportedModes.maxOf { it.refreshRate }.roundToInt()
        "${m.widthPixels} × ${m.heightPixels}, $hz Hz, ${m.densityDpi} dpi"
    } ?: "—"

    val battery = safe {
        val c = Class.forName("com.android.internal.os.PowerProfile")
        val o = c.getConstructor(Context::class.java).newInstance(ctx)
        "${(c.getMethod("getBatteryCapacity").invoke(o) as Double).toInt()} mAh"
    } ?: safe {
        val bm = ctx.getSystemService(BatteryManager::class.java)
        val counter = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        if (counter > 0 && pct > 5) "≈ ${(counter / 1000.0 / pct * 100).roundToInt()} mAh" else null
    } ?: "—"

    val cameras = safe {
        val cm = ctx.getSystemService(CameraManager::class.java)
        val back = ArrayList<Int>()
        val front = ArrayList<Int>()
        for (id in cm.cameraIdList) {
            val c = cm.getCameraCharacteristics(id)
            val s = c.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE) ?: continue
            val mp = (s.width.toLong() * s.height / 1_000_000.0).roundToInt()
            when (c.get(CameraCharacteristics.LENS_FACING)) {
                CameraCharacteristics.LENS_FACING_BACK -> back.add(mp)
                CameraCharacteristics.LENS_FACING_FRONT -> front.add(mp)
            }
        }
        val parts = ArrayList<String>()
        if (back.isNotEmpty()) parts.add(tr("Основна: ", "Rear: ") + back.joinToString(" + ") { "${it}MP" })
        if (front.isNotEmpty()) parts.add(tr("Фронтальна: ", "Front: ") + front.joinToString(" + ") { "${it}MP" })
        parts.joinToString("\n").ifEmpty { null }
    } ?: "—"

    val mem = ActivityManager.MemoryInfo().also { ctx.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
    val st = StatFs(Environment.getDataDirectory().path)
    val romTotal = st.totalBytes
    return DeviceInfo(
        model = Build.MODEL,
        codename = Build.DEVICE,
        androidLine = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        build = Build.DISPLAY,
        soc = soc,
        display = display,
        battery = battery,
        cameras = cameras,
        ramUsed = mem.totalMem - mem.availMem,
        ramTotal = mem.totalMem,
        romUsed = romTotal - st.availableBytes,
        romTotal = romTotal,
        patch = if (Build.VERSION.SDK_INT >= 23) Build.VERSION.SECURITY_PATCH else "—",
        kernel = System.getProperty("os.version") ?: "—",
        hardware = Build.HARDWARE,
        abis = Build.SUPPORTED_ABIS.joinToString(", "),
    )
}

@Composable
fun AboutDevice() {
    val ctx = LocalContext.current
    val info = remember { readDeviceInfo(ctx) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // top card: name, codename, system, phone picture
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(info.model, style = MaterialTheme.typography.headlineSmall)
                    Text("(${info.codename})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(24.dp))
                    Text(info.androidLine, style = MaterialTheme.typography.titleSmall)
                    Text(info.build, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                PhonePicture()
            }
        }
        // hardware card
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Field(tr("Процесор", "Processor"), info.soc)
                Field(tr("Дисплей", "Display"), info.display)
                Field(tr("Батарея", "Battery"), info.battery)
                Field(tr("Камера", "Camera"), info.cameras)
                Bar("RAM", info.ramUsed, info.ramTotal)
                Bar("ROM", info.romUsed, info.romTotal)
            }
        }
        // software card
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Field(tr("Виробник", "Manufacturer"), Build.MANUFACTURER)
                Field(tr("Оновлення безпеки Android", "Android security update"), info.patch)
                Field(tr("Ядро", "Kernel"), info.kernel)
                Field(tr("Платформа", "Hardware"), info.hardware)
                Field(tr("Архітектури (ABI)", "ABIs"), info.abis)
            }
        }
        val about = ENTRIES.first { it.action == android.provider.Settings.ACTION_DEVICE_INFO_SETTINGS }
        FilledTonalButton({ launch(ctx, about) }, Modifier.fillMaxWidth()) { Text(tr("Відкрити «Про телефон» системи", "Open the system About phone")) }
    }
}

@Composable
private fun Field(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun Bar(label: String, used: Long, total: Long) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${gb(used)} / ${gb(total)}", style = MaterialTheme.typography.titleSmall)
        }
        LinearProgressIndicator(progress = { if (total > 0) (used.toFloat() / total).coerceIn(0f, 1f) else 0f }, Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)))
    }
}

/** A simple phone outline filled with the theme colours (the real wallpaper is not readable without a storage permission). */
@Composable
private fun PhonePicture() {
    val a = MaterialTheme.colorScheme.primary
    val b = MaterialTheme.colorScheme.tertiary
    Box(
        Modifier.size(width = 84.dp, height = 160.dp).clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(a, b)))
            .border(3.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f), RoundedCornerShape(18.dp)),
    )
}
