//
//  GenericEntityCard.swift
//  Home Pilot
//
//  Created by onegeekypal on 22/12/2025.
//  Copyright © 2025 orgName. All rights reserved.
//

import SwiftUI

struct EntityStateCardModel: Hashable, Identifiable {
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


@MainActor
struct GenericEntityCard: View {
    let model: EntityStateCardModel
    var onTap: (() -> Void)?

    var body: some View {
        Button(action: { onTap?() }) {
            VStack(alignment: .leading, spacing: Theme.Space.x8) {
                HStack(alignment: .center, spacing: Theme.Space.x8) {
                    iconView
                    VStack(alignment: .leading, spacing: 2) {
                        Text(model.friendlyName ?? shortEntityId(model.entityId))
                            .font(.hpHeadline)
                            .lineLimit(1)
                        Text(model.state.capitalized)
                            .font(.subheadline)
                            .foregroundStyle(Color.hpTextSecondary)
                            .lineLimit(1)
                    }
                    Spacer(minLength: 0)
                }

                // Show up to two attributes beneath state
                attributeRows(limit: 2)
            }
            .padding(Theme.Space.x12)
            .frame(maxWidth: .infinity, minHeight: 96, alignment: .topLeading)
            .background(.regularMaterial, in: RoundedRectangle(cornerRadius: Theme.Radius.md, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: Theme.Radius.md, style: .continuous)
                    .strokeBorder(.quaternary, lineWidth: 0.5)
            )
        }
        .buttonStyle(.plain)
        .contentShape(RoundedRectangle(cornerRadius: Theme.Radius.md, style: .continuous))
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
        .font(.title.weight(.semibold))
    }

    private func attributeRows(limit: Int) -> some View {
        let filtered = model.attributes
            .filter { key, _ in key != "friendly_name" && key != "icon" }
            .sorted { $0.key < $1.key }
            .prefix(limit)

        return VStack(alignment: .leading, spacing: Theme.Space.x4) {
            ForEach(Array(filtered.enumerated()), id: \.0) { _, pair in
                HStack(spacing: Theme.Space.x8) {
                    Text(prettyKey(pair.key) + ":")
                        .font(.hpCaption)
                        .foregroundStyle(Color.hpTextSecondary)
                        .lineLimit(1)
                    Text(pair.value)
                        .font(.hpCaption)
                        .foregroundStyle(Color.hpText)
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

extension GenericEntityCard: @MainActor Equatable {
    static func == (lhs: GenericEntityCard, rhs: GenericEntityCard) -> Bool {
        lhs.model == rhs.model
    }
}

#Preview("GenericEntityCard Grid") {
    let sample = [
        EntityStateCardModel(entityId: "light.kitchen_ceiling", state: "on", attributes: [
            "friendly_name": "Kitchen Ceiling",
            "icon": "sf:lightbulb",
            "brightness": "75%",
            "color_temp": "3500K"
        ]),
        EntityStateCardModel(entityId: "sensor.outdoor_temp", state: "18.4", attributes: [
            "friendly_name": "Outdoor Temp",
            "unit_of_measurement": "°C",
        ]),
        EntityStateCardModel(entityId: "switch.garage", state: "off", attributes: [
            "friendly_name": "Garage",
            "icon": "sf:powerplug"
        ])
    ]

    let columns = [GridItem(.flexible()), GridItem(.flexible())]

    ScrollView {
        LazyVGrid(columns: columns, spacing: Theme.Space.x12) {
            ForEach(sample) { model in
                GenericEntityCard(model: model) { }
            }
        }
        .padding()
    }
}
