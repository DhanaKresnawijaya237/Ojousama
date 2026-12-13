package com.ojousama.ittgtb.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ojousama.ittgtb.data.TrackerLogEntity
import com.ojousama.ittgtb.network.UserProfileDto
import com.ojousama.ittgtb.tracking.BedtimeSchedule
import com.ojousama.ittgtb.tracking.InstalledAppInfo
import com.ojousama.ittgtb.ui.theme.LavenderAccent
import com.ojousama.ittgtb.ui.theme.MidnightSurface
import com.ojousama.ittgtb.ui.theme.RoseAlert
import com.ojousama.ittgtb.ui.theme.TextSecondary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun SettingsAndLogsScreen(
    userProfile: UserProfileDto?,
    apiBaseUrl: String,
    schedule: BedtimeSchedule,
    installedApps: List<InstalledAppInfo>,
    privatePackages: Set<String>,
    recentLogs: List<TrackerLogEntity>,
    onSaveSchedule: (Int, Int, Int, Int, Int) -> Unit,
    onSaveApiUrl: (String) -> Unit,
    onSignOut: () -> Unit,
    onTogglePrivateApp: (String) -> Unit,
    onCopyDiagnostics: () -> Unit,
    onClearLogs: () -> Unit,
) {
    var startHour by remember(schedule) { mutableIntStateOf(schedule.bedtimeStart.hour) }
    var startMinute by remember(schedule) { mutableIntStateOf(schedule.bedtimeStart.minute) }
    var endHour by remember(schedule) { mutableIntStateOf(schedule.bedtimeEnd.hour) }
    var endMinute by remember(schedule) { mutableIntStateOf(schedule.bedtimeEnd.minute) }
    var graceMin by remember(schedule) { mutableIntStateOf(schedule.graceMinutes) }
    var appQuery by remember { mutableStateOf("") }
    var urlInput by remember(apiBaseUrl) { mutableStateOf(apiBaseUrl) }

    val filteredApps = remember(installedApps, appQuery) {
        if (appQuery.isBlank()) installedApps.take(15)
        else installedApps.filter {
            it.label.contains(appQuery, ignoreCase = true) ||
                it.packageName.contains(appQuery, ignoreCase = true)
        }.take(25)
    }

    val logFmt = remember { DateTimeFormatter.ofPattern("MM-dd HH:mm:ss").withZone(ZoneId.systemDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Account & Server Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MidnightSurface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = userProfile?.let { "@${it.username}" } ?: "Not signed in",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (userProfile != null) {
                                Text(
                                    text = "Streak: ${userProfile.currentStreak}d (best ${userProfile.longestStreak}d)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                        OutlinedButton(onClick = onSignOut) {
                            Text("Sign Out", color = RoseAlert)
                        }
                    }

                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Backend API URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = { onSaveApiUrl(urlInput) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Update API URL")
                    }
                }
            }
        }

        // Bedtime Schedule Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MidnightSurface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Bedtime Schedule",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    TimeAdjustRow(
                        label = "Bedtime Start",
                        valueText = "%02d:%02d".format(startHour, startMinute),
                        onMinus = {
                            val total = (startHour * 60 + startMinute - 15 + 1440) % 1440
                            startHour = total / 60
                            startMinute = total % 60
                        },
                        onPlus = {
                            val total = (startHour * 60 + startMinute + 15) % 1440
                            startHour = total / 60
                            startMinute = total % 60
                        },
                    )
                    TimeAdjustRow(
                        label = "Wake / End",
                        valueText = "%02d:%02d".format(endHour, endMinute),
                        onMinus = {
                            val total = (endHour * 60 + endMinute - 15 + 1440) % 1440
                            endHour = total / 60
                            endMinute = total % 60
                        },
                        onPlus = {
                            val total = (endHour * 60 + endMinute + 15) % 1440
                            endHour = total / 60
                            endMinute = total % 60
                        },
                    )
                    TimeAdjustRow(
                        label = "Grace Buffer",
                        valueText = "${graceMin}m",
                        onMinus = { graceMin = (graceMin - 1).coerceAtLeast(0) },
                        onPlus = { graceMin = (graceMin + 1).coerceAtMost(30) },
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onSaveSchedule(startHour, startMinute, endHour, endMinute, graceMin) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Save Bedtime Schedule")
                    }
                }
            }
        }

        // Private App Redaction
        item {
            Text(
                text = "Private App Redaction (${privatePackages.size} masked)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Masked apps are replaced locally with 'Private App' (and package 'private.app') before saving or uploading.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = appQuery,
                onValueChange = { appQuery = it },
                placeholder = { Text("Search installed apps...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        items(filteredApps, key = { it.packageName }) { app ->
            val masked = app.packageName in privatePackages
            Card(
                colors = CardDefaults.cardColors(containerColor = MidnightSurface),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = app.label, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = app.packageName,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                    Switch(
                        checked = masked,
                        onCheckedChange = { onTogglePrivateApp(app.packageName) },
                    )
                }
            }
        }

        // Survival Diagnostics Log
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Survival Diagnostics Log",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onCopyDiagnostics) {
                        Text("Copy")
                    }
                    OutlinedButton(onClick = onClearLogs) {
                        Text("Clear")
                    }
                }
            }
        }

        items(recentLogs.take(40), key = { it.id }) { log ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MidnightSurface),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = logFmt.format(Instant.ofEpochMilli(log.timestampMs)),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = TextSecondary,
                        )
                        Text(
                            text = log.category,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = LavenderAccent,
                        )
                    }
                    Text(
                        text = log.message,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeAdjustRow(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onMinus) { Text("-") }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.width(12.dp))
            OutlinedButton(onClick = onPlus) { Text("+") }
        }
    }
}
