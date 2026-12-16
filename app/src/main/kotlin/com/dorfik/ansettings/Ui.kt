package com.dorfik.ansettings

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Screen {
    data object Home : Screen
    data class Category(val cat: Cat) : Screen
    data object Tweaks : Screen
    data object About : Screen
    data object StylePick : Screen
}

@Composable
fun App() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("an", Context.MODE_PRIVATE) }
    var style by remember { mutableStateOf(runCatching { StyleId.valueOf(prefs.getString("style", "") ?: "") }.getOrDefault(StyleId.LINEAGE)) }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    BackHandler(enabled = screen != Screen.Home) { screen = Screen.Home }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        when (val s = screen) {
            Screen.Home -> HomeScreen(style) { screen = it }
            is Screen.Category -> Frame(s.cat.title, style, { screen = Screen.Home }) {
                val list = ENTRIES.filter { it.cat == s.cat }
                items(list.size) { i -> EntryRow(style, i, list.size, list[i]) }
            }
            Screen.About -> Frame(tr("Про пристрій", "About device"), style, { screen = Screen.Home }) { item { AboutDevice() } }
            Screen.Tweaks -> Frame(tr("Твіки (Shizuku)", "Tweaks (Shizuku)"), style, { screen = Screen.Home }) { tweaks() }
            Screen.StylePick -> Frame(tr("Стиль застосунку", "App style"), style, { screen = Screen.Home }) {
                val all = StyleId.entries
                items(all.size) { i ->
                    val st = all[i]
                    SettingRow(style, i, all.size, Icons.Rounded.Palette, st.label, shapeText(st), trailing = { RadioButton(selected = style == st, onClick = null) }) {
                        style = st
                        prefs.edit().putString("style", st.name).apply()
                    }
                }
            }
        }
    }
}

private fun shapeText(st: StyleId) = when (st.shape) {
    RowShape.GROUPED -> tr("Згруповані секції, іконки в колах", "Grouped sections, circle icons")
    RowShape.SEPARATE -> tr("Окремі великі картки, картка пристрою", "Separate big cards, device card")
    RowShape.PILL -> tr("Овальні рядки, заголовок по центру", "Pill rows, centred title")
}

/** Screen with a header (back button + title) and a list. */
@Composable
private fun Frame(title: String, style: StyleId, onBack: (() -> Unit)?, content: LazyListScope.() -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().systemBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(gap(style)),
    ) {
        item { Header(title, style, onBack) }
        content()
        item { Spacer(Modifier.height(24.dp)) }
    }
}

private fun gap(style: StyleId) = when (style.shape) { RowShape.GROUPED -> 2.dp; RowShape.SEPARATE -> 8.dp; RowShape.PILL -> 6.dp }

@Composable
private fun Header(title: String, style: StyleId, onBack: (() -> Unit)?) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp)) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null) }
        } else Spacer(Modifier.height(24.dp))
        Text(
            title,
            style = MaterialTheme.typography.displaySmall,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            textAlign = if (style.centerTitle) TextAlign.Center else TextAlign.Start,
        )
    }
}

@Composable
private fun HomeScreen(style: StyleId, go: (Screen) -> Unit) {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    val tick = Ticker.value
    val shizuku = remember(tick) { Shell.state() }
    val results = remember(query) { if (query.isBlank()) emptyList() else ENTRIES.filter { it.matches(query) } }

    Frame(tr("Налаштування", "Settings"), style, null) {
        item { SearchBar(query, style) { query = it } }
        if (query.isNotBlank()) {
            if (results.isEmpty()) item { Text(tr("Нічого не знайдено", "Nothing found"), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(results.size) { i -> EntryRow(style, i, results.size, results[i], showCategory = true) }
            return@Frame
        }
        if (style.deviceCard) item {
            Card(Modifier.fillMaxWidth().clickable { go(Screen.About) }, shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(20.dp)) {
                    Text(Build.MODEL, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("${Build.MANUFACTURER} · Android ${Build.VERSION.RELEASE}", color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
        if (shizuku != ShizukuState.READY) item { ShizukuCard(shizuku, style) }
        item { QuickTiles(style, shizuku == ShizukuState.READY, tick) }
        item { Spacer(Modifier.height(8.dp)) }
        if (style.grid) {
            val pairs = Cat.entries.chunked(2)
            items(pairs.size) { i ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pairs[i].forEach { c -> CategoryCard(c, Modifier.weight(1f)) { go(Screen.Category(c)) } }
                    if (pairs[i].size == 1) Spacer(Modifier.weight(1f))
                }
            }
        } else {
            val cats = Cat.entries
            items(cats.size) { i ->
                val n = ENTRIES.count { it.cat == cats[i] }
                SettingRow(style, i, cats.size, cats[i].icon, cats[i].title, tr("$n розділів", "$n items")) { go(Screen.Category(cats[i])) }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
        item {
            SettingRow(style, 0, 3, Icons.Rounded.PhoneAndroid, tr("Про пристрій", "About device"), "${Build.MANUFACTURER} ${Build.MODEL}") { go(Screen.About) }
        }
        item {
            SettingRow(style, 1, 3, Icons.Rounded.AutoFixHigh, tr("Твіки (Shizuku)", "Tweaks (Shizuku)"), tr("Анімації, шрифт, DPI та інше", "Animations, font, DPI and more")) { go(Screen.Tweaks) }
        }
        item {
            SettingRow(style, 2, 3, Icons.Rounded.Palette, tr("Стиль застосунку", "App style"), style.label) { go(Screen.StylePick) }
        }
    }
}

@Composable
private fun SearchBar(query: String, style: StyleId, onChange: (String) -> Unit) {
    TextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text(tr("Пошук налаштувань", "Search settings")) },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        trailingIcon = { if (query.isNotEmpty()) IconButton({ onChange("") }) { Icon(Icons.Rounded.Close, null) } },
        shape = if (style.shape == RowShape.PILL) RoundedCornerShape(50) else RoundedCornerShape(28.dp),
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    )
}

@Composable
private fun ShizukuCard(state: ShizukuState, style: StyleId) {
    val ctx = LocalContext.current
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(if (style.shape == RowShape.PILL) 32.dp else 24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (state == ShizukuState.MISSING) tr("Shizuku не запущено", "Shizuku is not running") else tr("Потрібен дозвіл Shizuku", "Shizuku permission needed"),
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Text(
                if (state == ShizukuState.MISSING) tr("Запусти Shizuku (через бездротове налагодження), щоб перемикати Wi-Fi, Bluetooth, DPI та інше прямо тут.", "Start Shizuku (via wireless debugging) to switch Wi-Fi, Bluetooth, DPI and more right here.")
                else tr("Дай AnSettings доступ у Shizuku, щоб працювали швидкі перемикачі та твіки.", "Allow AnSettings in Shizuku so the quick toggles and tweaks work."),
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state == ShizukuState.NO_PERMISSION) Button({ Shell.requestPermission() }) { Text(tr("Дати доступ", "Allow")) }
                OutlinedButton({
                    val i = ctx.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                    if (i != null) ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    else Toast.makeText(ctx, tr("Shizuku не встановлено", "Shizuku is not installed"), Toast.LENGTH_SHORT).show()
                }) { Text(tr("Відкрити Shizuku", "Open Shizuku")) }
            }
        }
    }
}

private class Tile(val uk: String, val en: String, val icon: ImageVector, val key: String, val on: String, val off: String, val open: String)

private val TILES = listOf(
    Tile("Wi-Fi", "Wi-Fi", Icons.Rounded.Wifi, "wifi_on", "svc wifi enable", "svc wifi disable", Settings.ACTION_WIFI_SETTINGS),
    Tile("Bluetooth", "Bluetooth", Icons.Rounded.Bluetooth, "bluetooth_on", "svc bluetooth enable", "svc bluetooth disable", Settings.ACTION_BLUETOOTH_SETTINGS),
    Tile("Дані", "Data", Icons.Rounded.SignalCellularAlt, "mobile_data", "svc data enable", "svc data disable", Settings.ACTION_WIRELESS_SETTINGS),
    Tile("Політ", "Airplane", Icons.Rounded.AirplanemodeActive, "airplane_mode_on", "cmd connectivity airplane-mode enable", "cmd connectivity airplane-mode disable", Settings.ACTION_AIRPLANE_MODE_SETTINGS),
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickTiles(style: StyleId, shizuku: Boolean, tick: Int) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var local by remember { mutableIntStateOf(0) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TILES.forEach { t ->
            val isOn = remember(tick, local) { isTileOn(ctx, t.key) }
            val bg = if (isOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
            val fg = if (isOn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(if (style.shape == RowShape.PILL) 32.dp else 22.dp)).background(bg)
                    .combinedClickable(
                        onClick = {
                            if (shizuku) scope.launch {
                                withContext(Dispatchers.IO) { runCatching { Shell.run(if (isOn) t.off else t.on) } }
                                delay(700); local++
                            } else openAction(ctx, t.open)
                        },
                        onLongClick = { openAction(ctx, t.open) },
                    ).padding(vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(t.icon, null, tint = fg)
                Text(tr(t.uk, t.en), style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1)
            }
        }
    }
}

/** Mobile data is stored per SIM (`mobile_data<subId>`) on many phones; the plain key can be a stale leftover. */
private fun isTileOn(ctx: Context, key: String): Boolean {
    val cr = ctx.contentResolver
    if (key == "mobile_data") {
        val sub = try { android.telephony.SubscriptionManager.getDefaultDataSubscriptionId() } catch (_: Throwable) { -1 }
        if (sub >= 0) {
            val v = Settings.Global.getInt(cr, "mobile_data$sub", -1)
            if (v != -1) return v == 1
        }
    }
    return Settings.Global.getInt(cr, key, 0) == 1
}

private fun openAction(ctx: Context, action: String) {
    try { ctx.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    catch (_: Throwable) { Toast.makeText(ctx, tr("Недоступно", "Not available"), Toast.LENGTH_SHORT).show() }
}

@Composable
private fun CategoryCard(c: Cat, modifier: Modifier, onClick: () -> Unit) {
    Card(modifier.clickable(onClick = onClick), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                Icon(c.icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Text(c.title, style = MaterialTheme.typography.titleSmall, minLines = 2)
        }
    }
}

@Composable
private fun EntryRow(style: StyleId, index: Int, count: Int, e: Entry, showCategory: Boolean = false) {
    val ctx = LocalContext.current
    SettingRow(style, index, count, e.icon, e.title, if (showCategory) e.cat.title else null) { launch(ctx, e) }
}

/** One list row; its shape depends on the chosen style and on the row's place in its group. */
@Composable
private fun SettingRow(style: StyleId, index: Int, count: Int, icon: ImageVector, title: String, summary: String?, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val big = 28.dp
    val small = 6.dp
    val shape = when (style.shape) {
        RowShape.GROUPED -> RoundedCornerShape(
            topStart = if (index == 0) big else small, topEnd = if (index == 0) big else small,
            bottomStart = if (index == count - 1) big else small, bottomEnd = if (index == count - 1) big else small,
        )
        RowShape.SEPARATE -> RoundedCornerShape(24.dp)
        RowShape.PILL -> RoundedCornerShape(50)
    }
    val container = when (style.shape) {
        RowShape.GROUPED -> MaterialTheme.colorScheme.surfaceContainer
        RowShape.SEPARATE -> MaterialTheme.colorScheme.surfaceContainerHigh
        RowShape.PILL -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    Row(
        Modifier.fillMaxWidth().clip(shape).background(container).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        IconBadge(style.icon, icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (summary != null) Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing?.invoke()
    }
}

@Composable
private fun IconBadge(kind: IconStyle, icon: ImageVector) {
    when (kind) {
        IconStyle.CIRCLE -> Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        IconStyle.SQUIRCLE -> Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        IconStyle.PLAIN -> Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

// ---- Shizuku tweaks ----

private fun LazyListScope.tweaks() {
    item { TweaksBody() }
}

@Composable
private fun TweaksBody() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tick = Ticker.value
    var local by remember { mutableIntStateOf(0) }
    val ready = remember(tick) { Shell.state() == ShizukuState.READY }
    val cr = ctx.contentResolver

    fun run(cmd: String) {
        scope.launch {
            val out = withContext(Dispatchers.IO) { runCatching { Shell.run(cmd) }.getOrElse { it.message ?: "error" } }
            if (out.isNotBlank()) Toast.makeText(ctx, out.take(200), Toast.LENGTH_LONG).show()
            delay(300); local++
        }
    }

    if (!ready) {
        Text(tr("Спершу запусти Shizuku і дай доступ (картка на головному екрані).", "Start Shizuku and grant access first (card on the home screen)."), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val anim = remember(local) { Settings.Global.getFloat(cr, "window_animation_scale", 1f) }
        TweakCard(tr("Швидкість анімацій", "Animation speed")) {
            ChipRow(listOf(0f to tr("Вимк.", "Off"), 0.5f to "0.5x", 1f to "1x", 1.5f to "1.5x"), anim) { v ->
                run("settings put global window_animation_scale $v; settings put global transition_animation_scale $v; settings put global animator_duration_scale $v")
            }
        }
        val font = remember(local) { Settings.System.getFloat(cr, "font_scale", 1f) }
        TweakCard(tr("Розмір шрифту", "Font size")) {
            ChipRow(listOf(0.85f to "85%", 1f to "100%", 1.15f to "115%", 1.3f to "130%"), font) { v -> run("settings put system font_scale $v") }
        }
        val dpi = remember(local) { ctx.resources.displayMetrics.densityDpi }
        TweakCard(tr("Щільність екрана (DPI): $dpi", "Screen density (DPI): $dpi")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ run("wm density ${dpi - 20}") }) { Text("−20") }
                OutlinedButton({ run("wm density ${dpi + 20}") }) { Text("+20") }
                OutlinedButton({ run("wm density reset") }) { Text(tr("Скинути", "Reset")) }
            }
            Text(tr("Якщо екран став нечитабельним — «Скинути» через Shizuku або `adb shell wm density reset`.", "If the screen becomes unreadable, use Reset (or `adb shell wm density reset`)."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val touches = remember(local) { Settings.System.getInt(cr, "show_touches", 0) == 1 }
        SwitchCard(tr("Показувати дотики", "Show touches"), touches) { run("settings put system show_touches ${if (it) 1 else 0}") }
        val pointer = remember(local) { Settings.System.getInt(cr, "pointer_location", 0) == 1 }
        SwitchCard(tr("Розташування вказівника", "Pointer location"), pointer) { run("settings put system pointer_location ${if (it) 1 else 0}") }
        val awake = remember(local) { Settings.Global.getInt(cr, "stay_on_while_plugged_in", 0) != 0 }
        SwitchCard(tr("Не вимикати екран під час зарядки", "Stay awake while charging"), awake) { run("settings put global stay_on_while_plugged_in ${if (it) 7 else 0}") }
    }
}

@Composable
private fun TweakCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun SwitchCard(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Switch(
                checked = checked,
                onCheckedChange = onChange,
                thumbContent = { Icon(if (checked) Icons.Rounded.Check else Icons.Rounded.Close, null, Modifier.size(SwitchDefaults.IconSize)) },
            )
        }
    }
}

@Composable
private fun ChipRow(options: List<Pair<Float, String>>, current: Float, onPick: (Float) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (v, label) ->
            FilterChip(selected = kotlin.math.abs(v - current) < 0.01f, onClick = { onPick(v) }, label = { Text(label) })
        }
    }
}
