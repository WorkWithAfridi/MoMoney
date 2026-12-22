import SwiftUI
import SharedLogic

/// MoMoney iOS demonstration: one native SwiftUI screen rendering a portfolio summary
/// computed by the shared Kotlin Multiplatform domain layer.
struct DemoView: View {
    @StateObject private var viewModel = DemoViewModel()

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
        }
        .background(Theme.background.ignoresSafeArea())
    }

    private var header: some View {
        HStack(spacing: 10) {
            BrandMark().frame(width: 26, height: 26)
            Text("MoMoney").font(.title2.bold()).foregroundStyle(Theme.textPrimary)
            Spacer()
            Text("KMP DEMO")
                .font(.caption2.weight(.semibold)).tracking(1)
                .padding(.horizontal, 10).padding(.vertical, 5)
                .background(Theme.primary.opacity(0.14), in: Capsule())
                .foregroundStyle(Theme.primary)
        }
    }

    private var totalCard: some View {
        let s = viewModel.summary
        return Card {
            Text("Total portfolio value").font(.subheadline).foregroundStyle(Theme.textSecondary)
            Text(s.totalValue)
                .font(.system(size: 40, weight: .semibold)).monospacedDigit()
                .foregroundStyle(Theme.textPrimary)
                .contentTransition(.numericText())
            HStack(spacing: 6) {
                Image(systemName: s.isPnlNegative ? "arrow.down.right" : "arrow.up.right")
                Text("\(s.totalPnl)  \(s.totalPnlPercent)").monospacedDigit()
                Text("all time").foregroundStyle(Theme.textTertiary)
            }
            .font(.subheadline.weight(.medium))
            .foregroundStyle(s.isPnlNegative ? Theme.negative : Theme.positive)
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
                    Capsule().fill(Theme.primary)
                }
            }
            .frame(height: 10)
            HStack(spacing: 20) {
                legend(color: Theme.bitcoin, label: "Bitcoin", value: s.btcAllocationLabel)
                legend(color: Theme.primary, label: "Cash (USD)", value: s.usdAllocationLabel)
            }
        }
    }

    private var walletsCard: some View {
        let s = viewModel.summary
        return Card {
            Text("Wallets").font(.headline).foregroundStyle(Theme.textPrimary)
            walletRow(symbol: "bitcoinsign.circle.fill", tint: Theme.bitcoin, name: "Bitcoin", detail: s.btcBalance, value: s.btcValue)
            Divider().overlay(Theme.divider)
            walletRow(symbol: "dollarsign.circle.fill", tint: Theme.primary, name: "US Dollar", detail: "Virtual cash", value: s.usdBalance)
        }
    }

    private var activityCard: some View {
        Card {
            Text("Recent activity").font(.headline).foregroundStyle(Theme.textPrimary)
            ForEach(Array(viewModel.summary.recentActivity.enumerated()), id: \.offset) { _, line in
                HStack {
                    Image(systemName: line.isBuy ? "arrow.down" : "arrow.up")
                        .foregroundStyle(line.isBuy ? Theme.positive : Theme.negative)
                        .frame(width: 32, height: 32)
                        .background((line.isBuy ? Theme.positive : Theme.negative).opacity(0.14), in: Circle())
                    VStack(alignment: .leading) {
                        Text(line.title).foregroundStyle(Theme.textPrimary)
                        Text(line.detail).font(.footnote).foregroundStyle(Theme.textSecondary)
                    }
                    Spacer()
                    Text(line.amount).monospacedDigit().foregroundStyle(Theme.textPrimary)
                }
            }
        }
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
        HStack(spacing: 12) {
            Image(systemName: symbol).font(.title).foregroundStyle(tint)
            VStack(alignment: .leading, spacing: 2) {
                Text(name).font(.subheadline.weight(.semibold)).foregroundStyle(Theme.textPrimary)
                Text(detail).font(.footnote).monospacedDigit().foregroundStyle(Theme.textSecondary)
            }
            Spacer()
            Text(value).monospacedDigit().foregroundStyle(Theme.textPrimary)
        }
        .accessibilityElement(children: .combine)
    }
}

/// "Midnight Terminal" tokens mirrored from the Android design system.
enum Theme {
    static let background = Color(red: 0x0B / 255, green: 0x0F / 255, blue: 0x14 / 255)
    static let surface = Color(red: 0x15 / 255, green: 0x1C / 255, blue: 0x25 / 255)
    static let primary = Color(red: 0x64 / 255, green: 0xE6 / 255, blue: 0xB0 / 255)
    static let positive = primary
    static let negative = Color(red: 0xF0 / 255, green: 0x70 / 255, blue: 0x7D / 255)
    static let warning = Color(red: 0xF6 / 255, green: 0xBF / 255, blue: 0x61 / 255)
    static let textPrimary = Color(red: 0xE6 / 255, green: 0xED / 255, blue: 0xF5 / 255)
    static let textSecondary = Color(red: 0xA6 / 255, green: 0xB2 / 255, blue: 0xC1 / 255)
    static let textTertiary = Color(red: 0x6F / 255, green: 0x7C / 255, blue: 0x8C / 255)
    static let divider = Color(red: 0x29 / 255, green: 0x35 / 255, blue: 0x42 / 255)
    static let bitcoin = Color(red: 0xF7 / 255, green: 0xA9 / 255, blue: 0x3B / 255)
}

private struct Card<Content: View>: View {
    @ViewBuilder var content: Content
    var body: some View {
        VStack(alignment: .leading, spacing: 12) { content }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(16)
            .background(Theme.surface, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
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
                    .fill(Theme.primary)
                    .frame(width: barW, height: h * (bodies[i].1 - bodies[i].0))
                    .position(x: CGFloat(i) * (barW + gap) + barW / 2, y: h * (bodies[i].0 + bodies[i].1) / 2)
            }
        }
        .accessibilityLabel("MoMoney")
    }
}

#Preview {
    DemoView().preferredColorScheme(.dark)
}
