package app.ironweb.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.ironweb.domain.Category
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek

data class Settings(
    val weekStart: DayOfWeek = DayOfWeek.MONDAY,
    val use24h: Boolean = true,
    val multipliers: Map<Category, Double> = Category.entries.associateWith { 1.0 },
    val defaultLeadMinutes: Int = 10,
    val summaryMinute: Int = 480,
    val streakCheckMinute: Int = 1200,
    val weeklyBonusMax: Int = 70,
    val sound: Boolean = false,
    val haptics: Boolean = true,
)

/** One DataStore per process: the delegate owns the single instance for the "settings" file. */
private val Context.settingsDataStore by preferencesDataStore(name = "settings")

class SettingsStore(context: Context) {
    private val store = context.applicationContext.settingsDataStore

    val settings: Flow<Settings> = store.data.map(::read).distinctUntilChanged()

    suspend fun update(transform: (Settings) -> Settings) {
        store.edit { prefs -> write(prefs, transform(read(prefs))) }
    }

    private object Keys {
        val weekStart = stringPreferencesKey("week_start")
        val use24h = booleanPreferencesKey("use_24h")
        val multiplier = Category.entries.associateWith { doublePreferencesKey("multiplier_${it.name}") }
        val defaultLead = intPreferencesKey("default_lead_minutes")
        val summaryMinute = intPreferencesKey("summary_minute")
        val streakCheckMinute = intPreferencesKey("streak_check_minute")
        val weeklyBonusMax = intPreferencesKey("weekly_bonus_max")
        val sound = booleanPreferencesKey("sound")
        val haptics = booleanPreferencesKey("haptics")
    }

    private fun read(p: Preferences): Settings {
        val d = Settings()
        return Settings(
            weekStart = p[Keys.weekStart]?.let { n -> DayOfWeek.entries.firstOrNull { it.name == n } } ?: d.weekStart,
            use24h = p[Keys.use24h] ?: d.use24h,
            multipliers = Category.entries.associateWith { p[Keys.multiplier.getValue(it)] ?: 1.0 },
            defaultLeadMinutes = p[Keys.defaultLead] ?: d.defaultLeadMinutes,
            summaryMinute = p[Keys.summaryMinute] ?: d.summaryMinute,
            streakCheckMinute = p[Keys.streakCheckMinute] ?: d.streakCheckMinute,
            weeklyBonusMax = p[Keys.weeklyBonusMax] ?: d.weeklyBonusMax,
            sound = p[Keys.sound] ?: d.sound,
            haptics = p[Keys.haptics] ?: d.haptics,
        )
    }

    private fun write(p: MutablePreferences, s: Settings) {
        p[Keys.weekStart] = s.weekStart.name
        p[Keys.use24h] = s.use24h
        Category.entries.forEach { p[Keys.multiplier.getValue(it)] = s.multipliers[it] ?: 1.0 }
        p[Keys.defaultLead] = s.defaultLeadMinutes
        p[Keys.summaryMinute] = s.summaryMinute
        p[Keys.streakCheckMinute] = s.streakCheckMinute
        p[Keys.weeklyBonusMax] = s.weeklyBonusMax
        p[Keys.sound] = s.sound
        p[Keys.haptics] = s.haptics
    }
}
