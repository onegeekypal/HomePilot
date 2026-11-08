import Foundation
import Network
import Darwin
import SwiftUI
import KMPObservableViewModelSwiftUI
import shared
@MainActor
final class HomeAssistantBonjourBrowser: NSObject, ObservableObject {
    @Published private(set) var servers: [DiscoveredServer] = []
    @Published private(set) var isScanning = false
    @Published private(set) var error: String?

    private var browser: NWBrowser?
    private var resolutionServices: [String: NetService] = [:]
    private let queue = DispatchQueue(label: "pl.onegeekypal.homepilot.discovery")

    func start() {
        stop()
        error = nil
        isScanning = true

        #if targetEnvironment(simulator)
        addServer(
            host: "localhost",
            port: 8123,
            name: "Home Assistant (Simulator)",
            isSecure: false
        )
        #endif

        let browser = NWBrowser(
            for: .bonjour(type: "_home-assistant._tcp", domain: nil),
            using: .tcp
        )
        browser.stateUpdateHandler = { [weak self] state in
            Task { @MainActor in
                guard let self else { return }
                switch state {
                case .ready:
                    self.isScanning = false
                case .failed(let failure):
                    self.error = "Unable to browse the local network: \(failure.localizedDescription)"
                    self.isScanning = false
                case .cancelled:
                    self.isScanning = false
                default:
                    break
                }
            }
        }
        browser.browseResultsChangedHandler = { [weak self] results, _ in
            for result in results {
                Task { @MainActor in
                    self?.resolve(result.endpoint)
                }
            }
        }
        self.browser = browser
        browser.start(queue: queue)
    }

    func stop() {
        browser?.cancel()
        browser = nil
        resolutionServices.values.forEach { $0.stop() }
        resolutionServices.removeAll()
        isScanning = false
    }

    private func resolve(_ endpoint: NWEndpoint) {
        guard case let .service(name, type, domain, _) = endpoint else { return }

        let serviceKey = "\(name)|\(type)|\(domain)"
        guard resolutionServices[serviceKey] == nil else { return }

        let serviceType = type.hasSuffix(".") ? type : "\(type)."
        let service = NetService(domain: domain, type: serviceType, name: name)
        service.delegate = self
        resolutionServices[serviceKey] = service
        print("[Discovery] Resolving Bonjour service name=\(name) type=\(serviceType) domain=\(domain)")
        service.resolve(withTimeout: 5)
    }

    private func addServer(host: String, port: Int, name: String?, isSecure: Bool, instanceUuid: String? = nil) {
        let server = DiscoveredServer(
            id: "\(host):\(port)",
            name: name,
            host: host,
            port: Int32(port),
            addresses: [host],
            isSecure: isSecure,
            instanceUuid: instanceUuid
        )
        if let index = servers.firstIndex(where: { $0.host == host && $0.port == server.port }) {
            servers[index] = server
        } else {
            servers.append(server)
        }
        print("[Discovery] Server available name=\(name ?? "unknown") host=\(host) port=\(port)")
    }

    private func removeResolutionService(_ service: NetService) {
        guard let key = resolutionServices.first(where: { $0.value === service })?.key else { return }
        resolutionServices.removeValue(forKey: key)
    }

    private static func ipv4Address(from socketAddress: Data) -> String? {
        guard socketAddress.count >= MemoryLayout<sockaddr_in>.size else { return nil }
        return socketAddress.withUnsafeBytes { rawBuffer in
            guard let baseAddress = rawBuffer.baseAddress else { return nil }
            let address = baseAddress.assumingMemoryBound(to: sockaddr_in.self).pointee
            guard address.sin_family == sa_family_t(AF_INET) else { return nil }

            var ipv4 = address.sin_addr
            var text = [CChar](repeating: 0, count: Int(INET_ADDRSTRLEN))
            guard inet_ntop(AF_INET, &ipv4, &text, socklen_t(text.count)) != nil else { return nil }
            return String(decoding: text.prefix { $0 != 0 }.map { UInt8(bitPattern: $0) }, as: UTF8.self)
        }
    }
}

extension HomeAssistantBonjourBrowser: @MainActor NetServiceDelegate {
    func netServiceDidResolveAddress(_ sender: NetService) {
        guard let ipv4Address = sender.addresses?.compactMap(HomeAssistantBonjourBrowser.ipv4Address(from:)).first else {
            print("[Discovery] Bonjour service resolved without an IPv4 address name=\(sender.name)")
            error = "\(sender.name) has no usable IPv4 address. Enter its Home Assistant URL manually."
            sender.stop()
            removeResolutionService(sender)
            return
        }

        print("[Discovery] Resolved Bonjour server name=\(sender.name) host=\(ipv4Address) port=\(sender.port)")
        let txt = sender.txtRecordData().map(NetService.dictionary(fromTXTRecord:)) ?? [:]
        let instanceUuid = txt["uuid"].flatMap { String(data: $0, encoding: .utf8) }
        addServer(host: ipv4Address, port: sender.port, name: sender.name, isSecure: false, instanceUuid: instanceUuid)
        sender.stop()
        removeResolutionService(sender)
    }

    func netService(_ sender: NetService, didNotResolve errorDict: [String: NSNumber]) {
        print("[Discovery] Bonjour service resolution failed name=\(sender.name) error=\(errorDict)")
        error = "Could not resolve \(sender.name). Enter its Home Assistant URL manually."
        removeResolutionService(sender)
    }
}
