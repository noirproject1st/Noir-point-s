package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.auth.performSignOut
import com.example.i18n.AppStrings
import com.example.model.AppLanguage
import com.example.model.ThemeMode
import com.example.model.UserProfile
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.NoirCard
import com.example.ui.components.NoirTopBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.QualifiedGreen
import com.example.ui.theme.WarningAmber

@Composable
fun SettingsHubScreen(
    language: AppLanguage,
    themeMode: ThemeMode,
    userProfile: UserProfile?,
    isOnline: Boolean,
    pendingCount: Int,
    hasDemoData: Boolean,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onOpenBackup: () -> Unit,
    onOpenPublicLookup: () -> Unit,
    onStartFreshDemo: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showStartFreshConfirm by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        NoirTopBar(
            title = AppStrings.t("nav_settings", language),
            subtitle = "NOIR POINT'S"
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Account Card
            NoirCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(userProfile?.displayName?.ifBlank { "Esports Organizer" } ?: "Esports Organizer", style = MaterialTheme.typography.titleMedium)
                            Text(userProfile?.email ?: "Google Account", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    StatusPill(
                        text = if (isOnline) "ONLINE" else "OFFLINE",
                        containerColor = if (isOnline) QualifiedGreen.copy(alpha = 0.2f) else WarningAmber.copy(alpha = 0.2f),
                        contentColor = if (isOnline) QualifiedGreen else WarningAmber,
                        icon = if (isOnline) Icons.Default.CloudDone else Icons.Default.CloudOff
                    )
                }
            }

            // Theme Selection
            NoirCard {
                Text(AppStrings.t("theme", language), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { onThemeChange(mode) },
                            label = {
                                Text(
                                    when (mode) {
                                        ThemeMode.DARK -> "Dark"
                                        ThemeMode.LIGHT -> "Light"
                                        ThemeMode.SYSTEM -> "System"
                                    }
                                )
                            },
                            modifier = Modifier.testTag("theme_chip_${mode.wireValue}")
                        )
                    }
                }
            }

            // Language Selection (EN / BN)
            NoirCard {
                Text(AppStrings.t("language", language), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = language == lang,
                            onClick = { onLanguageChange(lang) },
                            label = { Text(if (lang == AppLanguage.EN) lang.labelEn else lang.labelBn) },
                            modifier = Modifier.testTag("lang_chip_${lang.code}")
                        )
                    }
                }
            }

            // Data, Sync & Spectator Shortcuts
            NoirCard {
                Text("Tools & Sync", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onOpenBackup, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Storage, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("${AppStrings.t("backup", language)} ($pendingCount queued)")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onOpenPublicLookup, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Public, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(AppStrings.t("public_view", language))
                }
                if (hasDemoData) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showStartFreshConfirm = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(AppStrings.t("start_fresh", language))
                    }
                }
            }

            // Sign Out
            Button(
                onClick = { showSignOutConfirm = true },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(AppStrings.t("sign_out", language))
            }
        }
    }

    if (showSignOutConfirm) {
        ConfirmDialog(
            title = AppStrings.t("sign_out", language),
            message = if (language == AppLanguage.BN) {
                "আপনি কি নিশ্চিত যে আপনার অ্যাকাউন্ট থেকে সাইন আউট করতে চান?"
            } else {
                "Sign out of your NOIR POINT'S organizer account?"
            },
            confirmLabel = AppStrings.t("sign_out", language),
            cancelLabel = AppStrings.t("cancel", language),
            destructive = true,
            onConfirm = {
                showSignOutConfirm = false
                performSignOut(credentialManager, scope, onSignedOut)
            },
            onDismiss = { showSignOutConfirm = false }
        )
    }

    if (showStartFreshConfirm) {
        ConfirmDialog(
            title = AppStrings.t("start_fresh", language),
            message = "Remove all preloaded DEMO DATA tournaments from your account?",
            confirmLabel = AppStrings.t("confirm", language),
            cancelLabel = AppStrings.t("cancel", language),
            destructive = true,
            onConfirm = {
                showStartFreshConfirm = false
                onStartFreshDemo()
            },
            onDismiss = { showStartFreshConfirm = false }
        )
    }
}
