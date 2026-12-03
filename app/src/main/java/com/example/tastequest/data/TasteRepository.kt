package com.example.tastequest.data

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import com.example.tastequest.model.FoodEntry
import com.google.firebase.auth.FirebaseAuth

interface TasteRepository {
    fun register(email: String, name: String, password: String): Boolean
    fun authenticate(email: String, password: String): Boolean
    fun getAccountName(email: String): String
    fun updateAccountName(email: String, name: String): Boolean
    fun getAllEntries(userId: String): List<FoodEntry>
    fun getEntryById(id: Long, userId: String): FoodEntry?
    fun saveEntry(entry: FoodEntry): Long
    fun deleteEntry(id: Long, userId: String): Boolean
    fun syncWithCloud(userId: String) {}
}

class SessionManager(context: Context) {
    private val appContext = context.applicationContext
    private val settingsPrefs = appContext.getSharedPreferences("app_settings", Context.MODE_PRIVATE)

    val currentUserId: String?
        get() = FirebaseAuth.getInstance().currentUser?.email

    val currentUserDisplayName: String?
        get() = FirebaseAuth.getInstance().currentUser?.displayName

    var isDarkModeEnabled: Boolean
        get() = settingsPrefs.getBoolean(KEY_DARK_MODE, false)
        set(value) {
            settingsPrefs.edit().putBoolean(KEY_DARK_MODE, value).apply()
            applySavedNightMode()
        }

    var isDailyReminderEnabled: Boolean
        get() = settingsPrefs.getBoolean(KEY_DAILY_REMINDER, false)
        set(value) {
            settingsPrefs.edit().putBoolean(KEY_DAILY_REMINDER, value).apply()
        }

    fun applySavedNightMode() {
        val mode = if (isDarkModeEnabled) {
            AppCompatDelegate.MODE_NIGHT_YES
        } else {
            AppCompatDelegate.MODE_NIGHT_NO
        }
        AppCompatDelegate.setDefaultNightMode(mode)
    }

    fun isLoggedIn(): Boolean = FirebaseAuth.getInstance().currentUser != null

    fun clear() {
        FirebaseAuth.getInstance().signOut()
    }

    var profilePhotoUrl: String?
        get() = settingsPrefs.getString(KEY_PROFILE_PHOTO, null)
            ?: FirebaseAuth.getInstance().currentUser?.photoUrl?.toString()
        set(value) {
            settingsPrefs.edit().putString(KEY_PROFILE_PHOTO, value).apply()
        }

    companion object {
        private const val KEY_DARK_MODE = "dark_mode_enabled"
        private const val KEY_DAILY_REMINDER = "daily_reminder_enabled"
        private const val KEY_PROFILE_PHOTO = "profile_photo_url"
    }
}
