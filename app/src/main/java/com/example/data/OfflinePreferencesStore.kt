package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.PendingSyncAction
import com.example.model.ThemeMode
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private val Context.noirDataStore by preferencesDataStore(name = "noir_points_prefs")

class OfflinePreferencesStore(private val context: Context) {

    private companion object {
        val KEY_THEME = stringPreferencesKey("theme_mode")
        val KEY_LANG = stringPreferencesKey("app_language")
        val KEY_ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    }

    val themeModeFlow: Flow<ThemeMode> = context.noirDataStore.data.map { prefs ->
        ThemeMode.fromWire(prefs[KEY_THEME])
    }

    val languageFlow: Flow<AppLanguage> = context.noirDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[KEY_LANG])
    }

    val onboardingDoneFlow: Flow<Boolean> = context.noirDataStore.data.map { prefs ->
        prefs[KEY_ONBOARDING_DONE] ?: false
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.noirDataStore.edit { it[KEY_THEME] = mode.wireValue }
    }

    suspend fun setLanguage(lang: AppLanguage) {
        context.noirDataStore.edit { it[KEY_LANG] = lang.code }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.noirDataStore.edit { it[KEY_ONBOARDING_DONE] = done }
    }

    // Local persistent pending sync queue (Android equivalent of IndexedDB offline queue)
    private val queueFile: File
        get() = File(context.filesDir, "offline_pending_queue.json")

    @Synchronized
    fun readPendingQueue(): List<PendingSyncAction> {
        if (!queueFile.exists()) return emptyList()
        return try {
            val arr = JSONArray(queueFile.readText())
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                PendingSyncAction(
                    id = obj.optString("id"),
                    tournamentId = obj.optString("tournamentId"),
                    matchId = obj.optString("matchId"),
                    payloadJson = obj.optString("payloadJson"),
                    summary = obj.optString("summary"),
                    timestampMillis = obj.optLong("timestampMillis")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun enqueuePendingAction(action: PendingSyncAction): List<PendingSyncAction> {
        val current = readPendingQueue().filterNot { it.id == action.id } + action
        writeQueue(current)
        return current
    }

    @Synchronized
    fun removePendingAction(actionId: String): List<PendingSyncAction> {
        val current = readPendingQueue().filterNot { it.id == actionId }
        writeQueue(current)
        return current
    }

    @Synchronized
    fun clearQueue() {
        if (queueFile.exists()) queueFile.delete()
    }

    private fun writeQueue(items: List<PendingSyncAction>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("tournamentId", item.tournamentId)
                put("matchId", item.matchId)
                put("payloadJson", item.payloadJson)
                put("summary", item.summary)
                put("timestampMillis", item.timestampMillis)
            })
        }
        queueFile.writeText(arr.toString())
    }

    fun observeNetworkConnected(): Flow<Boolean> = callbackFlow {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        fun isOnline(): Boolean {
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
        trySend(isOnline())
        val callback = object : NetworkCallbackImpl() {
            override fun onAvailable(network: Network) { trySend(true) }
            override fun onLost(network: Network) { trySend(isOnline()) }
        }
        val req = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        cm.registerNetworkCallback(req, callback)
        awaitClose { cm.unregisterNetworkCallback(callback) }
    }

    private open class NetworkCallbackImpl : ConnectivityManager.NetworkCallback()
}
