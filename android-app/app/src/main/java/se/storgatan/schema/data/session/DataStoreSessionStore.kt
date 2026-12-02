package se.storgatan.schema.data.session

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import se.storgatan.schema.domain.Employee

private val Context.dataStore by preferencesDataStore(name = "session")

private val json = Json { ignoreUnknownKeys = true }

class DataStoreSessionStore(
    private val context: Context,
    scope: CoroutineScope,
) : SessionStore {

    private val tokenKey = stringPreferencesKey("token")
    private val employeeKey = stringPreferencesKey("employee")

    private val _state = MutableStateFlow<SessionState>(SessionState.Loading)
    override val state: StateFlow<SessionState> = _state

    init {
        scope.launch { restore() }
    }

    private suspend fun restore() {
        val prefs = context.dataStore.data.first()
        val token = prefs[tokenKey]
        val empJson = prefs[employeeKey]
        if (token != null && empJson != null) {
            try {
                val stored = json.decodeFromString<StoredEmployee>(empJson)
                _state.value = SessionState.LoggedIn(token, stored.toDomain())
            } catch (e: Exception) {
                clear()
            }
        } else {
            _state.value = SessionState.LoggedOut
        }
    }

    override suspend fun save(token: String, employee: Employee) {
        context.dataStore.edit { prefs ->
            prefs[tokenKey] = token
            prefs[employeeKey] = json.encodeToString(StoredEmployee.from(employee))
        }
        _state.value = SessionState.LoggedIn(token, employee)
    }

    override suspend fun clear() {
        context.dataStore.edit { it.clear() }
        _state.value = SessionState.LoggedOut
    }

    @Serializable
    private data class StoredEmployee(val id: String, val name: String) {
        fun toDomain() = Employee(id, name)
        companion object {
            fun from(e: Employee) = StoredEmployee(e.id, e.name)
        }
    }
}
