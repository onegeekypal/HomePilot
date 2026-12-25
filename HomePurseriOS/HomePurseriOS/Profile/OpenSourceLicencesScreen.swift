import SwiftUI
@preconcurrency import shared

/// Profile → About → Open source licences: the `third-party` folder bundled with the app.
struct OpenSourceLicencesScreen: View {
    @State private var notices: [ThirdPartyNotice] = []
    @State private var loaded = false
    @State private var query = ""

    private var shown: [ThirdPartyNotice] { notices.filter { $0.matches(query: query) } }

    var body: some View {
        List(shown, id: \.id) { notice in
            NavigationLink {
                LicenceDetailScreen(notice: notice)
            } label: {
                VStack(alignment: .leading, spacing: Theme.Space.x4) {
                    Text(notice.name).font(.hpBody)
                    Text("\(notice.version) · \(notice.licence)")
                        .font(.hpFootnote)
                        .foregroundStyle(Color.hpTextSecondary)
                }
            }
            .accessibilityIdentifier("licence.\(notice.id)")
        }
        .overlay {
            if loaded && notices.isEmpty {
                ContentUnavailableView("Licences unavailable", systemImage: "doc.text")
            } else if loaded && shown.isEmpty {
                ContentUnavailableView.search(text: query)
            }
        }
        .searchable(text: $query, placement: .navigationBarDrawer(displayMode: .always), prompt: "Name or licence")
        .navigationTitle("Open source licences")
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            guard !loaded else { return }
            let json = BundledNotices.read("notices.json")
            notices = (try? ThirdPartyNotices.shared.forPlatform(notices: json, platform: "ios")) ?? []
            loaded = true
        }
    }
}

private struct LicenceDetailScreen: View {
    let notice: ThirdPartyNotice

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Theme.Space.x16) {
                VStack(alignment: .leading, spacing: Theme.Space.x4) {
                    Text("\(notice.version) · \(notice.licence)")
                    if let partOf = notice.partOf { Text("Part of \(partOf)") }
                    if let copyright = notice.copyright { Text(copyright) }
                    if let url = URL(string: notice.url) { Link(notice.url, destination: url) }
                    if let remark = notice.remark { Text(remark) }
                }
                .foregroundStyle(Color.hpTextSecondary)

                ForEach(notice.texts, id: \.self) { file in
                    Divider()
                    Text(BundledNotices.read("texts/\(file)")).foregroundStyle(Color.hpText)
                }
            }
            .font(.hpFootnote)
            .multilineTextAlignment(.leading)
            .textSelection(.enabled)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(Theme.Space.x16)
        }
        .navigationTitle(notice.name)
        .navigationBarTitleDisplayMode(.inline)
    }
}

private enum BundledNotices {
    /// A file from the bundled `third-party` folder, or an empty string if it is missing.
    static func read(_ path: String) -> String {
        guard let url = Bundle.main.resourceURL?.appending(path: "third-party/\(path)") else { return "" }
        return (try? String(contentsOf: url, encoding: .utf8)) ?? ""
    }
}

#Preview {
    NavigationStack { OpenSourceLicencesScreen() }
}
