import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct YearModeWrapper: View {
    let items: [AgendaItem]
    let selectedYear: Int
    let onPreviousYear: () -> Void
    let onNextYear: () -> Void
    let onSelectMonth: (Int, Int) -> Void

    var body: some View {
        VStack(spacing: 0) {
            // Year navigation header
            HStack {
                Button(action: onPreviousYear) {
                    Image(systemName: "chevron.left")
                        .font(.system(size: 17, weight: .medium))
                        .frame(width: 36, height: 36)
                }
                Spacer()
                // Use verbatim string to prevent locale-specific grouping separators (e.g. "2.026")
                Text(verbatim: String(selectedYear))
                    .font(.title2)
                    .fontWeight(.semibold)
                Spacer()
                Button(action: onNextYear) {
                    Image(systemName: "chevron.right")
                        .font(.system(size: 17, weight: .medium))
                        .frame(width: 36, height: 36)
                }
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 8)

            Divider()

            AgendaYearView(
                items: items,
                selectedYear: selectedYear,
                onSelectMonth: onSelectMonth
            )
        }
    }
}

#Preview("Empty agenda year") {
    YearModeWrapper(
        items: [],
        selectedYear: 2026,
        onPreviousYear: {},
        onNextYear: {},
        onSelectMonth: { _, _ in }
    )
}
