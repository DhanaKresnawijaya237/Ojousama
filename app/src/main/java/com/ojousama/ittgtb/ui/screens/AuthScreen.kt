package com.ojousama.ittgtb.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.ojousama.ittgtb.ui.theme.LavenderAccent
import com.ojousama.ittgtb.ui.theme.MidnightSurface
import com.ojousama.ittgtb.ui.theme.MidnightSurfaceVariant
import com.ojousama.ittgtb.ui.theme.RoseAlert
import com.ojousama.ittgtb.ui.theme.TextSecondary

@Composable
fun AuthScreen(
    isLoading: Boolean,
    needsUsername: Boolean,
    errorMessage: String?,
    onEmailSignIn: (String, String) -> Unit,
    onEmailSignUp: (String, String) -> Unit,
    onGoogleSignIn: () -> Unit,
    onConfirmUsername: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isSignUpMode by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "🌙 Ojousama",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = LavenderAccent,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "It's Time To Go To Bed — social accountability with friends.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )

        Spacer(modifier = Modifier.height(28.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = MidnightSurface),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (needsUsername) {
                    Text(
                        text = "Choose your username",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Friends use your @username to find you and share live bedtime status (3–24 lowercase letters, numbers, or _).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' } },
                        label = { Text("Username") },
                        prefix = { Text("@") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (!errorMessage.isNullOrBlank()) {
                        Text(text = errorMessage, color = RoseAlert, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = { onConfirmUsername(username) },
                        enabled = !isLoading && username.length >= 3,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.height(18.dp))
                        } else {
                            Text("Continue")
                        }
                    }
                    TextButton(
                        onClick = onSignOut,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text("Use a different account")
                    }
                } else {
                    Text(
                        text = if (isSignUpMode) "Create account" else "Sign in",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Text(text = errorMessage, color = RoseAlert, style = MaterialTheme.typography.bodySmall)
                    }

                    Button(
                        onClick = {
                            if (isSignUpMode) onEmailSignUp(email, password)
                            else onEmailSignIn(email, password)
                        },
                        enabled = !isLoading && email.isNotBlank() && password.length >= 6,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (isLoading) {
                            Text("Connecting...")
                        } else {
                            Text(if (isSignUpMode) "Create Account" else "Sign In")
                        }
                    }

                    TextButton(
                        onClick = { isSignUpMode = !isSignUpMode },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text(
                            if (isSignUpMode) "Already have an account? Sign in"
                            else "New here? Create an account"
                        )
                    }

                    HorizontalDivider(color = MidnightSurfaceVariant)

                    OutlinedButton(
                        onClick = onGoogleSignIn,
                        enabled = !isLoading,
                        colors = ButtonDefaults.outlinedButtonColors(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Continue with Google")
                    }
                }
            }
        }
    }
}
