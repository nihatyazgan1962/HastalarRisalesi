package com.nihatyazgan.hastalarrisalesi

import android.content.Context

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("prefs", Context.MODE_PRIVATE)

    var fontSize: Float
        get() = sp.getFloat("font", 20f)
        set(v) = sp.edit().putFloat("font", v).apply()

    var dark: Boolean
        get() = sp.getBoolean("dark", false)
        set(v) = sp.edit().putBoolean("dark", v).apply()

    var favorites: Set<String>
        get() = sp.getStringSet("fav", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("fav", v).apply()

    var zikir: Int
        get() = sp.getInt("zikir", 0)
        set(v) = sp.edit().putInt("zikir", v).apply()

    var notif: Boolean
        get() = sp.getBoolean("notif", false)
        set(v) = sp.edit().putBoolean("notif", v).apply()

    var hour: Int
        get() = sp.getInt("hour", 9)
        set(v) = sp.edit().putInt("hour", v).apply()

    var speechRate: Float
        get() = sp.getFloat("rate", 0.9f)
        set(v) = sp.edit().putFloat("rate", v).apply()

    var pendingDailyAutoPlay: Boolean
        get() = sp.getBoolean("pending_daily_autoplay", false)
        set(v) = sp.edit().putBoolean("pending_daily_autoplay", v).apply()

    var pendingDailySectionId: String?
        get() = sp.getString("pending_daily_section_id", null)
        set(v) = sp.edit().putString("pending_daily_section_id", v).apply()

    var lastSectionId: String?
        get() = sp.getString("last_section_id", null)
        set(v) = sp.edit().putString("last_section_id", v).apply()

    var lastReminderDevaIndex: Int
        get() = sp.getInt("last_reminder_deva_index", -1)
        set(v) = sp.edit().putInt("last_reminder_deva_index", v).apply()

    fun isReminderEnabled(slot: Int): Boolean =
        sp.getBoolean("rem_en_$slot", true)

    fun setReminderEnabled(slot: Int, enabled: Boolean) =
        sp.edit().putBoolean("rem_en_$slot", enabled).apply()

    fun getReminderHour(slot: Int): Int {
        val defaultHour = when (slot) {
            1 -> sp.getInt("hour", 9)
            2 -> 14
            else -> 21
        }
        return sp.getInt("rem_h_$slot", defaultHour).coerceIn(0, 23)
    }

    fun getReminderMinute(slot: Int): Int =
        sp.getInt("rem_m_$slot", 0).coerceIn(0, 59)

    fun setReminderTime(slot: Int, hour: Int, minute: Int) {
        sp.edit()
            .putInt("rem_h_$slot", hour.coerceIn(0, 23))
            .putInt("rem_m_$slot", minute.coerceIn(0, 59))
            .apply()
    }
}
