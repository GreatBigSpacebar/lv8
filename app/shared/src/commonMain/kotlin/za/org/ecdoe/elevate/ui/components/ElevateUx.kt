package za.org.ecdoe.elevate.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import za.org.ecdoe.elevate.VerificationStatus
import kotlin.time.Clock

/**
 * Distinct async state model required by Phase 3:
 * Unloaded, Loading, Empty, Error (with optional requestId), and Ready.
 */
sealed interface AsyncState<out T> {
    data object Unloaded : AsyncState<Nothing>
    data object Loading : AsyncState<Nothing>
    data class Empty(val reason: String? = null) : AsyncState<Nothing>
    data class Error(val message: String, val requestId: String? = null) : AsyncState<Nothing>
    data class Ready<T>(val data: T) : AsyncState<T>
}

fun String?.orNotProvided(): String =
    this?.trim()?.takeIf { it.isNotEmpty() } ?: "Not provided"

fun compactCount(value: Int): String = when {
    value >= 1_000_000 -> "${((value / 100_000.0).toInt()) / 10.0}M"
    value >= 1_000 -> "${((value / 100.0).toInt()) / 10.0}k"
    else -> value.toString()
}

/**
 * Shows a spinner only if loading lasts longer than 500 ms, and holds it for at
 * least 200 ms once visible to prevent jarring flashes.
 */
@Composable
fun DelayedSpinner(
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    var visible by remember { mutableStateOf(false) }
    var shownAtMillis by remember { mutableStateOf(0L) }

    LaunchedEffect(isLoading) {
        if (isLoading) {
            delay(500L)
            visible = true
            shownAtMillis = Clock.System.now().toEpochMilliseconds()
        } else if (visible) {
            val elapsed = Clock.System.now().toEpochMilliseconds() - shownAtMillis
            if (elapsed < 200L) {
                delay(200L - elapsed)
            }
            visible = false
        }
    }

    if (visible) {
        Row(
            modifier = modifier.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            if (!label.isNullOrBlank()) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Placeholder card row used while initial data loads so outer chrome stays stable. */
@Composable
fun SkeletonRow(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFE2E8F0)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(11.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFF1F5F9)),
            )
        }
    }
}

@Composable
fun TailoredEmptyState(
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

/**
 * Scoped error banner with plain-language message, Retry action, and copyable request ID.
 */
@Suppress("DEPRECATION")
@Composable
fun ScopedErrorBanner(
    message: String,
    requestId: String? = null,
    onRetry: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(requestId) { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFFFEF2F2),
        border = BorderStroke(1.dp, Color(0xFFFECACA)),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(message, color = Color(0xFF991B1B), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!requestId.isNullOrBlank()) {
                    TextButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(requestId))
                            copied = true
                        },
                    ) {
                        Text(
                            if (copied) "Ref copied" else "Copy ref: ${requestId.take(8)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF991B1B),
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(1.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (onRetry != null) {
                        TextButton(onClick = onRetry) { Text("Retry") }
                    }
                    if (onDismiss != null) {
                        TextButton(onClick = onDismiss) { Text("Dismiss") }
                    }
                }
            }
        }
    }
}

/**
 * Locked-width submit button that blocks double taps while submitting.
 */
@Composable
fun LockedSubmitButton(
    text: String,
    submittingText: String,
    isSubmitting: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = { if (!isSubmitting) onClick() },
        enabled = enabled && !isSubmitting,
        modifier = modifier.widthIn(min = 148.dp),
    ) {
        if (isSubmitting) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(submittingText, maxLines = 1)
        } else {
            Text(text, maxLines = 1)
        }
    }
}

/**
 * Text field that validates on blur rather than aggressively on every keystroke.
 */
@Composable
fun ValidatedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    validator: (String) -> String?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    supportingHint: String? = null,
) {
    var touched by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val errorText = if (touched && !focused) validator(value) else null

    OutlinedTextField(
        value = value,
        onValueChange = {
            onValueChange(it)
            if (!touched && it.isNotEmpty()) touched = true
        },
        label = { Text(label) },
        enabled = enabled,
        singleLine = singleLine,
        isError = errorText != null,
        visualTransformation = visualTransformation,
        supportingText = {
            when {
                errorText != null -> Text(errorText, color = MaterialTheme.colorScheme.error)
                !supportingHint.isNullOrBlank() -> Text(supportingHint)
            }
        },
        modifier = modifier.onFocusChanged { state ->
            if (focused && !state.isFocused) touched = true
            focused = state.isFocused
        },
    )
}

@Composable
fun VerificationBadge(label: String, status: VerificationStatus) {
    val (bg, fg, text) = when (status) {
        VerificationStatus.Verified -> Triple(Color(0xFFDCFCE7), Color(0xFF166534), "$label: Verified")
        VerificationStatus.Pending -> Triple(Color(0xFFFEF9C3), Color(0xFF854D0E), "$label: Pending")
        VerificationStatus.Rejected -> Triple(Color(0xFFFEE2E2), Color(0xFF991B1B), "$label: Rejected")
        VerificationStatus.Unverified -> Triple(Color(0xFFF1F5F9), Color(0xFF475569), "$label: Unverified")
    }
    Surface(color = bg, shape = RoundedCornerShape(4.dp)) {
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}
