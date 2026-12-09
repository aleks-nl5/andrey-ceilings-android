package com.andreyceilings.shared.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.resources.*
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private data class Release(val version: String, val notes: StringResource)

// Add the next documented Android version and its user-facing notes here at release time.
private val releases = listOf(
    Release("0.6.9", Res.string.adaptive_release_069),
    Release("0.6.8", Res.string.perf_release_068),
    Release("0.6.7", Res.string.p11a_release_067),
    Release("0.6.6", Res.string.p10_release_066),
    Release("0.6.5", Res.string.p8b_release_065),
    Release("0.6.4", Res.string.p8a_release_064),
    Release("0.6.3", Res.string.p8a_release_063),
    Release("0.6.2", Res.string.p8a_release_062),
    Release("0.6.1", Res.string.p8a_release_061),
    Release("0.6.0", Res.string.p8a_release_060),
)

private data class LibraryLicense(val libraries: StringResource, val license: String, val asset: String)

private val licenses = listOf(
    LibraryLicense(Res.string.p8a_license_apache_libraries, "Apache License 2.0", "apache-2.0.txt"),
    LibraryLicense(Res.string.p8a_license_cipher, "BSD 3-Clause", "sqlcipher.txt"),
    LibraryLicense(Res.string.p8a_license_libtomcrypt, "Public domain / WTFPL v2", "libtomcrypt.txt"),
    LibraryLicense(Res.string.p8b_license_cldr, "Unicode License v3", "unicode-cldr.txt"),
    LibraryLicense(Res.string.p8a_license_inter, "SIL Open Font License 1.1", "inter-ofl.txt"),
)

@Composable
internal fun AboutSettings(version: AppVersion?) {
    val current = version?.name?.substringBefore('-')
    SettingsCard {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.p8a_brand), style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val slogan = stringResource(Res.string.p8a_slogan)
                val translated = stringResource(Res.string.p8a_slogan_ukrainian)
                Text(slogan, Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                if (translated != slogan) Text(translated, Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }
            Text(if (version == null) stringResource(Res.string.p8a_version_unavailable)
                else stringResource(Res.string.p8a_version, version.name, version.build.toString()),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center)
        }
    }
    SettingsCard(Res.string.p8a_history) {
        releases.forEach { release ->
            key(release.version) {
                var expanded by remember(current) { mutableStateOf(release.version == current) }
                ExpandableRow(release.version, expanded, onClick = { expanded = !expanded })
                if (expanded) {
                    stringResource(release.notes).lines().filter(String::isNotBlank).forEach { line ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(Res.string.p8a_history_bullet), style = MaterialTheme.typography.bodyMedium)
                            Text(line, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                if (release != releases.last()) HorizontalDivider()
            }
        }
    }
    SettingsCard(Res.string.p8a_licenses) {
        var expandedAsset by remember { mutableStateOf<String?>(null) }
        licenses.forEach { entry ->
            val open = expandedAsset == entry.asset
            ExpandableRow(stringResource(entry.libraries), open, entry.license) {
                expandedAsset = if (open) null else entry.asset
            }
            if (open) LicenseText(entry.asset)
            if (entry != licenses.last()) HorizontalDivider()
        }
    }
}

@Composable
private fun ExpandableRow(
    title: String,
    expanded: Boolean,
    description: String? = null,
    onClick: () -> Unit,
) {
    val state = stringResource(if (expanded) Res.string.p8a_expanded else Res.string.p8a_collapsed)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { stateDescription = state }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            description?.let { SettingsStatus(it) }
        }
        Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
    }
}

@Composable
private fun LicenseText(asset: String) {
    val failure = stringResource(Res.string.p8a_license_read_failed)
    val text by produceState<String?>(null, asset, failure) {
        value = try {
            Res.readBytes("files/licenses/$asset").decodeToString()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failure
        }
    }
    val licenseText = text
    if (licenseText == null) LinearProgressIndicator(Modifier.fillMaxWidth())
    else SelectionContainer { Text(licenseText, style = MaterialTheme.typography.bodySmall) }
}
