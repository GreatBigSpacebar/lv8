package za.org.ecdoe.elevate

class JsPlatform : Platform {
    override val name: String = "Web (JS)"
}

actual fun getPlatform(): Platform = JsPlatform()
