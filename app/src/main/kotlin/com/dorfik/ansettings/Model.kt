package com.dorfik.ansettings

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.Locale

/** Ukrainian when the phone language is Ukrainian, English otherwise. */
fun tr(uk: String, en: String): String = if (Locale.getDefault().language == "uk") uk else en

enum class Cat(val uk: String, val en: String, val icon: ImageVector) {
    NETWORK("Мережа й інтернет", "Network & internet", Icons.Rounded.Wifi),
    DEVICE("Пристрій", "Device", Icons.Rounded.PhoneAndroid),
    APPS("Застосунки", "Apps", Icons.Rounded.Apps),
    PRIVACY("Безпека й приватність", "Security & privacy", Icons.Rounded.PrivacyTip),
    SYSTEM("Система", "System", Icons.Rounded.SettingsSuggest);

    val title get() = tr(uk, en)
}

/** One entry that opens a system settings screen. [action] or [component] is what gets launched. */
class Entry(
    val uk: String,
    val en: String,
    val cat: Cat,
    val icon: ImageVector,
    val action: String? = null,
    val component: Pair<String, String>? = null,
    val keywords: String = "",
) {
    val title get() = tr(uk, en)
    fun matches(q: String): Boolean {
        val s = q.trim().lowercase()
        return s.isEmpty() || uk.lowercase().contains(s) || en.lowercase().contains(s) || keywords.lowercase().contains(s)
    }
}

val ENTRIES: List<Entry> = listOf(
    // network
    Entry("Wi-Fi", "Wi-Fi", Cat.NETWORK, Icons.Rounded.Wifi, Settings.ACTION_WIFI_SETTINGS, keywords = "wifi вайфай мережа"),
    Entry("Bluetooth", "Bluetooth", Cat.NETWORK, Icons.Rounded.Bluetooth, Settings.ACTION_BLUETOOTH_SETTINGS, keywords = "блютуз"),
    Entry("Мобільна мережа", "Mobile network", Cat.NETWORK, Icons.Rounded.SignalCellularAlt, Settings.ACTION_WIRELESS_SETTINGS, keywords = "sim сім дані data"),
    Entry("Режим польоту", "Airplane mode", Cat.NETWORK, Icons.Rounded.AirplanemodeActive, Settings.ACTION_AIRPLANE_MODE_SETTINGS, keywords = "літак"),
    Entry("Точка доступу й модем", "Hotspot & tethering", Cat.NETWORK, Icons.Rounded.WifiTethering, component = "com.android.settings" to "com.android.settings.TetherSettings", keywords = "hotspot роздача"),
    Entry("VPN", "VPN", Cat.NETWORK, Icons.Rounded.VpnKey, "android.settings.VPN_SETTINGS"),
    Entry("NFC", "NFC", Cat.NETWORK, Icons.Rounded.Nfc, Settings.ACTION_NFC_SETTINGS, keywords = "оплата pay"),
    Entry("Передача даних і роумінг", "Data roaming", Cat.NETWORK, Icons.Rounded.Public, Settings.ACTION_DATA_ROAMING_SETTINGS),
    // device
    Entry("Екран", "Display", Cat.DEVICE, Icons.Rounded.BrightnessMedium, Settings.ACTION_DISPLAY_SETTINGS, keywords = "яскравість brightness тема темна"),
    Entry("Звук і вібрація", "Sound & vibration", Cat.DEVICE, Icons.Rounded.VolumeUp, Settings.ACTION_SOUND_SETTINGS, keywords = "гучність мелодія"),
    Entry("Не турбувати", "Do not disturb", Cat.DEVICE, Icons.Rounded.DoNotDisturbOn, "android.settings.ZEN_MODE_PRIORITY_SETTINGS", keywords = "dnd"),
    Entry("Акумулятор", "Battery", Cat.DEVICE, Icons.Rounded.BatteryChargingFull, Settings.ACTION_BATTERY_SAVER_SETTINGS, keywords = "економія батарея"),
    Entry("Сховище", "Storage", Cat.DEVICE, Icons.Rounded.Storage, Settings.ACTION_INTERNAL_STORAGE_SETTINGS, keywords = "пам'ять"),
    Entry("Трансляція екрана", "Cast", Cat.DEVICE, Icons.Rounded.Cast, Settings.ACTION_CAST_SETTINGS),
    Entry("Домашній екран", "Home app", Cat.DEVICE, Icons.Rounded.Home, Settings.ACTION_HOME_SETTINGS, keywords = "лаунчер launcher"),
    // apps
    Entry("Усі застосунки", "All apps", Cat.APPS, Icons.Rounded.Apps, Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS, keywords = "додатки програми"),
    Entry("Застосунки за замовчуванням", "Default apps", Cat.APPS, Icons.Rounded.CheckCircle, Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, keywords = "браузер"),
    Entry("Налаштування застосунків", "Application settings", Cat.APPS, Icons.Rounded.Tune, Settings.ACTION_APPLICATION_SETTINGS),
    // privacy
    Entry("Місцезнаходження", "Location", Cat.PRIVACY, Icons.Rounded.LocationOn, Settings.ACTION_LOCATION_SOURCE_SETTINGS, keywords = "gps геолокація"),
    Entry("Приватність", "Privacy", Cat.PRIVACY, Icons.Rounded.PrivacyTip, Settings.ACTION_PRIVACY_SETTINGS, keywords = "дозволи permissions"),
    Entry("Безпека", "Security", Cat.PRIVACY, Icons.Rounded.Lock, Settings.ACTION_SECURITY_SETTINGS, keywords = "блокування екрана пароль"),
    Entry("Біометрія", "Biometrics", Cat.PRIVACY, Icons.Rounded.Fingerprint, Settings.ACTION_BIOMETRIC_ENROLL, keywords = "відбиток обличчя"),
    // system
    Entry("Мова й регіон", "Language & region", Cat.SYSTEM, Icons.Rounded.Language, Settings.ACTION_LOCALE_SETTINGS, keywords = "locale"),
    Entry("Дата й час", "Date & time", Cat.SYSTEM, Icons.Rounded.Schedule, Settings.ACTION_DATE_SETTINGS, keywords = "часовий пояс"),
    Entry("Клавіатура", "Keyboard", Cat.SYSTEM, Icons.Rounded.Keyboard, Settings.ACTION_INPUT_METHOD_SETTINGS, keywords = "введення"),
    Entry("Спеціальні можливості", "Accessibility", Cat.SYSTEM, Icons.Rounded.Accessibility, Settings.ACTION_ACCESSIBILITY_SETTINGS),
    Entry("Облікові записи й синхронізація", "Accounts & sync", Cat.SYSTEM, Icons.Rounded.Sync, Settings.ACTION_SYNC_SETTINGS),
    Entry("Друк", "Printing", Cat.SYSTEM, Icons.Rounded.Print, Settings.ACTION_PRINT_SETTINGS),
    Entry("Для розробників", "Developer options", Cat.SYSTEM, Icons.Rounded.DeveloperMode, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, keywords = "usb налагодження debugging adb"),
    Entry("Про телефон", "About phone", Cat.SYSTEM, Icons.Rounded.Info, Settings.ACTION_DEVICE_INFO_SETTINGS, keywords = "версія android imei"),
    Entry("Усі системні налаштування", "Stock Settings", Cat.SYSTEM, Icons.Rounded.Settings, Settings.ACTION_SETTINGS),
)

/** Opens the system screen of [e]; says so when this phone has no such screen. */
fun launch(ctx: Context, e: Entry) {
    val i = if (e.component != null) Intent().setComponent(ComponentName(e.component.first, e.component.second)) else Intent(e.action)
    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        ctx.startActivity(i)
    } catch (t: Throwable) {
        Toast.makeText(ctx, tr("На цьому телефоні немає такого екрана", "This screen is not available on this phone"), Toast.LENGTH_SHORT).show()
    }
}
