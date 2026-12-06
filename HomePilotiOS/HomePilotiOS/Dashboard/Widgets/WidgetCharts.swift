import Charts
import SwiftUI
import shared

/// The last 24 hours as a soft line. Axis-free for Wide and Large widgets; with labels for Hero.
struct WidgetSparkline: View {
    let history: WidgetHistory?
    let tint: Color
    let palette: WidgetPalette
    var showsAxes = false
    var unit: String = ""

    private var points: [Double] { history?.points.map(\.doubleValue) ?? [] }

    var body: some View {
        if points.count < 2 {
            // Loading, or nothing numeric recorded: a quiet baseline instead of an empty gap.
            Capsule()
                .fill(palette.track)
                .frame(height: 3)
                .frame(maxHeight: .infinity)
                .accessibilityHidden(true)
        } else {
            chart
                .accessibilityElement()
                .accessibilityLabel("Last 24 hours")
                .accessibilityValue(summary)
        }
    }

    private var chart: some View {
        let low = points.min() ?? 0
        let high = points.max() ?? 1
        let padding = max((high - low) * 0.15, 0.2)
        return Chart {
            ForEach(Array(points.enumerated()), id: \.offset) { index, value in
                AreaMark(
                    x: .value("Time", index),
                    yStart: .value("Base", low - padding),
                    yEnd: .value("Value", value)
                )
                .interpolationMethod(.monotone)
                .foregroundStyle(
                    LinearGradient(colors: [tint.opacity(0.35), tint.opacity(0.02)], startPoint: .top, endPoint: .bottom)
                )
                LineMark(x: .value("Time", index), y: .value("Value", value))
                    .interpolationMethod(.monotone)
                    .lineStyle(StrokeStyle(lineWidth: 2, lineCap: .round))
                    .foregroundStyle(tint)
            }
        }
        .chartYScale(domain: (low - padding)...(high + padding))
        .chartXScale(domain: 0...(points.count - 1))
        .chartXAxis {
            if showsAxes {
                AxisMarks(values: [0]) { _ in
                    AxisValueLabel(anchor: .topLeading) { axisLabel("24 h") }
                }
                AxisMarks(values: [(points.count - 1) / 2]) { _ in
                    AxisValueLabel(anchor: .top) { axisLabel("12 h") }
                }
                AxisMarks(values: [points.count - 1]) { _ in
                    AxisValueLabel(anchor: .topTrailing) { axisLabel("Now") }
                }
            }
        }
        .chartYAxis {
            if showsAxes {
                AxisMarks(position: .trailing, values: [low, high]) { value in
                    AxisGridLine().foregroundStyle(palette.track)
                    AxisValueLabel {
                        Text("\((value.as(Double.self) ?? 0).formatted(.number.precision(.fractionLength(0...1))))\(unit)")
                            .font(.hpCaption2.monospacedDigit())
                            .foregroundStyle(palette.secondary)
                    }
                }
            }
        }
        .chartLegend(.hidden)
    }

    private func axisLabel(_ text: String) -> some View {
        Text(text).font(.hpCaption2).foregroundStyle(palette.secondary)
    }

    private var summary: String {
        guard let low = points.min(), let high = points.max() else { return "" }
        return "Low \(low.formatted())\(unit), high \(high.formatted())\(unit)"
    }
}

/// The last 24 hours of an on/off device as a strip: filled where it was open, on or detected.
struct WidgetTimeline: View {
    let history: WidgetHistory?
    let tint: Color
    let palette: WidgetPalette

    var body: some View {
        VStack(spacing: 3) {
            GeometryReader { geometry in
                ZStack(alignment: .leading) {
                    Capsule().fill(palette.track)
                    ForEach(Array((history?.spans ?? []).enumerated()), id: \.offset) { _, span in
                        Rectangle()
                            .fill(tint)
                            .frame(width: max(3, geometry.size.width * (span.end - span.start)))
                            .offset(x: geometry.size.width * span.start)
                    }
                }
                .clipShape(Capsule())
            }
            .frame(height: 12)
            HStack {
                Text("24 h")
                Spacer()
                Text("Now")
            }
            .font(.hpCaption2)
            .foregroundStyle(palette.secondary)
        }
        .accessibilityElement()
        .accessibilityLabel("Last 24 hours")
        .accessibilityValue(history.map { "\($0.spans.count) times" } ?? "Loading")
    }
}
