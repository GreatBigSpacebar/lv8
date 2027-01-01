package za.org.ecdoe.elevate.serialization

import kotlinx.serialization.json.Json

object Codec {
    val jsonCodec: Json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }
}
