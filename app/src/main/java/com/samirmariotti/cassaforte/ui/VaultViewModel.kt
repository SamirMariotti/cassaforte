package com.samirmariotti.cassaforte.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.samirmariotti.cassaforte.crypto.AuthManager
import com.samirmariotti.cassaforte.crypto.Session
import com.samirmariotti.cassaforte.data.AppSettings
import com.samirmariotti.cassaforte.data.Credential
import com.samirmariotti.cassaforte.data.SettingsStore
import com.samirmariotti.cassaforte.data.ThemeMode
import com.samirmariotti.cassaforte.data.ThumbnailLoader
import com.samirmariotti.cassaforte.data.VaultData
import com.samirmariotti.cassaforte.data.VaultDocument
import com.samirmariotti.cassaforte.data.VaultStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.crypto.Cipher

data class ImportProgress(val done: Int, val total: Int)

data class VaultUiState(
    val configured: Boolean = false,
    val unlocked: Boolean = false,
    val busy: Boolean = false,
    val vault: VaultData? = null,
    val justConfigured: Boolean = false,
    val biometricEnrolled: Boolean = false,
    val importProgress: ImportProgress? = null,
    val error: String? = null,
    val message: String? = null,
    val failedAttempts: Int = 0,
    val lockUntil: Long = 0L
)

class VaultViewModel(app: Application) : AndroidViewModel(app) {

    private val auth = AuthManager(app)
    private val store = VaultStore(app)
    private val settingsStore = SettingsStore(app)
    val thumbnails = ThumbnailLoader()

    private val _state = MutableStateFlow(
        VaultUiState(
            configured = auth.isConfigured(),
            failedAttempts = auth.failedAttempts(),
            lockUntil = auth.lockUntil(),
            biometricEnrolled = auth.isBiometricEnrolled()
        )
    )
    val state: StateFlow<VaultUiState> = _state.asStateFlow()

    val settings: StateFlow<AppSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val saveChannel = Channel<VaultData>(Channel.UNLIMITED)
    private var backgroundAt: Long? = null

    init {
        viewModelScope.launch { store.clearOpenCache() }
        viewModelScope.launch {
            for (data in saveChannel) {
                val key = Session.keyCopy() ?: continue
                try {
                    store.save(key, data)
                } catch (_: Throwable) {
                } finally {
                    key.fill(0)
                }
            }
        }
    }

    // ---- Sblocco / configurazione ----

    fun setup(pin: String) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                val key = withContext(Dispatchers.Default) { auth.setup(pin.toCharArray()) }
                Session.set(key)
                val data = loadVaultData()
                if (data == null) throw IllegalStateException("Indice non leggibile")
                _state.update {
                    it.copy(
                        configured = true,
                        unlocked = true,
                        busy = false,
                        vault = data,
                        justConfigured = true,
                        biometricEnrolled = auth.isBiometricEnrolled()
                    )
                }
            } catch (t: Throwable) {
                Session.lock()
                _state.update {
                    it.copy(busy = false, error = "Impossibile creare lo scrigno")
                }
            }
        }
    }

    fun unlock(pin: String) {
        if (_state.value.busy) return
        if (System.currentTimeMillis() < _state.value.lockUntil) return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                auth.unlock(pin.toCharArray())
            }
            when (result) {
                is AuthManager.UnlockResult.Success -> {
                    Session.set(result.masterKey)
                    val data = loadVaultData()
                    if (data == null) {
                        Session.lock()
                        _state.update {
                            it.copy(busy = false, error = "Dati non leggibili")
                        }
                    } else {
                        _state.update {
                            it.copy(
                                unlocked = true,
                                busy = false,
                                vault = data,
                                failedAttempts = 0,
                                lockUntil = 0L
                            )
                        }
                    }
                }

                is AuthManager.UnlockResult.WrongPin -> _state.update {
                    it.copy(
                        busy = false,
                        error = "PIN errato",
                        failedAttempts = result.attempts,
                        lockUntil = result.lockUntil
                    )
                }

                is AuthManager.UnlockResult.LockedOut -> _state.update {
                    it.copy(
                        busy = false,
                        error = "Troppi tentativi",
                        failedAttempts = auth.failedAttempts(),
                        lockUntil = result.lockUntil
                    )
                }
            }
        }
    }

    fun lock() {
        Session.lock()
        thumbnails.clear()
        viewModelScope.launch { store.clearOpenCache() }
        _state.update {
            it.copy(unlocked = false, vault = null, importProgress = null, justConfigured = false)
        }
    }

    fun onAppBackgrounded() {
        if (_state.value.unlocked) backgroundAt = System.currentTimeMillis()
    }

    fun onAppForegrounded() {
        val at = backgroundAt ?: return
        backgroundAt = null
        if (!_state.value.unlocked) return
        val timeout = settings.value.autoLockSeconds
        if (timeout <= 0 || System.currentTimeMillis() - at >= timeout * 1000L) lock()
    }

    fun dismissJustConfigured() {
        _state.update { it.copy(justConfigured = false) }
    }

    // ---- Biometria ----

    fun isBiometricEnrolled(): Boolean = auth.isBiometricEnrolled()

    fun biometricEncryptCipher(): Cipher? = auth.biometricEncryptCipher()

    fun biometricDecryptCipher(): Cipher? {
        val cipher = auth.biometricDecryptCipher()
        if (cipher == null && _state.value.biometricEnrolled) {
            _state.update { it.copy(biometricEnrolled = auth.isBiometricEnrolled()) }
        }
        return cipher
    }

    fun completeBiometricEnrollment(cipher: Cipher): Boolean {
        val key = Session.keyCopy() ?: return false
        val ok = try {
            auth.saveBiometricEnrollment(cipher, key)
        } catch (t: Throwable) {
            false
        } finally {
            key.fill(0)
        }
        if (ok) {
            _state.update { it.copy(biometricEnrolled = true) }
        }
        return ok
    }

    fun completeBiometricUnlock(cipher: Cipher) {
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val key = auth.biometricUnlock(cipher)
            if (key == null) {
                _state.update {
                    it.copy(busy = false, error = "Sblocco biometrico non riuscito")
                }
                return@launch
            }
            Session.set(key)
            val data = loadVaultData()
            if (data == null) {
                Session.lock()
                _state.update {
                    it.copy(busy = false, error = "Dati non leggibili")
                }
            } else {
                _state.update {
                    it.copy(
                        unlocked = true,
                        busy = false,
                        vault = data,
                        failedAttempts = 0,
                        lockUntil = 0L
                    )
                }
            }
        }
    }

    fun disableBiometric() {
        auth.disableBiometric()
        _state.update {
            it.copy(
                biometricEnrolled = false,
                message = "Sblocco biometrico disattivato"
            )
        }
    }

    // ---- Password ----

    fun addCredential(title: String, username: String, password: String, notes: String): Boolean {
        val data = _state.value.vault ?: return false
        if (title.isBlank()) return false
        val now = System.currentTimeMillis()
        val credential = Credential(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            username = username.trim(),
            password = password,
            notes = notes.trim(),
            createdAt = now,
            updatedAt = now
        )
        val updated = data.copy(credentials = listOf(credential) + data.credentials)
        _state.update { it.copy(vault = updated, message = "Password salvata") }
        enqueueSave(updated)
        return true
    }

    fun updateCredential(
        id: String,
        title: String,
        username: String,
        password: String,
        notes: String
    ): Boolean {
        val data = _state.value.vault ?: return false
        if (title.isBlank()) return false
        val updated = data.copy(
            credentials = data.credentials.map { credential ->
                if (credential.id == id) credential.copy(
                    title = title.trim(),
                    username = username.trim(),
                    password = password,
                    notes = notes.trim(),
                    updatedAt = System.currentTimeMillis()
                ) else credential
            }
        )
        _state.update { it.copy(vault = updated, message = "Password aggiornata") }
        enqueueSave(updated)
        return true
    }

    fun deleteCredential(id: String) {
        val data = _state.value.vault ?: return
        val updated = data.copy(credentials = data.credentials.filterNot { it.id == id })
        _state.update { it.copy(vault = updated, message = "Password eliminata") }
        enqueueSave(updated)
    }

    // ---- Documenti ----

    fun importDocuments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val base = _state.value.vault ?: return
        val key = Session.keyCopy() ?: return
        viewModelScope.launch {
            _state.update {
                it.copy(importProgress = ImportProgress(0, uris.size), error = null)
            }
            val added = mutableListOf<VaultDocument>()
            var failed = 0
            try {
                uris.forEachIndexed { index, uri ->
                    try {
                        added += store.importDocument(
                            key,
                            uri,
                            getApplication<Application>().contentResolver
                        )
                    } catch (t: Throwable) {
                        failed++
                    }
                    _state.update {
                        it.copy(importProgress = ImportProgress(index + 1, uris.size))
                    }
                }
                if (added.isNotEmpty()) {
                    val updated = base.copy(documents = added + base.documents)
                    store.save(key, updated)
                    if (_state.value.unlocked) {
                        _state.update { it.copy(vault = updated) }
                    }
                }
                val message = when {
                    added.isEmpty() && failed > 0 -> "Importazione non riuscita"
                    failed > 0 -> "${added.size} importati, $failed non riusciti"
                    added.size == 1 -> "Documento importato"
                    else -> "${added.size} documenti importati"
                }
                _state.update { it.copy(importProgress = null, message = message) }
            } catch (t: Throwable) {
                _state.update {
                    it.copy(importProgress = null, error = "Importazione non riuscita")
                }
            } finally {
                key.fill(0)
            }
        }
    }

    fun deleteDocument(doc: VaultDocument) {
        val data = _state.value.vault ?: return
        val updated = data.copy(documents = data.documents.filterNot { it.id == doc.id })
        _state.update { it.copy(vault = updated, message = "Documento eliminato") }
        thumbnails.evict(doc.id)
        enqueueSave(updated)
        viewModelScope.launch { store.deleteDocument(doc) }
    }

    fun openDocument(doc: VaultDocument, onReady: (File) -> Unit, onError: (String) -> Unit) {
        val key = Session.keyCopy() ?: return
        viewModelScope.launch {
            try {
                val file = store.prepareOpen(key, doc)
                onReady(file)
            } catch (t: Throwable) {
                onError("Impossibile aprire il documento")
            } finally {
                key.fill(0)
            }
        }
    }

    suspend fun loadThumbnail(doc: VaultDocument): Bitmap? = withContext(Dispatchers.IO) {
        val key = Session.keyCopy() ?: return@withContext null
        try {
            thumbnails.load(doc.id) { store.openStream(key, doc) }
        } catch (t: Throwable) {
            null
        } finally {
            key.fill(0)
        }
    }

    suspend fun loadFullImage(doc: VaultDocument): Bitmap? = withContext(Dispatchers.IO) {
        val key = Session.keyCopy() ?: return@withContext null
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            store.openStream(key, doc).use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
            var sample = 1
            while (bounds.outWidth / sample > 2048 || bounds.outHeight / sample > 2048) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            store.openStream(key, doc).use { BitmapFactory.decodeStream(it, null, options) }
        } catch (t: Throwable) {
            null
        } finally {
            key.fill(0)
        }
    }

    // ---- Impostazioni ----

    fun changePin(current: String, newPin: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.Default) {
                auth.changePin(current.toCharArray(), newPin.toCharArray())
            }
            onResult(if (ok) null else "PIN attuale non corretto")
            if (ok) _state.update { it.copy(message = "PIN aggiornato") }
        }
    }

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch { settingsStore.setTheme(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setDynamicColor(enabled) }
    }

    fun setAutoLockSeconds(seconds: Int) {
        viewModelScope.launch { settingsStore.setAutoLockSeconds(seconds) }
    }

    fun notify(message: String) {
        _state.update { it.copy(message = message) }
    }

    fun notifyError(message: String) {
        _state.update { it.copy(error = message) }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }

    private suspend fun loadVaultData(): VaultData? {
        val key = Session.keyCopy() ?: return null
        return try {
            withContext(Dispatchers.IO) { store.load(key) }
        } catch (t: Throwable) {
            null
        } finally {
            key.fill(0)
        }
    }

    private fun enqueueSave(data: VaultData) {
        saveChannel.trySend(data)
    }
}
