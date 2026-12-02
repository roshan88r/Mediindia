package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.SearchRadius
import com.example.data.model.SortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "medimap_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val RADIUS = stringPreferencesKey("search_radius")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
    }

    val radiusFlow: Flow<SearchRadius> = context.dataStore.data.map { prefs ->
        val saved = prefs[Keys.RADIUS]
        SearchRadius.entries.firstOrNull { it.name == saved } ?: SearchRadius.KM_5
    }

    val sortOrderFlow: Flow<SortOrder> = context.dataStore.data.map { prefs ->
        val saved = prefs[Keys.SORT_ORDER]
        SortOrder.entries.firstOrNull { it.name == saved } ?: SortOrder.NEAREST
    }

    val recentSearchesFlow: Flow<List<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.RECENT_SEARCHES]
            ?.split("|")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()
    }

    suspend fun saveRadius(radius: SearchRadius) {
        context.dataStore.edit { it[Keys.RADIUS] = radius.name }
    }

    suspend fun saveSortOrder(sortOrder: SortOrder) {
        context.dataStore.edit { it[Keys.SORT_ORDER] = sortOrder.name }
    }

    suspend fun addRecentSearch(query: String) {
        val cleaned = query.trim().replace("|", " ")
        if (cleaned.length < 2) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]
                ?.split("|")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() && !it.equals(cleaned, ignoreCase = true) }
                ?: emptyList()
            val updated = (listOf(cleaned) + current).take(6)
            prefs[Keys.RECENT_SEARCHES] = updated.joinToString("|")
        }
    }

    suspend fun clearRecentSearches() {
        context.dataStore.edit { it.remove(Keys.RECENT_SEARCHES) }
    }
}
