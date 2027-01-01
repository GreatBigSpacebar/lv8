package za.org.ecdoe.elevate.data.repository

import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import za.org.ecdoe.elevate.Portfolio
import za.org.ecdoe.elevate.data.schema.tables.UserPortfolios
import za.org.ecdoe.elevate.value.UserId

interface PortfolioRepository {
    suspend fun getByUserId(userId: UserId): Portfolio
    suspend fun save(portfolio: Portfolio)
}

class ExposedPortfolioRepository(private val db: Database) : PortfolioRepository {
    override suspend fun getByUserId(userId: UserId): Portfolio = transaction(db) {
        UserPortfolios.selectAll().where { UserPortfolios.user_id eq userId.value }
            .singleOrNull()
            ?.let {
                Portfolio(
                    userId = userId,
                    certificates = it[UserPortfolios.certificates],
                    badges = it[UserPortfolios.badges],
                )
            } ?: Portfolio(userId = userId, certificates = emptyList(), badges = emptyList())
    }

    override suspend fun save(portfolio: Portfolio): Unit = transaction(db) {
        val updated = UserPortfolios.update({ UserPortfolios.user_id eq portfolio.userId.value }) {
            it[UserPortfolios.certificates] = portfolio.certificates
            it[UserPortfolios.badges] = portfolio.badges
        }
        if (updated == 0) {
            UserPortfolios.insert {
                it[UserPortfolios.user_id] = portfolio.userId.value
                it[UserPortfolios.certificates] = portfolio.certificates
                it[UserPortfolios.badges] = portfolio.badges
            }
        }
    }
}
