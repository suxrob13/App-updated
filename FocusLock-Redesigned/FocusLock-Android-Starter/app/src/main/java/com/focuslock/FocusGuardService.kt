package com.focuslock

import android.accessibilityservice.AccessibilityService
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Accessibility-driven foreground monitor. UsageStats is used as a fallback/baseline;
 * elapsedRealtime tracking keeps the current foreground session responsive while
 * Android's aggregated UsageStats snapshot is catching up.
 */
class FocusGuardService : AccessibilityService() {
    private val prefs by lazy { getSharedPreferences("focuslock", Context.MODE_PRIVATE) }
    private val handler = Handler(Looper.getMainLooper())
    private var foregroundPackage: String? = null
    private var sessionStartedElapsed = 0L
    private var sessionDate = dayKey()
    private var lastHomeAction = 0L

    private val ticker = object : Runnable {
        override fun run() {
            rotateDayIfNeeded()
            persistCurrentSession()
            foregroundPackage?.let { enforceIfNeeded(it) }
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        seedDailyBaselines()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED) return
        val pkg = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        if (pkg != foregroundPackage) {
            persistCurrentSession()
            foregroundPackage = pkg
            sessionStartedElapsed = SystemClock.elapsedRealtime()
        }
        enforceIfNeeded(pkg)
    }

    private fun watchedPackages(): List<String> = prefs.getString(
        "packages",
        "com.instagram.android,com.zhiliaoapp.musically,com.google.android.youtube"
    ).orEmpty().split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()

    private fun limitMs(pkg: String): Long =
        prefs.getInt("limit_$pkg", prefs.getInt("limit", 60)).coerceIn(1, 1440) * 60_000L

    private fun key(pkg: String, day: String = dayKey()) = "tracked_${day}_$pkg"

    private fun seedDailyBaselines() {
        val editor = prefs.edit()
        watchedPackages().forEach { pkg ->
            val k = key(pkg)
            if (!prefs.contains(k)) editor.putLong(k, usageStatsToday(pkg))
        }
        editor.apply()
    }

    private fun persistCurrentSession() {
        val pkg = foregroundPackage ?: return
        if (sessionStartedElapsed <= 0L) return
        val now = SystemClock.elapsedRealtime()
        val elapsed = (now - sessionStartedElapsed).coerceAtLeast(0L)
        if (elapsed > 0L && pkg in watchedPackages()) {
            val k = key(pkg)
            prefs.edit().putLong(k, prefs.getLong(k, usageStatsToday(pkg)) + elapsed).apply()
        }
        sessionStartedElapsed = now
    }

    private fun rotateDayIfNeeded() {
        val today = dayKey()
        if (today == sessionDate) return
        sessionDate = today
        seedDailyBaselines()
        sessionStartedElapsed = SystemClock.elapsedRealtime()
    }

    private fun effectiveUsedToday(pkg: String): Long {
        val locallyTracked = prefs.getLong(key(pkg), 0L)
        return maxOf(locallyTracked, usageStatsToday(pkg))
    }

    private fun usageStatsToday(pkg: String): Long {
        return try {
            val calendar = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            val manager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            manager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                calendar.timeInMillis,
                System.currentTimeMillis()
            ).orEmpty().filter { it.packageName == pkg }.sumOf { it.totalTimeInForeground }
        } catch (_: SecurityException) { 0L }
        catch (_: Exception) { 0L }
    }

    private fun enforceIfNeeded(pkg: String) {
        if (pkg !in watchedPackages()) return
        if (effectiveUsedToday(pkg) < limitMs(pkg)) return

        notifyOnce(pkg)
        val now = SystemClock.elapsedRealtime()
        // Throttle HOME calls; if the user reopens the blocked app, its new window event
        // will trigger an immediate enforcement again.
        if (now - lastHomeAction >= 1400L) {
            lastHomeAction = now
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }

    private fun notifyOnce(pkg: String) {
        val notifyKey = "notified_${dayKey()}_$pkg"
        if (prefs.getBoolean(notifyKey, false)) return
        prefs.edit().putBoolean(notifyKey, true).apply()
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel("focuslock_limits", "FocusLock · лимиты", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, "focuslock_limits")
        } else {
            @Suppress("DEPRECATION") Notification.Builder(this)
        }
        try {
            manager.notify(pkg.hashCode(), builder
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("FocusLock · лимит достигнут")
                .setContentText("Дневное время в приложении исчерпано. Сделай паузу.")
                .setAutoCancel(true)
                .build())
        } catch (_: SecurityException) {
            // Android 13+: notification permission may be denied; HOME enforcement remains.
        }
    }

    private fun dayKey(): String = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

    override fun onInterrupt() {
        handler.removeCallbacks(ticker)
        persistCurrentSession()
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        persistCurrentSession()
        super.onDestroy()
    }
}
