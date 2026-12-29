package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class AppLanguage(val code: String, val nativeLabel: String, val shortBadge: String) {
    ARABIC(code = "ar", nativeLabel = "العربية", shortBadge = "عربي"),
    ENGLISH(code = "en", nativeLabel = "English", shortBadge = "EN");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ARABIC
    }
}

private val Context.languageDataStore by preferencesDataStore(name = "nabd_language_prefs")

object LanguagePreferences {
    private val KEY_LANGUAGE = stringPreferencesKey("selected_language")

    fun observeLanguage(context: Context): Flow<AppLanguage> {
        return context.applicationContext.languageDataStore.data.map { prefs ->
            AppLanguage.fromCode(prefs[KEY_LANGUAGE])
        }
    }

    suspend fun setLanguage(context: Context, language: AppLanguage) {
        context.applicationContext.languageDataStore.edit { prefs ->
            prefs[KEY_LANGUAGE] = language.code
        }
    }
}
