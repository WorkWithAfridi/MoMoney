---
name: compose-ui
description: Use when building or modifying Android screens, sheets, dialogs, navigation or ViewModel-to-UI wiring in androidApp. Covers the screen pattern, state collection, navigation and on-device verification.
---

# Native Jetpack Compose UI

## Feature pattern (copy from `feature/market/` or `feature/activity/`)

```kotlin
@Composable fun rememberXViewModel(): XViewModel = appViewModel { c, saved -> XViewModel(c.someUseCase, saved) }

@Composable fun XScreen(onNavigate: …, viewModel: XViewModel = rememberXViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    XContent(state, viewModel::onAction, onNavigate)
}

@Composable fun XContent(state: XUiState, onAction: (XAction) -> Unit, …)  // stateless, previewable
```

- **UI state:** an `@Immutable data class XUiState` holding preformatted strings, built in the ViewModel with `MoneyFormat` and `DateFormats`.
- **Actions:** `sealed interface XAction` passed to a single `onAction`.
- **Process death:** persist user input and selections in `SavedStateHandle` (see `TradeViewModel`, `MarketViewModel`).
- **Previews:** add `@Preview` for `XContent` in dark and light themes, using `DemoFixtures`-based state.

## Navigation (`core/navigation/`)

- Routes are `@Serializable` objects or classes in `Routes.kt`. Register them in `MoMoneyApp.kt`:
  - tabs go inside `navigation<MainGraph>`;
  - pushed screens use `detail<T>`.
- Read arguments with `savedStateHandle.toRoute<T>()`.
- **Tab switching:** use `navigateToTab`, which pops to `MarketRoute` while saving and restoring state.
- **Leaving auth flows:** pop inclusively so Back never loops.
- **Trade entry:** a sheet (`TradeSheetHost`), not a route.

## Rules

- **Design system only:**
  - Use the components and tokens from the `design-system` skill.
  - No `MaterialTheme.colorScheme` hex literals or ad-hoc `.dp` spacing in features.
  - Need a new pattern? Add it to `core/designsystem` first.
- **Every data screen handles** loading (`Skeleton`), empty (`EmptyState`), error (`ErrorState` with retry), stale/offline (`StatusBanner`) and disabled-trading states.
- **No business logic in composables:** no money math, validation or formatting. ViewModels call use cases.
- **Accessibility:**
  - 48dp minimum targets;
  - a `contentDescription` on icon-only controls;
  - `semantics(mergeDescendants)` on composite rows;
  - `liveRegion` for changing amounts and errors.
- **Adaptive layout:**
  - Content width is capped (≤720dp) on tablets.
  - Sheets must fit 360×640dp; use `LocalConfiguration.screenHeightDp` tiers as in `TradeSheet.kt`.
- **Haptics:** use `rememberAppHaptics()` (`core/ui/Haptics.kt`: `tick`/`confirm`/`reject`). It already respects the `hapticsEnabled` preference.

## Verify on the emulator

```bash
./gradlew :androidApp:installDebug
adb shell am start -n com.workwithafridi.momoney/.MainActivity
adb exec-out screencap -p > "$SCRATCHPAD/shot.png"            # then view it
adb shell uiautomator dump /sdcard/ui.xml && adb shell cat /sdcard/ui.xml   # find text/bounds
adb shell input tap X Y
adb shell wm size 720x1280 && adb shell wm density 320          # small phone; `wm size reset` / `wm density reset` after
adb logcat -b crash -d                                          # must be empty
```

Reinstalling clears in-memory state, so onboarding shows again. Use **Profile → Diagnostics** to switch feed scenarios and load the sample portfolio.
