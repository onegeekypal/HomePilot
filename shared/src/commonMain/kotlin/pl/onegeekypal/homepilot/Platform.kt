package pl.onegeekypal.homepilot

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform