package za.org.ecdoe.elevate

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import za.org.ecdoe.elevate.state.AuthMode
import za.org.ecdoe.elevate.state.ElevateStateHolder
import za.org.ecdoe.elevate.state.ElevateTab
import za.org.ecdoe.elevate.state.ElevateUiState
import za.org.ecdoe.elevate.value.EducationJurisdiction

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
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Elevate", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Eastern Cape Department of Education",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                state.error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                state.message?.let {
                    Text(it, color = Color(0xFF15803D), style = MaterialTheme.typography.bodySmall)
                }

                when (state.authMode) {
                    AuthMode.SignIn -> {
                        OutlinedTextField(
                            value = identifier,
                            onValueChange = { identifier = it },
                            label = { Text("Username or email") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                        Button(
                            onClick = { holder.signIn(identifier, password) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Sign in")
                        }
                        TextButton(onClick = { holder.setAuthMode(AuthMode.SignUp) }) {
                            Text("Create an account")
                        }
                    }

                    AuthMode.SignUp -> {
                        OutlinedTextField(
                            value = firstName,
                            onValueChange = { firstName = it },
                            label = { Text("First name") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = familyName,
                            onValueChange = { familyName = it },
                            label = { Text("Family name") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = identifier,
                            onValueChange = { identifier = it },
                            label = { Text("Username") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Primary email") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Password (min 6 chars)") },
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                        Button(
                            onClick = { holder.signUp(identifier, email, password, firstName, familyName) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Create account")
                        }
                        TextButton(onClick = { holder.setAuthMode(AuthMode.SignIn) }) {
                            Text("Back to sign in")
                        }
                    }

                    AuthMode.ForgotPassword -> {
                        Text(
                            "Password recovery connects to POST /authn/forgot-password on the Ktor server.",
                            style = MaterialTheme.typography.bodySmall,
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
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                ElevateTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = state.activeTab == tab,
                        onClick = { holder.selectTab(tab) },
                        icon = { Text(tab.label.take(2), style = MaterialTheme.typography.labelSmall) },
                        label = { Text(tab.label, maxLines = 1) },
                    )
                }
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(modifier = Modifier.height(12.dp))

            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(8.dp))
            }
            state.message?.let {
                Text(it, color = Color(0xFF15803D), style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(8.dp))
            }

            when (state.activeTab) {
                ElevateTab.Overview -> OverviewTab(state, holder)
                ElevateTab.Directory -> DirectoryTab(state, holder)
                ElevateTab.Profile -> ProfileTab(state, holder)
                ElevateTab.Portfolio -> PortfolioTab(state, holder)
                ElevateTab.Activity -> ActivityTab(state)
            }
        }
    }
}

@Composable
private fun OverviewTab(state: ElevateUiState, holder: ElevateStateHolder) {
    val user = state.currentUser ?: return
    val portfolio = state.portfolioOf(user.id)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Hello, ${user.firstName}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "${user.profile.designation.value} · ${user.profile.jurisdiction.jurisdiction} · ${user.status}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Accounts", state.users.size.toString(), Modifier.weight(1f))
            StatCard("Certificates", "${portfolio.certificates.size}/${ElevateCatalog.certificates.size}", Modifier.weight(1f))
            StatCard("Badges", "${portfolio.badges.size}/${ElevateCatalog.badges.size}", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { holder.openUserProfile(user.id) }) { Text("Edit profile") }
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

@Composable
private fun ProfileTab(state: ElevateUiState, holder: ElevateStateHolder) {
    val user = state.selectedUser ?: return
    val archived = user.isArchived()
    var familyName by remember(user.id) { mutableStateOf(user.profile.familyName) }
    var sace by remember(user.id) { mutableStateOf(user.profile.saceNumber ?: "") }
    var persal by remember(user.id) { mutableStateOf(user.profile.persalNumber ?: "") }
    var newContact by remember(user.id) { mutableStateOf("") }

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(user.fullName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("${user.credentials.email.value} · Status: ${user.status}", style = MaterialTheme.typography.bodySmall)

        if (archived) {
            Row(
                modifier = Modifier.fillMaxWidth().background(Color(0xFFF1F5F9)).padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Archived profile is read-only.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Button(onClick = { holder.updateStatus(user.id, UserStatus.Active) }) {
                    Text("Restore")
                }
            }
        }

        OutlinedTextField(
            value = familyName,
            onValueChange = { familyName = it },
            enabled = !archived,
            label = { Text("Family name") },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = sace,
            onValueChange = { sace = it },
            enabled = !archived,
            label = { Text("SACE number") },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = persal,
            onValueChange = { persal = it },
            enabled = !archived,
            label = { Text("PERSAL number") },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = newContact,
            onValueChange = { newContact = it },
            enabled = !archived,
            label = { Text("Add contact number (+27...)") },
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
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
                    newContact = newContact.ifBlank { null },
                )
                newContact = ""
            },
        ) {
            Text("Save profile")
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Text("Account status", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(UserStatus.Active, UserStatus.Locked, UserStatus.Archived).forEach { st ->
                OutlinedButton(
                    enabled = user.status != st,
                    onClick = { holder.updateStatus(user.id, st) },
                ) {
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

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Certificates · ${user.fullName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        items(ElevateCatalog.certificates, key = { it.code }) { cert ->
            val earned = cert.code in portfolio.certificates
            val missing = ElevateCatalog.missingPrerequisites(portfolio, cert)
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
                            if (missing.isEmpty()) cert.description else "Requires: ${missing.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (earned) {
                        OutlinedButton(onClick = { holder.revokeCertificate(user.id, cert.code) }) { Text("Revoke") }
                    } else {
                        Button(
                            onClick = { holder.awardCertificate(user.id, cert.code) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (missing.isEmpty()) MaterialTheme.colorScheme.primary else Color(0xFF94A3B8),
                            ),
                        ) { Text("Award") }
                    }
                }
            }
        }
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text("Badges", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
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
private fun ActivityTab(state: ElevateUiState) {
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
