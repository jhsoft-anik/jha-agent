package com.jhsoft.jha.memory

import android.security.keystore.UserNotAuthenticatedException
import com.jhsoft.jha.core.learn.memory.MemoryGraphPersistence
import com.jhsoft.jha.core.learn.memory.MemoryRelation
import com.jhsoft.jha.core.workspace.AtomicFiles
import com.jhsoft.jha.settings.KeyCipher
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyStoreException
import java.security.ProviderException

/**
 * Whole relation graph encrypted to `memory/graph.bin` (same AES-GCM key
 * alias as memory items). Mirrors [EncryptedMemoryFile]: atomic rename on
 * save, corrupt/key-lost content is quarantined aside instead of overwritten.
 */
class EncryptedMemoryGraphFile(
    dir: File,
    private val cipher: KeyCipher,
    private val clock: () -> Long,
) : MemoryGraphPersistence {
    private val memDir = File(dir, "memory")
    private val file = File(memDir, FILE)
    private val tmp = File(memDir, "$FILE.tmp")
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(MemoryRelation.serializer())

    @Synchronized
    override fun load(): List<MemoryRelation> {
        if (!file.exists()) return emptyList()
        val bytes = file.readBytes()
        return try {
            json.decodeFromString(serializer, cipher.decrypt(bytes).toString(Charsets.UTF_8))
        } catch (e: Exception) {
            if (e is UserNotAuthenticatedException || e is KeyStoreException || e is ProviderException) throw e
            AtomicFiles.quarantine(file, AtomicFiles.Quarantine.MoveBroken, now = clock())
            emptyList()
        }
    }

    @Synchronized
    override fun save(items: List<MemoryRelation>) {
        memDir.mkdirs()
        val bytes = cipher.encrypt(json.encodeToString(serializer, items).toByteArray(Charsets.UTF_8))
        AtomicFiles.write(file, bytes, durable = true, temp = tmp)
    }

    @Synchronized
    fun wipe() {
        file.delete()
        tmp.delete()
    }

    private companion object {
        const val FILE = "graph.bin"
    }
}
