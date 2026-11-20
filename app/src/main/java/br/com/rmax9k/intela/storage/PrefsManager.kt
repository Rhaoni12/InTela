package br.com.rmax9k.intela.storage

import android.content.Context
import android.os.Build
import br.com.rmax9k.intela.ui.i18n.AppLanguage
import br.com.rmax9k.intela.ui.theme.SurfaceMode
import br.com.rmax9k.intela.ui.theme.VisualProfile
import java.util.UUID

class PrefsManager(context: Context) {

    private val prefs = context.getSharedPreferences("localdrop_prefs", Context.MODE_PRIVATE)

    fun getDeviceName(isTv: Boolean): String {
        val fallback = Build.MODEL ?: if (isTv) "Smart TV" else "Dispositivo Android"
        return prefs.getString("device_name", fallback)?.takeIf { it.isNotBlank() } ?: fallback
    }

    fun setDeviceName(name: String) {
        prefs.edit().putString("device_name", name.trim()).apply()
    }

    fun getLanguage(): AppLanguage {
        val saved = prefs.getString("app_language", AppLanguage.PT_BR.name)
        return AppLanguage.entries.firstOrNull { it.name == saved } ?: AppLanguage.PT_BR
    }

    fun setLanguage(language: AppLanguage) {
        prefs.edit().putString("app_language", language.name).apply()
    }

    fun getSurfaceMode(): SurfaceMode {
        val saved = prefs.getString("surface_mode", SurfaceMode.LIGHT.name)
        return SurfaceMode.entries.firstOrNull { it.name == saved } ?: SurfaceMode.LIGHT
    }

    fun setSurfaceMode(mode: SurfaceMode) {
        prefs.edit().putString("surface_mode", mode.name).apply()
    }

    fun getVisualProfile(): VisualProfile {
        val saved = prefs.getString("visual_profile", VisualProfile.SOLARIS_DAYLIGHT.name)
        return VisualProfile.entries.firstOrNull { it.name == saved } ?: VisualProfile.SOLARIS_DAYLIGHT
    }

    fun setVisualProfile(profile: VisualProfile) {
        prefs.edit().putString("visual_profile", profile.name).apply()
    }

    fun isAutoAccept(): Boolean = prefs.getBoolean("auto_accept", false)

    fun setAutoAccept(enabled: Boolean) {
        prefs.edit().putBoolean("auto_accept", enabled).apply()
    }

    fun getDeviceId(): String {
        val existing = prefs.getString("device_id", null)
        if (!existing.isNullOrBlank()) return existing
        val generated = UUID.randomUUID().toString().replace("-", "").take(12)
        prefs.edit().putString("device_id", generated).apply()
        return generated
    }

    fun getPairingKey(): String {
        val existing = prefs.getString("pairing_key", null)
        if (!existing.isNullOrBlank()) return existing
        val generated = UUID.randomUUID().toString().replace("-", "").take(10)
        prefs.edit().putString("pairing_key", generated).apply()
        return generated
    }

    fun isTrustedDevice(deviceId: String): Boolean {
        if (deviceId.isBlank()) return false
        val trusted = prefs.getStringSet("trusted_device_ids", emptySet()) ?: emptySet()
        return deviceId in trusted
    }

    fun addTrustedDevice(deviceId: String) {
        if (deviceId.isBlank()) return
        val updated = (prefs.getStringSet("trusted_device_ids", emptySet()) ?: emptySet()).toMutableSet()
        if (updated.add(deviceId)) {
            prefs.edit().putStringSet("trusted_device_ids", updated).apply()
        }
    }
}
