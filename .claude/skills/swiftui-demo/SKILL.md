---
name: swiftui-demo
description: Use when working on the iOS demo in iosApp (SwiftUI views, view model, Kotlin framework interop, Xcode build). The demo is one screen that consumes shared Kotlin logic with no Swift-side financial math.
---

# Native SwiftUI demo

## Scope (spec §3; do not expand without instruction)

- One native screen: `iosApp/iosApp/DemoView.swift`.
- It is fed by `DemoViewModel.swift` (`ObservableObject`, `@MainActor`), which calls `PortfolioDemoFacade` from `import SharedLogic`.
- No auth, trading flows, charts or networking. It must never block Android delivery.

## Rules

- **Swift only presents.**
  - All numbers come preformatted from Kotlin.
  - `btcAllocationFraction` (a `Double`) is used only for bar widths.
  - If you need a new value, add it to the Kotlin facade (`sharedLogic/.../demo/`) and test it in `commonTest`.
- **Theme:** mirror the MoMoney Studio tokens (adaptive light/dark) in the `Theme` enum in `DemoView.swift`; don't invent colors. Use SF Symbols and `.monospacedDigit()` for figures.
- **Project files:** the Xcode project uses synchronized folders (objectVersion 77), so new `.swift` files in `iosApp/iosApp/` are included automatically. Don't hand-edit `project.pbxproj`.
- **Kotlin interop:**
  - Companion constants: `PortfolioDemoFacade.companion.SAMPLE`.
  - Kotlin `List` becomes a Swift array; a Kotlin `Boolean` property `isX` stays `isX`.

## Build and verify (macOS only)

1. Open `iosApp/iosApp.xcodeproj` and select an iOS Simulator (arm64). Build and run.
   - The "Compile Kotlin Framework" phase runs `./gradlew :sharedLogic:embedAndSignAppleFrameworkForXcode`.
2. CLI alternative:
   ```bash
   xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -destination 'platform=iOS Simulator,name=iPhone 17' build
   ```
3. Check both scenarios (Sample, New account) and confirm the values match the Android Portfolio for the same fixtures.

On Windows or Linux you cannot compile iOS. Report it as **unverified**.
