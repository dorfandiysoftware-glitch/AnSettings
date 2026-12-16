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
import android.app.WallpaperManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.PI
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
    val osVersion: String,
    val official: Boolean,
    val androidMajor: String,
)

private fun gb(b: Long) = String.format("%.2f %s", b / 1073741824.0, tr("ГБ", "GB"))

private fun prop(key: String): String = try {
    Class.forName("android.os.SystemProperties").getMethod("get", String::class.java, String::class.java).invoke(null, key, "") as String
} catch (_: Throwable) { "" }

/** Vendor skin version (XOS / HiOS / OriginOS …) like "v14.5"; falls back to the Android release. */
private fun osVersion(): String {
    val keys = listOf("ro.tranos.version", "ro.os_version", "ro.build.version.tranos", "ro.tos.version", "ro.build.version.xos",
        "ro.transsion.os.version", "ro.build.version.hios", "ro.build.version.opporom", "ro.miui.ui.version.name", "ro.build.version.oplusrom", "ro.build.version.emui")
    val re = Regex("\\d+(\\.\\d+)+")
    for (k in keys) {
        val v = prop(k)
        val m = re.find(v)
        if (m != null) return "v" + m.value.split('.').take(2).joinToString(".")
        if (v.isNotBlank() && v.any { it.isDigit() }) return "v" + v.filter { it.isDigit() || it == '.' }
    }
    return "Android " + Build.VERSION.RELEASE
}

/** Official = locked bootloader (verified boot green) and release-keys build. */
private fun isOfficial(): Boolean {
    val state = prop("ro.boot.verifiedbootstate")
    val locked = prop("ro.boot.flash.locked")
    val lockedOk = state == "green" || (state.isEmpty() && locked == "1")
    return lockedOk && Build.TAGS.contains("release-keys")
}

/** Reads what the phone says about itself. Every part is optional: when a source is blocked the field shows a dash. */
fun readDeviceInfo(ctx: Context): DeviceInfo {
    fun <T> safe(f: () -> T): T? = try { f() } catch (_: Throwable) { null }

    val soc = safe {
        val name = if (Build.VERSION.SDK_INT >= 31) "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}".trim() else Build.HARDWARE
        val cores = Runtime.getRuntime().availableProcessors()
        val maxKhz = (0 until cores).mapNotNull { safe { File("/sys/devices/system/cpu/cpu$it/cpufreq/cpuinfo_max_freq").readText().trim().toLong() } }.maxOrNull()
        buildString {
            append(name)
            if (maxKhz != null) append(String.format(" · %.2f GHz", maxKhz / 1_000_000.0))
        }
    } ?: "—"

    val display = safe {
        val d = ctx.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        val m = DisplayMetrics()
        @Suppress("DEPRECATION") d.getRealMetrics(m)
        val hz = d.supportedModes.maxOf { it.refreshRate }.roundToInt()
        "${m.widthPixels} × ${m.heightPixels}, $hz Hz"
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
        osVersion = osVersion(),
        official = isOfficial(),
        androidMajor = Build.VERSION.RELEASE.substringBefore('.'),
    )
}

@Composable
fun AboutDevice() {
    val ctx = LocalContext.current
    val info = remember { readDeviceInfo(ctx) }
    val wallpaper by produceState<ImageBitmap?>(null) { value = withContext(Dispatchers.IO) { loadWallpaper(ctx) } }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // top card: name, codename, system version + status, phone picture
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(info.model, style = MaterialTheme.typography.headlineSmall)
                    Text("(${info.codename})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(24.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(info.osVersion, style = MaterialTheme.typography.titleMedium)
                        Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if (info.official) tr("Офіційна", "Official") else tr("Неофіційна", "Unofficial"), style = MaterialTheme.typography.titleMedium)
                        Icon(
                            if (info.official) Icons.Filled.CheckCircle else Icons.Filled.Warning, null,
                            Modifier.size(20.dp),
                            tint = if (info.official) Color(0xFF2E9E5B) else MaterialTheme.colorScheme.error,
                        )
                    }
                    Text(info.androidLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                PhonePicture(wallpaper)
            }
        }
        // hardware card
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Box {
            AndroidBadge(info.androidMajor, Modifier.align(Alignment.TopEnd).padding(16.dp))
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Field(tr("Процесор", "Processor"), info.soc)
                Field(tr("Дисплей", "Display"), info.display)
                Field(tr("Батарея", "Battery"), info.battery)
                Field(tr("Камера", "Camera"), info.cameras)
                Bar("RAM", info.ramUsed, info.ramTotal)
                Bar("ROM", info.romUsed, info.romTotal)
            }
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

/** Wallpaper for the preview: system file via Shizuku if readable, else WallpaperManager (needs storage access on 13+), else null. */
private fun loadWallpaper(ctx: Context): ImageBitmap? {
    fun decode(b: ByteArray): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(b, 0, b.size, o)
        if (o.outWidth <= 0) return null
        var sample = 1
        while (o.outHeight / sample > 1200) sample *= 2
        return BitmapFactory.decodeByteArray(b, 0, b.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }
    if (Shell.state() == ShizukuState.READY) {
        for (f in listOf("wallpaper_orig", "wallpaper")) {
            try {
                val out = Shell.run("head -c 12000000 /data/system/users/0/$f 2>/dev/null | base64 -w0")
                if (out.length > 1000 && !out.contains(' ')) {
                    val bmp = decode(Base64.decode(out, Base64.DEFAULT))
                    if (bmp != null) return bmp.asImageBitmap()
                }
            } catch (_: Throwable) {}
        }
    }
    return try {
        val d = WallpaperManager.getInstance(ctx).drawable ?: return null
        val w = d.intrinsicWidth.coerceAtLeast(1)
        val h = d.intrinsicHeight.coerceAtLeast(1)
        val k = minOf(1f, 1200f / h)
        val bmp = Bitmap.createBitmap((w * k).toInt().coerceAtLeast(1), (h * k).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, bmp.width, bmp.height)
        d.draw(android.graphics.Canvas(bmp))
        bmp.asImageBitmap()
    } catch (_: Throwable) { null }
}

/** Phone outline with the device wallpaper inside (theme gradient when the wallpaper cannot be read). */
@Composable
private fun PhonePicture(wallpaper: ImageBitmap?) {
    val a = MaterialTheme.colorScheme.primary
    val b = MaterialTheme.colorScheme.tertiary
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier.size(width = 84.dp, height = 170.dp).clip(shape)
            .background(Brush.linearGradient(listOf(a, b)))
            .border(3.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f), shape),
    ) {
        if (wallpaper != null) Image(wallpaper, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}
/** Own mini "version badge": a scalloped shape with the Android major version (not Google's artwork). */
@Composable
private fun AndroidBadge(version: String, modifier: Modifier = Modifier) {
    val fill = MaterialTheme.colorScheme.primaryContainer
    Box(modifier.size(64.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r0 = size.minDimension / 2f * 0.88f
            val path = Path()
            val n = 360
            for (i in 0..n) {
                val a = 2 * PI * i / n
                val r = r0 * (1f + 0.07f * cos(8 * a).toFloat())
                val x = size.width / 2f + (r * cos(a)).toFloat()
                val y = size.height / 2f + (r * sin(a)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, fill)
        }
        Text(version, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}
