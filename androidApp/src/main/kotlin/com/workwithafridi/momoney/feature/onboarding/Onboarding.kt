package com.workwithafridi.momoney.feature.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.workwithafridi.momoney.core.designsystem.theme.Motion
import kotlin.math.abs

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.workwithafridi.momoney.core.designsystem.component.IconBadge
import com.workwithafridi.momoney.core.designsystem.component.MoPrimaryButton
import com.workwithafridi.momoney.core.designsystem.component.MoTextButton
import com.workwithafridi.momoney.core.designsystem.component.Wordmark
import com.workwithafridi.momoney.core.designsystem.theme.MoMoneyTheme
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Radius
import com.workwithafridi.momoney.core.designsystem.theme.Spacing
import com.workwithafridi.momoney.core.di.appViewModel
import com.workwithafridi.momoney.domain.repository.SessionRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

private data class OnboardingPage(val icon: ImageVector, val title: String, val body: String)

private val pages = listOf(
    OnboardingPage(
        Icons.Rounded.Savings,
        "Start with \$10,000 in virtual cash",
        "Practice buying and selling Bitcoin without risking a cent. Your balances live only on this device.",
    ),
    OnboardingPage(
        Icons.Rounded.CandlestickChart,
        "Follow the market as it moves",
        "Candlestick charts in 1m, 5m, 15m and 1h intervals with a clear live, stale or offline status at all times.",
    ),
    OnboardingPage(
        Icons.Rounded.Shield,
        "Trade safely, learn honestly",
        "Orders fill instantly at the latest price, with no fees. Nothing here is real money or financial advice.",
    ),
)

sealed interface OnboardingAction {
    data object Finish : OnboardingAction
}

class OnboardingViewModel(private val session: SessionRepository) : ViewModel() {
    private val _finished = Channel<Unit>(Channel.CONFLATED)
    val finished = _finished.receiveAsFlow()

    fun onAction(action: OnboardingAction) {
        when (action) {
            OnboardingAction.Finish -> viewModelScope.launch {
                session.completeOnboarding()
                _finished.send(Unit)
            }
        }
    }
}

@Composable
fun OnboardingScreen(onFinished: () -> Unit) {
    val viewModel = appViewModel { c, _ -> OnboardingViewModel(c.sessionRepository) }
    LaunchedEffect(viewModel) { viewModel.finished.collect { onFinished() } }
    OnboardingContent(onFinish = { viewModel.onAction(OnboardingAction.Finish) })
}

@Composable
fun OnboardingContent(onFinish: () -> Unit) {
    val pagerState = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val isLast = pagerState.currentPage == pages.lastIndex
    val reduced = Motion.reduced
    val short = LocalConfiguration.current.screenHeightDp < 700
    Column(
        Modifier
            .fillMaxSize()
            .background(MoTheme.colors.background)
            .safeDrawingPadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = Spacing.screen, end = Spacing.sm, top = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Wordmark(Modifier.weight(1f))
            AnimatedVisibility(!isLast, enter = fadeIn(Motion.short()), exit = fadeOut(Motion.micro())) {
                MoTextButton("Skip", onFinish, color = MoTheme.colors.textSecondary)
            }
        }
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { index ->
            val page = pages[index]
            // Offset of this page from the settled position, read in the draw phase only.
            val offset = { (pagerState.currentPage - index) + pagerState.currentPageOffsetFraction }
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                OnboardingIllustration(
                    index,
                    page.icon,
                    Modifier.size(if (short) 168.dp else 220.dp).graphicsLayer {
                        if (reduced) return@graphicsLayer
                        val o = offset().coerceIn(-1f, 1f)
                        // Parallax: the illustration trails the text and settles with a slight scale.
                        translationX = o * size.width * 0.35f
                        val s = 1f - 0.12f * abs(o)
                        scaleX = s
                        scaleY = s
                        alpha = 1f - 0.5f * abs(o)
                    },
                )
                Spacer(Modifier.height(if (short) Spacing.xl else Spacing.xxxl))
                Text(
                    page.title,
                    style = MoTheme.type.headlineMedium,
                    color = MoTheme.colors.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 420.dp),
                )
                Spacer(Modifier.height(Spacing.md))
                Text(
                    page.body,
                    style = MoTheme.type.bodyLarge,
                    color = MoTheme.colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 420.dp),
                )
            }
        }
        PageIndicator(pagerState.currentPage, pages.size, Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(Spacing.xxl))
        MoPrimaryButton(
            text = if (isLast) "Get started" else "Next",
            onClick = {
                if (isLast) onFinish() else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screen)
                .widthIn(max = 480.dp),
        )
        Spacer(Modifier.height(Spacing.xl))
    }
}

/** A white module holding the page's mark, over soft canvas rings unique per page. */
@Composable
private fun OnboardingIllustration(index: Int, icon: ImageVector, modifier: Modifier = Modifier) {
    val colors = MoTheme.colors
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val rings = 3 + index
            for (i in 1..rings) {
                drawCircle(colors.primary.copy(alpha = 0.035f + 0.02f * (rings - i)), radius = size.minDimension / 2f * i / rings)
            }
        }
        Box(
            Modifier.fillMaxSize(0.55f).clip(Radius.xl).background(colors.surface),
            contentAlignment = Alignment.Center,
        ) {
            IconBadge(icon, tint = colors.onPrimary, background = colors.primary, size = 64.dp)
        }
    }
}

@Composable
private fun PageIndicator(current: Int, count: Int, modifier: Modifier = Modifier) {
    Row(
        modifier.semantics { contentDescription = "Page ${current + 1} of $count" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(count) { i ->
            val width by animateDpAsState(if (i == current) 24.dp else 8.dp, Motion.settle(), label = "dotWidth")
            val color by animateColorAsState(if (i == current) MoTheme.colors.primary else MoTheme.colors.outline, Motion.short(), label = "dotColor")
            Box(
                Modifier
                    .height(8.dp)
                    .width(width)
                    .clip(Radius.pill)
                    .background(color),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF101110)
@Composable
private fun OnboardingPreview() = MoMoneyTheme(darkTheme = true) { OnboardingContent(onFinish = {}) }
