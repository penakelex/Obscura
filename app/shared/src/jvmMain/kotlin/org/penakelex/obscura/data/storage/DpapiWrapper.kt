package org.penakelex.obscura.data.storage

import co.touchlab.kermit.Logger
import com.sun.jna.Platform
import com.sun.jna.platform.win32.Crypt32Util

internal object DpapiWrapper {
    private val logger = Logger.withTag("DpapiWrapper")
    private val magic = StorageConfig.KEY_FILE_MAGIC

    private val isWindows: Boolean = Platform.isWindows()

    fun isWrapped(data: ByteArray): Boolean =
        data.size > magic.size && data.copyOfRange(0, magic.size).contentEquals(magic)

    fun wrap(plaintext: ByteArray): ByteArray {
        if (!isWindows) {
            return plaintext
        }

        return try {
            magic + Crypt32Util.cryptProtectData(plaintext)
        } catch (e: Exception) {
            logger.w(e) { "DPAPI protect failed, storing unwrapped" }
            plaintext
        }
    }

    fun unwrap(data: ByteArray): ByteArray {
        if (!isWrapped(data)) {
            return data
        }

        return try {
            Crypt32Util.cryptUnprotectData(data.copyOfRange(magic.size, data.size))
        } catch (e: Exception) {
            logger.e(e) { "DPAPI unprotect failed" }
            throw e
        }
    }
}
