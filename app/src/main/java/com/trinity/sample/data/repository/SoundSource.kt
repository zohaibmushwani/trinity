package com.trinity.sample.data.repository

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaPlayer
import android.net.Uri

/** A sound that can be heard before it becomes part of a project. Nothing is copied for listening. */
sealed interface SoundSource {
    /** Comes with the app. See [BundledSounds]. */
    data class Bundled(val id: String) : SoundSource
    /** Somewhere else on the phone. */
    data class OnPhone(val uri: Uri) : SoundSource
    /** Already a file of the app. */
    data class Stored(val path: String) : SoundSource

    fun openIn(context: Context, player: MediaPlayer) = when (this) {
        is Bundled -> BundledSounds.open(context, id).use { player.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
        is OnPhone -> player.setDataSource(context, uri)
        is Stored -> player.setDataSource(path)
    }

    fun openIn(context: Context, extractor: MediaExtractor) = when (this) {
        is Bundled -> BundledSounds.open(context, id).use { extractor.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
        is OnPhone -> extractor.setDataSource(context, uri, null)
        is Stored -> extractor.setDataSource(path)
    }
}
