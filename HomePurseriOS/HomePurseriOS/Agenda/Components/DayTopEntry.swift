import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DayTopEntry: Identifiable {
    let id: String
    let item: AgendaItem
    let kind: DayTopItemKind

    var todo: AgendaItem.Todo? { item as? AgendaItem.Todo }

    var title: String {
        switch item {
        case let e as AgendaItem.Event: return e.title
        case let t as AgendaItem.Todo:  return t.title
        default: return ""
        }
    }

    var colorHex: String {
        switch item {
        case let e as AgendaItem.Event: return e.colorHex
        case let t as AgendaItem.Todo:  return t.colorHex
        default: return "#4A90D9"
        }
    }

    var isCompleted: Bool { todo?.isCompleted == true }
}
