package com.personal.budspro.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.text.TextUtils
import com.personal.budspro.data.AudioDeviceClassifier
import com.personal.budspro.data.EarbudStatus
import com.personal.budspro.data.FastPairBatteryRepository
import com.personal.budspro.data.ParsedBatteryReadings
import com.personal.budspro.overlay.PopupOverlayManager

class FastPairNotificationListener : NotificationListenerService() {

    companion object {
        private const val GMS_PACKAGE = "com.google.android.gms"

        // Matches patterns like: "Left 85%", "L: 85%", "Left bud 85%", "85% Left"
        private val LEFT_REGEX = Regex("""(?i)\b(?:left|l)(?:\s*bud)?\s*[:\-]?\s*(\d{1,3})\s*%""")
        private val LEFT_REV_REGEX = Regex("""(?i)(\d{1,3})\s*%\s*(?:left|l)\b""")

        private val RIGHT_REGEX = Regex("""(?i)\b(?:right|r)(?:\s*bud)?\s*[:\-]?\s*(\d{1,3})\s*%""")
        private val RIGHT_REV_REGEX = Regex("""(?i)(\d{1,3})\s*%\s*(?:right|r)\b""")

        private val CASE_REGEX = Regex("""(?i)\b(?:case|charging\s*case|box|c)\s*[:\-]?\s*(\d{1,3})\s*%""")
        private val CASE_REV_REGEX = Regex("""(?i)(\d{1,3})\s*%\s*(?:case|box)\b""")

        fun isPermissionGranted(context: Context): Boolean {
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val target = ComponentName(context, FastPairNotificationListener::class.java)
            return flat.split(":").any {
                !TextUtils.isEmpty(it) && ComponentName.unflattenFromString(it) == target
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        // Fast-exit immediately for all non-GMS notifications (zero CPU overhead)
        if (sbn == null || sbn.packageName != GMS_PACKAGE) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()

        val combined = listOfNotNull(title, text, subText, bigText)
            .joinToString(" • ")
            .trim()

        if (combined.isEmpty() || !combined.contains("%")) return

        val left = extractPercent(combined, LEFT_REGEX, LEFT_REV_REGEX)
        val right = extractPercent(combined, RIGHT_REGEX, RIGHT_REV_REGEX)
        val caseBat = extractPercent(combined, CASE_REGEX, CASE_REV_REGEX)

        if (left == null && right == null && caseBat == null) return

        val isCharging = combined.contains("charging", ignoreCase = true)
        val readings = ParsedBatteryReadings(
            left = left,
            right = right,
            case = caseBat,
            isCharging = isCharging
        )

        FastPairBatteryRepository.updateFromNotification(title, readings)

        // Trigger or live-update the popup if Fast Pair just posted fresh battery info
        val deviceLabel = title?.takeIf { it.isNotBlank() && !it.contains("%") } ?: "Wireless Earbuds"
        val hasSeparate = readings.left != null || readings.right != null || readings.case != null
        val detectedType = AudioDeviceClassifier.classify(
            device = null,
            deviceName = deviceLabel,
            hasSeparateBudsData = hasSeparate
        )

        if (FastPairBatteryRepository.shouldTriggerPopupForNotification()) {
            PopupOverlayManager.show(
                context = applicationContext,
                status = EarbudStatus(
                    deviceName = deviceLabel,
                    leftBattery = readings.left,
                    rightBattery = readings.right,
                    caseBattery = readings.case,
                    unifiedBattery = listOfNotNull(readings.left, readings.right).minOrNull(),
                    isCharging = readings.isCharging,
                    isPreview = false,
                    deviceType = detectedType
                )
            )
        }
    }

    private fun extractPercent(source: String, primary: Regex, secondary: Regex): Int? {
        val raw = primary.find(source)?.groupValues?.getOrNull(1)
            ?: secondary.find(source)?.groupValues?.getOrNull(1)
            ?: return null
        return raw.toIntOrNull()?.takeIf { it in 0..100 }
    }
}