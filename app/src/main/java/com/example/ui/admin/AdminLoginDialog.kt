package com.example.ui.admin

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.auth.performSignOut
import com.example.ui.StoreViewModel
import com.example.ui.theme.BorderLight
import com.example.ui.theme.Ink500
import com.example.ui.theme.Ink950
import com.example.ui.theme.Red200
import com.example.ui.theme.Red50
import com.example.ui.theme.Red700
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueBorder
import com.example.ui.theme.RoyalBlueTint
import com.example.ui.theme.SunshineYellow
import kotlinx.coroutines.CoroutineScope

@Composable
fun AdminLoginDialog(
    authScope: CoroutineScope,
    onDismiss: () -> Unit,
    onAdminGoogleSignInVerified: () -> Unit,
    onUnauthorizedAdminAttempt: (String) -> Unit
) {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var secretCode by remember { mutableStateOf("") }
    var showSecretCode by remember { mutableStateOf(false) }
    var isVerifying by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = { if (!isVerifying) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, BorderLight),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(RoyalBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = SunshineYellow,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Admin Panel Login",
                                style = MaterialTheme.typography.titleLarge,
                                color = Ink950,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Two-Layer Owner Security",
                                style = MaterialTheme.typography.labelMedium,
                                color = RoyalBlue,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        enabled = !isVerifying
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_close_dialog)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = RoyalBlueTint,
                    border = BorderStroke(1.dp, RoyalBlueBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Step 1: सीक्रेट कोड दर्ज करें (Enter Secret Code)",
                            style = MaterialTheme.typography.labelMedium,
                            color = Ink950,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Step 2: स्टोर ओनर Gmail अकाउंट चुनें (Owner Google Sign-In)",
                            style = MaterialTheme.typography.labelMedium,
                            color = Ink500,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Step 1: Secret Code Input
                OutlinedTextField(
                    value = secretCode,
                    onValueChange = {
                        secretCode = it.filter(Char::isDigit).take(12)
                        if (errorMessage != null) errorMessage = null
                    },
                    label = { Text("Secret Code *") },
                    placeholder = { Text("Enter 8-Digit Secret Code") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Key,
                            contentDescription = null,
                            tint = RoyalBlue
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { showSecretCode = !showSecretCode }) {
                            Icon(
                                imageVector = if (showSecretCode) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showSecretCode) "Hide secret code" else "Show secret code"
                            )
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    enabled = !isVerifying,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = if (showSecretCode) VisualTransformation.None else PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_secret_code_input")
                )

                if (errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Red50,
                        border = BorderStroke(1.dp, Red200),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Red700,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Two-Layer Verify Button: Secret Code -> Owner Gmail Account Chooser
                Button(
                    onClick = {
                        // Layer 1: Secret Code Verification
                        val enteredCode = secretCode.trim()
                        if (enteredCode != StoreViewModel.SECRET_ADMIN_CODE) {
                            errorMessage = "गलत सीक्रेट कोड! (Invalid Secret Code)"
                            return@Button
                        }

                        // Layer 2: Owner Gmail Verification with Account Picker
                        errorMessage = null
                        isVerifying = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = { signedInUser ->
                                isVerifying = false
                                if (StoreViewModel.isAuthorizedAdminEmail(
                                        signedInUser.email,
                                        signedInUser.isEmailVerified
                                    )
                                ) {
                                    onAdminGoogleSignInVerified()
                                } else {
                                    // Unauthorized Gmail -> Block immediately & Sign Out
                                    onDismiss()
                                    onUnauthorizedAdminAttempt(StoreViewModel.OWNER_ACCESS_DENIED_MSG)
                                    performSignOut(
                                        credentialManager = credentialManager,
                                        scope = authScope
                                    )
                                }
                            },
                            onAuthError = { msg ->
                                isVerifying = false
                                errorMessage = "Google Login Error: $msg"
                            },
                            scope = authScope,
                            onAuthCancelled = {
                                isVerifying = false
                                errorMessage = "Google Sign-In cancelled. Please select the owner Gmail account to continue."
                            },
                            forceAccountPicker = true
                        )
                    },
                    enabled = !isVerifying,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoyalBlue,
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("admin_google_sign_in_button")
                ) {
                    if (isVerifying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp,
                            color = SunshineYellow
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Verifying Owner Gmail…", fontWeight = FontWeight.ExtraBold)
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Email,
                            contentDescription = null,
                            tint = SunshineYellow,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.btn_admin_two_layer_verify),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                androidx.compose.material3.TextButton(
                    onClick = {
                        val enteredCode = secretCode.trim()
                        if (enteredCode != StoreViewModel.SECRET_ADMIN_CODE) {
                            errorMessage = "गलत सीक्रेट कोड! (Invalid Secret Code)"
                            return@TextButton
                        }
                        errorMessage = null
                        isVerifying = true
                        com.example.auth.signInWithGoogleWebOAuth(
                            context = context,
                            onAuthSuccess = { signedInUser ->
                                isVerifying = false
                                if (StoreViewModel.isAuthorizedAdminEmail(
                                        signedInUser.email,
                                        signedInUser.isEmailVerified
                                    )
                                ) {
                                    onAdminGoogleSignInVerified()
                                } else {
                                    onDismiss()
                                    onUnauthorizedAdminAttempt(StoreViewModel.OWNER_ACCESS_DENIED_MSG)
                                    performSignOut(
                                        credentialManager = credentialManager,
                                        scope = authScope
                                    )
                                }
                            },
                            onAuthError = { msg ->
                                isVerifying = false
                                errorMessage = "Google Login Error: $msg"
                            },
                            onAuthCancelled = {
                                isVerifying = false
                                errorMessage = "Google Sign-In cancelled. Please select the owner Gmail account to continue."
                            },
                            scope = authScope
                        )
                    },
                    enabled = !isVerifying,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_browser_google_sign_in_button")
                ) {
                    Text(
                        text = "Use Google Browser Login (For Downloaded APK)",
                        style = MaterialTheme.typography.labelMedium,
                        color = RoyalBlue,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
