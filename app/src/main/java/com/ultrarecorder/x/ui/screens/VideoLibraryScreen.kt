package com.ultrarecorder.x.ui.screens

import android.content.Intent
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.ultrarecorder.x.data.RecordedVideo
import com.ultrarecorder.x.data.VideoLibraryRepository
import com.ultrarecorder.x.ui.theme.*

@Composable
fun VideoLibraryScreen() {
    val context = LocalContext.current
    var videos by remember { mutableStateOf(VideoLibraryRepository.loadVideos(context)) }
    var playingVideo by remember { mutableStateOf<RecordedVideo?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Video Library", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            IconButton(onClick = { videos = VideoLibraryRepository.loadVideos(context) }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = ElectricBlue)
            }
        }

        if (videos.isEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "No recordings found in Movies/UltraRecorder yet.",
                    color = TextSecondary,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(videos, key = { it.id }) { video ->
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { playingVideo = video }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Play", tint = ElectricBlue)
                                Column {
                                    Text(video.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    val sizeMb = video.sizeBytes / (1024.0 * 1024.0)
                                    Text("${"%.1f".format(sizeMb)} MB", color = TextSecondary, fontSize = 12.sp)
                                }
                            }
                            Row {
                                IconButton(onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "video/mp4"
                                        putExtra(Intent.EXTRA_STREAM, video.uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Recording"))
                                }) {
                                    Icon(Icons.Default.Share, contentDescription = "Share", tint = TextSecondary)
                                }
                                IconButton(onClick = {
                                    if (VideoLibraryRepository.deleteVideo(context, video)) {
                                        videos = VideoLibraryRepository.loadVideos(context)
                                    }
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = RecordRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    playingVideo?.let { video ->
        Dialog(onDismissRequest = { playingVideo = null }) {
            Surface(color = UltraBlack, shape = MaterialTheme.shapes.large) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(video.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoURI(video.uri)
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                start()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = { playingVideo = null },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Close", color = ElectricBlue)
                    }
                }
            }
        }
    }
}
