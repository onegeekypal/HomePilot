import Nuke
import Foundation

/// Configures the shared `ImagePipeline` used for caching avatar images.
///
/// Call `ImagePipelineConfig.setup()` once at app startup (inside `iOSApp.init()`).
/// After that, `LazyImage` and all other NukeUI views automatically use this pipeline.
///
/// Cache behaviour:
/// - **Memory cache:** entries expire after 15 minutes (matching the KMM `ProfileCache` TTL).
/// - **Disk cache:** dedicated `DataCache` stored in the system caches directory,
///   capped at 50 MB. Entries are evicted by size; the KMM layer controls data freshness.
enum ImagePipelineConfig {

    /// Time-to-live for memory-cached images — mirrors the KMM ProfileCache TTL.
    private static let memoryTTL: TimeInterval = 15 * 60

    /// Disk cache capacity in bytes (50 MB).
    private static let diskCapacity: Int = 50 * 1_024 * 1_024

    /// Installs a custom `ImagePipeline` as the shared instance.
    static func setup() {
        // Memory cache with 15-minute TTL.
        let imageCache = ImageCache.shared
        imageCache.ttl = memoryTTL

        // Disk cache capped at 50 MB, stored in the system caches directory.
        let dataCache = try? DataCache(name: "com.homepurser.avatarcache")
        dataCache?.sizeLimit = diskCapacity

        ImagePipeline.shared = ImagePipeline {
            $0.imageCache = imageCache
            $0.dataCache = dataCache
            $0.dataCachePolicy = .storeAll
        }
    }
}
