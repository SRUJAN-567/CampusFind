package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.PrivateContactInfo
import com.example.data.model.PublicProfile
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.prefs.AppSettings
import com.example.ui.theme.FoundBadgeGreen

@Composable
fun SettingsScreen(
    settings: AppSettings,
    myProfileState: UiState<PublicProfile?>,
    privateInfoState: UiState<PrivateContactInfo?>,
    onThemeModeChange: (ThemeMode) -> Unit,
    onNearbyAlertsChange: (Boolean) -> Unit,
    onFriendAlertsChange: (Boolean) -> Unit,
    onChatAlertsChange: (Boolean) -> Unit,
    onShowResolvedChange: (Boolean) -> Unit,
    onDiscoverableChange: (Boolean) -> Unit,
    onBack: (() -> Unit)? = null,
    onSignOut: () -> Unit
) {
    if (onBack != null) {
        BackHandler { onBack() }
    }

    val profile = (myProfileState as? UiState.Success)?.data
    val privateInfo = (privateInfoState as? UiState.Success)?.data
    val handle = if (!profile?.username.isNullOrBlank()) "@${profile?.username}" else (profile?.studentId ?: "@you")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
                Column {
                    Text("Settings", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Theme, feed preferences, @username privacy & security",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Dark Mode / Theme Section
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Night Accessibility & Theme", style = MaterialTheme.typography.titleMedium)
                    }
                    ThemeMode.entries.forEach { mode ->
                        val icon = when (mode) {
                            ThemeMode.SYSTEM -> Icons.Filled.SettingsBrightness
                            ThemeMode.LIGHT -> Icons.Filled.LightMode
                            ThemeMode.DARK -> Icons.Filled.DarkMode
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onThemeModeChange(mode) }
                                .padding(vertical = 6.dp)
                                .testTag("theme_mode_${mode.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                                Text(mode.label, style = MaterialTheme.typography.bodyLarge)
                            }
                            RadioButton(
                                selected = settings.themeMode == mode,
                                onClick = { onThemeModeChange(mode) }
                            )
                        }
                    }
                }
            }
        }

        // Notifications Section
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Campus Alerts", style = MaterialTheme.typography.titleMedium)
                    }
                    SettingsToggleRow(
                        title = "New Lost Drop Alerts",
                        subtitle = "Highlight fresh lost items in your campus feed",
                        checked = settings.nearbyLostAlerts,
                        onCheckedChange = onNearbyAlertsChange,
                        testTag = "toggle_nearby_alerts"
                    )
                    SettingsToggleRow(
                        title = "Friend Request Alerts",
                        subtitle = "Notify when classmates look up your @username",
                        checked = settings.friendRequestAlerts,
                        onCheckedChange = onFriendAlertsChange,
                        testTag = "toggle_friend_alerts"
                    )
                    SettingsToggleRow(
                        title = "DM Alerts",
                        subtitle = "Alert on incoming item recovery DMs",
                        checked = settings.chatAlerts,
                        onCheckedChange = onChatAlertsChange,
                        testTag = "toggle_chat_alerts"
                    )
                }
            }
        }

        // Feed & Privacy Section
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.PrivacyTip, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Feed & Privacy", style = MaterialTheme.typography.titleMedium)
                    }
                    SettingsToggleRow(
                        title = "Show Reunited Drops in Feed",
                        subtitle = "Display resolved success stories alongside open items",
                        checked = settings.showResolvedInFeed,
                        onCheckedChange = onShowResolvedChange,
                        testTag = "toggle_resolved_feed"
                    )
                    SettingsToggleRow(
                        title = "Discoverable by @username",
                        subtitle = "Let friends find you by $handle",
                        checked = settings.discoverableByUsername,
                        onCheckedChange = onDiscoverableChange,
                        testTag = "toggle_discoverable"
                    )
                }
            }
        }

        // Security & Account Info
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = FoundBadgeGreen)
                        Text("University Account & Security", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.AlternateEmail, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Campus Email: ${privateInfo?.universityEmail?.ifBlank { "Not set (edit in Profile)" } ?: "Loading..."}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Recovery Mobile: ${privateInfo?.mobileNumber?.ifBlank { "Not set (edit in Profile)" } ?: "Loading..."}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onSignOut,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.tertiary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sign_out_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
