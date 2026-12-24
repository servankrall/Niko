package com.niko.ai.tools

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.text.format.Formatter
import com.niko.ai.offline.AppTarget

data class BatteryInfo(val percent: Int, val charging: Boolean)
data class StorageInfo(val freeBytes: Long, val totalBytes: Long)

/**
 * Thin, honest wrapper over official Android APIs and intents (Part 7). Every method returns
 * a real success/failure — nothing is faked. Intents are launched from the application context
 * with FLAG_ACTIVITY_NEW_TASK so Niko can act from a background/service context.
 */
class AndroidTools(context: Context) {

    private val appContext = context.applicationContext

    fun openApp(target: AppTarget): Boolean {
        val intent = intentFor(target)?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) } ?: return false
        return runCatching {
            if (intent.resolveActivity(appContext.packageManager) != null) {
                appContext.startActivity(intent)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    private fun intentFor(target: AppTarget): Intent? = when (target) {
        AppTarget.CALCULATOR -> appCategory(Intent.CATEGORY_APP_CALCULATOR)
        AppTarget.CALENDAR -> appCategory(Intent.CATEGORY_APP_CALENDAR)
        AppTarget.BROWSER -> appCategory(Intent.CATEGORY_APP_BROWSER)
        AppTarget.MAPS -> appCategory(Intent.CATEGORY_APP_MAPS)
        AppTarget.MUSIC -> appCategory(Intent.CATEGORY_APP_MUSIC)
        AppTarget.MESSAGING -> appCategory(Intent.CATEGORY_APP_MESSAGING)
        AppTarget.CONTACTS -> appCategory(Intent.CATEGORY_APP_CONTACTS)
        AppTarget.EMAIL -> appCategory(Intent.CATEGORY_APP_EMAIL)
        AppTarget.GALLERY -> appCategory(Intent.CATEGORY_APP_GALLERY)
        AppTarget.CAMERA -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        AppTarget.SETTINGS -> Intent(Settings.ACTION_SETTINGS)
        AppTarget.PHONE -> Intent(Intent.ACTION_DIAL)
        AppTarget.CLOCK -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
        AppTarget.PLAYSTORE -> Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=app"))
        AppTarget.WHATSAPP -> launchPackage("com.whatsapp")
        AppTarget.YOUTUBE -> launchPackage("com.google.android.youtube")
        AppTarget.INSTAGRAM -> launchPackage("com.instagram.android")
        AppTarget.SPOTIFY -> launchPackage("com.spotify.music")
    }

    private fun appCategory(category: String): Intent =
        Intent(Intent.ACTION_MAIN).addCategory(category)

    private fun launchPackage(pkg: String): Intent? =
        appContext.packageManager.getLaunchIntentForPackage(pkg)

    /**
     * Opens any installed app the user named by voice ("Trendyol'u aç"), by matching the spoken
     * name against the labels of apps that have a launcher icon ([AppMatcher]). Returns true only
     * when a confident match was found AND Android actually started it — never faked. Launching an
     * app the user asked for by name is a safe, user-initiated action, so it needs no allowlist.
     */
    fun openAppByName(spokenName: String): Boolean {
        val match = AppMatcher.bestMatch(spokenName, installedLaunchableApps()) ?: return false
        val launch = launchPackage(match.packageName)?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            ?: return false
        return runCatching { appContext.startActivity(launch); true }.getOrDefault(false)
    }

    /** All apps with a launcher icon, excluding Niko itself. Visibility comes from the manifest's
     *  <queries> launcher-intent entry (no QUERY_ALL_PACKAGES). */
    private fun installedLaunchableApps(): List<InstalledApp> = runCatching {
        val pm = appContext.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(intent, 0).mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == appContext.packageName) return@mapNotNull null
            val label = runCatching { info.loadLabel(pm).toString() }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            InstalledApp(label, pkg)
        }.distinctBy { it.packageName }
    }.getOrDefault(emptyList())

    /** Opens the system clock app's alarm UI prefilled — the user confirms the alarm. */
    fun openSetAlarm(hour: Int, minute: Int, label: String): Boolean {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            if (intent.resolveActivity(appContext.packageManager) != null) {
                appContext.startActivity(intent); true
            } else false
        }.getOrDefault(false)
    }

    fun batteryInfo(): BatteryInfo {
        val bm = appContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val percent = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        val charging = bm?.isCharging ?: false
        return BatteryInfo(percent, charging)
    }

    fun storageInfo(): StorageInfo {
        val path = Environment.getDataDirectory()
        val stat = StatFs(path.path)
        val free = stat.availableBytes
        val total = stat.totalBytes
        return StorageInfo(free, total)
    }

    fun formatBytes(bytes: Long): String = Formatter.formatShortFileSize(appContext, bytes)

    enum class NetKind { WIFI, CELLULAR, ETHERNET, OTHER, NONE }

    fun networkKind(): NetKind {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return NetKind.NONE
        val net = cm.activeNetwork ?: return NetKind.NONE
        val caps = cm.getNetworkCapabilities(net) ?: return NetKind.NONE
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetKind.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetKind.CELLULAR
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetKind.ETHERNET
            else -> NetKind.OTHER
        }
    }

    /**
     * Toggles the device torch using CameraManager (no CAMERA permission required for torch).
     * Returns true only when Android accepted the call.
     */
    fun setFlashlight(on: Boolean): Boolean {
        val cm = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false
        return runCatching {
            val cameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id)
                    .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            cm.setTorchMode(cameraId, on)
            true
        }.getOrDefault(false)
    }

    fun deviceSummary(): String {
        val model = "${Build.MANUFACTURER} ${Build.MODEL}"
        return "$model · Android ${Build.VERSION.RELEASE}"
    }
}
