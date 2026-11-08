import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct AgendaDateHeaderView: View {
    let label: String
    let isToday: Bool
    let showTodayButton: Bool
    var showChevrons: Bool = true
    let onPrevious: () -> Void
    let onNext: () -> Void
    let onGoToToday: () -> Void
    let onOpenMonthPicker: () -> Void

    var body: some View {
        HStack(spacing: 4) {
            if showChevrons {
                Button(action: onPrevious) {
                    Image(systemName: "chevron.left")
                        .font(.system(size: 17, weight: .medium))
                        .frame(width: 36, height: 36)
                }
            }

            Text(label)
                .font(.headline)
                .lineLimit(1)
                .minimumScaleFactor(0.8)
                .frame(maxWidth: .infinity)

            Button(action: onOpenMonthPicker) {
                Image(systemName: "calendar")
                    .font(.system(size: 17))
                    .frame(width: 36, height: 36)
            }

            if showTodayButton {
                Button("Today", action: onGoToToday)
                    .font(.system(size: 14, weight: .medium))
                    .disabled(isToday)
                    .opacity(isToday ? 0.35 : 1)
            }

            if showChevrons {
                Button(action: onNext) {
                    Image(systemName: "chevron.right")
                        .font(.system(size: 17, weight: .medium))
                        .frame(width: 36, height: 36)
                }
            }
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 6)
    }
}

#Preview("Agenda date header") {
    AgendaDateHeaderView(
        label: "Wednesday, August 20",
        isToday: true,
        showTodayButton: true,
        onPrevious: {},
        onNext: {},
        onGoToToday: {},
        onOpenMonthPicker: {}
    )
}
