package com.rns.balancemaintainer.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.rns.balancemaintainer.R
import com.rns.balancemaintainer.ui.theme.AccentBlue
import com.rns.balancemaintainer.ui.theme.DeepNavy
import com.rns.balancemaintainer.ui.theme.LightBlueTint
import com.rns.balancemaintainer.ui.theme.MutedSlate
import com.rns.balancemaintainer.ui.theme.OffWhiteSurface
import com.rns.balancemaintainer.ui.theme.PureWhite
import com.rns.balancemaintainer.ui.theme.RoyalBlue
import java.util.Calendar

enum class MascotMood {
    IDLE,
    GREET,
    LISTENING,
    THINKING,
    SPEAKING,
    HAPPY,
    SUCCESS,
    SORRY,
    SURPRISED,
    ALERT,
    PRIVACY,
    SLEEP
}

fun isNightSleepTime(): Boolean {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return hour >= 22 || hour < 6
}

/**
 * 2nd Image Style Ambient Background:
 * Crisp pure white base with soft floating geometric circles.
 */
@Composable
fun RnsAmbientBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "ambient_bg")
    val circleFloat by infinite.animateFloat(
        initialValue = -12f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "circleFloat"
    )

    Box(modifier = modifier.fillMaxSize().background(OffWhiteSurface)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val floatPx = circleFloat.dp.toPx()

            drawCircle(
                color = LightBlueTint.copy(alpha = 0.85f),
                radius = 78.dp.toPx(),
                center = Offset(w * 0.90f, h * 0.12f + floatPx * 0.6f)
            )
            drawCircle(
                color = RoyalBlue.copy(alpha = 0.045f),
                radius = 46.dp.toPx(),
                center = Offset(w * 0.10f, h * 0.34f - floatPx * 0.8f)
            )
            drawCircle(
                color = AccentBlue.copy(alpha = 0.04f),
                radius = 62.dp.toPx(),
                center = Offset(w * 0.85f, h * 0.68f + floatPx)
            )
            drawCircle(
                color = LightBlueTint.copy(alpha = 0.7f),
                radius = 36.dp.toPx(),
                center = Offset(w * 0.18f, h * 0.88f - floatPx * 0.5f)
            )
        }
        content()
    }
}

/**
 * Renders the banking-assistant.lottie character natively with all 12 reaction states.
 */
@Composable
fun RnsBankerCharacter(
    mood: MascotMood = MascotMood.IDLE,
    sizeDp: Dp = 76.dp,
    showCoinDrop: Boolean = false,
    modifier: Modifier = Modifier
) {
    val rawRes = when (mood) {
        MascotMood.IDLE -> R.raw.anim_idle
        MascotMood.GREET -> R.raw.anim_greet
        MascotMood.LISTENING -> R.raw.anim_listening
        MascotMood.THINKING -> R.raw.anim_thinking
        MascotMood.SPEAKING -> R.raw.anim_speaking
        MascotMood.HAPPY -> R.raw.anim_happy
        MascotMood.SUCCESS -> R.raw.anim_success
        MascotMood.SORRY -> R.raw.anim_sorry
        MascotMood.SURPRISED -> R.raw.anim_surprised
        MascotMood.ALERT -> R.raw.anim_alert
        MascotMood.PRIVACY -> R.raw.anim_privacy
        MascotMood.SLEEP -> R.raw.anim_sleep
    }

    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(rawRes))

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(sizeDp)
    ) {
        LottieAnimation(
            composition = composition,
            iterations = LottieConstants.IterateForever,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Dashboard Hero Mascot with a sleek animated rotating ring.
 */
@Composable
fun RnsRingAnimatedMascot(
    mood: MascotMood,
    sizeDp: Dp = 96.dp,
    ringTrackColor: Color = PureWhite.copy(alpha = 0.25f),
    ringSweepColor: Color = PureWhite,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "ring_mascot")
    val sweepRotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringSweep"
    )
    val secondaryRotation by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringSweep2"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(sizeDp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawArc(
                color = ringTrackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = ringSweepColor,
                startAngle = sweepRotation,
                sweepAngle = 110f,
                useCenter = false,
                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = ringSweepColor.copy(alpha = 0.55f),
                startAngle = secondaryRotation,
                sweepAngle = 60f,
                useCenter = false,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        RnsBankerCharacter(
            mood = mood,
            sizeDp = sizeDp - 12.dp
        )
    }
}

@Composable
fun BankingLoadingOverlay(
    title: String = "Updating Ledger",
    subtitle: String = "Syncing securely with database..."
) {
    val infiniteTransition = rememberInfiniteTransition(label = "banking_loader")
    val sweepRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepNavy.copy(alpha = 0.38f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.5.dp, RoyalBlue.copy(alpha = 0.35f)),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
            modifier = Modifier.width(260.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(124.dp)
                ) {
                    Canvas(modifier = Modifier.size(124.dp)) {
                        drawArc(
                            color = LightBlueTint,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = RoyalBlue,
                            startAngle = sweepRotation,
                            sweepAngle = 105f,
                            useCenter = false,
                            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    RnsBankerCharacter(
                        mood = MascotMood.THINKING,
                        sizeDp = 104.dp
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavy
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = MutedSlate
                )
            }
        }
    }
}
