package com.isaakhanimann.journal.ui.tabs.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.isaakhanimann.journal.localization.i18n
import com.isaakhanimann.journal.ui.utils.rememberOpenLink

internal const val QQ_FEEDBACK_URL = "https://qm.qq.com/cgi-bin/qm/qr?k=6Mn8fyuAffcYrzNVFY2THJ9st3LPioM3"
internal const val TELEGRAM_FEEDBACK_URL = "https://t.me/TOYO8964"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FeedbackScreen(onBack: () -> Unit) {
    val openExternalLink = LocalUriHandler.current
    val openFallback = rememberOpenLink()
    fun open(url: String) {
        runCatching { openExternalLink.openUri(url) }.onFailure { openFallback(url) }
    }
    Scaffold(
        topBar = {
            MediumTopAppBar(
                title = { Text(i18n("settings_feedback"), style = MaterialTheme.typography.headlineLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, i18n("common_back"))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { insets ->
        Column(
            modifier = Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ContactCard("QQ", Icons.Outlined.ChatBubbleOutline) { open(QQ_FEEDBACK_URL) }
            ContactCard("Telegram", Icons.AutoMirrored.Outlined.Send) { open(TELEGRAM_FEEDBACK_URL) }
        }
    }
}

@Composable
private fun ContactCard(name: String, icon: ImageVector, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = MaterialTheme.shapes.medium,
                color = colors.primaryContainer,
                contentColor = colors.onPrimaryContainer
            ) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null) } }
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, tint = colors.onSurfaceVariant)
        }
    }
}