import SwiftUI

struct DashboardTemperatureControl: View {
    let title: String
    let value: Double?
    let unit: String
    let minimum: Double?
    let maximum: Double?
    let step: Double
    let tint: Color
    let commit: (Double) -> Void

    var body: some View {
        VStack(spacing: Theme.Space.x4) {
            Text(title).font(.hpCaption).foregroundStyle(Color.hpTextSecondary)
            HStack(spacing: Theme.Space.x4) {
                Button("Decrease \(title)", systemImage: "minus") { change(-step) }
                    .labelStyle(.iconOnly).frame(width: 44, height: 44)
                    .disabled(value == nil || belowMinimum)
                Text(value.map { $0.formatted() } ?? "—")
                    .font(.title2.bold()).monospacedDigit()
                    .frame(maxWidth: .infinity)
                    .accessibilityLabel("\(title), \(value.map { $0.formatted() } ?? "unavailable") \(unit)")
                Button("Increase \(title)", systemImage: "plus") { change(step) }
                    .labelStyle(.iconOnly).frame(width: 44, height: 44)
                    .disabled(value == nil || exceedsMaximum)
            }
            .buttonStyle(.plain)
            .foregroundStyle(tint)
            Text(unit).font(.hpCaption).foregroundStyle(Color.hpTextSecondary)
        }
    }

    private var belowMinimum: Bool {
        guard let value, let minimum else { return false }
        return value - step < minimum
    }

    private var exceedsMaximum: Bool {
        guard let value, let maximum else { return false }
        return value + step > maximum
    }

    private func change(_ delta: Double) {
        guard let value else { return }
        let next = value + delta
        guard minimum.map({ next >= $0 }) ?? true, maximum.map({ next <= $0 }) ?? true else { return }
        commit(next)
    }
}
