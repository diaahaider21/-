package com.alfirqah.majuwalah

import android.app.ActivityManager
import android.content.Context
import android.os.Bundle
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.alfirqah.majuwalah.game.AlFirqahGame
import com.alfirqah.majuwalah.localization.Language
import com.alfirqah.majuwalah.save.GameSettings
import com.alfirqah.majuwalah.save.GraphicsQuality
import com.alfirqah.majuwalah.save.PlatformSettingsStorage
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.File

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "alfirqah_settings")

class MainActivity : AndroidApplication() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val supportsGlEs30 = detectGlEs30Support()
        val config = AndroidApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useGyroscope = false
            useImmersiveMode = true
            useWakelock = true
            useGL30 = supportsGlEs30
            r = 8
            g = 8
            b = 8
            a = 8
            depth = 24
            stencil = 8
            numSamples = if (supportsGlEs30) 2 else 0
        }

        val storage = AndroidDataStoreStorage(applicationContext, supportsGlEs30)
        initialize(AlFirqahGame(storage), config)
    }

    private fun detectGlEs30Support(): Boolean {
        val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val configInfo = activityManager?.deviceConfigurationInfo ?: return false
        return configInfo.reqGlEsVersion >= 0x30000
    }
}

private class AndroidDataStoreStorage(
    private val context: Context,
    private val supportsGlEs30: Boolean
) : PlatformSettingsStorage {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val QUALITY = stringPreferencesKey("graphics_quality")
        val CAMERA_SPEED = floatPreferencesKey("camera_pan_speed")
        val MASTER_VOLUME = floatPreferencesKey("master_volume")
        val UNLOCKED_MISSION = intPreferencesKey("unlocked_campaign_mission")
    }

    override fun loadSettings(): GameSettings = runBlocking {
        val prefs = context.settingsDataStore.data.first()
        val language = Language.fromCode(prefs[Keys.LANGUAGE])
        val quality = prefs[Keys.QUALITY]?.let { name ->
            GraphicsQuality.entries.firstOrNull { it.name == name }
        } ?: if (supportsGlEs30) GraphicsQuality.MEDIUM else GraphicsQuality.LOW
        val cameraSpeed = prefs[Keys.CAMERA_SPEED] ?: 1.0f
        val masterVolume = prefs[Keys.MASTER_VOLUME] ?: 0.8f
        val unlocked = (prefs[Keys.UNLOCKED_MISSION] ?: 1).coerceIn(1, 6)
        GameSettings(
            language = language,
            graphicsQuality = quality,
            cameraPanSpeed = cameraSpeed,
            masterVolume = masterVolume,
            unlockedCampaignMission = unlocked
        )
    }

    override fun saveSettings(settings: GameSettings) {
        runBlocking {
            context.settingsDataStore.edit { prefs ->
                prefs[Keys.LANGUAGE] = settings.language.code
                prefs[Keys.QUALITY] = settings.graphicsQuality.name
                prefs[Keys.CAMERA_SPEED] = settings.cameraPanSpeed
                prefs[Keys.MASTER_VOLUME] = settings.masterVolume
                prefs[Keys.UNLOCKED_MISSION] = settings.unlockedCampaignMission
            }
        }
    }

    private val savedMatchFile: File by lazy { File(context.filesDir, "saved_match.json") }

    override fun loadMatchJson(): String? {
        return try {
            if (savedMatchFile.exists()) savedMatchFile.readText(Charsets.UTF_8) else null
        } catch (_: Exception) {
            null
        }
    }

    override fun saveMatchJson(json: String?) {
        try {
            if (json.isNullOrBlank()) {
                if (savedMatchFile.exists()) savedMatchFile.delete()
            } else {
                savedMatchFile.writeText(json, Charsets.UTF_8)
            }
        } catch (_: Exception) {
            // Keep game responsive if storage write fails
        }
    }

    override fun getGraphicsBackendSummary(): String {
        return if (supportsGlEs30) "OpenGL ES 3.0" else "OpenGL ES 2.0 (Fallback)"
    }
}
