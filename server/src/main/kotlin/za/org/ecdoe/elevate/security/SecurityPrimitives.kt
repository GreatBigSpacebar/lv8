package za.org.ecdoe.elevate.security

import org.slf4j.LoggerFactory
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Clock

object TokenCrypto {
    private val rng = SecureRandom()

    fun generateOpaqueToken(byteLength: Int = 32): String {
        val bytes = ByteArray(byteLength)
        rng.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun generateShortCode(length: Int = 8): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(length) {
            repeat(length) {
                append(alphabet[rng.nextInt(alphabet.length)])
            }
        }
    }

    fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun constantTimeEquals(a: String, b: String): Boolean =
        MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
}

/** Simple thread-safe sliding-window rate limiter keyed by bucket (e.g., IP + endpoint). */
class SlidingWindowRateLimiter(
    private val maxAttempts: Int,
    private val windowSeconds: Long,
) {
    private data class Bucket(val count: AtomicInteger, val resetAtEpoch: Long)
    private val buckets = ConcurrentHashMap<String, Bucket>()

    fun tryAcquire(key: String): Boolean {
        val now = Clock.System.now().epochSeconds
        val updated = buckets.compute(key) { _, existing ->
            if (existing == null || now >= existing.resetAtEpoch) {
                Bucket(AtomicInteger(1), now + windowSeconds)
            } else {
                existing.count.incrementAndGet()
                existing
            }
        }!!
        return updated.count.get() <= maxAttempts
    }
}

enum class EmailDeliveryResult(val wireStatus: String) {
    SENT("sent"),
    OUTBOX_DEV("outbox_dev"),
    FAILED("failed"),
}

interface EmailSender {
    fun send(toEmail: String, subject: String, body: String): EmailDeliveryResult
}

/**
 * Email sender implementing the roadmap's deferred-email contract:
 * - When ELEVATE_EMAIL_MODE=dev, writes message files to ./.dev-outbox (NEVER for production).
 * - Otherwise reports FAILED until a real SMTP/API provider is configured.
 * Raw tokens are NEVER written to application logs.
 */
class OutboxEmailSender(
    private val mode: String? = System.getenv("ELEVATE_EMAIL_MODE"),
    private val outboxDir: File = File(System.getenv("ELEVATE_OUTBOX_DIR") ?: ".dev-outbox"),
) : EmailSender {
    private val logger = LoggerFactory.getLogger(OutboxEmailSender::class.java)

    override fun send(toEmail: String, subject: String, body: String): EmailDeliveryResult {
        if (!mode.equals("dev", ignoreCase = true)) {
            logger.warn("Email delivery is not configured (ELEVATE_EMAIL_MODE != dev); reporting send failure for recipient domain={}", toEmail.substringAfter('@', "unknown"))
            return EmailDeliveryResult.FAILED
        }
        return runCatching {
            if (!outboxDir.exists()) outboxDir.mkdirs()
            val ts = Clock.System.now().epochSeconds
            val safeName = "${ts}_${TokenCrypto.generateShortCode(6)}.txt"
            val file = File(outboxDir, safeName)
            file.writeText(
                buildString {
                    appendLine("To: $toEmail")
                    appendLine("Subject: $subject")
                    appendLine("DateEpoch: $ts")
                    appendLine("WARNING: Development outbox message. May contain live tokens. Never deploy in production.")
                    appendLine()
                    appendLine(body)
                },
            )
            logger.info("Wrote dev outbox email to {} (subject='{}')", file.name, subject)
            EmailDeliveryResult.OUTBOX_DEV
        }.getOrElse {
            logger.error("Failed to write dev outbox email: {}", it.message)
            EmailDeliveryResult.FAILED
        }
    }
}

sealed interface ScanResult {
    data object Clean : ScanResult
    data class Rejected(val reason: String) : ScanResult
}

interface MalwareScanner {
    fun scan(fileName: String, mimeType: String, sizeBytes: Long): ScanResult
}

class PolicyMalwareScanner : MalwareScanner {
    override fun scan(fileName: String, mimeType: String, sizeBytes: Long): ScanResult {
        val lower = fileName.lowercase()
        val blockedExt = listOf(".exe", ".bat", ".sh", ".js", ".msi", ".cmd", ".ps1")
        if (blockedExt.any { lower.endsWith(it) }) {
            return ScanResult.Rejected("Executable file types are not permitted.")
        }
        return ScanResult.Clean
    }
}
