package com.workwithafridi.momoney.feature.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.workwithafridi.momoney.core.designsystem.component.BrandMark
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Motion
import com.workwithafridi.momoney.core.designsystem.theme.Spacing
import com.workwithafridi.momoney.core.di.appViewModel
import com.workwithafridi.momoney.domain.repository.SessionRepository
import com.workwithafridi.momoney.domain.repository.TradingRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

enum class SplashDestination { Onboarding, SignIn, Main }

/** Restores the local session, holds the brand moment briefly, then routes. */
class SplashViewModel(
    private val session: SessionRepository,
    private val trading: TradingRepository,
    minimumDisplayMillis: Long = 900L,
) : ViewModel() {
    private val _destination = Channel<SplashDestination>(Channel.CONFLATED)
    val destination = _destination.receiveAsFlow()

    init {
        viewModelScope.launch {
            val state = session.session.first { it.isLoaded }
            trading.account.first { it.isLoaded } // database initialised (wallet exists)
            delay(minimumDisplayMillis)
            _destination.send(
                when {
                    state.isSignedIn -> SplashDestination.Main
                    state.onboardingCompleted -> SplashDestination.SignIn
                    else -> SplashDestination.Onboarding
                },
            )
        }
    }
}

@Composable
fun SplashScreen(onFinished: (SplashDestination) -> Unit) {
    val viewModel = appViewModel { c, _ -> SplashViewModel(c.sessionRepository, c.tradingRepository) }
    LaunchedEffect(viewModel) { viewModel.destination.collect(onFinished) }
    SplashContent()
}

/** Uses the current theme's canvas so it continues seamlessly from the (day/night) system splash. */
@Composable
fun SplashContent() {
    val colors = MoTheme.colors
    // Brand moment: the mark settles in, then the name rises. Routing never waits on it —
    // the ViewModel decides when to leave, and reduced motion shows the final frame at once.
    val reduced = Motion.reduced
    val mark = remember { Animatable(if (reduced) 1f else 0f) }
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (reduced) return@LaunchedEffect
        launch { mark.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow)) }
        delay(Motion.MICRO.toLong())
        progress.animateTo(1f, tween(Motion.LONG, easing = Motion.Emphasized))
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        Column(
            Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BrandMark(
                size = 72.dp,
                color = colors.primary,
                modifier = Modifier.graphicsLayer {
                    val m = mark.value
                    scaleX = 0.82f + 0.18f * m
                    scaleY = 0.82f + 0.18f * m
                    alpha = (m * 1.6f).coerceAtMost(1f)
                },
            )
            Spacer(Modifier.height(Spacing.xl))
            Column(
                Modifier.graphicsLayer {
                    alpha = progress.value
                    translationY = (1f - progress.value) * 16.dp.toPx()
                },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text("MoMoney", color = colors.textPrimary, style = MoTheme.type.displaySmall)
                Text("Real markets. Virtual money.", color = colors.textSecondary, style = MoTheme.type.bodyLarge)
            }
        }
        Text(
            "Paper trading simulator",
            color = colors.textTertiary,
            style = MoTheme.type.labelMedium,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = Spacing.xxxl)
                .graphicsLayer { alpha = progress.value },
        )
    }
}
