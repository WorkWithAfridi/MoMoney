import SwiftUI

@main
struct MoMoneyApp: App {
    var body: some Scene {
        WindowGroup {
            // Follows the system appearance; DemoView's Studio tokens adapt to light and dark,
            // matching Android's default "System" theme.
            DemoView()
        }
    }
}
