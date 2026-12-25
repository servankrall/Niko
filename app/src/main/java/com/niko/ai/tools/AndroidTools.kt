package com.niko.ai.tools

import android.Manifest
import android.app.NotificationManager
import android.app.SearchManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.telephony.SmsManager
import android.text.format.Formatter
import androidx.core.content.ContextCompat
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

    // ---------------------------------------------------------------------------------------------
    // Real device actions (5.0). Each builds an official Android intent/service call and reports a
    // genuine success/failure — nothing is faked, and nothing destructive runs without the user's
    // own confirmation (calls open the dialer, messages open the composer prefilled, etc.).
    // ---------------------------------------------------------------------------------------------

    /** Shared launcher: adds NEW_TASK and only starts an activity that something can handle. */
    private fun launch(intent: Intent): Boolean = runCatching {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(appContext.packageManager) != null) {
            appContext.startActivity(intent)
            true
        } else {
            false
        }
    }.getOrDefault(false)

    /** Starts a countdown timer in the system clock app (no UI prompt — it just starts). */
    fun setTimer(seconds: Int, label: String): Boolean {
        if (seconds <= 0) return false
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        }
        return launch(intent)
    }

    /** Opens the dialer prefilled with [number]. The user taps call. Always available. */
    fun dial(number: String): Boolean =
        launch(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)))

    fun canPlaceCall(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED

    /** Places the call directly (hands-free). Only works when the user granted CALL_PHONE. */
    fun placeCall(number: String): Boolean {
        if (!canPlaceCall()) return false
        return launch(Intent(Intent.ACTION_CALL, Uri.fromParts("tel", number, null)))
    }

    fun canSendSms(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.SEND_SMS) ==
            PackageManager.PERMISSION_GRANTED

    /** Sends an SMS directly (hands-free). Only works when the user granted SEND_SMS. */
    fun sendSmsDirect(number: String, body: String): Boolean {
        if (!canSendSms() || number.isBlank() || body.isBlank()) return false
        return runCatching {
            val sms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                appContext.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            } ?: return false
            val parts = sms.divideMessage(body)
            if (parts.size > 1) {
                sms.sendMultipartTextMessage(number, null, parts, null, null)
            } else {
                sms.sendTextMessage(number, null, body, null, null)
            }
            true
        }.getOrDefault(false)
    }

    /** Looks up a contact's primary phone number by (fuzzy) display name. Needs READ_CONTACTS. */
    fun lookupContactNumber(name: String): String? {
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }
        val resolver = appContext.contentResolver
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        return runCatching {
            resolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                arrayOf("%$name%"),
                null,
            )?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    /** Opens the messaging composer prefilled with recipient and body — the user sends it. */
    fun composeSms(number: String, body: String): Boolean {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null)).apply {
            putExtra("sms_body", body)
        }
        return launch(intent)
    }

    /** Opens a WhatsApp chat with [number] (digits only, country code included) prefilled. */
    fun whatsAppTo(number: String, body: String): Boolean {
        val digits = number.filter { it.isDigit() }
        if (digits.isEmpty()) return false
        val uri = Uri.parse("https://wa.me/$digits?text=${Uri.encode(body)}")
        return launch(Intent(Intent.ACTION_VIEW, uri))
    }

    /** Opens the email composer prefilled — the user sends it. */
    fun composeEmail(to: String?, subject: String, body: String): Boolean {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
            if (!to.isNullOrBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(to))
            if (subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        return launch(intent)
    }

    /** Shares plain text through the system chooser. */
    fun shareText(text: String): Boolean = runCatching {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(chooser)
        true
    }.getOrDefault(false)

    fun openUrl(url: String): Boolean {
        val normalized = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        return launch(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)))
    }

    /** Runs a web search in the device's default engine/browser. */
    fun webSearch(query: String): Boolean {
        val search = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query)
        if (launch(search)) return true
        val url = "https://www.google.com/search?q=${Uri.encode(query)}"
        return launch(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    /** Starts turn-by-turn navigation to [place]; falls back to showing it on the map. */
    fun navigateTo(place: String): Boolean {
        val nav = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${Uri.encode(place)}"))
        if (launch(nav)) return true
        return launch(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(place)}")))
    }

    /** Sets media volume to [percent] (0..100), showing the system volume slider. */
    fun setMediaVolumePercent(percent: Int): Boolean {
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return runCatching {
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val index = (percent.coerceIn(0, 100) / 100.0 * max).toInt()
            am.setStreamVolume(AudioManager.STREAM_MUSIC, index, AudioManager.FLAG_SHOW_UI)
            true
        }.getOrDefault(false)
    }

    /** Silences (true) or restores to a moderate level (false) the media volume. */
    fun setMediaMuted(muted: Boolean): Boolean = setMediaVolumePercent(if (muted) 0 else 50)

    /** Sends a media-button key event (play/pause, next, previous, stop) to the active media app. */
    fun mediaControl(keyCode: Int): Boolean {
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return runCatching {
            val now = android.os.SystemClock.uptimeMillis()
            am.dispatchMediaKeyEvent(android.view.KeyEvent(now, now, android.view.KeyEvent.ACTION_DOWN, keyCode, 0))
            am.dispatchMediaKeyEvent(android.view.KeyEvent(now, now, android.view.KeyEvent.ACTION_UP, keyCode, 0))
            true
        }.getOrDefault(false)
    }

    enum class RingerMode { NORMAL, VIBRATE, SILENT }

    /** Sets the ringer mode. SILENT needs Do-Not-Disturb access on API 23+; returns false if denied. */
    fun setRinger(mode: RingerMode): Boolean {
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        val value = when (mode) {
            RingerMode.NORMAL -> AudioManager.RINGER_MODE_NORMAL
            RingerMode.VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
            RingerMode.SILENT -> AudioManager.RINGER_MODE_SILENT
        }
        // setting SILENT without DND policy throws SecurityException -> caught; verify it applied.
        return runCatching { am.ringerMode = value; am.ringerMode == value }.getOrDefault(false)
    }

    private fun notificationManager(): NotificationManager? =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    fun hasDndAccess(): Boolean =
        runCatching { notificationManager()?.isNotificationPolicyAccessGranted == true }.getOrDefault(false)

    /** Turns Do-Not-Disturb on/off. Requires notification-policy access; false if not granted. */
    fun setDoNotDisturb(on: Boolean): Boolean {
        val nm = notificationManager() ?: return false
        if (!nm.isNotificationPolicyAccessGranted) return false
        return runCatching {
            nm.setInterruptionFilter(
                if (on) NotificationManager.INTERRUPTION_FILTER_NONE
                else NotificationManager.INTERRUPTION_FILTER_ALL,
            )
            true
        }.getOrDefault(false)
    }

    fun openDndAccessSettings(): Boolean =
        launch(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))

    /** Opens the camera ready to shoot a still photo (the user taps the shutter — we never auto-shoot). */
    fun takePhoto(): Boolean {
        if (launch(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))) return true
        return launch(Intent(MediaStore.ACTION_IMAGE_CAPTURE))
    }

    enum class SettingScreen {
        WIFI, BLUETOOTH, MOBILE_DATA, LOCATION, DISPLAY, SOUND, BATTERY, AIRPLANE, APPS, DATE,
        NFC, DATA_USAGE, VPN, DEFAULT_APPS, SECURITY,
    }

    fun openSettingScreen(screen: SettingScreen): Boolean {
        val action = when (screen) {
            SettingScreen.WIFI -> Settings.ACTION_WIFI_SETTINGS
            SettingScreen.BLUETOOTH -> Settings.ACTION_BLUETOOTH_SETTINGS
            SettingScreen.MOBILE_DATA -> Settings.ACTION_NETWORK_OPERATOR_SETTINGS
            SettingScreen.LOCATION -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            SettingScreen.DISPLAY -> Settings.ACTION_DISPLAY_SETTINGS
            SettingScreen.SOUND -> Settings.ACTION_SOUND_SETTINGS
            SettingScreen.BATTERY -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            SettingScreen.AIRPLANE -> Settings.ACTION_AIRPLANE_MODE_SETTINGS
            SettingScreen.APPS -> Settings.ACTION_APPLICATION_SETTINGS
            SettingScreen.DATE -> Settings.ACTION_DATE_SETTINGS
            SettingScreen.NFC -> Settings.ACTION_NFC_SETTINGS
            SettingScreen.DATA_USAGE ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) Settings.ACTION_DATA_USAGE_SETTINGS
                else Settings.ACTION_DATA_ROAMING_SETTINGS
            SettingScreen.VPN -> Settings.ACTION_VPN_SETTINGS
            SettingScreen.DEFAULT_APPS -> Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS
            SettingScreen.SECURITY -> Settings.ACTION_SECURITY_SETTINGS
        }
        return launch(Intent(action))
    }

    fun canWriteSystemSettings(): Boolean =
        runCatching { Settings.System.canWrite(appContext) }.getOrDefault(false)

    /** Opens the "modify system settings" permission screen so the user can grant WRITE_SETTINGS. */
    fun openWriteSettings(): Boolean = runCatching {
        appContext.startActivity(
            Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${appContext.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        true
    }.getOrDefault(false)

    /** Sets screen brightness to [percent] (0..100). Requires WRITE_SETTINGS; false if not granted. */
    fun setBrightnessPercent(percent: Int): Boolean {
        if (!canWriteSystemSettings()) return false
        return runCatching {
            val p = percent.coerceIn(0, 100)
            // Keep a visible floor so the screen never goes fully black.
            val value = (10 + p / 100.0 * 245).toInt().coerceIn(1, 255)
            Settings.System.putInt(
                appContext.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
            )
            Settings.System.putInt(appContext.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
            true
        }.getOrDefault(false)
    }

    /** Turns auto-rotate on/off. Requires WRITE_SETTINGS; false if not granted. */
    fun setAutoRotate(on: Boolean): Boolean {
        if (!canWriteSystemSettings()) return false
        return runCatching {
            Settings.System.putInt(
                appContext.contentResolver,
                Settings.System.ACCELEROMETER_ROTATION,
                if (on) 1 else 0,
            )
            true
        }.getOrDefault(false)
    }

    /** Reads the current ringer mode (for the status report). */
    fun currentRinger(): RingerMode {
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return RingerMode.NORMAL
        return when (am.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> RingerMode.SILENT
            AudioManager.RINGER_MODE_VIBRATE -> RingerMode.VIBRATE
            else -> RingerMode.NORMAL
        }
    }

    /** Opens the contact editor prefilled with [name] and optional [number]; the user saves it. */
    fun addContact(name: String, number: String?): Boolean {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            type = ContactsContract.Contacts.CONTENT_TYPE
            if (name.isNotBlank()) putExtra(ContactsContract.Intents.Insert.NAME, name)
            if (!number.isNullOrBlank()) putExtra(ContactsContract.Intents.Insert.PHONE, number)
        }
        return launch(intent)
    }

    /** Opens the call log (recent calls). */
    fun showCallLog(): Boolean =
        launch(Intent(Intent.ACTION_VIEW).apply { type = CallLog.Calls.CONTENT_TYPE })

    /** Opens the clock app's alarm list. */
    fun showAlarms(): Boolean = launch(Intent(AlarmClock.ACTION_SHOW_ALARMS))

    private fun resolvePackage(spokenName: String): String? =
        AppMatcher.bestMatch(spokenName, installedLaunchableApps())?.packageName

    /** Opens the system app-details screen for the named app. False if the app is not found. */
    fun openAppDetails(spokenName: String): Boolean {
        val pkg = resolvePackage(spokenName) ?: return false
        return launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null)))
    }

    /** Starts the system uninstall flow for the named app (Android shows its own confirm dialog). */
    fun uninstallApp(spokenName: String): Boolean {
        val pkg = resolvePackage(spokenName) ?: return false
        @Suppress("DEPRECATION")
        return launch(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", pkg, null)))
    }

    /** Opens the named app's store page (Play Store app, or the web fallback). */
    fun openInStore(spokenName: String): Boolean {
        val pkg = resolvePackage(spokenName) ?: return false
        if (launch(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")))) return true
        return launch(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg")))
    }

    /** Copies text to the clipboard. Returns true on success. */
    fun copyToClipboard(label: String, text: String): Boolean {
        val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
        return runCatching {
            cm.setPrimaryClip(ClipData.newPlainText(label, text))
            true
        }.getOrDefault(false)
    }

    /** Opens the calendar's new-event editor prefilled — the user saves it. */
    fun addCalendarEvent(title: String, beginMillis: Long, endMillis: Long): Boolean {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, beginMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
        }
        return launch(intent)
    }
}
