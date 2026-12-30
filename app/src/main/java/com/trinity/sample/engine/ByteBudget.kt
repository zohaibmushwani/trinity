package com.trinity.sample.engine

/**
 * Keeps what was used last, up to [mostBytes] together. [drop] frees what has to go. Android's LruCache
 * could also throw out what is on screen right now.
 */
internal class ByteBudget<K : Any, V : Any>(private val mostBytes: Long, private val drop: (V) -> Unit) {
    private class Kept<V>(val value: V, val bytes: Long)

    // In the order of use, oldest first.
    private val kept = LinkedHashMap<K, Kept<V>>(16, 0.75f, true)
    var bytes = 0L
        private set

    operator fun get(key: K): V? = kept[key]?.value

    fun put(key: K, value: V, bytes: Long) {
        kept.put(key, Kept(value, bytes))?.let(::forget)
        this.bytes += bytes
    }

    /** Drops the oldest until the rest fits. Those [inUse] stay, even when they alone are too much. */
    fun trim(inUse: Set<K>, most: Long = mostBytes) {
        val oldest = kept.entries.iterator()
        while (bytes > most && oldest.hasNext()) {
            val (key, item) = oldest.next()
            if (key in inUse) continue
            oldest.remove()
            forget(item)
        }
    }

    fun clear() {
        kept.values.forEach { drop(it.value) }
        kept.clear()
        bytes = 0L
    }

    private fun forget(item: Kept<V>) {
        bytes -= item.bytes
        drop(item.value)
    }
}
