package za.org.ecdoe.elevate.data.schema.tables

import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.Table

object UserPortfolios : Table("user_portfolios") {
    val user_id = uuid("user_id").references(UserAccounts.id, onDelete = ReferenceOption.CASCADE)
    val certificates = array<String>("certificates").default(emptyList())
    val badges = array<String>("badges").default(emptyList())

    override val primaryKey = PrimaryKey(user_id)
}
