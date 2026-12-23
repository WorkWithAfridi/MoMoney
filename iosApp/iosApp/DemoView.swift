import SwiftUI
import SharedLogic

/// MoMoney iOS demonstration: one native SwiftUI screen rendering a portfolio summary
/// computed by the shared Kotlin Multiplatform domain layer.
struct DemoView: View {
    @StateObject private var viewModel = DemoViewModel()
    @Environment(\.dynamicTypeSize) private var typeSize
    /// Hero figure scales with Dynamic Type so it stays the largest text on the card.
    @ScaledMetric(relativeTo: .largeTitle) private var heroSize: CGFloat = 40

    /// At accessibility text sizes, rows stack vertically so figures never break mid-number.
    private var rowLayout: AnyLayout {
        typeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: 4))
            : AnyLayout(HStackLayout(spacing: 12))
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                header
                Picker("Scenario", selection: $viewModel.scenario) {
                    ForEach(DemoViewModel.Scenario.allCases) { Text($0.title).tag($0) }
                }
                .pickerStyle(.segmented)

                totalCard
                allocationCard
                walletsCard
                if !viewModel.summary.recentActivity.isEmpty { activityCard }

                Label(viewModel.summary.dataNote, systemImage: "flask")
                    .font(.footnote)
                    .foregroundStyle(Theme.warning)
                Text("Computed by the shared Kotlin PortfolioCalculator — no financial logic is duplicated in Swift.")
                    .font(.footnote)
                    .foregroundStyle(Theme.textTertiary)
            }
            .padding(20)
            // Scenario switches roll the figures (numericText) and ease card sizes together.
            .animation(.easeInOut(duration: 0.3), value: viewModel.scenario)
        }
        .background(Theme.background.ignoresSafeArea())
    }

    private var header: some View {
        HStack(spacing: 10) {
            BrandMark().frame(width: 26, height: 26)
            Text("MoMoney").font(.title2.weight(.heavy)).foregroundStyle(Theme.textPrimary)
                .lineLimit(1)
            Spacer()
            Text("KMP demo")
                .font(.caption.weight(.semibold))
                .lineLimit(1)
                .padding(.horizontal, 12).padding(.vertical, 6)
                .background(Theme.surface, in: Capsule())
                .foregroundStyle(Theme.textSecondary)
        }
        // The wordmark and badge are branding, not content: cap their growth so the
        // logo never wraps mid-word at accessibility sizes.
        .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
    }

    private var totalCard: some View {
        let s = viewModel.summary
        return Card {
            Text("Total portfolio value").font(.subheadline).foregroundStyle(Theme.textSecondary)
            Text(s.totalValue)
                .font(.system(size: heroSize, weight: .bold)).monospacedDigit()
                .foregroundStyle(Theme.textPrimary)
                .lineLimit(1).minimumScaleFactor(0.5)
                .contentTransition(.numericText())
            pnlBadge(s)
            Text("BTC marked at \(s.markPrice) · \(s.tradeCount) trades")
                .font(.footnote).foregroundStyle(Theme.textSecondary)
        }
    }

    private var allocationCard: some View {
        let s = viewModel.summary
        return Card {
            Text("Allocation").font(.headline).foregroundStyle(Theme.textPrimary)
            GeometryReader { geo in
                let btcWidth = geo.size.width * CGFloat(s.btcAllocationFraction)
                HStack(spacing: s.btcAllocationFraction > 0 && s.btcAllocationFraction < 1 ? 3 : 0) {
                    Capsule().fill(Theme.bitcoin).frame(width: btcWidth)
                    Capsule().fill(Theme.cash)
                }
            }
            .frame(height: 12)
            HStack(spacing: 20) {
                legend(color: Theme.bitcoin, label: "Bitcoin", value: s.btcAllocationLabel)
                legend(color: Theme.cash, label: "Cash", value: s.usdAllocationLabel)
            }
        }
    }

    private var walletsCard: some View {
        let s = viewModel.summary
        return Card {
            Text("Wallets").font(.headline).foregroundStyle(Theme.textPrimary)
            walletRow(symbol: "bitcoinsign.circle.fill", tint: Theme.bitcoin, name: "Bitcoin", detail: s.btcBalance, value: s.btcValue)
            Divider().overlay(Theme.divider)
            walletRow(symbol: "dollarsign.circle.fill", tint: Theme.textSecondary, name: "US Dollar", detail: "Virtual cash", value: s.usdBalance)
        }
    }

    private var activityCard: some View {
        Card {
            Text("Recent activity").font(.headline).foregroundStyle(Theme.textPrimary)
            ForEach(Array(viewModel.summary.recentActivity.enumerated()), id: \.offset) { _, line in
                rowLayout {
                    HStack(spacing: 12) {
                        Image(systemName: line.isBuy ? "arrow.down.left" : "arrow.up.right")
                            .foregroundStyle(line.isBuy ? Theme.positive : Theme.negative)
                            .frame(width: 32, height: 32)
                            .background((line.isBuy ? Theme.positive : Theme.negative).opacity(0.14), in: Circle())
                        VStack(alignment: .leading) {
                            Text(line.title).foregroundStyle(Theme.textPrimary)
                            Text(line.detail).font(.footnote).monospacedDigit().foregroundStyle(Theme.textSecondary)
                        }
                    }
                    if !typeSize.isAccessibilitySize { Spacer(minLength: 8) }
                    Text(line.amount).monospacedDigit().foregroundStyle(Theme.textPrimary)
                        .lineLimit(1).minimumScaleFactor(0.6)
                }
                .accessibilityElement(children: .combine)
            }
        }
    }

    private func pnlBadge(_ s: PortfolioSummaryItem) -> some View {
        let tint = s.isPnlFlat ? Theme.textSecondary : (s.isPnlNegative ? Theme.negative : Theme.positive)
        let arrow = s.isPnlFlat ? "minus" : (s.isPnlNegative ? "arrow.down.right" : "arrow.up.right")
        let stacked = typeSize.isAccessibilitySize
        let layout = stacked
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: 2))
            : AnyLayout(HStackLayout(spacing: 6))
        return layout {
            HStack(spacing: 6) {
                Image(systemName: arrow)
                Text(s.totalPnl).monospacedDigit().lineLimit(1).minimumScaleFactor(0.6)
            }
            Text(s.totalPnlPercent).monospacedDigit().lineLimit(1)
            Text("all time").foregroundStyle(Theme.textTertiary).lineLimit(1)
        }
        .font(.subheadline.weight(.semibold))
        .foregroundStyle(tint)
        .padding(.horizontal, stacked ? 14 : 10).padding(.vertical, stacked ? 10 : 6)
        // A capsule only reads as a pill on one line; stacked content gets a rounded rect.
        .background(tint.opacity(0.12), in: RoundedRectangle(cornerRadius: stacked ? 16 : 100, style: .continuous))
        .accessibilityElement(children: .combine)
    }

    private func legend(color: Color, label: String, value: String) -> some View {
        HStack(spacing: 6) {
            Circle().fill(color).frame(width: 8, height: 8)
            Text(label).foregroundStyle(Theme.textSecondary)
            Text(value).monospacedDigit().foregroundStyle(Theme.textPrimary)
        }
        .font(.footnote)
    }

    private func walletRow(symbol: String, tint: Color, name: String, detail: String, value: String) -> some View {
        rowLayout {
            HStack(spacing: 12) {
                Image(systemName: symbol).font(.title).foregroundStyle(tint)
                VStack(alignment: .leading, spacing: 2) {
                    Text(name).font(.subheadline.weight(.semibold)).foregroundStyle(Theme.textPrimary)
                    Text(detail).font(.footnote).monospacedDigit().foregroundStyle(Theme.textSecondary)
                        .lineLimit(1).minimumScaleFactor(0.6)
                }
            }
            if !typeSize.isAccessibilitySize { Spacer(minLength: 8) }
            Text(value).monospacedDigit().foregroundStyle(Theme.textPrimary)
                .lineLimit(1).minimumScaleFactor(0.6)
        }
        .accessibilityElement(children: .combine)
    }
}

/// "MoMoney Studio" tokens mirrored from the Android design system (Color.kt). Each token
/// adapts to light/dark; green/red text variants meet WCAG AA on the canvas and cards.
enum Theme {
    static let background = adaptive(0xF3F4F2, 0x101110)
    static let surface = adaptive(0xFFFFFF, 0x1C1E1C)
    static let surfaceElevated = adaptive(0xEDEEEB, 0x252825)
    static let primary = adaptive(0x161616, 0xF2F4F1)
    static let onPrimary = adaptive(0xFFFFFF, 0x101110)
    static let positive = adaptive(0x1A7F45, 0x70D991)
    static let positiveAccent = adaptive(0x55C878, 0x70D991)
    static let negative = adaptive(0xC23B34, 0xF08A82)
    static let warning = adaptive(0x946200, 0xE8B04F)
    static let textPrimary = adaptive(0x161616, 0xF2F4F1)
    static let textSecondary = adaptive(0x5D615C, 0xA9ADA8)
    static let textTertiary = adaptive(0x6B6F6A, 0x878B86)
    static let divider = adaptive(0xE8E9E6, 0x2A2D2A)
    static let bitcoin = adaptive(0xF5A524, 0xF5A524)
    static let cash = adaptive(0x8FA39A, 0x7F948B)

    private static func adaptive(_ light: UInt32, _ dark: UInt32) -> Color {
        Color(UIColor { $0.userInterfaceStyle == .dark ? rgb(dark) : rgb(light) })
    }

    private static func rgb(_ hex: UInt32) -> UIColor {
        UIColor(
            red: CGFloat((hex >> 16) & 0xFF) / 255,
            green: CGFloat((hex >> 8) & 0xFF) / 255,
            blue: CGFloat(hex & 0xFF) / 255,
            alpha: 1
        )
    }
}

private struct Card<Content: View>: View {
    @ViewBuilder var content: Content
    var body: some View {
        VStack(alignment: .leading, spacing: 12) { content }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(20)
            .background(Theme.surface, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
    }
}

/// The MoMoney mark: three candles forming an abstract "M".
private struct BrandMark: View {
    var body: some View {
        GeometryReader { geo in
            let w = geo.size.width, h = geo.size.height
            let barW = w * 0.22, gap = (w - barW * 3) / 2
            let bodies: [(CGFloat, CGFloat)] = [(0.18, 0.92), (0.34, 0.70), (0.08, 0.92)]
            ForEach(0..<3, id: \.self) { i in
                RoundedRectangle(cornerRadius: barW * 0.32)
                    .fill(i == 1 ? Theme.positiveAccent : Theme.primary)
                    .frame(width: barW, height: h * (bodies[i].1 - bodies[i].0))
                    .position(x: CGFloat(i) * (barW + gap) + barW / 2, y: h * (bodies[i].0 + bodies[i].1) / 2)
            }
        }
        .accessibilityLabel("MoMoney")
    }
}

#Preview("Light") {
    DemoView().preferredColorScheme(.light)
}

#Preview("Dark") {
    DemoView().preferredColorScheme(.dark)
}
