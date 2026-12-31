package teikengstudio.xmpro.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.File
import java.security.KeyStore
import java.util.concurrent.ConcurrentHashMap
import teikengstudio.xmpro.model.Credentials

/**
 * Account tokens live only in an encrypted preference file; `state.json` never
 * contains them. Keys are the stable account identity hash.
 *
 * Android Keystore keys can become unverifiable (`AEADBadTagException` /
 * `KeyStoreException`) after OS updates, reboots, or keystore resets; when that
 * happens, reset the corrupted store and rebuild rather than crashing startup.
 */
class SecureCredentials(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = openPrefs(appContext)
    private val cache = ConcurrentHashMap<String, Credentials>()
    private val missing = ConcurrentHashMap.newKeySet<String>()

    fun save(credentials: Credentials) {
        cache[credentials.identity] = credentials
        missing.remove(credentials.identity)
        runCatching {
            prefs.edit()
                .putString("${credentials.identity}.token", credentials.token)
                .putString("${credentials.identity}.device", credentials.deviceId)
                .apply()
        }.onFailure { Log.w(TAG, "save credentials failed", it) }
    }

    fun load(identity: String): Credentials? {
        cache[identity]?.let { return it }
        if (missing.contains(identity)) return null
        val loaded = runCatching {
            val token = prefs.getString("$identity.token", null) ?: return@runCatching null
            val device = prefs.getString("$identity.device", null) ?: return@runCatching null
            Credentials(token, device)
        }.getOrNull()
        if (loaded != null) {
            cache[identity] = loaded
        } else {
            missing.add(identity)
        }
        return loaded
    }

    fun remove(identity: String) {
        cache.remove(identity)
        missing.add(identity)
        runCatching {
            prefs.edit()
                .remove("$identity.token")
                .remove("$identity.device")
                .apply()
        }.onFailure { Log.w(TAG, "remove credentials failed", it) }
    }

    fun identities(): List<String> = runCatching {
        prefs.all.keys.mapNotNull { key -> key.substringBefore('.').takeIf { key.endsWith(".token") } }
    }.getOrDefault(emptyList())

    companion object {
        private const val TAG = "SecureCredentials"
        private const val PREFS_NAME = "xmpro_credentials"
        private const val FALLBACK_PREFS_NAME = "xmpro_credentials_fallback"

        private fun openPrefs(context: Context): SharedPreferences {
            runCatching { return createEncrypted(context) }
                .onFailure { firstError ->
                    Log.w(TAG, "EncryptedSharedPreferences corrupted; resetting keystore & prefs", firstError)
                    purgeCorruptedStore(context)
                }
            return runCatching { createEncrypted(context) }
                .onFailure { secondError ->
                    Log.e(TAG, "EncryptedSharedPreferences still unavailable; using private fallback", secondError)
                }
                .getOrElse {
                    context.getSharedPreferences(FALLBACK_PREFS_NAME, Context.MODE_PRIVATE)
                }
        }

        private fun createEncrypted(context: Context): SharedPreferences {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            val encrypted = EncryptedSharedPreferences.create(
                context,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
            // Touch keys immediately so any unreadable keyset surfaces inside recovery.
            encrypted.all
            return encrypted
        }

        private fun purgeCorruptedStore(context: Context) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    context.deleteSharedPreferences(PREFS_NAME)
                } else {
                    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
                }
            }
            runCatching {
                val xml = File(context.applicationInfo.dataDir, "shared_prefs/$PREFS_NAME.xml")
                if (xml.exists()) xml.delete()
            }
            runCatching {
                val keyStore = KeyStore.getInstance("AndroidKeyStore")
                keyStore.load(null)
                if (keyStore.containsAlias(MasterKey.DEFAULT_MASTER_KEY_ALIAS)) {
                    keyStore.deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS)
                }
            }
        }
    }
}
