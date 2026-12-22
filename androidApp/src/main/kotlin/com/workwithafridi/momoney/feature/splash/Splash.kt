package com.workwithafridi.momoney.feature.splash

import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.workwithafridi.momoney.core.designsystem.component.BrandMark
import com.workwithafridi.momoney.core.designsystem.theme.DarkMoMoneyColors
import com.workwithafridi.momoney.core.designsystem.theme.Motion
import com.workwithafridi.momoney.core.designsystem.theme.Spacing
import com.workwithafridi.momoney.core.di.appViewModel
import com.workwithafridi.momoney.domain.repository.SessionRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

enum class SplashDestination { Onboarding, SignIn, Main }

/** Restores the local session, holds the brand moment briefly, then routes. */
class SplashViewModel(private val session: SessionRepository, minimumDisplayMillis: Long = 900L) : ViewModel() {
    private val _destination = Channel<SplashDestination>(Channel.CONFLATED)
    val destination = _destination.receiveAsFlow()

    init {
        viewModelScope.launch {
            val state = session.session.first { it.isLoaded }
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
    val viewModel = appViewModel { c, _ -> SplashViewModel(c.sessionRepository) }
    LaunchedEffect(viewModel) { viewModel.destination.collect(onFinished) }
    SplashContent()
}

/** Always uses the dark brand palette so it continues seamlessly from the system splash. */
@Composable
fun SplashContent() {
    val colors = DarkMoMoneyColors
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(Motion.LONG + 200, easing = Motion.Emphasized)) }
    Box(
        Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        Column(
            Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BrandMark(size = 72.dp, color = colors.primary)
            Spacer(Modifier.height(Spacing.xl))
            Column(
                Modifier
                    .alpha(progress.value)
                    .graphicsLayer { translationY = (1f - progress.value) * 24f },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text("MoMoney", color = colors.textPrimary, fontSize = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.03).em)
                Text("Real markets. Virtual money.", color = colors.textSecondary, fontSize = 15.sp)
            }
        }
        Text(
            "Paper trading simulator",
            color = colors.textTertiary,
            fontSize = 12.sp,
            letterSpacing = 0.08.em,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = Spacing.xxxl)
                .alpha(progress.value),
        )
    }
}
