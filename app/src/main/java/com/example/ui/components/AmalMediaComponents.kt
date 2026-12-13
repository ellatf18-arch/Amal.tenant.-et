package com.example.ui.components

import android.media.MediaPlayer
import android.widget.VideoView
import androidx.core.net.toUri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.SignalCellularAlt1Bar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.ui.theme.Forest
import com.example.ui.theme.Gold
import com.example.ui.theme.Mint
import com.example.ui.theme.Pine

@Composable
fun ProductMediaStage(
  imageUri: String?,
  videoUri: String?,
  fallbackInitials: String,
  accentHex: Long,
  isReducedDataMode: Boolean,
  modifier: Modifier = Modifier,
) {
  var playVideo by remember(videoUri) { mutableStateOf(false) }
  var isMuted by remember { mutableStateOf(true) }
  var playerRef by remember { mutableStateOf<MediaPlayer?>(null) }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(210.dp)
      .clip(RoundedCornerShape(20.dp))
      .background(Brush.linearGradient(listOf(Forest, Color(accentHex), Pine))),
    contentAlignment = Alignment.Center,
  ) {
    if (playVideo && !videoUri.isNullOrBlank() && !isReducedDataMode) {
      AndroidView(
        factory = { ctx ->
          VideoView(ctx).apply {
            setVideoURI(videoUri.toUri())
            setOnPreparedListener { mp ->
              playerRef = mp
              mp.isLooping = true
              val vol = if (isMuted) 0f else 1f
              mp.setVolume(vol, vol)
              start()
            }
            setOnErrorListener { _, _, _ ->
              playVideo = false
              playerRef = null
              true
            }
          }
        },
        update = {
          val vol = if (isMuted) 0f else 1f
          runCatching { playerRef?.setVolume(vol, vol) }
        },
        onRelease = { view ->
          runCatching { view.stopPlayback() }
          playerRef = null
        },
        modifier = Modifier.fillMaxSize(),
      )
    } else if (!imageUri.isNullOrBlank() && !isReducedDataMode) {
      AsyncImage(
        model = imageUri.toUri(),
        contentDescription = "Product photograph",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          Icons.Rounded.RestaurantMenu,
          contentDescription = null,
          tint = Gold,
          modifier = Modifier.size(40.dp),
        )
        Text(
          text = fallbackInitials,
          style = MaterialTheme.typography.titleLarge,
          color = Color.White,
        )
      }
    }

    if (isReducedDataMode) {
      Surface(
        modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
        shape = RoundedCornerShape(99.dp),
        color = Forest.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, Gold),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(Icons.Rounded.SignalCellularAlt1Bar, contentDescription = null, tint = Gold, modifier = Modifier.size(14.dp))
          Text("Reduced-Data Fallback", style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
      }
    }

    if (!videoUri.isNullOrBlank() && !isReducedDataMode) {
      Row(
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (playVideo) {
          IconButton(
            onClick = { isMuted = !isMuted },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clip(CircleShape)
              .background(Forest.copy(alpha = 0.78f)),
          ) {
            Icon(
              imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
              contentDescription = if (isMuted) "Unmute video" else "Mute video",
              tint = Color.White,
            )
          }
        }
        IconButton(
          onClick = { playVideo = !playVideo },
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(Mint),
        ) {
          Icon(
            imageVector = if (playVideo) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (playVideo) "Pause video" else "Play muted promo video",
            tint = Forest,
          )
        }
      }
    }
  }
}
