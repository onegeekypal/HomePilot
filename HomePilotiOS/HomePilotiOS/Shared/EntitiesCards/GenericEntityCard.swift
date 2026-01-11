//
//  GenericEntityCard.swift
//  Home Pilot
//
//  Created by onegeekypal on 22/12/2025.
//  Copyright © 2025 orgName. All rights reserved.
//

import SwiftUI

struct DeviceStateCardModel: Hashable, Identifiable {
    var id: String { entityId }
    let entityId: String
    let state: String
    let friendlyName: String?
    let iconName: String?
    let attributes: [String: String]
    
    init(entityId: String, state: String, attributes: [String: String]) {
        self.entityId = entityId
        self.state = state
        self.friendlyName = attributes["friendly_name"]
        self.iconName = attributes["icon"]
        self.attributes = attributes
    }
}


struct GenericEntityCard: View, Equatable {
    let model: DeviceStateCardModel
    var onTap: (() -> Void)?

    static func == (lhs: GenericEntityCard, rhs: GenericEntityCard) -> Bool {
        // Only compare the model; closures are not equatable
        lhs.model == rhs.model
    }

    var body: some View {
        Button(action: { onTap?() }) {
            VStack(alignment: .leading, spacing: 8) {
                HStack(alignment: .center, spacing: 8) {
                    iconView
                    VStack(alignment: .leading, spacing: 2) {
                        Text(model.friendlyName ?? shortEntityId(model.entityId))
                            .font(.headline)
                            .lineLimit(1)
                        Text(model.state.capitalized)
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                    }
                    Spacer(minLength: 0)
                }

                // Show up to two attributes beneath state
                attributeRows(limit: 2)
            }
            .padding(12)
            .frame(maxWidth: .infinity, minHeight: 96, alignment: .topLeading)
            .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .strokeBorder(.quaternary, lineWidth: 0.5)
            )
        }
        .buttonStyle(.plain)
        .contentShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
    }

    private var iconView: some View {
        Group {
            if let sf = model.iconName, sf.starts(with: "sf:") {
                Image(systemName: String(sf.dropFirst(3)))
                    .symbolRenderingMode(.hierarchical)
                    .foregroundStyle(.tint)
            } else {
                // Fallback icon
                Image(systemName: "power.circle")
                    .symbolRenderingMode(.hierarchical)
                    .foregroundStyle(.tint)
            }
        }
        .font(.system(size: 28, weight: .semibold))
    }

    private func attributeRows(limit: Int) -> some View {
        let filtered = model.attributes
            .filter { key, _ in key != "friendly_name" && key != "icon" }
            .sorted { $0.key < $1.key }
            .prefix(limit)

        return VStack(alignment: .leading, spacing: 4) {
            ForEach(Array(filtered.enumerated()), id: \.0) { _, pair in
                HStack(spacing: 6) {
                    Text(prettyKey(pair.key) + ":")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                    Text(pair.value)
                        .font(.caption)
                        .foregroundStyle(.primary)
                        .lineLimit(1)
                }
            }
        }
    }

    private func shortEntityId(_ entityId: String) -> String {
        entityId.split(separator: ".").last.map(String.init) ?? entityId
    }

    private func prettyKey(_ key: String) -> String {
        key.replacingOccurrences(of: "_", with: " ").capitalized
    }
}

#Preview("GenericEntityCard Grid") {
    let sample = [
        DeviceStateCardModel(entityId: "light.kitchen_ceiling", state: "on", attributes: [
            "friendly_name": "Kitchen Ceiling",
            "icon": "sf:lightbulb",
            "brightness": "75%",
            "color_temp": "3500K"
        ]),
        DeviceStateCardModel(entityId: "sensor.outdoor_temp", state: "18.4", attributes: [
            "friendly_name": "Outdoor Temp",
            "unit_of_measurement": "°C",
        ]),
        DeviceStateCardModel(entityId: "switch.garage", state: "off", attributes: [
            "friendly_name": "Garage",
            "icon": "sf:powerplug"
        ])
    ]

    let columns = [GridItem(.flexible()), GridItem(.flexible())]

    ScrollView {
        LazyVGrid(columns: columns, spacing: 12) {
            ForEach(sample) { model in
                GenericEntityCard(model: model) { }
            }
        }
        .padding()
    }
}

