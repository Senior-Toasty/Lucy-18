package com.lucy.app.ui.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Material 3 window-size classes without adding an adaptive dependency. */
enum class LucyWindowSize { COMPACT, MEDIUM, EXPANDED }

fun lucyWindowSizeFor(width: Dp): LucyWindowSize = when {
    width >= 840.dp -> LucyWindowSize.EXPANDED
    width >= 600.dp -> LucyWindowSize.MEDIUM
    else -> LucyWindowSize.COMPACT
}

val LocalLucyWindowSize = staticCompositionLocalOf { LucyWindowSize.COMPACT }

@Composable
fun ProvideLucyWindowSize(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        CompositionLocalProvider(
            LocalLucyWindowSize provides lucyWindowSizeFor(maxWidth),
            content = content,
        )
    }
}

/**
 * Centres readable content on large windows and adds breathing room at the edges
 * instead of stretching phone layouts across the full tablet width.
 */
@Composable
fun LucyResponsiveContent(
    modifier: Modifier = Modifier,
    maxContentWidth: Dp = 1200.dp,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val edgePadding = when {
            maxWidth >= 1200.dp -> 32.dp
            maxWidth >= 840.dp -> 24.dp
            else -> 0.dp
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = edgePadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(max = maxContentWidth)
                    .fillMaxWidth(),
            ) {
                content()
            }
        }
    }
}

/** Places two independent column flows side by side when the window is wide enough. */
@Composable
fun LucyAdaptiveTwoPane(
    modifier: Modifier = Modifier,
    breakpoint: Dp = 720.dp,
    horizontalGap: Dp = 24.dp,
    verticalGap: Dp = 24.dp,
    first: @Composable () -> Unit,
    second: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        if (maxWidth >= breakpoint) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(horizontalGap),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(verticalGap),
                ) { first() }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(verticalGap),
                ) { second() }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(verticalGap),
            ) {
                first()
                second()
            }
        }
    }
}
