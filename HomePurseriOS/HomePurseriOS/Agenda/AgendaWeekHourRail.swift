import SwiftUI

// The hour labels down the left of the Day/Week time grid.

struct WeekHourRail: View {
    let hourHeight: CGFloat
    let width: CGFloat
    /// When today is on screen: the red time pill at the current time, which replaces
    /// any hour label it would overlap.
    var now: Date? = nil

    private var nowMinutes: Int? {
        now.map {
            let c = Calendar.current.dateComponents([.hour, .minute], from: $0)
            return (c.hour ?? 0) * 60 + (c.minute ?? 0)
        }
    }

    var body: some View {
        ZStack(alignment: .topTrailing) {
            VStack(spacing: 0) {
                ForEach(0..<24, id: \.self) { hour in
                    Text(AgendaDateFormat.time(hour, 0))
                        .font(AgendaDesign.hourLabel)
                        .foregroundStyle(Color.hpTextSecondary)
                        .opacity(nowMinutes.map { abs(hour * 60 - $0) < 12 } == true ? 0 : 1)
                        .frame(width: width - 8, height: hourHeight, alignment: .topTrailing)
                        .padding(.trailing, Theme.Space.x8)
                        .offset(y: -7)
                }
                Spacer().frame(height: hourHeight)
            }

            if let now, let minutes = nowMinutes {
                Text(AgendaDateFormat.time(minutes / 60, minutes % 60))
                    .font(.hpCaption2.monospacedDigit().weight(.semibold))
                    .foregroundStyle(Color.hpOnGlyph)
                    .padding(.horizontal, 5)
                    .padding(.vertical, 1)
                    .background(AgendaDesign.nowLine, in: Capsule())
                    .padding(.trailing, 3)
                    .offset(y: CGFloat(minutes) * hourHeight / 60 - 8)
                    .accessibilityLabel("Now, \(now.formatted(date: .omitted, time: .shortened))")
            }
        }
        .frame(width: width, alignment: .topTrailing)
    }
}
