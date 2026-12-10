package com.samirmariotti.cassaforte.crypto

/** Chiave master in memoria, solo mentre l'app e' sbloccata. */
object Session {

    @Volatile
    private var master: ByteArray? = null

    val isUnlocked: Boolean
        get() = master != null

    fun set(key: ByteArray) {
        lock()
        master = key.copyOf()
        key.fill(0)
    }

    fun keyCopy(): ByteArray? = master?.copyOf()

    fun lock() {
        master?.fill(0)
        master = null
    }
}
