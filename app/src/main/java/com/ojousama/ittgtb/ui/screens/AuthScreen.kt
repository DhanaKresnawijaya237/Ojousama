package com.ojousama.ittgtb.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ojousama.ittgtb.R
import com.ojousama.ittgtb.tracking.BedtimeSchedule
import com.ojousama.ittgtb.ui.theme.Champagne300
import com.ojousama.ittgtb.ui.theme.Champagne400
import com.ojousama.ittgtb.ui.theme.Coral400
import com.ojousama.ittgtb.ui.theme.Coral500
import com.ojousama.ittgtb.ui.theme.Moon300
import com.ojousama.ittgtb.ui.theme.Moon400
import com.ojousama.ittgtb.ui.theme.Moon500
import com.ojousama.ittgtb.ui.theme.Moon600
import com.ojousama.ittgtb.ui.theme.Obsidian800
import com.ojousama.ittgtb.ui.theme.Obsidian850
import com.ojousama.ittgtb.ui.theme.Obsidian900
import com.ojousama.ittgtb.ui.theme.Obsidian950
import com.ojousama.ittgtb.ui.theme.Slate300
import com.ojousama.ittgtb.ui.theme.Slate400
import com.ojousama.ittgtb.ui.theme.Slate500
import kotlin.math.roundToInt

@Composable
fun AuthScreen(
    isLoading: Boolean,
    needsUsername: Boolean,
    initialSchedule: BedtimeSchedule,
    errorMessage: String?,
    onClearError: () -> Unit,
    onEmailSignIn: (String, String) -> Unit,
    onEmailSignUp: (String, String) -> Unit,
    onGoogleSignIn: () -> Unit,
    onGuestSignIn: () -> Unit,
    onConfirmOnboarding: (username: String, startHour: Int, startMinute: Int, endHour: Int, endMinute: Int, graceMinutes: Int) -> Unit,
    onSignOut: () -> Unit,
) {
    if (needsUsername) {
        UsernameOnboardingContent(
            isLoading = isLoading,
            initialSchedule = initialSchedule,
            errorMessage = errorMessage,
            onClearError = onClearError,
            onConfirmOnboarding = onConfirmOnboarding,
            onSignOut = onSignOut,
        )
    } else {
        SignInUpContent(
            isLoading = isLoading,
            errorMessage = errorMessage,
            onClearError = onClearError,
            onEmailSignIn = onEmailSignIn,
            onEmailSignUp = onEmailSignUp,
            onGoogleSignIn = onGoogleSignIn,
            onGuestSignIn = onGuestSignIn,
        )
    }
}

@Composable
private fun SignInUpContent(
    isLoading: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onEmailSignIn: (String, String) -> Unit,
    onEmailSignUp: (String, String) -> Unit,
    onGoogleSignIn: () -> Unit,
    onGuestSignIn: () -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isSignUpMode by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            // Emblem & Brand
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(82.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Champagne400.copy(alpha = 0.55f),
                                    Moon400.copy(alpha = 0.35f),
                                    Color.Transparent,
                                )
                            )
                        )
                        .padding(2.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ojousama_logo),
                        contentDescription = "Ojousama emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(22.dp)),
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Ojousama",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.4).sp,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Gentle late-night accountability with friends who nudge you to sleep.",
                    color = Slate400,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            // Segmented Sign In / Create Account Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Obsidian900)
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AuthSegmentTab(
                    label = "Sign In",
                    selected = !isSignUpMode,
                    onClick = {
                        isSignUpMode = false
                        onClearError()
                    },
                    modifier = Modifier.weight(1f),
                )
                AuthSegmentTab(
                    label = "Create Account",
                    selected = isSignUpMode,
                    onClick = {
                        isSignUpMode = true
                        onClearError()
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Inline Error Banner
            if (!errorMessage.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Coral500.copy(alpha = 0.13f))
                        .border(1.dp, Coral400.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = Coral400,
                        modifier = Modifier
                            .size(16.dp)
                            .padding(top = 1.dp),
                    )
                    Text(
                        text = errorMessage,
                        color = Color(0xFFFECDD3),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                }
            }

            // Email Field
            Text(
                text = "Email",
                color = Slate400,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                placeholder = { Text("you@domain.com", color = Slate500, fontSize = 14.sp) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(16.dp),
                colors = nightTextFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Password Field
            Row(
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Password",
                    color = Slate400,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "(min. 6 chars)",
                    color = Slate500,
                    fontSize = 11.sp,
                )
            }
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                placeholder = { Text("••••••••", color = Slate500, fontSize = 14.sp) },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showPassword) "Hide password" else "Show password",
                            tint = Slate400,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = nightTextFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Primary Gradient CTA
            val canSubmit = !isLoading && email.isNotBlank() && password.length >= 6
            GradientPrimaryButton(
                enabled = canSubmit,
                loading = isLoading,
                loadingLabel = "Waking server…",
                label = if (isSignUpMode) "Create Account" else "Sign In",
                onClick = {
                    if (isSignUpMode) onEmailSignUp(email, password)
                    else onEmailSignIn(email, password)
                },
            )

            // Divider
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = Color.White.copy(alpha = 0.10f))
                Text("or", color = Slate500, fontSize = 11.sp)
                HorizontalDivider(modifier = Modifier.weight(1f), color = Color.White.copy(alpha = 0.10f))
            }

            // Continue with Google
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Obsidian850)
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                    .alpha(if (isLoading) 0.6f else 1f)
                    .clickable(enabled = !isLoading, onClick = onGoogleSignIn)
                    .padding(vertical = 13.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GoogleGMark(modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Continue with Google",
                    color = Color(0xFFF1F5F9),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Continue as Guest (Cloud Guest via Firebase Anonymous Auth)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Transparent)
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                    .alpha(if (isLoading) 0.6f else 1f)
                    .clickable(enabled = !isLoading, onClick = onGuestSignIn)
                    .padding(vertical = 11.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PersonOutline,
                    contentDescription = null,
                    tint = Moon300,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Continue as Guest",
                    color = Slate300,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        // Bottom mode switch
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (isSignUpMode) "Already have an account? Sign in" else "New here? Create an account",
                color = Moon300,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        isSignUpMode = !isSignUpMode
                        onClearError()
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UsernameOnboardingContent(
    isLoading: Boolean,
    initialSchedule: BedtimeSchedule,
    errorMessage: String?,
    onClearError: () -> Unit,
    onConfirmOnboarding: (username: String, startHour: Int, startMinute: Int, endHour: Int, endMinute: Int, graceMinutes: Int) -> Unit,
    onSignOut: () -> Unit,
) {
    var username by remember { mutableStateOf("") }
    var startHour by remember { mutableIntStateOf(initialSchedule.bedtimeStart.hour) }
    var startMinute by remember { mutableIntStateOf(initialSchedule.bedtimeStart.minute) }
    var endHour by remember { mutableIntStateOf(initialSchedule.bedtimeEnd.hour) }
    var endMinute by remember { mutableIntStateOf(initialSchedule.bedtimeEnd.minute) }
    var graceMin by remember { mutableIntStateOf(initialSchedule.graceMinutes.coerceIn(0, 30)) }
    var editingTimeTarget by remember { mutableStateOf<String?>(null) } // "start" | "end" | null
    val valid = username.length in 3..24

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Moon500.copy(alpha = 0.16f))
                    .border(1.dp, Moon400.copy(alpha = 0.30f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AlternateEmail,
                    contentDescription = null,
                    tint = Moon300,
                    modifier = Modifier.size(24.dp),
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Set up your profile",
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.4).sp,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Choose your @handle and bedtime schedule so tracking and morning backfill are accurate from night one.",
                color = Slate400,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Coral500.copy(alpha = 0.13f))
                        .border(1.dp, Coral400.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = Coral400,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = errorMessage,
                        color = Color(0xFFFECDD3),
                        fontSize = 12.sp,
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            OutlinedTextField(
                value = username,
                onValueChange = { raw ->
                    username = raw.lowercase().filter { it.isLetterOrDigit() || it == '_' }.take(24)
                    if (errorMessage != null) onClearError()
                },
                prefix = {
                    Text(
                        text = "@",
                        color = Moon300,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 15.sp,
                    )
                },
                placeholder = {
                    Text(
                        text = "night_owl",
                        color = Slate500,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = nightTextFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, start = 4.dp, end = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (username.length < 3) "At least 3 characters (letters, digits, _)" else "Handle looks good",
                    color = Slate500,
                    fontSize = 11.sp,
                )
                Text(
                    text = "${username.length}/24",
                    color = Slate500,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Bedtime Schedule setup card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Obsidian900.copy(alpha = 0.88f))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NightsStay,
                            contentDescription = null,
                            tint = Moon300,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "YOUR BEDTIME SCHEDULE",
                            color = Slate300,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.7.sp,
                        )
                    }
                    Text(
                        text = initialSchedule.zoneId.id,
                        color = Slate500,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OnboardingTimeTile(
                        label = "BEDTIME START",
                        timeText = "%02d:%02d".format(startHour, startMinute),
                        onClick = { editingTimeTarget = "start" },
                        modifier = Modifier.weight(1f),
                    )
                    OnboardingTimeTile(
                        label = "WAKE TIME",
                        timeText = "%02d:%02d".format(endHour, endMinute),
                        onClick = { editingTimeTarget = "end" },
                        modifier = Modifier.weight(1f),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Sleep Edge Buffer", color = Slate300, fontSize = 12.sp)
                        Text(
                            text = "±$graceMin min",
                            color = Champagne300,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Slider(
                        value = graceMin.toFloat(),
                        onValueChange = { graceMin = it.roundToInt().coerceIn(0, 30) },
                        valueRange = 0f..30f,
                        steps = 29,
                        colors = SliderDefaults.colors(
                            thumbColor = Moon400,
                            activeTrackColor = Moon500,
                            inactiveTrackColor = Obsidian800,
                            activeTickColor = Color.Transparent,
                            inactiveTickColor = Color.Transparent,
                        ),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("0m (Strict)", color = Slate500, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                        Text("15m", color = Slate500, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                        Text("30m", color = Slate500, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    }
                    val strictCore = com.ojousama.ittgtb.tracking.NightDateCalculator.formatStrictCoreRange(
                        startHour, startMinute, endHour, endMinute, graceMin
                    )
                    Text(
                        text = if (graceMin > 0) {
                            "Strict sleep core: $strictCore (wind-down & early-wake forgiven)"
                        } else {
                            "Strict sleep window: $strictCore (no edge buffer)"
                        },
                        color = Slate400,
                        fontSize = 11.sp,
                    )
                }

                Text(
                    text = "You can adjust this anytime outside your active bedtime window.",
                    color = Slate500,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            GradientPrimaryButton(
                enabled = valid && !isLoading,
                loading = isLoading,
                loadingLabel = "Saving profile…",
                label = "Continue",
                onClick = {
                    onConfirmOnboarding(username, startHour, startMinute, endHour, endMinute, graceMin)
                },
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Use a different account",
                color = Slate400,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onSignOut)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }

    editingTimeTarget?.let { target ->
        val initialHour = if (target == "start") startHour else endHour
        val initialMinute = if (target == "start") startMinute else endMinute
        val pickerState = rememberTimePickerState(
            initialHour = initialHour,
            initialMinute = initialMinute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { editingTimeTarget = null },
            containerColor = Obsidian900,
            title = {
                Text(
                    text = if (target == "start") "Select Bedtime Start" else "Select Wake Time",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                TimePicker(
                    state = pickerState,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = Obsidian800,
                        clockDialSelectedContentColor = Color.White,
                        clockDialContentColor = Slate300,
                        selectorColor = Moon500,
                        containerColor = Obsidian900,
                        timeSelectorSelectedContainerColor = Moon500.copy(alpha = 0.28f),
                        timeSelectorContainerColor = Obsidian800,
                        timeSelectorSelectedContentColor = Color.White,
                        timeSelectorContentColor = Slate300,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (target == "start") {
                            startHour = pickerState.hour
                            startMinute = pickerState.minute
                        } else {
                            endHour = pickerState.hour
                            endMinute = pickerState.minute
                        }
                        editingTimeTarget = null
                    },
                ) {
                    Text("Set", color = Moon300, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingTimeTarget = null }) {
                    Text("Cancel", color = Slate400)
                }
            },
        )
    }
}

@Composable
private fun OnboardingTimeTile(
    label: String,
    timeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Obsidian950)
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Text(
            text = label,
            color = Slate400,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.5.sp,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = timeText,
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun AuthSegmentTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Obsidian800 else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Slate400,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun GradientPrimaryButton(
    label: String,
    enabled: Boolean,
    loading: Boolean,
    loadingLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                brush = Brush.horizontalGradient(listOf(Moon500, Moon600)),
                shape = shape,
            )
            .alpha(if (enabled || loading) 1f else 0.42f)
            .clickable(enabled = enabled && !loading, onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = loadingLabel,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        } else {
            Text(
                text = label,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun nightTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Obsidian900,
    unfocusedContainerColor = Obsidian900,
    focusedBorderColor = Moon400.copy(alpha = 0.70f),
    unfocusedBorderColor = Color.White.copy(alpha = 0.10f),
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    cursorColor = Moon400,
)

/** Crisp 4-color Google 'G' mark drawn with Compose Canvas (zero extra drawable assets). */
@Composable
fun GoogleGMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.20f
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)

        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -145f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt),
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 145f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt),
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 40f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt),
        )
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -10f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt),
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.52f, size.height * 0.50f),
            end = Offset(size.width * 0.94f, size.height * 0.50f),
            strokeWidth = stroke,
            cap = StrokeCap.Butt,
        )
    }
}
