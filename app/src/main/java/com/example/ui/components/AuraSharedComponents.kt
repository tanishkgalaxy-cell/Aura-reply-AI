package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.TargetApp
import com.example.ui.theme.LocalAuraColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AuraCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    borderColor: Color = LocalAuraColors.current.cardBorder,
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun AuraSectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun targetAppAccentColor(packageName: String): Color {
    val aura = LocalAuraColors.current
    return when (packageName) {
        TargetApp.WHATSAPP.packageName -> aura.whatsappAccent
        TargetApp.WHATSAPP_BUSINESS.packageName -> aura.whatsappBusinessAccent
        TargetApp.INSTAGRAM.packageName -> aura.instagramAccent
        TargetApp.TELEGRAM.packageName -> aura.telegramAccent
        else -> MaterialTheme.colorScheme.primary
    }
}

fun targetAppIcon(app: TargetApp): ImageVector = when (app) {
    TargetApp.WHATSAPP -> Icons.Rounded.ChatBubble
    TargetApp.WHATSAPP_BUSINESS -> Icons.Rounded.BusinessCenter
    TargetApp.INSTAGRAM -> Icons.Rounded.PhotoCamera
    TargetApp.TELEGRAM -> Icons.AutoMirrored.Rounded.Send
}

@Composable
fun TargetAppIconBadge(
    app: TargetApp,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val accent = targetAppAccentColor(app.packageName)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = targetAppIcon(app),
            contentDescription = app.displayName,
            tint = accent,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun ContactMonogramAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp
) {
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

fun formatLogTimestamp(timestampMillis: Long): String {
    val now = System.currentTimeMillis()
    val diffMs = (now - timestampMillis).coerceAtLeast(0L)
    val diffMinutes = diffMs / 60_000L
    return when {
        diffMinutes < 1L -> "Just now"
        diffMinutes < 60L -> "${diffMinutes}m ago"
        else -> SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(timestampMillis))
    }
}
