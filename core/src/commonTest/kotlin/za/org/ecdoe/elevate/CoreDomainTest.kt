package za.org.ecdoe.elevate

import za.org.ecdoe.elevate.auth.DefaultRoles
import za.org.ecdoe.elevate.auth.DirectGrant
import za.org.ecdoe.elevate.auth.Grant
import za.org.ecdoe.elevate.auth.PermissionScope
import za.org.ecdoe.elevate.auth.PermissionTarget
import za.org.ecdoe.elevate.auth.RoleAssignment
import za.org.ecdoe.elevate.auth.can
import za.org.ecdoe.elevate.reporting.ReportingPrivacy
import za.org.ecdoe.elevate.value.EcdoeGeography
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.UserId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.uuid.ExperimentalUuidApi

@OptIn(ExperimentalUuidApi::class)
class CoreDomainTest {
    @Test
    fun `email address accepts uppercase letters and normalizes`() {
        val email = Email("Sipho.Dlamini@ECDOE.ORG.ZA")
        assertEquals("sipho.dlamini@ecdoe.org.za", email.normalized())
    }

    @Test
    fun `can checks direct grants first then role assignments and respects scope`() {
        val actor = UserId()
        val bcmTarget = PermissionTarget(userId = "u1", cmcCode = "BCM-ELC", districtCode = "BCM")
        val nmbTarget = PermissionTarget(userId = "u2", cmcCode = "NMB-GQB", districtCode = "NMB")

        val districtRole = listOf(RoleAssignment(DefaultRoles.districtOfficial, PermissionScope.District("BCM")))
        assertTrue(can(actor, Grant.UserWrite, bcmTarget, emptyList(), districtRole))
        assertFalse(can(actor, Grant.UserWrite, nmbTarget, emptyList(), districtRole))
        assertFalse(can(actor, Grant.SettingsSignupMode, bcmTarget, emptyList(), districtRole))

        val directProvinceGrant = listOf(DirectGrant(Grant.ReportRead, PermissionScope.Province))
        assertTrue(can(actor, Grant.ReportRead, nmbTarget, directProvinceGrant, districtRole))
    }

    @Test
    fun `lifecycle prevents skipping from Active straight to Deleted`() {
        assertFalse(AccountLifecycle.canTransition(UserStatus.Active, UserStatus.Deleted))
        assertTrue(AccountLifecycle.canTransition(UserStatus.Active, UserStatus.Archived))
        assertTrue(AccountLifecycle.canTransition(UserStatus.Archived, UserStatus.Deleted))
    }

    @Test
    fun `geography links circuits to their parent districts and resolves EMIS schools`() {
        val cmc = EcdoeGeography.findCircuit("BCM-ELC")
        assertNotNull(cmc)
        assertEquals("BCM", cmc.districtCode)
        assertNotNull(EcdoeGeography.findSchoolByEmis("200200101"))
    }

    @Test
    fun `reporting privacy suppresses counts below five`() {
        val small = ReportingPrivacy.suppress("Indian", 3)
        assertTrue(small.suppressed)
        assertEquals("<5", small.countDisplay)

        val zero = ReportingPrivacy.suppress("Other", 0)
        assertFalse(zero.suppressed)
        assertEquals("0", zero.countDisplay)
    }
}
