package ua.kpi.pw06.task26.data

import android.content.Context

enum class ThemeMode(val title: String) {
    SYSTEM("Системна"), LIGHT("Світла"), DARK("Темна")
}

val UPDATE_INTERVALS_MS = listOf(500L, 1000L, 2000L)

/** User choices that survive restarts of the application. */
class MonitorPrefs(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("pw06_task26", Context.MODE_PRIVATE)

    var theme: ThemeMode
        get() = ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: ThemeMode.SYSTEM
        set(value) = prefs.edit().putString("theme", value.name).apply()

    var intervalMs: Long
        get() = prefs.getLong("interval", 1000L).takeIf { it in UPDATE_INTERVALS_MS } ?: 1000L
        set(value) = prefs.edit().putLong("interval", value).apply()
}
