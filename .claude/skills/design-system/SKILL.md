---
name: design-system
description: Use when creating or styling any Android UI element, choosing colors, typography or spacing, or adding a reusable component or chart feature. Catalogs MoMoney's existing tokens and components to prevent duplicates.
---

# MoMoney design system (`androidApp/.../core/designsystem/`)

## Tokens (`theme/`)

- **Access:** `MoTheme.colors`, `MoTheme.type`, `MoTheme.numbers` (tabular figures for all amounts).
- **Spacing and shape:** `Spacing.{xxs,xs,sm,md,lg,xl,xxl,xxxl,huge,screen}` (screen padding 20dp), `Radius.{xs 8, sm 12, md 16, lg 22, xl 28, pill}` (`cardDp` 22, `sheetDp` 30), `Border.{hairline, emphasis}`, `IconSize.{xs,sm,md,lg,badge}`, `Elevation.{none,raised,overlay}`, `MinTouchTarget` (48dp).
- **"MoMoney Studio" palette (ADR-010):**
  - Light: canvas `#F3F4F2`, surface `#FFFFFF`, primary (ink) `#161616`.
  - Dark: canvas `#101110`, surface `#1C1E1C`, primary (paper) `#F2F4F1`.
  - Text-safe semantics (AA): `positive`, `negative`, `warning`. Graphic-only accents: `positiveAccent` (`#55C878` / `#70D991`), `negativeAccent` (`#E66C65` / `#F08A82`), `warningAccent`. Never put accents on text.
  - Assets: `bitcoin`, `cash`. Tonal fills: `surfaceElevated`, `surfaceHighlight`.
- **Typography (ADR-011):** Manrope for `display*`, `headline*`, `titleLarge` and `numbers.hero/large`; Inter for everything else. All `MoTheme.numbers` styles use tabular figures.
- **Motion (ADR-012):** `Motion.micro()/short()/medium()/long()/exit()/press()/settle()`, `Motion.orSnap(spec)`, `Motion.reduced`. Primitives in `motion/MotionPrimitives.kt`: `Modifier.pressScale`, `Modifier.entrance(index)`, `RollingText`, `animatedFraction`. Read animated values in `graphicsLayer`/`drawBehind`; respect reduced motion.
- **Theme switching** cross-fades the palette inside `MoMoneyTheme`; don't add per-screen theme animations.
- **Never** use literal colors or `MaterialTheme.colorScheme` directly in features. Add a token instead.

## Component catalog (`component/`, `chart/`). Reuse before creating.

| File | Components |
|---|---|
| Buttons.kt | `MoPrimaryButton` (ink pill; `MoButtonTone.Primary/Positive/Negative/Neutral`), `MoSecondaryButton` (tonal pill), `MoTextButton`, `MoIconButton` (round, 48dp target) |
| Surfaces.kt | `MoCard`, `SectionHeader`, `MoDivider`, `IconBadge`, `MoTag`, `KeyValueRow`, `ScreenColumnSpacer` |
| Financial.kt | `AmountText` (flash on change, `roll = true` for rolling digits), `PriceChangeIndicator`, `Trend`, `BalanceTile`, `AssetCard`, `AssetIcon`, `AllocationBar`, `StatItem` |
| Status.kt | `StatusTone`, `StatusDot`, `ConnectionIndicator`, `SimulatedBadge`, `StatusBanner` |
| States.kt | `Skeleton`, `EmptyState`, `ErrorState` |
| Selectors.kt | `SegmentedSelector` (`SegmentedStyle.Track` pill track / `Subtle` soft pill, sliding indicator), `PercentageSelector` |
| Keypad.kt | `NumericKeypad` (configurable `keyHeight`) |
| ListItems.kt | `TransactionListItem`, `SettingsGroup`, `SettingsRow`, `SettingsSwitchRow`, `RadioOptionRow` |
| Overlays.kt | `ConfirmationDialog`, `MoBottomSheet`, `MoSnackbarHost`, `SheetTitle` |
| AppBars.kt | `BrandMark`, `Wordmark`, `MoTopAppBar`, `MoDetailAppBar`, `ScreenTitle` |
| chart/CandleChart.kt | `CandleChart(ChartData, ChartMode.Compact/Expanded)`: OHLCV candles (mandatory; never replace with a line/area), dashed grid, right axis, last-price pill, crosshair + OHLC readout, volume, tap-scrub (compact) and long-press/pinch/pan (expanded), one-shot reveal per timeframe |
| chart/Sparkline.kt | `Sparkline` (supplementary trends only) |
| motion/MotionPrimitives.kt | `pressScale`, `entrance`, `RollingText`, `animatedFraction` |

Check the current list with `Grep "^fun [A-Z]" core/designsystem`.

## Adding or changing a component

1. **Confirm no existing component fits.** Prefer adding a parameter to an existing component over creating a sibling.
2. **Make it stateless:**
   - it takes a `modifier: Modifier = Modifier` as the first optional parameter;
   - it uses tokens only;
   - it supports light and dark themes, 48dp targets and semantics.
3. **Add a `@Preview`** in both themes.
4. **Financial text:**
   - Use `MoTheme.numbers`.
   - Signs use "−" from `MoneyFormat`.
   - Gains and losses use positive and negative colors **plus** an icon or sign, never color alone.
5. **Simulated or stale data** is always shown with a `SimulatedBadge` or `StatusBanner`.

## Brand

The mark is three candles forming an abstract "M" (`BrandMark`; launcher icon vectors in `res/drawable`). Keep the interface original, never a Binance look-alike.
