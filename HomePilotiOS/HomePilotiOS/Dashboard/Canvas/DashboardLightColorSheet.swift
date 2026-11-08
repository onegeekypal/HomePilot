import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardLightColorSheet: View {
    let card: DashboardCard
    @StateViewModel var viewModel: DashboardViewModel
    var memberEntityId: String? = nil
    @Environment(\.dismiss) private var dismiss
    @Environment(\.self) private var environment
    @State private var color = Color.white
    @State private var kelvin: Double = 0
    @State private var whiteMode = false

    private var live: DashboardCard { viewModel.uiState.card(matching: card) }

    var body: some View {
        NavigationStack {
            Form {
                if let light = live.entityCard?.light {
                    Section {
                        Image(systemName: "lightbulb.fill")
                            .font(.largeTitle).foregroundStyle(whiteMode ? live.dashboardTint : color)
                            .frame(maxWidth: .infinity, minHeight: 80).accessibilityHidden(true)
                        Text("Preview").foregroundStyle(.secondary)
                        if light.supportsColor && light.supportsTemperature {
                            Picker("Mode", selection: $whiteMode) {
                                Text("Color").tag(false)
                                Text("White").tag(true)
                            }.pickerStyle(.segmented)
                        }
                        if whiteMode, let minimum = light.minimumKelvin?.doubleValue, let maximum = light.maximumKelvin?.doubleValue, minimum < maximum {
                            LabeledContent("White temperature", value: "\(Int(kelvin)) K")
                            Slider(value: $kelvin, in: minimum...maximum, step: 1)
                                .accessibilityLabel("White temperature")
                        } else if light.supportsColor {
                            ColorPicker("Color", selection: $color, supportsOpacity: false)
                        }
                        if live.isOn?.boolValue != true { Text("Apply turns this light on.").font(.subheadline) }
                    }
                    .disabled(!viewModel.uiState.isConnected || live.actionStatus == .pending)
                } else {
                    Text("Color controls are unavailable.")
                }
            }
            .navigationTitle("Light color")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Apply", action: apply)
                        .disabled(!viewModel.uiState.isConnected || live.actionStatus == .pending || live.kind != .light)
                }
            }
        }
        .onChange(of: viewModel.uiState.activeDashboardId) { _, _ in dismiss() }
        .onAppear {
            guard let light = live.entityCard?.light else { return }
            color = Color(hue: (light.hue?.doubleValue ?? 0) / 360, saturation: (light.saturation?.doubleValue ?? 0) / 100, brightness: 1)
            whiteMode = light.supportsTemperature && (!light.supportsColor || light.colorMode == "color_temp")
            kelvin = min(light.maximumKelvin?.doubleValue ?? 0, max(light.minimumKelvin?.doubleValue ?? 0, light.kelvin?.doubleValue ?? light.minimumKelvin?.doubleValue ?? 0))
        }
        .onChange(of: viewModel.uiState.isConnected) { _, connected in if !connected { dismiss() } }
    }

    private func apply() {
        guard viewModel.uiState.isConnected, live.actionStatus != .pending else { return }
        if whiteMode {
            viewModel.setLightTemperature(itemId: card.itemId, kelvin: kelvin, entityId: memberEntityId)
        } else {
            let resolved = color.resolve(in: environment)
            viewModel.setLightRGB(itemId: card.itemId, red: Double(resolved.red), green: Double(resolved.green), blue: Double(resolved.blue), entityId: memberEntityId)
        }
        dismiss()
    }
}
