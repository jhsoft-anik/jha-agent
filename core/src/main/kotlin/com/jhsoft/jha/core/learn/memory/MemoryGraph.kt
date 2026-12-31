package com.jhsoft.jha.core.learn.memory

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

/**
 * One relationship between two named things about the user, e.g.
 * subject=`Rahim bhai`, predicate=`works at`, target=`City Bank`.
 * A small local graph built on top of [MemoryItem] facts: entities are plain
 * text (no server, no graph database), and duplicates upsert by the
 * normalized (subject, predicate, target) triple.
 */
@Serializable
data class MemoryRelation(
    val id: String,
    val subject: String,
    val predicate: String,
    val target: String,
    val source: MemorySource,
    val createdAt: Long,
    val updatedAt: Long,
    val lastUsedAt: Long? = null,
    val useCount: Int = 0,
    val pinned: Boolean = false,
) {
    /** One-line rendering for prompts and the memory page list. */
    fun line(): String = "$subject $predicate $target"
}

/** Whole-graph persistence; encrypted storage is implemented in the app layer. */
interface MemoryGraphPersistence {
    fun load(): List<MemoryRelation>
    fun save(items: List<MemoryRelation>)
}

/**
 * The graph's single write entry, mirroring [MemoryStore]: one lock,
 * sensitive-content check before saving, whole graph persisted per change.
 * Deliberately simpler than memory items: no pending/approval state —
 * relations are only extracted from what the user actually said.
 */
class MemoryGraphStore(
    private val persistence: MemoryGraphPersistence,
    val clock: () -> Long,
    private val ids: () -> String,
    val limit: Int = 300,
) {
    private val lock = Any()
    @Volatile private var loaded = false
    private val _items = MutableStateFlow(tryLoad() ?: emptyList())
    val items: StateFlow<List<MemoryRelation>> = _items.asStateFlow()

    val available: Boolean get() = loaded

    fun reloadIfNeeded(): Boolean = synchronized(lock) {
        if (loaded) return true
        val got = tryLoad() ?: return false
        _items.value = got
        true
    }

    private fun tryLoad(): List<MemoryRelation>? = try {
        persistence.load().also { loaded = true }
    } catch (e: Exception) {
        null
    }

    fun upsert(
        subject: String,
        predicate: String,
        target: String,
        source: MemorySource,
    ): Result<MemoryRelation> = synchronized(lock) {
        if (!reloadIfNeeded()) return Result.failure(MemoryRejected("unavailable"))
        val s = clean(subject); val p = clean(predicate); val t = clean(target)
        checkParts(s, p, t)?.let { return Result.failure(it) }
        val key = tripleKey(s, p, t)
        val existing = _items.value.firstOrNull { tripleKey(it.subject, it.predicate, it.target) == key }
        val now = clock()
        if (existing != null) {
            val updated = existing.copy(updatedAt = now, source = source, useCount = existing.useCount + 1)
            commit(_items.value.map { if (it.id == existing.id) updated else it })
            return Result.success(updated)
        }
        if (_items.value.size >= limit) return Result.failure(MemoryRejected("memory_full"))
        val id = ids()
        if (_items.value.any { it.id == id }) return Result.failure(MemoryRejected("duplicate_id"))
        val item = MemoryRelation(id, s, p, t, source, now, now)
        commit(_items.value + item)
        Result.success(item)
    }

    fun forget(id: String): Boolean = synchronized(lock) {
        if (!reloadIfNeeded()) return false
        if (_items.value.none { it.id == id }) return false
        commit(_items.value.filter { it.id != id })
        true
    }

    fun setPinned(id: String, pinned: Boolean): Unit = synchronized(lock) {
        if (!loaded || _items.value.none { it.id == id }) return
        commit(_items.value.map { if (it.id == id) it.copy(pinned = pinned) else it })
    }

    fun markUsed(ids: List<String>): Unit = synchronized(lock) {
        if (ids.isEmpty() || !loaded) return
        val set = ids.toSet()
        val now = clock()
        commit(_items.value.map {
            if (it.id in set) it.copy(useCount = it.useCount + 1, lastUsedAt = now) else it
        })
    }

    fun clearAll(): Unit = synchronized(lock) {
        loaded = true
        commit(emptyList())
    }

    /** Relations touching [query]'s terms, best first; pinned relations always lead. */
    fun related(query: String, limit: Int = 6): List<MemoryRelation> {
        if (!loaded || limit <= 0) return emptyList()
        val terms = Tokenize.terms(query).toSet()
        if (terms.isEmpty()) return _items.value.filter { it.pinned }.take(limit)
        fun score(r: MemoryRelation): Int {
            val text = (r.subject + " " + r.predicate + " " + r.target).lowercase()
            return terms.count { it in text }
        }
        val scored = _items.value
            .map { it to score(it) }
            .filter { it.second > 0 || it.first.pinned }
            .sortedWith(
                compareByDescending<Pair<MemoryRelation, Int>> { it.first.pinned }
                    .thenByDescending { it.second }
                    .thenByDescending { it.first.updatedAt },
            )
        return scored.take(limit).map { it.first }
    }

    private fun checkParts(s: String, p: String, t: String): MemoryRejected? {
        if (s.isEmpty() || p.isEmpty() || t.isEmpty()) return MemoryRejected("too_long")
        if (s.length > MAX_PART || p.length > MAX_PART || t.length > MAX_PART) {
            return MemoryRejected("too_long")
        }
        if (SensitiveFilter.hit("$s $p $t") != null) return MemoryRejected("sensitive")
        return null
    }

    private fun clean(text: String) = WHITESPACE.replace(text.trim(), " ")

    private fun tripleKey(s: String, p: String, t: String): String =
        (clean(s) + "|" + clean(p) + "|" + clean(t)).lowercase()

    private fun commit(next: List<MemoryRelation>) {
        check(loaded) { "memory graph not loaded" }
        persistence.save(next)
        _items.value = next
    }

    companion object {
        const val MAX_PART = 80
        private val WHITESPACE = Regex("\\s+")
    }
}
