package com.umbloom.app.ui.placeholders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.umbloom.app.ui.tracking.TrackingScreen

@Composable
fun GenericPlaceholderScreen(
    title: String,
    subtitle: String,
    icon: ImageVector
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun HomeScreen() {
    GenericPlaceholderScreen(
        title = "UmBloom Home",
        subtitle = "Welcome back! Check your daily eco-impact overview.",
        icon = Icons.Default.Home
    )
}

@Composable
fun CampusMapScreen() {
    // Hosts the live route & tracking screen for campus mobility
    TrackingScreen()
}

@Composable
fun MyGardenScreen() {
    GenericPlaceholderScreen(
        title = "My Virtual Garden",
        subtitle = "Nurture your eco-flora by completing campus missions.",
        icon = Icons.Default.LocalFlorist
    )
}

@Composable
fun LeaderboardScreen() {
    GenericPlaceholderScreen(
        title = "Campus Leaderboard",
        subtitle = "Top eco-warriors and residential college rankings.",
        icon = Icons.Default.EmojiEvents
    )
}

@Composable
fun AIAssistantScreen() {
    GenericPlaceholderScreen(
        title = "Eco AI Assistant",
        subtitle = "Ask for sustainable route suggestions and green habits.",
        icon = Icons.Default.AutoAwesome
    )
}
