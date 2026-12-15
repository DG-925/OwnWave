package com.ownwave.app.data

import android.app.RecoverableSecurityException
import android.content.Context
import android.content.IntentSender
import android.os.Build
import android.provider.MediaStore

/**
 * Deletes song files from the phone. On Android 11+ the system shows its own confirmation;
 * on Android 10 the user grants access once; on Android 8–9 the app needs storage permission.
 */
class SongDeleter(private val context: Context) {

    sealed interface Step {
        /** Ask the system to confirm, then call [finish] (Android 10+). */
        data class Confirm(val sender: IntentSender) : Step
        data object Done : Step
        data class Failed(val message: String) : Step
    }

    fun start(songs: List<Song>): Step {
        if (songs.isEmpty()) return Step.Done
        val uris = songs.map { it.uri }
        return runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                    Step.Confirm(MediaStore.createDeleteRequest(context.contentResolver, uris).intentSender)
                else -> deleteDirectly(songs)
            }
        }.getOrElse { e ->
            if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                Step.Confirm(e.userAction.actionIntent.intentSender)
            } else Step.Failed(e.message ?: "Couldn't delete")
        }
    }

    /** After the system confirmation: Android 11+ already deleted; Android 10 deletes now. */
    fun finish(songs: List<Song>): Step =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Step.Done
        else runCatching { deleteDirectly(songs) }.getOrElse { Step.Failed(it.message ?: "Couldn't delete") }

    private fun deleteDirectly(songs: List<Song>): Step {
        var failed = 0
        for (s in songs) {
            if (context.contentResolver.delete(s.uri, null, null) <= 0) failed++
        }
        return if (failed == 0) Step.Done else Step.Failed("$failed song(s) couldn't be deleted")
    }
}
