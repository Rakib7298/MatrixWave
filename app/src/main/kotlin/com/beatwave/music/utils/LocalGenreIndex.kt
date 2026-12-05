/**
 * Matrix Wave (BeatWave Derivative) (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.utils

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Groups on-device audio tracks by MediaStore Genre without requiring a Room schema migration.
 *
 * Uses `MediaStore.Audio.Media.GENRE` on Android 11 (API 30)+ and gracefully falls back
 * to `MediaStore.Audio.Genres` on API 26–29. Song IDs match [LocalAudioScanner]'s content URIs.
 */
object LocalGenreIndex {

    private const val MIN_DURATION_MS = 15_000L

    data class GenreGroup(
        val name: String,
        val songIds: List<String>,
    )

    @Volatile
    private var cache: List<GenreGroup> = emptyList()

    suspend fun load(context: Context): List<GenreGroup> = withContext(Dispatchers.IO) {
        val byGenre = linkedMapOf<String, MutableList<String>>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.GENRE,
            )
            val selection =
                "(${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.MIME_TYPE} LIKE 'audio/%')" +
                    " AND ${MediaStore.Audio.Media.DURATION} >= ?"
            val selectionArgs = arrayOf(MIN_DURATION_MS.toString())

            val collections = MediaStore.getExternalVolumeNames(context).map {
                MediaStore.Audio.Media.getContentUri(it)
            }
            collections.forEach { collection ->
                runCatching {
                    context.contentResolver.query(collection, projection, selection, selectionArgs, null)
                }.getOrNull()?.use { cursor ->
                    val idCol = cursor.getColumnIndex(MediaStore.Audio.Media._ID)
                    val genreCol = cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
                    if (idCol < 0 || genreCol < 0) return@use
                    while (cursor.moveToNext()) {
                        val genre = cursor.getString(genreCol)?.trim().takeIf { !it.isNullOrEmpty() }
                            ?: "Unknown Genre"
                        val id = ContentUris.withAppendedId(collection, cursor.getLong(idCol)).toString()
                        byGenre.getOrPut(genre) { mutableListOf() }.add(id)
                    }
                }
            }
        } else {
            // API 26–29 legacy MediaStore.Audio.Genres lookup
            runCatching {
                context.contentResolver.query(
                    MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Audio.Genres._ID, MediaStore.Audio.Genres.NAME),
                    null,
                    null,
                    null,
                )
            }.getOrNull()?.use { genreCursor ->
                val genreIdCol = genreCursor.getColumnIndex(MediaStore.Audio.Genres._ID)
                val genreNameCol = genreCursor.getColumnIndex(MediaStore.Audio.Genres.NAME)
                if (genreIdCol < 0 || genreNameCol < 0) return@use
                while (genreCursor.moveToNext()) {
                    val genreId = genreCursor.getLong(genreIdCol)
                    val genreName = genreCursor.getString(genreNameCol)?.trim()
                        .takeIf { !it.isNullOrEmpty() } ?: continue
                    val membersUri = MediaStore.Audio.Genres.Members.getContentUri("external", genreId)
                    runCatching {
                        context.contentResolver.query(
                            membersUri,
                            arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DURATION),
                            "${MediaStore.Audio.Media.DURATION} >= ?",
                            arrayOf(MIN_DURATION_MS.toString()),
                            null,
                        )
                    }.getOrNull()?.use { memberCursor ->
                        val songIdCol = memberCursor.getColumnIndex(MediaStore.Audio.Media._ID)
                        if (songIdCol < 0) return@use
                        while (memberCursor.moveToNext()) {
                            val id = ContentUris.withAppendedId(
                                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                                memberCursor.getLong(songIdCol),
                            ).toString()
                            byGenre.getOrPut(genreName) { mutableListOf() }.add(id)
                        }
                    }
                }
            }
        }

        byGenre
            .map { (name, ids) -> GenreGroup(name = name, songIds = ids.distinct()) }
            .sortedBy { it.name.lowercase() }
            .also { cache = it }
    }

    suspend fun songIdsFor(context: Context, genreName: String): List<String> =
        (cache.ifEmpty { load(context) }).firstOrNull { it.name == genreName }?.songIds.orEmpty()
}
