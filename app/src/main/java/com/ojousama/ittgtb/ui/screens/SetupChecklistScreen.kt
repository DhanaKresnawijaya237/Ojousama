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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ojousama.ittgtb.tracking.OemSurvivalProfile
import com.ojousama.ittgtb.tracking.PermissionSnapshot
import com.ojousama.ittgtb.ui.theme.AmberWarn
import com.ojousama.ittgtb.ui.theme.LavenderAccent
import com.ojousama.ittgtb.ui.theme.MidnightSurface
import com.ojousama.ittgtb.ui.theme.MintOk
import com.ojousama.ittgtb.ui.theme.RoseAlert
import com.ojousama.ittgtb.ui.theme.TextSecondary

@Composable
fun SetupChecklistScreen(
    permissions: PermissionSnapshot,
    oemProfile: OemSurvivalProfile,
    onRequestUsageAccess: () -> Unit,
    onRequestBatteryExemption: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenOemSettings: () -> Unit,
    onRefreshStatus: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Permissions & Battery Survival",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Complete these steps once so Android and your phone manufacturer don't kill Ojousama overnight.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }

        item {
            PermissionStepCard(
                stepNumber = "1",
                title = "Usage Access",
                description = "Required to detect which foreground app is active and run the morning OS backfill.",
                granted = permissions.hasUsageAccess,
                buttonLabel = "Open Usage Access",
                onClick = onRequestUsageAccess,
            )
        }

        item {
            PermissionStepCard(
                stepNumber = "2",
                title = "Battery Optimization Exemption",
                description = "Allows Android 12+ WorkManager self-healing to legally restart tracking if the OS kills it.",
                granted = permissions.isIgnoringBatteryOptimizations,
                buttonLabel = "Disable Optimization",
                onClick = onRequestBatteryExemption,
            )
        }

        item {
            PermissionStepCard(
                stepNumber = "3",
                title = "Notifications",
                description = "Shows the low-priority tracking status notification and delivers bedtime nudges.",
                granted = permissions.hasNotificationsPermission,
                buttonLabel = "Allow Notifications",
                onClick = onRequestNotifications,
            )
        }

        item {
            val riskColor = when (oemProfile.riskLevel) {
                "High" -> RoseAlert
                "Medium" -> AmberWarn
                else -> MintOk
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = MidnightSurface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "4. OEM Survival Checklist",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${oemProfile.riskLevel} Risk",
                            style = MaterialTheme.typography.labelMedium,
                            color = riskColor,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Detected device: ${oemProfile.manufacturerDisplay}",
                        style = MaterialTheme.typography.labelMedium,
                        color = LavenderAccent,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    oemProfile.checklistSteps.forEachIndexed { idx, step ->
                        Text(
                            text = "${idx + 1}. $step",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(vertical = 3.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onOpenOemSettings,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Open Manufacturer / App Info Settings")
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onRefreshStatus,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Re-check Permissions")
            }
        }
    }
}

@Composable
private fun PermissionStepCard(
    stepNumber: String,
    title: String,
    description: String,
    granted: Boolean,
    buttonLabel: String,
    onClick: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MidnightSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$stepNumber. $title",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (granted) "GRANTED" else "ACTION NEEDED",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (granted) MintOk else AmberWarn,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            if (!granted) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onClick) {
                    Text(buttonLabel)
                }
            }
        }
    }
}
