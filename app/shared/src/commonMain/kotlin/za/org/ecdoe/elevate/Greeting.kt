package za.org.ecdoe.elevate

class Greeting {
    private val platform = getPlatform()
    fun greet(): String = sayHello(platform.name)
}
