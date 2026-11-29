package com.wowsha.repilot

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/** Each face shows a different feeling. */
val LOGO_FACES = listOf(
    ":)", ":D", ";)", "B)", "^_^", "<3", ":O", "o_O", "-_-", ":/", ":(", "T_T", ">:(", ">_<",
    "¯\\_(ツ)_/¯", "(^^)", "(✯ᴗ✯)", "(●♡∀♡)", "(◍•ᴗ•◍)", "(づ｡◕‿‿◕｡)づ", "(・o・)",
    "♪～(´ε｀ )", "ಠ_ಠ", "(╯︵╰,)", "(๑•﹏•)", "(☞ ಠ_ಠ)☞", "(◔‿◔)"
)

/** The Repilot name. Tap it to cycle through faces, then it turns back into the name. */
@Composable
fun LogoEasterEgg(modifier: Modifier = Modifier) {
    // -1 means the plain logo.
    var index by remember { mutableIntStateOf(-1) }
    AnimatedContent(
        targetState = index,
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null
        ) {
            index = if (index + 1 >= LOGO_FACES.size) -1 else index + 1
        },
        transitionSpec = {
            (fadeIn(tween(160)) + scaleIn(spring(Spring.DampingRatioMediumBouncy), initialScale = 0.5f)) togetherWith
                (fadeOut(tween(120)) + scaleOut(targetScale = 1.4f))
        },
        label = "logo"
    ) { i ->
        if (i < 0) {
            Text(
                "Repilot",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
        } else {
            Text(
                LOGO_FACES[i],
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}
