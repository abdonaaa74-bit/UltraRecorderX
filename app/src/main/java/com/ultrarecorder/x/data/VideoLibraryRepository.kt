package com.ultrarecorder.x.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

data class RecordedVideo(
    val id: Long,
    val name: String,
    val uri: Uri,
    val sizeBytes: Long,
    val durationMs: Long,
    val dateAddedSec: Long
)

object VideoLibraryRepository {

    fun loadVideos(context: Context): List<RecordedVideo> {
        val list = mutableListOf<RecordedVideo>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.DATE_ADDED
        )
        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?"
        } else {
            "${MediaStore.Video.Media.DATA} LIKE ?"
        }
        val selectionArgs = arrayOf("%UltraRecorder%")
        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: "Recording.mp4"
                    val size = cursor.getLong(sizeCol)
                    val dur = cursor.getLong(durCol)
                    val date = cursor.getLong(dateCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    list.add(RecordedVideo(id, name, uri, size, dur, date))
                }
            }
        }

        if (list.isEmpty() && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                "UltraRecorder"
            )
            dir.listFiles()?.filter { it.extension.equals("mp4", true) }
                ?.sortedByDescending { it.lastModified() }
                ?.forEachIndexed { idx, file ->
                    list.add(
                        RecordedVideo(
                            id = idx.toLong(),
                            name = file.name,
                            uri = Uri.fromFile(file),
                            sizeBytes = file.length(),
                            durationMs = 0L,
                            dateAddedSec = file.lastModified() / 1000L
                        )
                    )
                }
        }
        return list
    }

    fun deleteVideo(context: Context, video: RecordedVideo): Boolean {
        return runCatching {
            context.contentResolver.delete(video.uri, null, null) > 0
        }.getOrDefault(false)
    }
}
