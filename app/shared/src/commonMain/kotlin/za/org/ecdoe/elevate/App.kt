package za.org.ecdoe.elevate

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import za.org.ecdoe.elevate.auth.SignupMode
import za.org.ecdoe.elevate.learning.AwardStatus
import za.org.ecdoe.elevate.learning.EvidenceStatus
import za.org.ecdoe.elevate.state.AuthMode
import za.org.ecdoe.elevate.state.ElevateStateHolder
import za.org.ecdoe.elevate.state.ElevateTab
import za.org.ecdoe.elevate.state.ElevateUiState
import za.org.ecdoe.elevate.ui.components.AsyncState
import za.org.ecdoe.elevate.ui.components.DelayedSpinner
import za.org.ecdoe.elevate.ui.components.LockedSubmitButton
import za.org.ecdoe.elevate.ui.components.ScopedErrorBanner
import za.org.ecdoe.elevate.ui.components.SkeletonRow
import za.org.ecdoe.elevate.ui.components.TailoredEmptyState
import za.org.ecdoe.elevate.ui.components.ValidatedTextField
import za.org.ecdoe.elevate.ui.components.VerificationBadge
import za.org.ecdoe.elevate.ui.components.compactCount
import za.org.ecdoe.elevate.ui.components.orNotProvided
import za.org.ecdoe.elevate.value.EcdoeGeography

private val ElevateColors = lightColorScheme(
    primary = Color(0xFF0F4C5C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEBF3F5),
    onPrimaryContainer = Color(0xFF0F4C5C),
    background = Color(0xFFF6F7F9),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFE2E8F0),
    error = Color(0xFFB91C1C),
)

@Composable
fun App() {
    val holder = remember { ElevateStateHolder() }
    val state by holder.state.collectAsState()

    MaterialTheme(colorScheme = ElevateColors) {
        Surface(
            modifier = Modifier.fillMaxSize().safeContentPadding(),
            color = MaterialTheme.colorScheme.background,
        ) {
            if (state.currentUser == null) {
                AuthScreen(state, holder)
            } else {
                WorkspaceScreen(state, holder)
            }
        }
    }
}

@Composable
private fun AuthScreen(state: ElevateUiState, holder: ElevateStateHolder) {
    var identifier by remember { mutableStateOf("sdlamini") }
    var password by remember { mutableStateOf("Elevate2027!") }
    var email by remember { mutableStateOf("") }
    var firstName by remember { mutableStateOf("") }
    var familyName by remember { mutableStateOf("") }
    var schoolEmis by remember { mutableStateOf("") }
    var inviteToken by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Elevate", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Eastern Cape Department of Education",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                state.error?.let {
                    ScopedErrorBanner(
                        message = it,
                        requestId = state.errorRequestId,
                        onDismiss = { holder.clearFeedback() },
                    )
                }
                state.message?.let {
                    Text(it, color = Color(0xFF15803D), style = MaterialTheme.typography.bodySmall)
                }

                when (state.authMode) {
                    AuthMode.SignIn -> {
                        ValidatedTextField(
                            value = identifier,
                            onValueChange = { identifier = it },
                            label = "Username or email",
                            validator = { if (it.isBlank()) "Enter your username or email." else null },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        ValidatedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = "Password",
                            visualTransformation = PasswordVisualTransformation(),
                            validator = { if (it.length < 8) "Minimum 8 characters." else null },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        LockedSubmitButton(
                            text = "Sign in",
                            submittingText = "Signing in...",
                            isSubmitting = state.isSubmitting,
                            onClick = { holder.signIn(identifier, password) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { holder.setAuthMode(AuthMode.SignUp) }) {
                                Text("Create account")
                            }
                            TextButton(onClick = { holder.setAuthMode(AuthMode.ResetPassword) }) {
                                Text("Reset password")
                            }
                        }
                    }

                    AuthMode.SignUp -> {
                        Text(
                            if (state.signupMode == SignupMode.TOKEN_ONLY) {
                                "Invite-only signup is enabled. Enter the single-use token from your invitation."
                            } else {
                                "Open signup is enabled."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        ValidatedTextField(
                            value = firstName,
                            onValueChange = { firstName = it },
                            label = "First name",
                            validator = {
                                if (it.length > UserProfile.FirstNameMaxLength) "Max ${UserProfile.FirstNameMaxLength} characters." else null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        ValidatedTextField(
                            value = familyName,
                            onValueChange = { familyName = it },
                            label = "Family name",
                            validator = {
                                if (it.length > UserProfile.FamilyNameMaxLength) "Max ${UserProfile.FamilyNameMaxLength} characters." else null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        ValidatedTextField(
                            value = identifier,
                            onValueChange = { identifier = it },
                            label = "Username",
                            validator = { if (it.isBlank()) "Username is required." else null },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        ValidatedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = "Primary email",
                            validator = { if (!it.contains("@")) "Enter a valid email address." else null },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        ValidatedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = "Password (min 8 chars)",
                            visualTransformation = PasswordVisualTransformation(),
                            validator = { if (it.length < 8) "Minimum 8 characters." else null },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = schoolEmis,
                            onValueChange = { schoolEmis = it },
                            label = { Text("School EMIS number (optional)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                        if (state.signupMode == SignupMode.TOKEN_ONLY) {
                            ValidatedTextField(
                                value = inviteToken,
                                onValueChange = { inviteToken = it },
                                label = "Invitation token",
                                validator = { if (it.isBlank()) "Invitation token is required." else null },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        LockedSubmitButton(
                            text = "Create account",
                            submittingText = "Creating...",
                            isSubmitting = state.isSubmitting,
                            onClick = { holder.signUp(identifier, email, password, firstName, familyName, schoolEmis, inviteToken) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(onClick = { holder.setAuthMode(AuthMode.SignIn) }) {
                            Text("Back to sign in")
                        }
                    }

                    AuthMode.ResetPassword -> {
                        Text(
                            "Direct password reset is disabled for security. Request a single-use expiring reset link instead.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        ValidatedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = "Account email",
                            validator = { if (!it.contains("@")) "Enter a valid email address." else null },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        LockedSubmitButton(
                            text = "Send reset link",
                            submittingText = "Sending...",
                            isSubmitting = state.isSubmitting,
                            onClick = { holder.requestPasswordResetLink(email) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(onClick = { holder.setAuthMode(AuthMode.SignIn) }) {
                            Text("Back to sign in")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceScreen(state: ElevateUiState, holder: ElevateStateHolder) {
    Scaffold(
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Elevate · ${state.activeTab.label}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    TextButton(onClick = { holder.signOut() }) {
                        Text("Sign out")
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ElevateTab.entries.forEach { tab ->
                        val selected = state.activeTab == tab
                        if (selected) {
                            Button(onClick = { holder.selectTab(tab) }) { Text(tab.label, maxLines = 1) }
                        } else {
                            OutlinedButton(onClick = { holder.selectTab(tab) }) { Text(tab.label, maxLines = 1) }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            DelayedSpinner(isLoading = state.loadState is AsyncState.Loading, label = "Loading records...")

            state.error?.let {
                ScopedErrorBanner(
                    message = it,
                    requestId = state.errorRequestId,
                    onDismiss = { holder.clearFeedback() },
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            state.message?.let {
                Text(it, color = Color(0xFF15803D), style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (state.loadState is AsyncState.Loading) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(3) { SkeletonRow() }
                }
            } else {
                when (state.activeTab) {
                    ElevateTab.Overview -> OverviewTab(state, holder)
                    ElevateTab.Learning -> LearningTab(state, holder)
                    ElevateTab.Directory -> DirectoryTab(state, holder)
                    ElevateTab.Profile -> ProfileTab(state, holder)
                    ElevateTab.Portfolio -> PortfolioTab(state, holder)
                    ElevateTab.Reports -> ReportsTab(state, holder)
                    ElevateTab.Admin -> AdminTab(state, holder)
                    ElevateTab.Activity -> ActivityTab(state)
                }
            }
        }
    }
}

@Composable
private fun OverviewTab(state: ElevateUiState, holder: ElevateStateHolder) {
    val user = state.currentUser ?: return
    val portfolio = state.portfolioOf(user.id)
    val cptd = state.cptdSummaryOf(user.id)
    val progress = (cptd.totalPoints / cptd.targetPoints.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Hello, ${user.firstName}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "${user.profile.designation.value} · ${user.profile.jurisdiction.jurisdiction} · ${user.status}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("Accounts", compactCount(state.users.size), Modifier.weight(1f))
            StatCard("Certificates", "${portfolio.certificates.size}/${ElevateCatalog.certificates.size}", Modifier.weight(1f))
            StatCard("Pending evidence", compactCount(state.evidenceSubmissions.count { it.status == EvidenceStatus.Pending }), Modifier.weight(1f))
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Indicative CPTD cycle progress", fontWeight = FontWeight.SemiBold)
                Text("${cptd.totalPoints} / ${cptd.targetPoints} pts (Type 1: ${cptd.type1Points}, Type 2: ${cptd.type2Points}, Type 3: ${cptd.type3Points})", style = MaterialTheme.typography.bodySmall)
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Text(cptd.disclaimer, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { holder.selectTab(ElevateTab.Learning) }) { Text("Learning") }
            OutlinedButton(onClick = { holder.openUserProfile(user.id) }) { Text("Profile") }
            OutlinedButton(onClick = { holder.openUserPortfolio(user.id) }) { Text("Portfolio") }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun LearningTab(state: ElevateUiState, holder: ElevateStateHolder) {
    var checkInInput by remember { mutableStateOf("") }
    var evTitle by remember { mutableStateOf("") }
    var evReflection by remember { mutableStateOf("") }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Programmes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
        if (state.programmes.isEmpty()) {
            item {
                TailoredEmptyState("No programmes published yet", "District coordinators can publish CPTD programmes once permissions are assigned.")
            }
        } else {
            items(state.programmes, key = { it.id }) { p ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${p.code} · ${p.title}", fontWeight = FontWeight.SemiBold)
                        Text(p.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${p.cptdPoints} pts · ${p.durationDays} day(s) · Cert: ${p.certificateCode}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        item { Text("Workshop sessions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
        items(state.sessions, key = { it.id }) { s ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(s.title, fontWeight = FontWeight.SemiBold)
                    Text("${s.districtCode} · Code: ${s.checkInCode}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { holder.enrollInSession(s.id) }) { Text("Enrol") }
                        OutlinedTextField(
                            value = checkInInput,
                            onValueChange = { checkInInput = it },
                            label = { Text("Check-in code") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(onClick = { holder.checkInOfflineSafe(s.id, checkInInput) }) { Text("Check in") }
                    }
                }
            }
        }

        item { Text("Submit evidence", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
        item {
            val firstEnr = state.enrollments.firstOrNull { it.userId == state.currentUserId?.toString() }
            if (firstEnr == null) {
                TailoredEmptyState("No active enrolments", "Enrol in a workshop session first before submitting reflection evidence.")
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = evTitle, onValueChange = { evTitle = it }, label = { Text("Evidence title") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = evReflection, onValueChange = { evReflection = it }, label = { Text("Reflection (avoid learner personal data)") }, modifier = Modifier.fillMaxWidth())
                        Button(onClick = {
                            holder.submitEvidence(firstEnr.id, evTitle, evReflection)
                            evTitle = ""
                            evReflection = ""
                        }) { Text("Submit evidence") }
                    }
                }
            }
        }

        item { Text("Evidence review queue", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
        items(state.evidenceSubmissions, key = { it.id }) { ev ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${ev.title} · ${ev.status}", fontWeight = FontWeight.SemiBold)
                    Text(ev.reflection, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (ev.status == EvidenceStatus.Pending) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { holder.reviewEvidence(ev.id, EvidenceStatus.Approved) }) { Text("Approve") }
                            OutlinedButton(onClick = { holder.reviewEvidence(ev.id, EvidenceStatus.Rejected) }) { Text("Reject") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectoryTab(state: ElevateUiState, holder: ElevateStateHolder) {
    var query by remember { mutableStateOf("") }
    val filtered = state.users.filter {
        val q = query.trim().lowercase()
        q.isEmpty() ||
            it.fullName.lowercase().contains(q) ||
            it.credentials.username.lowercase().contains(q) ||
            it.credentials.email.value.lowercase().contains(q)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search name, username, or email") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        if (filtered.isEmpty()) {
            TailoredEmptyState("No matching accounts", "Try clearing your search query or checking the jurisdiction filter.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered, key = { it.id.toString() }) { user ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.fullName, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${user.credentials.username} · ${user.profile.jurisdiction.jurisdiction} · ${user.status}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row {
                                TextButton(onClick = { holder.openUserProfile(user.id) }) { Text("Profile") }
                                TextButton(onClick = { holder.openUserPortfolio(user.id) }) { Text("Portfolio") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileTab(state: ElevateUiState, holder: ElevateStateHolder) {
    val user = state.selectedUser ?: return
    val archived = user.isArchived()
    var familyName by remember(user.id) { mutableStateOf(user.profile.familyName) }
    var sace by remember(user.id) { mutableStateOf(user.profile.saceNumber ?: "") }
    var persal by remember(user.id) { mutableStateOf(user.profile.persalNumber ?: "") }
    var schoolEmis by remember(user.id) { mutableStateOf(user.profile.schoolEmis ?: "") }
    var newContact by remember(user.id) { mutableStateOf("") }

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(user.fullName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("${user.credentials.email.value} · Status: ${user.status}", style = MaterialTheme.typography.bodySmall)
        Text(
            "School: ${EcdoeGeography.findSchoolByEmis(user.profile.schoolEmis ?: "")?.name.orNotProvided()}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VerificationBadge("SACE", user.profile.saceVerification)
            VerificationBadge("PERSAL", user.profile.persalVerification)
        }

        if (archived) {
            Row(
                modifier = Modifier.fillMaxWidth().background(Color(0xFFF1F5F9)).padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Archived profile is read-only.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Button(onClick = { holder.updateStatus(user.id, UserStatus.Active) }) { Text("Restore") }
            }
        }

        OutlinedTextField(value = familyName, onValueChange = { familyName = it }, enabled = !archived, label = { Text("Family name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = sace, onValueChange = { sace = it }, enabled = !archived, label = { Text("SACE number") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = persal, onValueChange = { persal = it }, enabled = !archived, label = { Text("PERSAL number (optional for SGB)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = schoolEmis, onValueChange = { schoolEmis = it }, enabled = !archived, label = { Text("School EMIS (optional)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = newContact, onValueChange = { newContact = it }, enabled = !archived, label = { Text("Add contact number (+27...)") }, modifier = Modifier.fillMaxWidth())
        LockedSubmitButton(
            text = "Save profile",
            submittingText = "Saving...",
            isSubmitting = state.isSubmitting,
            enabled = !archived,
            onClick = {
                holder.updateProfile(
                    userId = user.id,
                    firstNames = user.profile.firstNames,
                    familyName = familyName,
                    designation = user.profile.designation,
                    jurisdiction = user.profile.jurisdiction,
                    saceNumber = sace,
                    persalNumber = persal,
                    schoolEmis = schoolEmis,
                    newContact = newContact.ifBlank { null },
                )
                newContact = ""
            },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Text("Account status", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(UserStatus.Active, UserStatus.Locked, UserStatus.Archived).forEach { st ->
                OutlinedButton(enabled = user.status != st, onClick = { holder.updateStatus(user.id, st) }) {
                    Text(st.name)
                }
            }
        }
    }
}

@Composable
private fun PortfolioTab(state: ElevateUiState, holder: ElevateStateHolder) {
    val user = state.selectedUser ?: return
    val portfolio = state.portfolioOf(user.id)
    val userAwards = state.awards.filter { it.userId == user.id.toString() }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Certificates · ${user.fullName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
        items(ElevateCatalog.certificates, key = { it.code }) { cert ->
            val earned = cert.code in portfolio.certificates
            val missing = ElevateCatalog.missingPrerequisites(portfolio, cert)
            val record = userAwards.firstOrNull { it.code == cert.code && it.status == AwardStatus.Active }
            Card(
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${cert.code} · ${cert.name}", fontWeight = FontWeight.SemiBold)
                        Text(
                            if (missing.isEmpty()) "${cert.cptdPoints} pts · ${record?.verificationCode?.let { "QR: $it" } ?: cert.description}"
                            else "Requires: ${missing.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (earned) {
                        OutlinedButton(onClick = { holder.revokeCertificate(user.id, cert.code) }) { Text("Revoke") }
                    } else {
                        Button(
                            onClick = { holder.awardCertificate(user.id, cert.code) },
                            colors = ButtonDefaults.buttonColors(containerColor = if (missing.isEmpty()) MaterialTheme.colorScheme.primary else Color(0xFF94A3B8)),
                        ) { Text("Award") }
                    }
                }
            }
        }
        item { Text("Badges", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
        items(ElevateCatalog.badges, key = { it.name }) { badge ->
            val earned = badge.name in portfolio.badges
            Card(
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${badge.name} · ${badge.category}", fontWeight = FontWeight.SemiBold)
                        Text(badge.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { holder.toggleBadge(user.id, badge.name) }) {
                        Text(if (earned) "Revoke" else "Award")
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportsTab(state: ElevateUiState, holder: ElevateStateHolder) {
    var verifyCode by remember { mutableStateOf("ELV-DEMO201") }
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("District compliance summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text("Groups smaller than 5 are suppressed as \"<5\" to protect privacy.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Equity breakdown (Gender)", fontWeight = FontWeight.SemiBold)
                state.equityBucketsByGender().forEach { b ->
                    Text("${b.label}: ${b.displayCount}", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text("Equity breakdown (Ethnicity)", fontWeight = FontWeight.SemiBold)
                state.equityBucketsByEthnicity().forEach { b ->
                    Text("${b.label}: ${b.displayCount}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Text("QR credential verification", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = verifyCode,
                onValueChange = { verifyCode = it },
                label = { Text("Verification code") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = { holder.verifyCredentialCode(verifyCode) }) { Text("Verify") }
        }
        state.lastVerification?.let { v ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${v.code} · ${v.status}", fontWeight = FontWeight.SemiBold, color = if (v.status == AwardStatus.Active) Color(0xFF166534) else Color(0xFF991B1B))
                    Text("${v.title} — ${v.recipientDisplayName}", style = MaterialTheme.typography.bodySmall)
                    Text("Code: ${v.verificationCode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun AdminTab(state: ElevateUiState, holder: ElevateStateHolder) {
    var inviteEmail by remember { mutableStateOf("") }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Signup mode: ${state.signupMode.name}", fontWeight = FontWeight.SemiBold)
                    Text("Default is TOKEN_ONLY. Only admins with settings.signup_mode may change this.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { holder.toggleSignupMode() }) {
                        Text("Switch to ${if (state.signupMode == SignupMode.TOKEN_ONLY) "OPEN" else "TOKEN_ONLY"}")
                    }
                }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Email invitations", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = inviteEmail,
                            onValueChange = { inviteEmail = it },
                            label = { Text("Recipient email") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(onClick = {
                            holder.createInvite(inviteEmail)
                            inviteEmail = ""
                        }) { Text("Invite") }
                    }
                }
            }
        }
        items(state.invites, key = { it.id }) { inv ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(inv.email, fontWeight = FontWeight.SemiBold)
                        Text("${inv.status} · email: ${inv.email_delivery_status}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (inv.status == "pending") {
                        TextButton(onClick = { holder.revokeInvite(inv.id) }) { Text("Revoke") }
                    }
                }
            }
        }
        item { Text("Audit log (${state.auditLogs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
        items(state.auditLogs.take(20), key = { it.id }) { entry ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(entry.action, fontWeight = FontWeight.Medium)
                    Text("${entry.targetType}:${entry.targetId.take(12)} ${entry.detail.orEmpty()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ActivityTab(state: ElevateUiState) {
    if (state.events.isEmpty()) {
        TailoredEmptyState("No activity recorded yet", "Profile updates, registrations, and credential awards will appear here.")
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(state.events, key = { it.id }) { event ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(event.summary, fontWeight = FontWeight.Medium)
                    Text(
                        listOfNotNull(event.type, event.detail).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
