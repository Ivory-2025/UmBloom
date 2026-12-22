package com.umbloom.app.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.umbloom.app.ui.theme.BotanicalGreen
import com.umbloom.app.ui.theme.BotanicalGreenDark
import com.umbloom.app.ui.theme.HairlineBorder
import com.umbloom.app.ui.theme.InactiveTab
import com.umbloom.app.ui.theme.WarmCreamBg

/** App name on the left; leaderboard, AI help and profile on the right. */
@Composable
fun AppTopBar(
    currentRoute: String?,
    onLeaderboard: () -> Unit,
    onAiHelp: () -> Unit,
    onProfile: () -> Unit
) {
    Surface(color = WarmCreamBg) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(56.dp)
                    .padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "UMbloom",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineMedium,
                    color = BotanicalGreenDark
                )
                TopBarIcon(Icons.Default.EmojiEvents, "Leaderboard", currentRoute == Screen.Leaderboard.route, onLeaderboard)
                TopBarIcon(Icons.Default.AutoAwesome, "AI Help", currentRoute == Screen.AIAssistant.route, onAiHelp)
                TopBarIcon(Icons.Default.Person, "Profile", currentRoute == Screen.Profile.route, onProfile)
            }
            HorizontalDivider(thickness = 1.dp, color = HairlineBorder)
        }
    }
}

@Composable
private fun TopBarIcon(icon: ImageVector, description: String, selected: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(icon, contentDescription = description, tint = if (selected) BotanicalGreen else InactiveTab)
    }
}

@Composable
fun AppBottomBar(currentRoute: String?, onSelect: (String) -> Unit) {
    Column {
        HorizontalDivider(thickness = 1.dp, color = HairlineBorder)
        NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
            bottomNavItems.forEach { item ->
                val selected = currentRoute == item.route
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelect(item.route) },
                    icon = {
                        Icon(item.icon, contentDescription = item.title, modifier = Modifier.size(22.dp))
                    },
                    label = {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) BotanicalGreen else InactiveTab
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        unselectedIconColor = InactiveTab,
                        indicatorColor = BotanicalGreen
                    )
                )
            }
        }
    }
}
