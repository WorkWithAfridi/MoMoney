# Third-party notices

## Fonts (bundled in `androidApp/src/main/res/font/`)

| Font | Use | License | Source |
|---|---|---|---|
| **Manrope** | Display, headings, hero balances | SIL Open Font License 1.1, © 2018 The Manrope Project Authors | <https://github.com/googlefonts/manrope> (via google/fonts) |
| **Inter** | Body, labels, buttons, financial figures | SIL Open Font License 1.1, © 2020 The Inter Project Authors | <https://github.com/rsms/inter> (via google/fonts) |

Both files are **modified versions**:
- subset to Latin, Latin-1, general punctuation, currency, arrows and math symbols;
- Inter's `opsz` axis is pinned at 14. The `wght` axis and all OpenType features (including `tnum`) are kept.

Neither license declares a Reserved Font Name. The full license texts ship with the app in `androidApp/src/main/assets/licenses/` and are referenced from **Profile → About**.

The fonts are bundled, not sold separately, as the OFL permits.
