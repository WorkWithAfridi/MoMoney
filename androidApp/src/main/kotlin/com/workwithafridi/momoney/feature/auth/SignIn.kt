package com.workwithafridi.momoney.feature.auth

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clip
import com.workwithafridi.momoney.core.designsystem.theme.windowHeightDp
import com.workwithafridi.momoney.core.designsystem.motion.entrance
import com.workwithafridi.momoney.core.designsystem.theme.IconSize
import com.workwithafridi.momoney.core.designsystem.theme.Radius

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.workwithafridi.momoney.core.designsystem.component.BrandMark
import com.workwithafridi.momoney.core.designsystem.component.MoCard
import com.workwithafridi.momoney.core.designsystem.component.MoPrimaryButton
import com.workwithafridi.momoney.core.designsystem.component.MoTag
import com.workwithafridi.momoney.core.designsystem.theme.MoMoneyTheme
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Spacing
import com.workwithafridi.momoney.core.di.appViewModel
import com.workwithafridi.momoney.core.format.MoneyFormat
import com.workwithafridi.momoney.domain.repository.SessionRepository
import com.workwithafridi.momoney.domain.repository.TradingRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class SignInUiState(
    val isSigningIn: Boolean = false,
    val isReturning: Boolean = false,
    val balanceSummary: String = "",
)

sealed interface SignInAction {
    data object ContinueWithDemo : SignInAction
}

class SignInViewModel(
    private val session: SessionRepository,
    trading: TradingRepository,
) : ViewModel() {
    private val signingIn = MutableStateFlow(false)
    private val _signedIn = Channel<Unit>(Channel.CONFLATED)
    val signedIn = _signedIn.receiveAsFlow()

    val state: StateFlow<SignInUiState> = combine(signingIn, session.session, trading.account) { busy, s, account ->
        SignInUiState(
            isSigningIn = busy,
            isReturning = s.accountCreatedAtMillis != null,
            balanceSummary = "${MoneyFormat.usd(account.wallet.usd)} · ${MoneyFormat.btc(account.wallet.btc, decimals = 4)}",
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SignInUiState())

    fun onAction(action: SignInAction) {
        when (action) {
            SignInAction.ContinueWithDemo -> {
                if (signingIn.value) return
                viewModelScope.launch {
                    signingIn.value = true
                    delay(450) // brief local "session restore" so the transition reads as an action
                    session.signInWithDemoAccount()
                    _signedIn.send(Unit)
                }
            }
        }
    }
}

@Composable
fun SignInScreen(onSignedIn: () -> Unit) {
    val viewModel = appViewModel { c, _ -> SignInViewModel(c.sessionRepository, c.tradingRepository) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.signedIn.collect { onSignedIn() } }
    SignInContent(state, viewModel::onAction)
}

@Composable
fun SignInContent(state: SignInUiState, onAction: (SignInAction) -> Unit) {
    // The action stays pinned; only the introduction scrolls, so large fonts or short
    // screens never push "Continue" off-screen.
    val short = windowHeightDp() < 700
    Column(
        Modifier
            .fillMaxSize()
            .background(MoTheme.colors.background)
            .safeDrawingPadding()
            .padding(horizontal = Spacing.screen),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(
        Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Spacer(Modifier.height(if (short) Spacing.xl else Spacing.huge))
        BrandMark(size = 56.dp, modifier = Modifier.entrance(0))
        Spacer(Modifier.height(Spacing.xl))
        Text(
            if (state.isReturning) "Welcome back" else "Welcome to MoMoney",
            style = MoTheme.type.headlineMedium,
            color = MoTheme.colors.textPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.entrance(1),
        )
        Spacer(Modifier.height(Spacing.sm))
        Text(
            "Real markets. Virtual money.",
            style = MoTheme.type.bodyLarge,
            color = MoTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.entrance(1),
        )
        Spacer(Modifier.height(if (short) Spacing.xl else Spacing.xxxl))

        MoCard(Modifier.fillMaxWidth().widthIn(max = 480.dp).entrance(2)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Demo account", style = MoTheme.type.titleMedium, color = MoTheme.colors.textPrimary, modifier = Modifier.weight(1f))
                MoTag("Local only", MoTheme.colors.textSecondary, MoTheme.colors.surfaceElevated)
            }
            Spacer(Modifier.height(Spacing.xs))
            Text(state.balanceSummary, style = MoTheme.numbers.body, color = MoTheme.colors.textSecondary)
            Spacer(Modifier.height(Spacing.lg))
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Benefit(Icons.Rounded.Bolt, "One tap, no sign-up or password")
                Benefit(Icons.Rounded.PhoneAndroid, "Wallet and history stay on this device")
                Benefit(Icons.Rounded.Lock, "No real funds, cards or exchange accounts")
            }
        }
        Spacer(Modifier.height(Spacing.lg))
      }
        Spacer(Modifier.height(Spacing.md))
        MoPrimaryButton(
            text = if (state.isReturning) "Continue to demo account" else "Continue with Demo Account",
            onClick = { onAction(SignInAction.ContinueWithDemo) },
            loading = state.isSigningIn,
            modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp),
        )
        Spacer(Modifier.height(Spacing.md))
        Text(
            "This is a local demo session, not a real account. Your wallet and trades never leave this device.",
            style = MoTheme.type.bodySmall,
            color = MoTheme.colors.textTertiary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(if (short) Spacing.md else Spacing.xl))
    }
}

@Composable
private fun Benefit(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(36.dp).clip(Radius.sm).background(MoTheme.colors.surfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MoTheme.colors.textPrimary, modifier = Modifier.size(IconSize.sm))
        }
        Spacer(Modifier.width(Spacing.md))
        Text(text, style = MoTheme.type.bodyMedium, color = MoTheme.colors.textPrimary)
    }
}

@Preview(showBackground = true)
@Composable
private fun SignInPreviewLight() = MoMoneyTheme(darkTheme = false) {
    SignInContent(SignInUiState(balanceSummary = "\$10,000.00 · 0.0000 BTC"), {})
}

@Preview(showBackground = true, backgroundColor = 0xFF101110)
@Composable
private fun SignInPreviewDark() = MoMoneyTheme(darkTheme = true) {
    SignInContent(SignInUiState(isReturning = true, balanceSummary = "\$8,412.20 · 0.0432 BTC"), {})
}
