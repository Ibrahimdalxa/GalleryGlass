package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.compose.runtime.Immutable
import com.example.domain.model.MediaFilter
import com.example.domain.model.MediaSortOption
import com.example.domain.model.ViewerTransitionStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "glassbook_settings")

@Immutable
data class UserSettings(
    val transitionStyle: ViewerTransitionStyle = ViewerTransitionStyle.BOOK_PAGE,
    val includeCuratedShowcase: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val mediaFilter: MediaFilter = MediaFilter.ALL,
    val mediaSortOption: MediaSortOption = MediaSortOption.NEWEST_FIRST
)

class SettingsPreferencesRepository(private val context: Context) {

    private object Keys {
        val TRANSITION_STYLE = stringPreferencesKey("transition_style")
        val INCLUDE_SHOWCASE = booleanPreferencesKey("include_curated_showcase")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback_enabled")
        val MEDIA_FILTER = stringPreferencesKey("media_filter")
        val MEDIA_SORT_OPTION = stringPreferencesKey("media_sort_option")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val styleName = prefs[Keys.TRANSITION_STYLE] ?: ViewerTransitionStyle.BOOK_PAGE.name
        val style = runCatching { ViewerTransitionStyle.valueOf(styleName) }
            .getOrDefault(ViewerTransitionStyle.BOOK_PAGE)
        val includeShowcase = prefs[Keys.INCLUDE_SHOWCASE] ?: true
        val haptics = prefs[Keys.HAPTIC_FEEDBACK] ?: true

        val filterName = prefs[Keys.MEDIA_FILTER] ?: MediaFilter.ALL.name
        val filter = runCatching { MediaFilter.valueOf(filterName) }
            .getOrDefault(MediaFilter.ALL)

        val sortName = prefs[Keys.MEDIA_SORT_OPTION] ?: MediaSortOption.NEWEST_FIRST.name
        val sortOption = runCatching { MediaSortOption.valueOf(sortName) }
            .getOrDefault(MediaSortOption.NEWEST_FIRST)

        UserSettings(
            transitionStyle = style,
            includeCuratedShowcase = includeShowcase,
            hapticFeedbackEnabled = haptics,
            mediaFilter = filter,
            mediaSortOption = sortOption
        )
    }.distinctUntilChanged()

    suspend fun setTransitionStyle(style: ViewerTransitionStyle) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TRANSITION_STYLE] = style.name
        }
    }

    suspend fun setIncludeCuratedShowcase(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.INCLUDE_SHOWCASE] = enabled
        }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HAPTIC_FEEDBACK] = enabled
        }
    }

    suspend fun setMediaFilter(filter: MediaFilter) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MEDIA_FILTER] = filter.name
        }
    }

    suspend fun setMediaSortOption(sortOption: MediaSortOption) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MEDIA_SORT_OPTION] = sortOption.name
        }
    }
}
