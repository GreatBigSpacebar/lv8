package za.org.ecdoe.elevate.services

import za.org.ecdoe.elevate.ElevateCatalog
import za.org.ecdoe.elevate.Portfolio
import za.org.ecdoe.elevate.data.repository.DomainEventRepository
import za.org.ecdoe.elevate.data.repository.PortfolioRepository
import za.org.ecdoe.elevate.data.repository.UserRepository
import za.org.ecdoe.elevate.rx.BadgeAwarded
import za.org.ecdoe.elevate.rx.BadgeRevoked
import za.org.ecdoe.elevate.rx.CertificateAwarded
import za.org.ecdoe.elevate.rx.CertificateRevoked
import za.org.ecdoe.elevate.rx.EventPublisher
import za.org.ecdoe.elevate.throwable.UserDomainError
import za.org.ecdoe.elevate.value.UserId

class PortfolioService(
    private val userRepository: UserRepository,
    private val portfolioRepository: PortfolioRepository,
    private val eventRepository: DomainEventRepository,
    private val eventPublisher: EventPublisher,
) {
    suspend fun getPortfolio(userId: UserId): Portfolio {
        userRepository.findById(userId) ?: throw UserDomainError.UserNotFound(userId)
        return portfolioRepository.getByUserId(userId)
    }

    suspend fun awardCertificate(userId: UserId, code: String): Portfolio {
        val user = userRepository.findById(userId) ?: throw UserDomainError.UserNotFound(userId)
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
        eventPublisher.publish(CertificateAwarded(userId, code))
        eventRepository.append(
            type = "CertificateAwarded",
            userId = userId,
            summary = "Certificate $code awarded to ${user.fullName}",
            detail = cert.name,
        )
        return updated
    }

    suspend fun revokeCertificate(userId: UserId, code: String): Portfolio {
        val user = userRepository.findById(userId) ?: throw UserDomainError.UserNotFound(userId)
        val portfolio = portfolioRepository.getByUserId(userId)
        if (code !in portfolio.certificates) return portfolio

        val updated = portfolio.copy(certificates = portfolio.certificates - code)
        portfolioRepository.save(updated)
        eventPublisher.publish(CertificateRevoked(userId, code))
        eventRepository.append(
            type = "CertificateRevoked",
            userId = userId,
            summary = "Certificate $code revoked from ${user.fullName}",
        )
        return updated
    }

    suspend fun awardBadge(userId: UserId, name: String): Portfolio {
        val user = userRepository.findById(userId) ?: throw UserDomainError.UserNotFound(userId)
        val badge = ElevateCatalog.findBadge(name)
            ?: throw IllegalArgumentException("Unknown badge name: $name")
        val portfolio = portfolioRepository.getByUserId(userId)
        if (name in portfolio.badges) return portfolio

        val updated = portfolio.copy(badges = portfolio.badges + name)
        portfolioRepository.save(updated)
        eventPublisher.publish(BadgeAwarded(userId, name))
        eventRepository.append(
            type = "BadgeAwarded",
            userId = userId,
            summary = "Badge ${badge.name} awarded to ${user.fullName}",
            detail = badge.category,
        )
        return updated
    }

    suspend fun revokeBadge(userId: UserId, name: String): Portfolio {
        val user = userRepository.findById(userId) ?: throw UserDomainError.UserNotFound(userId)
        val portfolio = portfolioRepository.getByUserId(userId)
        if (name !in portfolio.badges) return portfolio

        val updated = portfolio.copy(badges = portfolio.badges - name)
        portfolioRepository.save(updated)
        eventPublisher.publish(BadgeRevoked(userId, name))
        eventRepository.append(
            type = "BadgeRevoked",
            userId = userId,
            summary = "Badge $name revoked from ${user.fullName}",
        )
        return updated
    }
}
