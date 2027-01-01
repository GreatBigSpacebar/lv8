package za.org.ecdoe.elevate.core.services

import kotlinx.coroutines.test.runTest
import za.org.ecdoe.elevate.UserStatus
import za.org.ecdoe.elevate.auth.DefaultRoles
import za.org.ecdoe.elevate.auth.Grant
import za.org.ecdoe.elevate.auth.PermissionScope
import za.org.ecdoe.elevate.auth.RoleAssignment
import za.org.ecdoe.elevate.auth.RoleKey
import za.org.ecdoe.elevate.auth.SignupMode
import za.org.ecdoe.elevate.data.repository.ElevatePlatformStore
import za.org.ecdoe.elevate.data.repository.InMemoryAuthRepository
import za.org.ecdoe.elevate.data.repository.InMemoryDomainEventRepository
import za.org.ecdoe.elevate.data.repository.InMemoryElevateStore
import za.org.ecdoe.elevate.data.repository.InMemoryPortfolioRepository
import za.org.ecdoe.elevate.data.repository.InMemoryUserRepository
import za.org.ecdoe.elevate.dto.AssignGrantRequest
import za.org.ecdoe.elevate.dto.AssignRoleRequest
import za.org.ecdoe.elevate.dto.CreateInviteRequest
import za.org.ecdoe.elevate.dto.CreateSessionRequest
import za.org.ecdoe.elevate.dto.OfflineSyncItem
import za.org.ecdoe.elevate.dto.ReviewEvidenceRequest
import za.org.ecdoe.elevate.dto.SignupRequest
import za.org.ecdoe.elevate.dto.SubmitEvidenceRequest
import za.org.ecdoe.elevate.learning.AwardStatus
import za.org.ecdoe.elevate.learning.EvidenceStatus
import za.org.ecdoe.elevate.reporting.ReportingPrivacy
import za.org.ecdoe.elevate.rx.DefaultEventPublisher
import za.org.ecdoe.elevate.security.EmailDeliveryResult
import za.org.ecdoe.elevate.security.EmailSender
import za.org.ecdoe.elevate.security.OutboxEmailSender
import za.org.ecdoe.elevate.security.PolicyMalwareScanner
import za.org.ecdoe.elevate.security.auth.jwt.JwtManager_Impl
import za.org.ecdoe.elevate.security.auth.password.PasswordHashProvider
import za.org.ecdoe.elevate.services.AccountSecurityService
import za.org.ecdoe.elevate.services.AuthenticationService
import za.org.ecdoe.elevate.services.AuthorizationService
import za.org.ecdoe.elevate.services.InviteAndSettingsService
import za.org.ecdoe.elevate.services.LearningService
import za.org.ecdoe.elevate.services.ReportingService
import za.org.ecdoe.elevate.services.UserService
import za.org.ecdoe.elevate.throwable.UserDomainError
import za.org.ecdoe.elevate.value.Email
import za.org.ecdoe.elevate.value.UserId
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock

class PlatformRoadmapTest {

    private class CapturingEmailSender(private val mode: EmailDeliveryResult = EmailDeliveryResult.OUTBOX_DEV) : EmailSender {
        val sentBodies = mutableListOf<String>()
        override fun send(toEmail: String, subject: String, body: String): EmailDeliveryResult {
            sentBodies += body
            return mode
        }
        fun lastToken(): String {
            val body = sentBodies.last()
            return body.lineSequence()
                .firstOrNull { it.startsWith("Invitation token:") }
                ?.substringAfter("Invitation token:")?.trim()
                ?: body.lines().first { it.length >= 20 }.trim()
        }
    }

    private object TestHasher : PasswordHashProvider {
        override fun hashPassword(plainPassword: String): String = "test:$plainPassword"
        override fun verifyPassword(hash: String, plainPassword: String): Boolean = hash == "test:$plainPassword"
    }

    private data class Harness(
        val inMem: InMemoryElevateStore,
        val platform: ElevatePlatformStore,
        val emailSender: CapturingEmailSender,
        val authz: AuthorizationService,
        val invites: InviteAndSettingsService,
        val security: AccountSecurityService,
        val authn: AuthenticationService,
        val users: UserService,
        val learning: LearningService,
        val reporting: ReportingService,
        val adminId: UserId,
        val districtOfficialId: UserId,
        val educatorId: UserId,
    )

    private fun newHarness(): Harness {
        val inMem = InMemoryElevateStore(TestHasher, seedDemoUsers = true)
        val platform = ElevatePlatformStore(defaultSignupMode = SignupMode.TOKEN_ONLY).also {
            it.seedDemoRelationships(inMem.demoUsersByUsername)
        }
        val userRepo = InMemoryUserRepository(inMem)
        val authRepo = InMemoryAuthRepository(inMem)
        val portfolioRepo = InMemoryPortfolioRepository(inMem)
        val eventRepo = InMemoryDomainEventRepository(inMem)
        val emailSender = CapturingEmailSender()
        val authz = AuthorizationService(platform, userRepo)
        val invites = InviteAndSettingsService(platform, authz, emailSender)
        val security = AccountSecurityService(platform, userRepo, authz, emailSender)
        val authn = AuthenticationService(
            authRepo, userRepo, eventRepo, TestHasher, JwtManager_Impl(), authz, invites, security,
        )
        val users = UserService(userRepo, eventRepo, DefaultEventPublisher(), authz, security)
        val learning = LearningService(platform, userRepo, portfolioRepo, authz, PolicyMalwareScanner())
        val reporting = ReportingService(platform, userRepo, authz, learning)
        return Harness(
            inMem = inMem,
            platform = platform,
            emailSender = emailSender,
            authz = authz,
            invites = invites,
            security = security,
            authn = authn,
            users = users,
            learning = learning,
            reporting = reporting,
            adminId = inMem.demoUsersByUsername.getValue("sdlamini"),
            districtOfficialId = inMem.demoUsersByUsername.getValue("nmokoena"),
            educatorId = inMem.demoUsersByUsername.getValue("pnaidoo"),
        )
    }

    @Test
    fun `uppercase email addresses are accepted and normalized`() = runTest {
        val h = newHarness()
        val email = Email("Teacher.One@ECDOE.ORG.ZA")
        assertEquals("teacher.one@ecdoe.org.za", email.normalized())
        val found = h.users.getUserById(h.adminId, h.adminId)
        assertTrue(found != null)
    }

    @Test
    fun `token only mode rejects missing, wrong, mismatched, reused, and revoked invites`() = runTest {
        val h = newHarness()
        // Missing token rejected
        assertFailsWith<UserDomainError.InviteInvalid> {
            h.authn.signUp(SignupRequest(email = "new1@ecdoe.org.za", username = "new1", password = "Password123!"))
        }

        // Create invite for invited@ecdoe.org.za
        h.invites.createInvite(h.adminId, CreateInviteRequest(email = "INVITED@ECDOE.ORG.ZA", expires_hours = 72))
        val token = h.emailSender.lastToken()

        // Mismatched email rejected
        assertFailsWith<UserDomainError.InviteInvalid> {
            h.authn.signUp(
                SignupRequest(
                    email = "other@ecdoe.org.za",
                    username = "other",
                    password = "Password123!",
                    invite_token = token,
                ),
            )
        }

        // Valid signup succeeds once
        val created = h.authn.signUp(
            SignupRequest(
                email = "invited@ecdoe.org.za",
                username = "invited1",
                password = "Password123!",
                first_name = "Lindiwe",
                family_name = "Khumalo",
                invite_token = token,
            ),
        )
        assertEquals("invited@ecdoe.org.za", created.credentials.email.normalized())

        // Reuse rejected
        assertFailsWith<UserDomainError.InviteInvalid> {
            h.authn.signUp(
                SignupRequest(
                    email = "invited@ecdoe.org.za",
                    username = "invited2",
                    password = "Password123!",
                    invite_token = token,
                ),
            )
        }

        // Revoked invite rejected
        val second = h.invites.createInvite(h.adminId, CreateInviteRequest(email = "revoked@ecdoe.org.za"))
        val secondToken = h.emailSender.lastToken()
        h.invites.revokeInvite(h.adminId, second.id, "No longer needed")
        assertFailsWith<UserDomainError.InviteInvalid> {
            h.authn.signUp(
                SignupRequest(
                    email = "revoked@ecdoe.org.za",
                    username = "revoked1",
                    password = "Password123!",
                    invite_token = secondToken,
                ),
            )
        }
    }

    @Test
    fun `dev outbox sender writes files only in dev mode and fails otherwise`() {
        val dir = File(System.getProperty("java.io.tmpdir"), "elevate-outbox-test-${System.nanoTime()}")
        try {
            val prodSender = OutboxEmailSender(mode = null, outboxDir = dir)
            assertEquals(EmailDeliveryResult.FAILED, prodSender.send("a@b.org", "Test", "Body"))

            val devSender = OutboxEmailSender(mode = "dev", outboxDir = dir)
            assertEquals(EmailDeliveryResult.OUTBOX_DEV, devSender.send("a@b.org", "Test", "Body"))
            assertTrue(dir.listFiles()?.isNotEmpty() == true)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `rbac enforces scope, blocks privilege escalation, and protects last admin`() = runTest {
        val h = newHarness()

        // District official cannot assign provincial admin role (privilege escalation)
        h.platform.userGrants.getOrPut(h.districtOfficialId) { mutableListOf() } +=
            za.org.ecdoe.elevate.auth.DirectGrant(Grant.RoleAssign, PermissionScope.District("BCM"))

        assertFailsWith<UserDomainError.PrivilegeEscalation> {
            h.authz.assignRole(
                actor = h.districtOfficialId,
                targetUserId = h.educatorId,
                request = AssignRoleRequest(RoleKey.Admin, "province"),
            )
        }

        // Cannot assign a grant actor does not hold
        assertFailsWith<UserDomainError.PrivilegeEscalation> {
            h.authz.assignDirectGrant(
                actor = h.districtOfficialId,
                targetUserId = h.educatorId,
                request = AssignGrantRequest(Grant.UserPurge, "province"),
            )
        }

        // Last provincial admin cannot be removed
        assertFailsWith<UserDomainError.LastAdminProtected> {
            h.authz.revokeRole(h.adminId, h.adminId, RoleKey.Admin, "province")
        }

        // Promote a second admin, then revoking the first succeeds
        h.authz.assignRole(h.adminId, h.districtOfficialId, AssignRoleRequest(RoleKey.Admin, "province"))
        h.authz.revokeRole(h.adminId, h.adminId, RoleKey.Admin, "province")
        assertTrue(h.authz.getRoleAssignments(h.districtOfficialId).any { it.role.key == RoleKey.Admin })
    }

    @Test
    fun `sensitive profile fields are redacted for viewers without read sensitive grant`() = runTest {
        val h = newHarness()
        val viewer = h.inMem.demoUsersByUsername.getValue("tndlovu")
        val target = h.inMem.demoUsersByUsername.getValue("nmokoena")

        // Grant only basic user.read at Province scope (NOT user.read_sensitive)
        h.platform.userGrants.getOrPut(viewer) { mutableListOf() } +=
            za.org.ecdoe.elevate.auth.DirectGrant(Grant.UserRead, PermissionScope.Province)

        val seen = h.users.getUserById(viewer, target)!!
        assertNull(seen.profile.persalNumber)
    }

    @Test
    fun `session revocation increments token version`() = runTest {
        val h = newHarness()
        val before = h.authz.getTokenVersion(h.adminId)
        h.security.revokeSessions(h.adminId, h.adminId, "Sign out all")
        val after = h.authz.getTokenVersion(h.adminId)
        assertNotEquals(before, after)
        assertEquals(before + 1, after)
    }

    @Test
    fun `self review is blocked and valid approval auto awards credential`() = runTest {
        val h = newHarness()
        h.invites.createInvite(h.adminId, CreateInviteRequest(email = "learner@ecdoe.org.za"))
        val token = h.emailSender.lastToken()
        val learner = h.authn.signUp(
            SignupRequest(
                email = "learner@ecdoe.org.za",
                username = "learner1",
                password = "Password123!",
                first_name = "Zama",
                family_name = "Moyo",
                invite_token = token,
            ),
        )
        val programme = h.learning.listProgrammes().first { it.code == "PRG-FND-101" }
        val now = Clock.System.now().epochSeconds
        val session = h.learning.createSession(
            h.adminId,
            CreateSessionRequest(programme.id, "Test Induction", "BCM", "BCM-ELC", now, now + 3600),
        )
        val enr = h.learning.enroll(learner.id, session.id)
        h.learning.checkInAttendance(learner.id, session.id, session.checkInCode, "req-chk-1")
        val (ev, _) = h.learning.submitEvidence(
            learner.id,
            SubmitEvidenceRequest(enr.id, "Reflection", "Applied safeguarding checklist", client_request_id = "req-ev-1"),
        )

        // Educator cannot approve their own evidence
        assertFailsWith<UserDomainError.SelfReviewBlocked> {
            h.learning.reviewEvidence(learner.id, ev.id, ReviewEvidenceRequest(EvidenceStatus.Approved))
        }

        // Admin approves -> auto-awards certificate
        val (reviewed, award) = h.learning.reviewEvidence(
            h.adminId, ev.id, ReviewEvidenceRequest(EvidenceStatus.Approved, "Looks solid"),
        )
        assertEquals(EvidenceStatus.Approved, reviewed.status)
        assertEquals("EC-FND-101", award?.code)

        // Public verification reflects Active, then Revoked
        val vActive = h.learning.verifyCredential(award!!.verificationCode)
        assertEquals(AwardStatus.Active, vActive?.status)
        h.learning.revokeAward(h.adminId, award.id, "Issued in error")
        val vRevoked = h.learning.verifyCredential(award.verificationCode)
        assertEquals(AwardStatus.Revoked, vRevoked?.status)
    }

    @Test
    fun `small group suppression hides counts below 5 and district reports respect scope`() = runTest {
        val h = newHarness()
        val bucket = ReportingPrivacy.suppress("Indian", 2)
        assertTrue(bucket.suppressed)
        assertEquals("<5", bucket.displayCount)

        // BCM official can read BCM report but NOT SB report
        val bcm = h.reporting.buildComplianceReport(h.districtOfficialId, "BCM")
        assertEquals("BCM", bcm.scopeLabel)
        assertFailsWith<UserDomainError.Forbidden> {
            h.reporting.buildComplianceReport(h.districtOfficialId, "SB")
        }
    }

    @Test
    fun `offline batch sync deduplicates repeated client_request_id`() = runTest {
        val h = newHarness()
        val programme = h.learning.listProgrammes().first { it.code == "PRG-FND-101" }
        val now = Clock.System.now().epochSeconds
        val session = h.learning.createSession(
            h.adminId,
            CreateSessionRequest(programme.id, "Offline Test", "BCM", "BCM-ELC", now, now + 3600),
        )
        h.learning.enroll(h.educatorId, session.id)

        val item = OfflineSyncItem(
            client_request_id = "offline-uuid-123",
            kind = "checkin",
            session_id = session.id,
            check_in_code = session.checkInCode,
        )
        val first = h.learning.processOfflineBatch(h.educatorId, listOf(item))
        val second = h.learning.processOfflineBatch(h.educatorId, listOf(item))
        assertEquals("applied", first.first().status)
        assertEquals("duplicate_ignored", second.first().status)
    }

    @Test
    fun `post purge anonymisation scrubs expired records after 120 days`() = runTest {
        val h = newHarness()
        val targetId = h.inMem.demoUsersByUsername.getValue("padams")
        h.security.queuePurgedAccount(targetId)
        val farFuture = Clock.System.now().epochSeconds + 121L * 86400L
        val count = h.security.anonymiseExpiredPurgedRecords(farFuture)
        assertEquals(1, count)
        assertTrue(h.platform.awards.none { it.userId == targetId.toString() })
    }
}
