package com.yoshi507.glasslauncher

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.accessibility.AccessibilityEvent
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "glasslauncher")

class Store(private val ctx: Context) {
    private val settingsKey = stringPreferencesKey("settings")
    private val layoutKey = stringPreferencesKey("layout")
    val settingsFlow: Flow<Settings> = ctx.dataStore.data.map { p ->
        p[settingsKey]?.let { try { Settings.fromJson(JSONObject(it)) } catch (e: Exception) { Settings() } } ?: Settings()
    }
    val layoutFlow: Flow<Layout?> = ctx.dataStore.data.map { p ->
        p[layoutKey]?.let { try { Layout.fromJson(JSONObject(it)) } catch (e: Exception) { null } }
    }
    suspend fun saveSettings(s: Settings) { ctx.dataStore.edit { it[settingsKey] = s.toJson().toString() } }
    suspend fun saveLayout(l: Layout) { ctx.dataStore.edit { it[layoutKey] = l.toJson().toString() } }
    suspend fun saveBoth(s: Settings, l: Layout) { ctx.dataStore.edit { it[settingsKey]=s.toJson().toString(); it[layoutKey]=l.toJson().toString() } }
}

object BadgeStore {
    @Volatile var counts: Map<String,Int> = emptyMap()
    @Volatile var listener: (() -> Unit)? = null
    fun updateFrom(active: Array<StatusBarNotification>?) {
        counts = active?.groupingBy { it.packageName }?.eachCount() ?: emptyMap()
        listener?.invoke()
    }
}

class BadgeListenerService : NotificationListenerService() {
    override fun onListenerConnected() { BadgeStore.updateFrom(activeNotifications) }
    override fun onNotificationPosted(sbn: StatusBarNotification?) { BadgeStore.updateFrom(activeNotifications) }
    override fun onNotificationRemoved(sbn: StatusBarNotification?) { BadgeStore.updateFrom(activeNotifications) }
}

object LockBridge {
    @Volatile var service: LockAccessibilityService? = null
    fun lock(): Boolean = service?.lockNow() ?: false
}

class LockAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() { LockBridge.service = this }
    override fun onDestroy() { if (LockBridge.service == this) LockBridge.service = null; super.onDestroy() }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) { }
    override fun onInterrupt() { }
    fun lockNow(): Boolean = performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
}
