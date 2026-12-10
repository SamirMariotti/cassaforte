package com.samirmariotti.cassaforte.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import com.samirmariotti.cassaforte.crypto.Crypto

/**
 * Archivio locale: indice cifrato (JSON) + blob cifrati uno per uno.
 * Nessun nome di file, codice o segreto viene scritto in chiaro su disco.
 */
class VaultStore(context: Context) {

    private val appContext = context.applicationContext
    private val root = File(appContext.filesDir, "vault").apply { mkdirs() }
    private val indexFile = File(root, "index.enc")
    private val tmpFile = File(root, "index.tmp")
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val writeMutex = Mutex()

    suspend fun load(key: ByteArray): VaultData = withContext(Dispatchers.IO) {
        if (!indexFile.exists()) return@withContext VaultData()
        val plain = Crypto.decrypt(key, indexFile.readBytes())
        try {
            json.decodeFromString<VaultData>(plain.decodeToString())
        } finally {
            plain.fill(0)
        }
    }

    suspend fun save(key: ByteArray, data: VaultData) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val plain = json.encodeToString(VaultData.serializer(), data).encodeToByteArray()
            val encrypted = try {
                Crypto.encrypt(key, plain)
            } finally {
                plain.fill(0)
            }
            tmpFile.writeBytes(encrypted)
            if (!tmpFile.renameTo(indexFile)) {
                indexFile.writeBytes(encrypted)
                tmpFile.delete()
            }
        }
    }

    suspend fun importDocument(
        key: ByteArray,
        uri: Uri,
        resolver: ContentResolver
    ): VaultDocument = withContext(Dispatchers.IO) {
        val name = queryName(resolver, uri)?.takeIf { it.isNotBlank() } ?: "Documento"
        val mime = resolver.getType(uri)?.takeIf { it.isNotBlank() } ?: mimeFromName(name)
        val id = UUID.randomUUID().toString()
        val blob = "$id.bin"
        val dest = File(root, blob)
        val (cipher, iv) = Crypto.streamEncryptCipher(key)
        var size = 0L

        try {
            val input = resolver.openInputStream(uri)
                ?: throw IOException("Impossibile aprire il file")
            input.use { source ->
                FileOutputStream(dest).use { fos ->
                    fos.write(iv)
                    CipherOutputStream(fos, cipher).use { out ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = source.read(buffer)
                            if (read < 0) break
                            out.write(buffer, 0, read)
                            size += read
                        }
                        out.flush()
                    }
                }
            }
        } catch (t: Throwable) {
            dest.delete()
            throw t
        }

        VaultDocument(
            id = id,
            name = name,
            mime = mime,
            size = size,
            addedAt = System.currentTimeMillis(),
            blob = blob
        )
    }

    fun openStream(key: ByteArray, doc: VaultDocument): InputStream {
        val file = File(root, doc.blob)
        if (!file.exists()) throw IOException("File non trovato")
        val input = FileInputStream(file)
        try {
            val iv = ByteArray(Crypto.IV_BYTES)
            var read = 0
            while (read < iv.size) {
                val r = input.read(iv, read, iv.size - read)
                if (r < 0) throw IOException("File cifrato non valido")
                read += r
            }
            val cipher = Crypto.streamDecryptCipher(key, iv)
            return CipherInputStream(input, cipher)
        } catch (t: Throwable) {
            input.close()
            throw t
        }
    }

    suspend fun deleteDocument(doc: VaultDocument) = withContext(Dispatchers.IO) {
        File(root, doc.blob).delete()
    }

    /** Decifra il documento in cache per aprirlo con un'app esterna. */
    suspend fun prepareOpen(key: ByteArray, doc: VaultDocument): File =
        withContext(Dispatchers.IO) {
            val dir = File(appContext.cacheDir, "open").apply { mkdirs() }
            val ext = extensionFor(doc)
            val target = File(dir, doc.id + if (ext.isNotEmpty()) ".$ext" else "")
            openStream(key, doc).use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output, 64 * 1024)
                }
            }
            target
        }

    suspend fun clearOpenCache() = withContext(Dispatchers.IO) {
        File(appContext.cacheDir, "open").deleteRecursively()
    }

    fun extensionFor(doc: VaultDocument): String {
        val fromMime = MimeTypeMap.getSingleton()
            .getExtensionFromMimeType(doc.mime)
            ?.lowercase()
            ?.filter { it.isLetterOrDigit() }
        if (!fromMime.isNullOrEmpty()) return fromMime
        return doc.name.substringAfterLast('.', "")
            .lowercase()
            .filter { it.isLetterOrDigit() }
            .take(8)
    }

    private fun queryName(resolver: ContentResolver, uri: Uri): String? {
        try {
            resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) return cursor.getString(index)
                }
            }
        } catch (_: Throwable) {
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun mimeFromName(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: "application/octet-stream"
    }
}
