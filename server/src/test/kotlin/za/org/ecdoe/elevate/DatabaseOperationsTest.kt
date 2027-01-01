package za.org.ecdoe.elevate

import org.jetbrains.exposed.v1.core.Schema
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.koin.core.context.GlobalContext.startKoin
import org.koin.core.context.stopKoin
import org.koin.test.KoinTest
import org.koin.test.get
import za.org.ecdoe.elevate.di.dataModule
import za.org.ecdoe.elevate.data.schema.SchemaEnvironment
import za.org.ecdoe.elevate.data.schema.tables.UserAccounts
import za.org.ecdoe.elevate.data.schema.tables.UserProfiles
import za.org.ecdoe.elevate.di.securityModule
import za.org.ecdoe.elevate.value.EducationJurisdiction
import za.org.ecdoe.elevate.value.Ethnicity
import za.org.ecdoe.elevate.value.Gender
import za.org.ecdoe.elevate.value.UserId
import za.org.ecdoe.elevate.value.email
import za.org.ecdoe.elevate.value.tel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
class DatabaseOperationsTest: KoinTest {

    lateinit var db: Database
    lateinit var uuId: Uuid
    lateinit var schema: Schema

    @BeforeTest
    fun setUp() {

        startKoin {
            modules(securityModule(), dataModule())
        }


        db = get<Database>()
        uuId = Uuid.generateV7()
        schema = SchemaEnvironment.SCHEMA
        transaction(db) {
            SchemaUtils.createSchema(schema)
            println("schema:\t${connection.schema}")
            SchemaUtils.setSchema(schema)
            println("schema:\t${connection.schema}")
            SchemaUtils.create(UserAccounts, UserProfiles)
        }


    }

    @Test
    fun `can create user with profile`() {
        transaction(db) {
            SchemaUtils.setSchema(schema)
            println("schema:\t${connection.schema}")
            val userId = UserId(uuId)
            val emailAddress = "user@example.com".email.value
            UserAccounts.insert {
                it[id] = userId.value
                it[email] = emailAddress
                it[username] = "Theo"
                it[hash] = "Theo"
                it[ts_updated]= Clock.System.now().epochSeconds
            }
            UserProfiles.insert {
                it[id] = userId.value
                it[first_names] = "Igeaux Moon Star".split(Regex("\\s"))
                it[family_name] = "Mortiphaese"

                it[date_of_birth] = 0L
                it[ethnicity] = Ethnicity.African
                it[gender] = Gender.Male
                it[is_disabled] = false
                it[designation] = Designation.Unspecified.value

                it[sace_number] = "1984684984"
                it[contact_numbers] = listOf("0741236985".tel.value, "0736549512".tel.value)
                it[contact_emails] = listOf(emailAddress)
                it[jurisdiction] = EducationJurisdiction.HeadOffice.jurisdiction


            }
        }
    }

    @Test
    fun `can delete user & cascade profile`() {
        transaction(db) {
            SchemaUtils.setSchema(schema)

            UserAccounts.deleteWhere {
                id eq UserId(uuId).value
            }
        }
    }

    @AfterTest
    fun tearDown() {
        transaction(db) {
            SchemaUtils.setSchema(SchemaEnvironment.SCHEMA)

            SchemaUtils.dropSchema(
                SchemaEnvironment.SCHEMA,
                cascade = true,
            )

        }

        stopKoin()
    }
}