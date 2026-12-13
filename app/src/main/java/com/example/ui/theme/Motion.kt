package com.example.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

object AmalMotion {
  const val BUTTON_FEEDBACK_MS = 130
  const val PAGE_TRANSITION_MS = 210
  const val CARD_TRANSITION_MS = 220
  const val SUCCESS_FEEDBACK_MS = 260

  fun <T> pageTween(reducedMotion: Boolean): TweenSpec<T> =
    tween(durationMillis = if (reducedMotion) 0 else PAGE_TRANSITION_MS, easing = FastOutSlowInEasing)

  fun <T> cardTween(reducedMotion: Boolean): TweenSpec<T> =
    tween(durationMillis = if (reducedMotion) 0 else CARD_TRANSITION_MS, easing = FastOutSlowInEasing)

  fun <T> feedbackTween(reducedMotion: Boolean): TweenSpec<T> =
    tween(durationMillis = if (reducedMotion) 0 else SUCCESS_FEEDBACK_MS, easing = FastOutSlowInEasing)
}

@Composable
fun rememberReducedMotion(): Boolean {
  val context = LocalContext.current
  return remember(context) {
    runCatching {
      Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
      ) == 0f
    }.getOrDefault(false)
  }
}
