---
name: design-system
description: Use when creating or styling any Android UI element, choosing colors, typography or spacing, or adding a reusable component or chart feature. Catalogs MoMoney's existing tokens and components to prevent duplicates.
---

# MoMoney design system (`androidApp/.../core/designsystem/`)

## Tokens (`theme/`)

- **Access:** `MoTheme.colors`, `MoTheme.type`, `MoTheme.numbers` (tabular figures for all amounts).
- **Spacing and shape:** `Spacing.{xxs,xs,sm,md,lg,xl,xxl,xxxl,huge,screen}` (screen padding is 20dp), `Radius.*`, `Elevation`, `MinTouchTarget`, and `Motion` (`short()`, `medium()`, `long()`).
- **Midnight Terminal (dark) palette:**
  - Backgrounds: background `#0B0F14`, surface `#151C25`, elevated `#202B36`, divider `#293542`.
  - Status: primary/positive `#64E6B0`, negative `#F0707D`, warning `#F6BF61`.
  - Text: primary `#E6EDF5`, secondary `#A6B2C1`.
- **Light theme:** a mirrored palette, with `ThemePreference.isDark()` resolving the system option.
- **Never** use literal colors or `MaterialTheme.colorScheme` directly in features. Add a token instead.

## Component catalog (`component/`, `chart/`). Reuse before creating.

| File | Components |
|---|---|
| Buttons.kt | `MoPrimaryButton` (`MoButtonTone.Primary/Positive/Negative/Neutral`), `MoSecondaryButton`, `MoTextButton` |
| Surfaces.kt | `MoCard`, `SectionHeader`, `MoDivider`, `IconBadge`, `MoTag`, `KeyValueRow`, `ScreenColumnSpacer` |
| Financial.kt | `AmountText` (flash on change), `PriceChangeIndicator`, `Trend`, `BalanceTile`, `AssetCard`, `AssetIcon`, `AllocationBar`, `StatItem` |
| Status.kt | `StatusTone`, `StatusDot`, `ConnectionIndicator`, `SimulatedBadge`, `StatusBanner` |
| States.kt | `Skeleton`, `EmptyState`, `ErrorState` |
| Selectors.kt | `SegmentedSelector`, `PercentageSelector` |
| Keypad.kt | `NumericKeypad` (configurable `keyHeight`) |
| ListItems.kt | `TransactionListItem`, `SettingsGroup`, `SettingsRow`, `SettingsSwitchRow`, `RadioOptionRow` |
| Overlays.kt | `ConfirmationDialog`, `MoBottomSheet`, `MoSnackbarHost`, `SheetTitle` |
| AppBars.kt | `BrandMark`, `Wordmark`, `MoTopAppBar`, `MoDetailAppBar`, `ScreenTitle` |
| chart/CandleChart.kt | `CandleChart(ChartData, ChartMode.Compact/Expanded)` with axes, last-price tag, crosshair/OHLC, volume, and pinch/pan when expanded |
| chart/Sparkline.kt | `Sparkline` |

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
