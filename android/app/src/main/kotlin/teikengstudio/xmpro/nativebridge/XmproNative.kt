package teikengstudio.xmpro.nativebridge

import java.nio.ByteBuffer
import teikengstudio.xmpro.data.AppLogger
import teikengstudio.xmpro.data.StorageException
import teikengstudio.xmpro.model.XmlyException

/**
 * Thread-safe JNI bridge to `libxmpro_core.so` (Rust native core engine).
 *
 * Every entry point is backed by an automatic Kotlin fallback when running on
 * environments where the native shared library is unavailable (e.g. desktop JVM
 * unit tests without a host build).
 */
object XmproNative {
    @Volatile
    var isAvailable: Boolean = false
        private set

    @Volatile
    var engineVersion: String = "kotlin-fallback"
        private set

    init {
        runCatching {
            System.loadLibrary("xmpro_core")
            if (isNativeReady()) {
                isAvailable = true
                engineVersion = runCatching { nativeVersion() }.getOrDefault("xmpro-core")
                AppLogger.record("RustCore", "activated $engineVersion")
            }
        }.onFailure { err ->
            isAvailable = false
            AppLogger.record("RustCore", "fallback mode (${err.javaClass.simpleName})")
        }
    }

    @JvmStatic
    private external fun isNativeReady(): Boolean

    @JvmStatic
    private external fun nativeVersion(): String

    // ------------------------------------------------------------------ DSP

    @JvmStatic
    external fun dspCreate(): Long

    @JvmStatic
    external fun dspDestroy(handle: Long)

    @JvmStatic
    external fun dspSetFormat(handle: Long, sampleRate: Int, channelCount: Int)

    @JvmStatic
    external fun dspConfigure(handle: Long, preset: Int, strength: Int, volumeBoost: Int)

    @JvmStatic
    external fun dspReset(handle: Long)

    @JvmStatic
    external fun dspProcessDirect(
        handle: Long,
        input: ByteBuffer,
        inOffset: Int,
        output: ByteBuffer,
        outOffset: Int,
        byteCount: Int,
    ): Int

    @JvmStatic
    external fun dspProcessArray(
        handle: Long,
        input: ByteArray,
        output: ByteArray,
        byteCount: Int,
    ): Int

    // ------------------------------------------------------------------ Crypto

    @JvmStatic
    private external fun aesEncryptEnvelope(json: String, key: ByteArray): String

    @JvmStatic
    private external fun aesDecryptEnvelope(value: String, key: ByteArray): String

    @JvmStatic
    private external fun decryptManuscriptUrl(encrypted: String): String

    @JvmStatic
    private external fun decryptManuscriptBody(hexCipher: String): String

    @JvmStatic
    private external fun decryptAndParseManuscript(hexCipher: String): String

    @JvmStatic
    private external fun freshTicket(
        uid: String,
        deviceId: String,
        attributes: String?,
        nowSeconds: Long,
    ): String

    // ------------------------------------------------------------------ History & Storage

    @JvmStatic
    private external fun mergeHistoryJson(cloudJson: String, localJson: String): String

    @JvmStatic
    private external fun validateStateJson(json: String): String

    @JvmStatic
    private external fun atomicWriteState(directory: String, json: String): String

    // ------------------------------------------------------------------ Safe Kotlin wrappers

    fun encryptEnvelopeOrNull(json: String, key: ByteArray): String? {
        if (!isAvailable) return null
        return unwrapXmly(aesEncryptEnvelope(json, key))
    }

    fun decryptEnvelopeOrNull(value: String, key: ByteArray): String? {
        if (!isAvailable) return null
        return unwrapXmly(aesDecryptEnvelope(value, key))
    }

    fun decryptManuscriptUrlOrNull(encrypted: String): String? {
        if (!isAvailable) return null
        return unwrapXmly(decryptManuscriptUrl(encrypted))
    }

    fun decryptManuscriptBodyOrNull(hexCipher: String): String? {
        if (!isAvailable) return null
        return unwrapXmly(decryptManuscriptBody(hexCipher))
    }

    fun decryptAndParseManuscriptOrNull(hexCipher: String): String? {
        if (!isAvailable) return null
        return unwrapXmly(decryptAndParseManuscript(hexCipher))
    }

    fun freshTicketOrNull(
        uid: String,
        deviceId: String,
        attributes: String?,
        nowSeconds: Long,
    ): String? {
        if (!isAvailable) return null
        return unwrapXmly(freshTicket(uid, deviceId, attributes, nowSeconds))
    }

    fun mergeHistoryOrNull(cloudJson: String, localJson: String): String? {
        if (!isAvailable) return null
        val raw = mergeHistoryJson(cloudJson, localJson)
        return if (raw.startsWith("O")) raw.substring(1) else null
    }

    fun validateStateOrSkip(json: String): Boolean {
        if (!isAvailable) return false
        unwrapStorage(validateStateJson(json))
        return true
    }

    fun atomicWriteStateOrSkip(directory: String, json: String): Boolean {
        if (!isAvailable) return false
        unwrapStorage(atomicWriteState(directory, json))
        return true
    }

    private fun unwrapXmly(tagged: String): String {
        if (tagged.startsWith("O")) return tagged.substring(1)
        val body = if (tagged.startsWith("E")) tagged.substring(1) else tagged
        val sep = body.indexOf('\n')
        val code = if (sep > 0) body.substring(0, sep) else "native_error"
        val msg = if (sep > 0) body.substring(sep + 1) else body
        throw XmlyException(code, msg)
    }

    private fun unwrapStorage(tagged: String): String {
        if (tagged.startsWith("O")) return tagged.substring(1)
        val body = if (tagged.startsWith("E")) tagged.substring(1) else tagged
        val sep = body.indexOf('\n')
        val code = if (sep > 0) body.substring(0, sep) else "write_failed"
        val msg = if (sep > 0) body.substring(sep + 1) else body
        throw StorageException(code, msg)
    }
}
