package com.example.data.local

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.UserRole
import com.example.domain.model.UserSession
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.sessionDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "session_prefs")

class SessionStore(private val context: Context) {
  private object Keys {
    val NAME = stringPreferencesKey("session_name")
    val ROLE = stringPreferencesKey("session_role")
  }

  val sessionFlow: Flow<UserSession?> =
    context.sessionDataStore.data
      .catch { error ->
        if (error is IOException || error is CorruptionException) emit(emptyPreferences())
        else throw error
      }
      .map { prefs ->
        val name = prefs[Keys.NAME]?.trim().orEmpty()
        if (name.isEmpty()) null
        else UserSession(name = name, role = UserRole.fromKey(prefs[Keys.ROLE]))
      }

  suspend fun signIn(name: String, role: UserRole) {
    context.sessionDataStore.edit { prefs ->
      prefs[Keys.NAME] = name.trim()
      prefs[Keys.ROLE] = role.storageKey
    }
  }

  suspend fun signOut() {
    context.sessionDataStore.edit { prefs ->
      prefs.remove(Keys.NAME)
      prefs.remove(Keys.ROLE)
    }
  }
}