package za.org.ecdoe.elevate.services

import kotlinx.coroutines.sync.withLock
import za.org.ecdoe.elevate.ElevateCatalog
import za.org.ecdoe.elevate.Portfolio
import za.org.ecdoe.elevate.auth.Grant
import za.org.ecdoe.elevate.data.repository.DomainEventRepository
import za.org.ecdoe.elevate.data.repository.ElevatePlatformStore
import za.org.ecdoe.elevate.data.repository.PortfolioRepository
import za.org.ecdoe.elevate.data.repository.UserRepository
import za.org.ecdoe.elevate.learning.AwardKind
import za.org.ecdoe.elevate.learning.AwardRecord
import za.org.ecdoe.elevate.learning.AwardStatus
import za.org.ecdoe.elevate.rx.BadgeAwarded
import za.org.ecdoe.elevate.rx.BadgeRevoked
import za.org.ecdoe.elevate.rx.CertificateAwarded
import za.org.ecdoe.elevate.rx.CertificateRevoked
import za.org.ecdoe.elevate.rx.EventPublisher
import za.org.ecdoe.elevate.security.TokenCrypto
import za.org.ecdoe.elevate.throwable.UserDomainError
import za.org.ecdoe.elevate.value.UserId
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
internal class PortfolioService(
    private val userRepository: UserRepository,
    private val portfolioRepository: PortfolioRepository,
    private val eventRepository: DomainEventRepository,
    private val eventPublisher: EventPublisher,
    private val authz: AuthorizationService,
    private val store: ElevatePlatformStore,
) {
    suspend fun getPortfolio(actor: UserId, userId: UserId): Portfolio {
        val target = userRepository.findById(userId) ?: throw UserDomainError.UserNotFound(userId)
        authz.requirePermission(actor, Grant.UserRead, authz.targetForUser(target))
        return portfolioRepository.getByUserId(userId)
    }

    suspend fun awardCertificate(
        actor: UserId,
        userId: UserId,
        code: String,
        reason: String? = null,
    ): Portfolio {
        val user = userRepository.findById(userId) ?: throw UserDomainError.UserNotFound(userId)
        authz.requirePermission(actor, Grant.CertificateAward, authz.targetForUser(user))
        val cert = ElevateCatalog.findCertificate(code)
            ?: throw IllegalArgumentException("Unknown certificate code: $code")
        val portfolio = portfolioRepository.getByUserId(userId)
        if (code in portfolio.certificates) return portfolio

        val missing = ElevateCatalog.missingPrerequisites(portfolio, cert)
        if (missing.isNotEmpty()) {
            throw UserDomainError.PrerequisiteNotMet(code, missing)
        }

        val updated = portfolio.copy(certificates = portfolio.certificates + code)
        portfolioRepository.save(updated)

        val now = Clock.System.now().epochSeconds
        val award = AwardRecord(
            id = Uuid.generateV7().toString(),
            userId = userId.toString(),
            kind = AwardKind.Certificate,
            code = cert.code,
            title = cert.name,
            points = cert.cptdPoints,
            activityType = cert.activityType,
            awarderUserId = actor.toString(),
            status = AwardStatus.Active,
            issuedAt = now,
            verificationCode = "ELV-${TokenCrypto.generateShortCode(10)}",
        )
        store.mutex.withLock { store.awards += award }

        eventPublisher.publish(CertificateAwarded(userId, code))
        eventRepository.append(
            type = "CertificateAwarded",
            userId = userId,
            summary = "Certificate $code awarded to ${user.fullName}",
            detail = cert.name,
        )
        authz.recordAudit(
            actorUserId = actor,
            action = "certificate.awarded",
            targetType = "award",
            targetId = award.id,
            reason = reason,
            detail = "recipient=$userId, code=$code, verification=${award.verificationCode}",
        )
        return updated
    }

    suspend fun revokeCertificate(
        actor: UserId,
        userId: UserId,
        code: String,
        reason: String? = null,
    ): Portfolio {
        val user = userRepository.findById(userId) ?: throw UserDomainError.UserNotFound(userId)
        authz.requirePermission(actor, Grant.CertificateRevoke, authz.targetForUser(user))
        val portfolio = portfolioRepository.getByUserId(userId)
        if (code !in portfolio.certificates) return portfolio

        val updated = portfolio.copy(certificates = portfolio.certificates - code)
        portfolioRepository.save(updated)

        val now = Clock.System.now().epochSeconds
        store.mutex.withLock {
            for (i in store.awards.indices) {
                val rec = store.awards[i]
                if (rec.userId == userId.toString() &&
                    rec.kind == AwardKind.Certificate &&
                    rec.code == code &&
                    rec.status == AwardStatus.Active
                ) {
                    store.awards[i] = rec.copy(
                        status = AwardStatus.Revoked,
                        revokedAt = now,
                        revocationReason = reason?.trim(),
                    )
                }
            }
        }

        eventPublisher.publish(CertificateRevoked(userId, code))
        eventRepository.append(
            type = "CertificateRevoked",
            userId = userId,
            summary = "Certificate $code revoked from ${user.fullName}",
        )
        authz.recordAudit(
            actorUserId = actor,
            action = "certificate.revoked",
            targetType = "user",
            targetId = userId.toString(),
            reason = reason,
            detail = "code=$code",
        )
        return updated
    }

    suspend fun awardBadge(
        actor: UserId,
        userId: UserId,
        name: String,
        reason: String? = null,
    ): Portfolio {
        val user = userRepository.findById(userId) ?: throw UserDomainError.UserNotFound(userId)
        authz.requirePermission(actor, Grant.BadgeAward, authz.targetForUser(user))
        val badge = ElevateCatalog.findBadge(name)
            ?: throw IllegalArgumentException("Unknown badge name: $name")
        val portfolio = portfolioRepository.getByUserId(userId)
        if (name in portfolio.badges) return portfolio

        val updated = portfolio.copy(badges = portfolio.badges + name)
        portfolioRepository.save(updated)

        val now = Clock.System.now().epochSeconds
        val award = AwardRecord(
            id = Uuid.generateV7().toString(),
            userId = userId.toString(),
            kind = AwardKind.Badge,
            code = badge.name,
            title = badge.name,
            points = badge.cptdPoints,
            awarderUserId = actor.toString(),
            status = AwardStatus.Active,
            issuedAt = now,
            verificationCode = "ELV-${TokenCrypto.generateShortCode(10)}",
        )
        store.mutex.withLock { store.awards += award }

        eventPublisher.publish(BadgeAwarded(userId, name))
        eventRepository.append(
            type = "BadgeAwarded",
            userId = userId,
            summary = "Badge ${badge.name} awarded to ${user.fullName}",
            detail = badge.category,
        )
        authz.recordAudit(
            actorUserId = actor,
            action = "badge.awarded",
            targetType = "award",
            targetId = award.id,
            reason = reason,
            detail = "recipient=$userId, badge=$name",
        )
        return updated
    }

    suspend fun revokeBadge(
        actor: UserId,
        userId: UserId,
        name: String,
        reason: String? = null,
    ): Portfolio {
        val user = userRepository.findById(userId) ?: throw UserDomainError.UserNotFound(userId)
        authz.requirePermission(actor, Grant.BadgeRevoke, authz.targetForUser(user))
        val portfolio = portfolioRepository.getByUserId(userId)
        if (name !in portfolio.badges) return portfolio

        val updated = portfolio.copy(badges = portfolio.badges - name)
        portfolioRepository.save(updated)

        val now = Clock.System.now().epochSeconds
        store.mutex.withLock {
            for (i in store.awards.indices) {
                val rec = store.awards[i]
                if (rec.userId == userId.toString() &&
                    rec.kind == AwardKind.Badge &&
                    rec.code == name &&
                    rec.status == AwardStatus.Active
                ) {
                    store.awards[i] = rec.copy(
                        status = AwardStatus.Revoked,
                        revokedAt = now,
                        revocationReason = reason?.trim(),
                    )
                }
            }
        }

        eventPublisher.publish(BadgeRevoked(userId, name))
        eventRepository.append(
            type = "BadgeRevoked",
            userId = userId,
            summary = "Badge $name revoked from ${user.fullName}",
        )
        authz.recordAudit(
            actorUserId = actor,
            action = "badge.revoked",
            targetType = "user",
            targetId = userId.toString(),
            reason = reason,
            detail = "badge=$name",
        )
        return updated
    }
}
