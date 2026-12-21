package com.wpsa.tester.ui.components

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wpsa.tester.R
import com.wpsa.tester.ui.theme.Dimensions

private const val SUPPORT = "https://ko-fi.com/devbehindyou"
private const val GITHUB = "https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0"
private const val WEBSITE = "https://www.devbehindyou.com"

@Composable
fun DeveloperSection() {
    val context = LocalContext.current
    var showDeveloper by rememberSaveable { mutableStateOf(false) }

    Card(
        onClick = { showDeveloper = true },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimensions.cardCornerRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        ListItem(
            headlineContent = { Text(stringResource(R.string.developer), fontWeight = FontWeight.SemiBold) },
            supportingContent = { Text(stringResource(R.string.developer_summary)) },
            leadingContent = {
                Icon(Icons.Default.AccountCircle, null, tint = MaterialTheme.colorScheme.primary)
            },
            trailingContent = { Icon(Icons.Default.ChevronRight, null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
        )
    }

    if (showDeveloper) {
        DeveloperDialog(onDismiss = { showDeveloper = false }) { url ->
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                true
            } catch (_: ActivityNotFoundException) {
                false
            } catch (_: SecurityException) {
                false
            }
        }
    }
}

@Composable
internal fun DeveloperDialog(onDismiss: () -> Unit, openLink: (String) -> Boolean) {
    var unavailable by rememberSaveable { mutableStateOf<String?>(null) }
    fun open(url: String) {
        unavailable = if (openLink(url)) null else url
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                Text("D/", Modifier.padding(14.dp), style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold)
            }
        },
        title = { Text("DevBehindYou", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.developer_intro))
                HorizontalDivider()
                Text(stringResource(R.string.development_support),
                    style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.support_reason))
                Button(onClick = { open(SUPPORT) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Favorite, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.support_on_kofi))
                }
                Text(stringResource(R.string.external_links), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { open(GITHUB) }) {
                        Text("GitHub")
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.padding(start = 4.dp).size(16.dp))
                    }
                    TextButton(onClick = { open(WEBSITE) }) {
                        Text(stringResource(R.string.developer_website))
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.padding(start = 4.dp).size(16.dp))
                    }
                }
                unavailable?.let { url ->
                    Text(stringResource(R.string.link_unavailable), color = MaterialTheme.colorScheme.error)
                    SelectionContainer { Text(url) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        }
    )
}
