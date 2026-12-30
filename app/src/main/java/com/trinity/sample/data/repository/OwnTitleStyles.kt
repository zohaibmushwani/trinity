package com.trinity.sample.data.repository

import com.google.gson.Gson
import com.trinity.sample.data.model.TextLook
import com.trinity.sample.data.model.TitleStyle
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The looks the user saved, newest first, for all projects. */
class OwnTitleStyles(private val file: File) {
    private val _all = MutableStateFlow(emptyList<TitleStyle>())
    val all: StateFlow<List<TitleStyle>> = _all.asStateFlow()
    private val lock = Mutex()
    private var isLoaded = false

    suspend fun load() = change { it }

    /** Saving the same look again only brings it to the front. */
    suspend fun save(colorHex: String, look: TextLook) = change { styles ->
        listOf(TitleStyle(UUID.randomUUID().toString(), colorHex, look)) + styles.filterNot { it.colorHex == colorHex && it.look == look }
    }

    suspend fun remove(id: String) = change { styles -> styles.filterNot { it.id == id } }

    private suspend fun change(how: (List<TitleStyle>) -> List<TitleStyle>) = lock.withLock {
        withContext(Dispatchers.IO) {
            if (!isLoaded) _all.value = read()
            isLoaded = true
            val next = how(_all.value)
            if (next == _all.value) return@withContext
            _all.value = next
            runCatching {
                val temp = File(file.path + ".tmp")
                temp.writeText(Gson().toJson(next))
                if (!temp.renameTo(file)) temp.copyTo(file, overwrite = true)
            }
        }
    }

    @Suppress("USELESS_CAST")
    private fun read(): List<TitleStyle> = runCatching {
        Gson().fromJson(file.readText(), Array<TitleStyle?>::class.java).filterNotNull()
            .filter { (it.id as String?) != null && (it.colorHex as String?) != null && (it.look as TextLook?) != null }.map { it.copy(look = it.look.checked()) }
    }.getOrDefault(emptyList())
}
