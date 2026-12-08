package org.penakelex.obscura.data.storage

import co.touchlab.kermit.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.penakelex.obscura.data.storage.exception.TokenStorageException
import org.penakelex.obscura.domain.model.auth.SessionData
import java.io.File
import java.io.FileNotFoundException
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.encoding.Base64

actual class TokenStorage {
    private val logger = Logger.withTag(StorageConfig.Log.TAG)
    private val mutex = Mutex()
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = false
        }

    private val sessionFile: File by lazy {
        val dir = File(System.getProperty("user.home"), StorageConfig.Desktop.APP_DIR_NAME)

        if (!dir.exists()) {
            dir.mkdirs()
            restrictPermissions(dir)
        }

        File(dir, StorageConfig.Desktop.SESSION_FILE_NAME)
    }

    private val _sessionFlow = MutableStateFlow(loadSync())
    actual val sessionFlow = _sessionFlow.asStateFlow()

    actual suspend fun save(session: SessionData) =
        mutex.withLock {
            withContext(Dispatchers.IO) {
                try {
                    val content = json.encodeToString(session)
                    val wrapped = DpapiWrapper.wrap(content.toByteArray(Charsets.UTF_8))
                    sessionFile.writeText(Base64.encode(wrapped), Charsets.UTF_8)
                    restrictPermissions(sessionFile)
                    _sessionFlow.value = session
                    logger.i { "Session saved for user: ${session.userId}" }
                } catch (e: Exception) {
                    logger.e(e) { "Failed to save session" }
                    throw TokenStorageException.SaveFailed(e)
                }
            }
        }

    actual suspend fun clear() =
        mutex.withLock {
            withContext(Dispatchers.IO) {
                try {
                    if (sessionFile.exists()) {
                        sessionFile.delete()
                    }

                    _sessionFlow.value = null
                    logger.i { "Session cleared" }
                } catch (e: Exception) {
                    logger.e(e) { "Failed to clear session" }
                    throw TokenStorageException.ClearFailed(e)
                }
            }
        }

    private fun loadSync(): SessionData? =
        try {
            if (!sessionFile.exists()) {
                null
            } else {
                val raw = sessionFile.readText(Charsets.UTF_8)
                val content =
                    try {
                        val decoded = Base64.decode(raw)

                        if (DpapiWrapper.isWrapped(decoded)) {
                            String(DpapiWrapper.unwrap(decoded), Charsets.UTF_8)
                        } else {
                            raw
                        }
                    } catch (e: TokenStorageException) {
                        throw e
                    } catch (_: Exception) {
                        raw
                    }

                json.decodeFromString<SessionData>(content).also {
                    logger.d { "Session restored for user: ${it.userId}" }
                }
            }
        } catch (_: FileNotFoundException) {
            null
        } catch (e: Exception) {
            logger.w(e) { "Failed to restore session on init" }
            null
        }

    private fun restrictPermissions(file: File) {
        try {
            val path = file.toPath()
            val fs = path.fileSystem

            if (fs.supportedFileAttributeViews().contains("posix")) {
                Files.setPosixFilePermissions(
                    path,
                    PosixFilePermissions.fromString(StorageConfig.Desktop.POSIX_PERMISSIONS),
                )
            }
        } catch (e: Exception) {
            logger.w(e) { "Could not set POSIX permissions on ${file.name}" }
        }
    }
}
