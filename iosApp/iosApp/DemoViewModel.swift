import Foundation
import SharedLogic

/// Bridges the shared Kotlin `PortfolioDemoFacade` to SwiftUI.
/// All portfolio arithmetic and formatting happen in Kotlin (commonMain); Swift only presents.
@MainActor
final class DemoViewModel: ObservableObject {
    enum Scenario: String, CaseIterable, Identifiable {
        case sample
        case fresh

        var id: String { rawValue }
        var title: String { self == .sample ? "Sample portfolio" : "New account" }
        var kotlinKey: String {
            self == .sample ? PortfolioDemoFacade.companion.SAMPLE : PortfolioDemoFacade.companion.FRESH
        }
    }

    @Published var scenario: Scenario = .sample {
        didSet { load() }
    }
    @Published private(set) var summary: PortfolioSummaryItem

    private let facade = PortfolioDemoFacade()

    init() {
        summary = facade.summary(scenario: Scenario.sample.kotlinKey)
    }

    func load() {
        summary = facade.summary(scenario: scenario.kotlinKey)
    }
}
