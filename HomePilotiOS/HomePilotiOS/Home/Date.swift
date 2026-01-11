// KotlinInstant+Date.swift
import Foundation
import shared

extension KotlinInstant {
    // Assumes KotlinInstant exposes `epochSeconds` as Int64
    var asDate: Date {
        Date(timeIntervalSince1970: TimeInterval(self.epochSeconds))
    }
}

