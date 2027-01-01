package za.org.ecdoe.elevate.serialization

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json

object Codec {
    @OptIn(ExperimentalSerializationApi::class)
    val jsonCodec: Json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }
}
