package com.libellaro.app.activation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.libellaro.app.R
import com.libellaro.shared.localization.localizedAndroidContext
import io.nayuki.qrcodegen.QrCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.floor

/**
 * Standalone activation content; host supplies the same process-wide service as future admission.
 * Not wired into MainActivity until a reviewed trust/test configuration can exercise both outcomes.
 * Host must independently recheck activation before opening business data.
 */
@Composable
internal fun ActivationScreen(service: ActivationService, onActivated: () -> Unit) {
    val context = LocalContext.current
    val strings = localizedAndroidContext()
    val scope = rememberCoroutineScope()
    var status by remember(service) { mutableStateOf<ActivationStatus?>(null) }
    var busy by remember(service) { mutableStateOf(true) }
    var request by remember(service) { mutableStateOf<String?>(null) }
    var qr by remember(service) { mutableStateOf<QrCode?>(null) }
    var input by remember(service) { mutableStateOf("") } // never persisted to saved instance state
    var error by remember(service) { mutableStateOf<Int?>(null) }
    var confirmReissue by remember(service) { mutableStateOf(false) }
    val activated by rememberUpdatedState(onActivated)

    fun perform(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = R.string.activation_unavailable
            } finally {
                busy = false
            }
        }
    }

    suspend fun refreshStatus() {
        val current = withContext(Dispatchers.IO) { service.status() }
        status = current
        if (current is ActivationStatus.Valid) activated()
    }

    suspend fun installToken(token: String) {
        val result = withContext(Dispatchers.IO) { service.install(token) }
        if (result is ActivationStatus.Valid) {
            input = ""
            refreshStatus()
        } else {
            // An unsuccessful import must not replace the status of an earlier saved license.
            error = when (result) {
                ActivationStatus.KeyLost -> R.string.activation_key_lost
                ActivationStatus.Unavailable -> R.string.activation_unavailable
                else -> R.string.activation_invalid
            }
            refreshStatus()
        }
    }

    fun generate(reissue: Boolean) = perform {
        val pair = withContext(Dispatchers.IO) {
            val value = ActivationExchange.request(service.requestDevice(reissue).getOrThrow())
            value to ActivationExchange.qr(value)
        }
        request = pair.first
        qr = pair.second
        refreshStatus()
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) perform {
            val token = try {
                withContext(Dispatchers.IO) {
                    require(uri.scheme == "content")
                    checkNotNull(context.contentResolver.openInputStream(uri)).use(ActivationExchange::readLicense)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = R.string.activation_file_error
                return@perform
            }
            installToken(token)
        }
    }

    LaunchedEffect(service) {
        try {
            refreshStatus()
        } finally {
            busy = false
        }
    }

    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.Start,
            ) {
                Text(strings.getString(R.string.app_launcher_name), style = MaterialTheme.typography.headlineMedium)
                Text(strings.getString(R.string.activation_title), style = MaterialTheme.typography.titleLarge)
                Text(strings.getString(R.string.activation_help))
                val statusResource = when (status) {
                    null -> R.string.activation_checking
                    ActivationStatus.Missing -> R.string.activation_missing
                    ActivationStatus.Invalid -> R.string.activation_invalid
                    ActivationStatus.KeyLost -> R.string.activation_key_lost
                    ActivationStatus.Unavailable -> R.string.activation_unavailable
                    is ActivationStatus.Valid -> R.string.activation_valid
                }
                Text(strings.getString(statusResource))
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                Button(onClick = {
                    if (status == ActivationStatus.KeyLost) confirmReissue = true else generate(false)
                }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(strings.getString(if (status == ActivationStatus.KeyLost)
                        R.string.activation_reissue else R.string.activation_request))
                }
                request?.let { value ->
                    Text(strings.getString(R.string.activation_request_label), style = MaterialTheme.typography.titleMedium)
                    qr?.let { code ->
                        val label = strings.getString(R.string.activation_qr_description)
                        Canvas(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 260.dp)
                            .fillMaxWidth().aspectRatio(1f).semantics { contentDescription = label }) {
                            drawRect(Color.White)
                            val module = floor(minOf(size.width, size.height) / (code.size + 8))
                            if (module >= 1f) {
                                val originX = floor((size.width - module * code.size) / 2f)
                                val originY = floor((size.height - module * code.size) / 2f)
                                for (y in 0 until code.size) for (x in 0 until code.size) {
                                    if (code.getModule(x, y)) drawRect(Color.Black,
                                        Offset(originX + x * module, originY + y * module),
                                        Size(module, module))
                                }
                            }
                        }
                    }
                    SelectionContainer { Text(value, style = MaterialTheme.typography.bodySmall) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            runCatching {
                                context.getSystemService(ClipboardManager::class.java)
                                    .setPrimaryClip(ClipData.newPlainText(strings.getString(R.string.activation_request_label), value))
                            }.onFailure { error = R.string.activation_unavailable }
                        }, enabled = !busy, modifier = Modifier.weight(1f)) {
                            Text(strings.getString(R.string.activation_copy))
                        }
                        OutlinedButton(onClick = {
                            runCatching {
                                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND)
                                    .setType("text/plain").putExtra(Intent.EXTRA_TEXT, value),
                                    strings.getString(R.string.activation_share)))
                            }.onFailure { error = R.string.activation_unavailable }
                        }, enabled = !busy, modifier = Modifier.weight(1f)) {
                            Text(strings.getString(R.string.activation_share))
                        }
                    }
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { value ->
                        if (value.length <= LicenseCodec.MAX_TOKEN_BYTES) { input = value; error = null }
                        else error = R.string.activation_invalid
                    },
                    label = { Text(strings.getString(R.string.activation_license)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6,
                    enabled = !busy,
                )
                Button(onClick = { perform { installToken(input) } }, enabled = !busy && input.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()) { Text(strings.getString(R.string.activation_apply)) }
                OutlinedButton(onClick = {
                    runCatching { picker.launch(arrayOf("*/*")) }
                        .onFailure { error = R.string.activation_file_error }
                }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(strings.getString(R.string.activation_import))
                }
                TextButton(onClick = { perform { refreshStatus() } }, enabled = !busy) {
                    Text(strings.getString(R.string.activation_retry))
                }
                error?.let { Text(strings.getString(it), color = MaterialTheme.colorScheme.error) }
            }
        }
    }
    if (confirmReissue) AlertDialog(
        onDismissRequest = { confirmReissue = false },
        title = { Text(strings.getString(R.string.activation_reissue)) },
        text = { Text(strings.getString(R.string.activation_reissue_help)) },
        confirmButton = {
            TextButton(onClick = { confirmReissue = false; generate(true) }) {
                Text(strings.getString(R.string.activation_reissue))
            }
        },
        dismissButton = {
            TextButton(onClick = { confirmReissue = false }) {
                Text(strings.getString(R.string.activation_cancel))
            }
        },
    )
}
