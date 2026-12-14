package com.focuslock

import android.app.Activity
import android.app.AppOpsManager
import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.provider.Settings.Secure
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("focuslock", Context.MODE_PRIVATE) }
    private val ink = Color.rgb(11, 16, 32)
    private val panel = Color.rgb(20, 28, 47)
    private val panel2 = Color.rgb(26, 36, 58)
    private val white = Color.rgb(242, 245, 255)
    private val muted = Color.rgb(151, 164, 190)
    private val violet = Color.rgb(139, 124, 255)
    private val mint = Color.rgb(91, 224, 176)
    private val appRows = mutableListOf<AppRow>()
    private lateinit var usageValue: TextView
    private lateinit var usageSub: TextView
    private lateinit var usageProgress: ProgressBar
    private lateinit var usageAccessStatus: TextView
    private lateinit var accessibilityStatus: TextView
    private lateinit var customPackages: EditText
    private lateinit var rootColumn: LinearLayout

    private data class AppDef(val label: String, val packageName: String, val glyph: String)
    private data class AppRow(val def: AppDef, val toggle: Switch, val minutes: EditText)

    private val apps = listOf(
        AppDef("Instagram", "com.instagram.android", "◎"),
        AppDef("TikTok", "com.zhiliaoapp.musically", "♪"),
        AppDef("YouTube", "com.google.android.youtube", "▶")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = ink
        window.navigationBarColor = ink
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        buildScreen()
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 42)
        }
    }

    override fun onResume() {
        super.onResume()
        if (::usageAccessStatus.isInitialized) refreshStatusAndStats()
    }

    private fun buildScreen() {
        val scroll = ScrollView(this).apply { setBackgroundColor(ink); clipToPadding = false }
        rootColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(30))
        }
        scroll.fitsSystemWindows = true
        scroll.addView(rootColumn, ScrollView.LayoutParams(-1, -2))
        setContentView(scroll)

        val brand = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val logo = TextView(this).apply {
            text = "◉"; textSize = 25f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = shape(violet, 18); layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
        }
        brand.addView(logo)
        val brandTexts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
        brandTexts.addView(text("FOCUSLOCK", 17f, white, true))
        brandTexts.addView(text("DIGITAL WELLBEING", 10f, muted, true))
        brand.addView(brandTexts, LinearLayout.LayoutParams(0, -2, 1f))
        val local = text("LOCAL · PRIVATE", 10f, mint, true).apply { background = shape(Color.rgb(20, 54, 51), 20); setPadding(dp(10), dp(8), dp(10), dp(8)) }
        brand.addView(local)
        rootColumn.addView(brand)

        addSpace(26)
        rootColumn.addView(text("Верни себе\nвнимание.", 32f, white, true).apply { letterSpacing = -0.02f })
        addSpace(8)
        rootColumn.addView(text("Меньше бесконечной ленты. Больше жизни вне экрана.", 14f, muted, false))
        addSpace(20)

        val hero = card(panel, 22)
        hero.addView(text("ЭКРАННОЕ ВРЕМЯ СЕГОДНЯ", 11f, muted, true))
        addSpace(8, hero)
        usageValue = text("—", 38f, white, true)
        hero.addView(usageValue)
        usageSub = text("Выбранные приложения · за сегодня", 13f, muted, false)
        hero.addView(usageSub)
        addSpace(18, hero)
        usageProgress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progress = 0
            progressTintList = ColorStateList.valueOf(mint)
            progressBackgroundTintList = ColorStateList.valueOf(Color.rgb(43, 53, 74))
        }
        hero.addView(usageProgress, LinearLayout.LayoutParams(-1, dp(7)))
        addSpace(12, hero)
        hero.addView(text("UsageStats Android + локальный счётчик активного сеанса.", 12f, muted, false))
        rootColumn.addView(hero)

        addSpace(22)
        rootColumn.addView(sectionTitle("ТВОИ ПРИЛОЖЕНИЯ", "Лимит для каждого отдельно"))
        addSpace(12)
        val enabledDefaults = prefs.getString("packages", apps.joinToString(",") { it.packageName })!!.split(",").map { it.trim() }.toSet()
        apps.forEach { def ->
            val rowCard = card(panel, 18)
            val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val icon = TextView(this).apply {
                text = def.glyph; textSize = 22f; gravity = Gravity.CENTER; setTextColor(white)
                background = shape(panel2, 14); layoutParams = LinearLayout.LayoutParams(dp(46), dp(46))
            }
            top.addView(icon)
            val names = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
            names.addView(text(def.label, 16f, white, true))
            names.addView(text(def.packageName, 10f, muted, false))
            top.addView(names, LinearLayout.LayoutParams(0, -2, 1f))
            val toggle = Switch(this).apply { isChecked = def.packageName in enabledDefaults; text = "" }
            top.addView(toggle)
            rowCard.addView(top)
            addSpace(14, rowCard)
            val limitLine = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            limitLine.addView(text("Дневной лимит", 13f, muted, false), LinearLayout.LayoutParams(0, -2, 1f))
            val edit = EditText(this).apply {
                inputType = InputType.TYPE_CLASS_NUMBER
                setSingleLine(true)
                setText(prefs.getInt("limit_${def.packageName}", prefs.getInt("limit", 60)).toString())
                setTextColor(white); textSize = 16f; gravity = Gravity.CENTER
                background = shape(panel2, 12); setPadding(dp(8), dp(6), dp(8), dp(6))
                layoutParams = LinearLayout.LayoutParams(dp(72), dp(44))
            }
            limitLine.addView(edit)
            limitLine.addView(text("мин", 12f, muted, false).apply { setPadding(dp(8), 0, 0, 0) })
            rowCard.addView(limitLine)
            rootColumn.addView(rowCard)
            addSpace(10)
            appRows.add(AppRow(def, toggle, edit))
        }

        addSpace(10)
        rootColumn.addView(text("Дополнительные package ID", 14f, white, true))
        addSpace(6)
        customPackages = EditText(this).apply {
            hint = "com.example.app, com.example.other"
            setHintTextColor(muted); setTextColor(white); textSize = 13f
            inputType = InputType.TYPE_CLASS_TEXT
            setText(prefs.getString("customPackages", ""))
            background = shape(panel, 16); setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        rootColumn.addView(customPackages, LinearLayout.LayoutParams(-1, dp(58)))
        addSpace(8)
        rootColumn.addView(text("Включи приложение переключателем. Лимит можно задать от 1 до 1440 минут.", 12f, muted, false))
        addSpace(18)
        val save = Button(this).apply {
            text = "Сохранить настройки  ✓"; isAllCaps = false; textSize = 15f; setTextColor(Color.WHITE)
            background = shape(violet, 16); setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener { saveSettings() }
        }
        rootColumn.addView(save, LinearLayout.LayoutParams(-1, dp(56)))

        addSpace(24)
        rootColumn.addView(sectionTitle("РАЗРЕШЕНИЯ", "Нужны для системного контроля"))
        addSpace(12)
        val permissions = card(panel, 18)
        usageAccessStatus = text("Usage Access · проверка…", 14f, white, true)
        permissions.addView(usageAccessStatus)
        addSpace(6, permissions)
        permissions.addView(text("Доступ позволяет Android сообщать FocusLock время в выбранных приложениях.", 12f, muted, false))
        addSpace(12, permissions)
        permissions.addView(actionButton("Открыть Usage Access", violet) {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        })
        addSpace(18, permissions)
        accessibilityStatus = text("Accessibility · проверка…", 14f, white, true)
        permissions.addView(accessibilityStatus)
        addSpace(6, permissions)
        permissions.addView(text("Сервис обнаруживает открытие приложения и возвращает на главный экран при превышении лимита.", 12f, muted, false))
        addSpace(12, permissions)
        permissions.addView(actionButton("Включить блокировщик", mint, true) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        rootColumn.addView(permissions)
        addSpace(18)
        rootColumn.addView(text("FocusLock работает локально. Он не отправляет историю приложений на сервер. Android может задерживать статистику Usage Access; доступность блокировки зависит от того, включён ли Accessibility-сервис.", 11f, muted, false))
        refreshStatusAndStats()
    }

    private fun saveSettings() {
        val selected = mutableListOf<String>()
        appRows.forEach { row ->
            if (row.toggle.isChecked) selected.add(row.def.packageName)
            val value = row.minutes.text.toString().toIntOrNull()?.coerceIn(1, 1440) ?: 60
            row.minutes.setText(value.toString())
            prefs.edit().putInt("limit_${row.def.packageName}", value).apply()
        }
        val custom = customPackages.text.toString().split(",", "\n", ";")
            .map { it.trim() }
            .filter { it.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")) }
            .distinct()
        selected.addAll(custom)
        val clean = selected.distinct()
        prefs.edit()
            .putString("packages", clean.joinToString(","))
            .putString("customPackages", custom.joinToString(", "))
            .putInt("limit", 60)
            .apply()
        Toast.makeText(this, "Настройки сохранены", Toast.LENGTH_SHORT).show()
        refreshStatusAndStats()
    }

    private fun refreshStatusAndStats() {
        val usage = hasUsageAccess()
        val accessibility = isAccessibilityEnabled()
        usageAccessStatus.text = if (usage) "● Usage Access · подключён" else "○ Usage Access · не подключён"
        usageAccessStatus.setTextColor(if (usage) mint else Color.rgb(255, 190, 105))
        accessibilityStatus.text = if (accessibility) "● Accessibility · активен" else "○ Accessibility · выключен"
        accessibilityStatus.setTextColor(if (accessibility) mint else Color.rgb(255, 190, 105))
        val watched = prefs.getString("packages", apps.joinToString(",") { it.packageName }).orEmpty().split(",").map { it.trim() }.filter { it.isNotBlank() }
        val total = watched.sumOf { dailyUsage(it) }
        val limit = watched.sumOf { prefs.getInt("limit_$it", prefs.getInt("limit", 60)) }.coerceAtLeast(1) * 60_000L
        usageValue.text = formatDuration(total)
        usageSub.text = if (usage) "${watched.size} прилож. под наблюдением · сегодня" else "Разреши Usage Access, чтобы увидеть статистику"
        usageProgress.progress = ((total * 100L / limit).coerceIn(0, 100)).toInt()
    }

    private fun hasUsageAccess(): Boolean {
        return try {
            val ops = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= 29) ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
            else ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) { false }
    }

    private fun isAccessibilityEnabled(): Boolean {
        val expected = ComponentName(this, FocusGuardService::class.java).flattenToString()
        val enabled = Secure.getString(contentResolver, Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return enabled.split(":").any { it.equals(expected, true) }
    }

    private fun dailyUsage(pkg: String): Long {
        if (!hasUsageAccess()) return 0L
        val start = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val raw = try {
            val manager = getSystemService(Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager
            manager.queryUsageStats(android.app.usage.UsageStatsManager.INTERVAL_DAILY, start, System.currentTimeMillis())
                .filter { it.packageName == pkg }.sumOf { it.totalTimeInForeground }
        } catch (_: Exception) { 0L }
        val day = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val localTracked = prefs.getLong("tracked_${day}_$pkg", 0L)
        return maxOf(raw, localTracked)
    }

    private fun formatDuration(ms: Long): String {
        val minutes = (ms / 60_000L).toInt()
        val hours = minutes / 60
        val rest = minutes % 60
        return if (hours > 0) "${hours}ч ${rest}м" else "${rest} мин"
    }

    private fun sectionTitle(title: String, subtitle: String): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        addView(text(title, 11f, violet, true))
        addView(text(subtitle, 14f, muted, false))
    }

    private fun card(color: Int, radius: Int): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(18), dp(18), dp(18))
        background = shape(color, radius)
    }

    private fun actionButton(label: String, color: Int, darkText: Boolean = false, action: () -> Unit): Button = Button(this).apply {
        text = label; isAllCaps = false; textSize = 14f
        setTextColor(if (darkText) ink else Color.WHITE)
        background = shape(color, 14)
        setOnClickListener { action() }
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean): TextView = TextView(this).apply {
        text = value; textSize = size; setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        includeFontPadding = true
    }

    private fun shape(color: Int, radius: Int): GradientDrawable = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }

    private fun addSpace(height: Int, parent: LinearLayout = rootColumn) {
        parent.addView(View(this), LinearLayout.LayoutParams(1, dp(height)))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()
}
