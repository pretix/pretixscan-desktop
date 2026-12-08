package eu.pretix.scan.main.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.pretix.desktop.app.ui.CustomColor
import eu.pretix.desktop.app.ui.asColor
import org.jetbrains.compose.resources.stringResource
import pretixscan.composeapp.generated.resources.Res
import pretixscan.composeapp.generated.resources.dismiss
import pretixscan.composeapp.generated.resources.update_available
import pretixscan.composeapp.generated.resources.update_download
import pretixscan.composeapp.generated.resources.update_head

private const val DOWNLOAD_URL = "https://pretix.eu/about/en/scan"

@Composable
fun MainUpdateBanner(viewModel: MainViewModel) {
    val availableUpdate by viewModel.availableUpdate.collectAsState()
    val uriHandler = LocalUriHandler.current
    availableUpdate?.let { version ->
        UpdateBanner(
            version = version,
            onDownload = {
                uriHandler.openUri(DOWNLOAD_URL)
                viewModel.dismissUpdateNotice()
            },
            onDismiss = viewModel::dismissUpdateNotice
        )
    }
}

@Composable
fun UpdateBanner(
    modifier: Modifier = Modifier,
    version: String,
    onDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    val contentColor = CustomColor.BrandDark.asColor()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(CustomColor.BrandOrange.asColor())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(Res.string.update_head),
                color = contentColor,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = stringResource(Res.string.update_available, version),
                color = contentColor,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        TextButton(
            onClick = onDownload,
            modifier = Modifier.focusProperties { canFocus = false },
            colors = ButtonDefaults.textButtonColors(contentColor = contentColor)
        ) {
            Text(stringResource(Res.string.update_download), fontWeight = FontWeight.Bold)
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.focusProperties { canFocus = false }
        ) {
            Icon(
                Icons.Default.Close,
                contentDescription = stringResource(Res.string.dismiss),
                tint = contentColor
            )
        }
    }
}
