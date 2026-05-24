import SwiftUI

/// Full-screen placeholder shown on any tab when Home Assistant is not yet configured.
struct NotConfiguredView: View {
    var body: some View {
        VStack(spacing: 16) {
            Image(systemName: "house.slash")
                .font(.system(size: 52))
                .foregroundStyle(.secondary)

            Text("Home Assistant not configured")
                .font(.title3.weight(.semibold))

            Text("Set up the integration from the **Profile** tab to get started.")
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 40)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color(.systemGroupedBackground))
    }
}

#Preview {
    NotConfiguredView()
}
