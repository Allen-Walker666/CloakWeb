package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import org.json.JSONArray

private val Context.cloakDataStore: DataStore<Preferences> by preferencesDataStore(name = "cloakweb_profiles")

class ProfileStore(private val context: Context) {

    private val profilesKey = stringPreferencesKey("saved_profiles_json")
    private val activeIdKey = stringPreferencesKey("active_profile_id")

    suspend fun loadState(): Pair<List<DeviceProfile>, String?> {
        val prefs = context.cloakDataStore.data.first()
        val raw = prefs[profilesKey] ?: return emptyList<DeviceProfile>() to null
        val activeId = prefs[activeIdKey]
        val list = runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    DeviceProfile.fromStorageJson(arr.getJSONObject(i))?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())
        return list to activeId
    }

    suspend fun saveState(profiles: List<DeviceProfile>, activeId: String) {
        val arr = JSONArray()
        profiles.forEach { arr.put(it.toStorageJson()) }
        context.cloakDataStore.edit { prefs ->
            prefs[profilesKey] = arr.toString()
            prefs[activeIdKey] = activeId
        }
    }
}
