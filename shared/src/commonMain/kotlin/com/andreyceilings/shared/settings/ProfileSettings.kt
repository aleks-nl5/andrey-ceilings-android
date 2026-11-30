package com.andreyceilings.shared.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.estimate.ProfileSaveResult
import com.andreyceilings.shared.profile.*
import com.andreyceilings.shared.resources.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.stringResource

private data class ProfileState(val digest: String?, val value: IssuerProfile)

@Composable
internal fun ProfileSettings(store: DocumentSettingsStore?, picker: IssuerImagePicker?,
    onEdit: (dirty: Boolean, busy: Boolean) -> Unit) {
    LoadDocumentEditor(store, {
        val repository = checkNotNull(store).profiles
        ProfileState(repository.currentDigest(), repository.current())
    }) { initial ->
        ProfileForm(checkNotNull(store), picker, initial, onEdit)
    }
}

@Composable
private fun ProfileForm(store: DocumentSettingsStore, picker: IssuerImagePicker?, initial: ProfileState,
    onEdit: (Boolean, Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    var saved by remember { mutableStateOf(initial) }
    var draft by remember { mutableStateOf(initial.value) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var clear by remember { mutableStateOf(false) }
    var warning by remember { mutableStateOf(false) }
    var imageError by remember { mutableStateOf(false) }
    var pendingImage by remember { mutableStateOf<Pair<IssuerImageKind, IssuerImageInput>?>(null) }
    var conflict by remember { mutableStateOf<IssuerProfile?>(null) }
    var individual by remember { mutableStateOf("") }
    var consolidated by remember { mutableStateOf("") }
    val dirty = saved.value != draft
    SideEffect { onEdit(dirty, busy) }
    DisposableEffect(Unit) { onDispose { onEdit(false, false) } }

    fun save(value: IssuerProfile, manual: Pair<String, String>? = null) {
        busy = true
        failed = false
        scope.launch {
            try {
                runEditorAction({
                    when (store.write { store.numbering.replaceProfile(value, saved.digest, manual) }) {
                        ProfileSaveResult.SAVED -> {
                            saved = store.read { ProfileState(store.profiles.currentDigest(), store.profiles.current()) }
                            draft = saved.value
                            conflict = null
                        }
                        ProfileSaveResult.CHANGED -> failed = true
                        ProfileSaveResult.PREFIX_CONFLICT -> conflict = value
                    }
                }) { failed = true }
            } finally { busy = false }
        }
    }

    fun pick(kind: IssuerImageKind) {
        busy = true
        imageError = false
        picker?.pick { result ->
            busy = false
            result?.onSuccess { pendingImage = kind to it }?.onFailure { imageError = true }
        }
    }

    SettingsCard {
        val fields = draft.fields
        ProfileText(fields.givenName, Res.string.p8b_given_name, !busy) { draft = draft.copy(fields = fields.copy(givenName = it)) }
        ProfileText(fields.familyName, Res.string.p8b_family_name, !busy) { draft = draft.copy(fields = fields.copy(familyName = it)) }
        ProfileText(fields.phone, Res.string.oc_phone, !busy) { draft = draft.copy(fields = fields.copy(phone = it)) }
        ProfileText(fields.extraPhone, Res.string.p8b_extra_phone, !busy) { draft = draft.copy(fields = fields.copy(extraPhone = it)) }
        ProfileText(fields.email, Res.string.oc_email, !busy) { draft = draft.copy(fields = fields.copy(email = it)) }
        ProfileText(fields.website, Res.string.p8b_website, !busy) { draft = draft.copy(fields = fields.copy(website = it)) }
        ProfileText(fields.address, Res.string.p8b_address, !busy) { draft = draft.copy(fields = fields.copy(address = it)) }
        ProfileText(fields.company, Res.string.p8b_company, !busy) { draft = draft.copy(fields = fields.copy(company = it)) }
        ProfileText(fields.taxId, Res.string.p8b_tax_id, !busy) { draft = draft.copy(fields = fields.copy(taxId = it)) }
        ProfileText(fields.legalAddress, Res.string.p8b_legal_address, !busy) { draft = draft.copy(fields = fields.copy(legalAddress = it)) }
        ProfileText(fields.iban, Res.string.p8b_iban, !busy) { draft = draft.copy(fields = fields.copy(iban = it)) }
        ProfileText(fields.bank, Res.string.p8b_bank, !busy) { draft = draft.copy(fields = fields.copy(bank = it)) }
        ProfileText(fields.signatureRole, Res.string.p8b_signature_role, !busy) { draft = draft.copy(fields = fields.copy(signatureRole = it)) }
    }
    SettingsCard {
        ProfileImage(draft.logo, Res.string.p8b_logo, picker != null && !busy, !busy,
            { pick(IssuerImageKind.LOGO) }, { draft = draft.copy(logo = null) })
        ProfileImage(draft.signature, Res.string.p8b_signature, picker != null && !busy, !busy,
            { pick(IssuerImageKind.SIGNATURE) }, { draft = draft.copy(signature = null) })
        if (imageError) SettingsStatus(stringResource(Res.string.p8b_image_error))
        if (failed) SettingsStatus(stringResource(Res.string.p8b_save_failed))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(enabled = !busy && (saved.value != IssuerProfile() || dirty),
                onClick = { clear = true },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text(stringResource(Res.string.p8b_clear_profile))
            }
            Button(enabled = dirty && !busy, onClick = {
                val value = draft.trimmed()
                if (value.fields.hasFormatWarnings()) warning = true else save(value)
            }) { Text(stringResource(Res.string.oc_save)) }
        }
    }
    if (clear) DocumentDestructiveConfirmation(Res.string.p8b_clear_profile_title, Res.string.p8b_clear_profile,
        { clear = false; save(IssuerProfile()) }, { clear = false })
    if (warning) AlertDialog(onDismissRequest = { warning = false },
        title = { Text(stringResource(Res.string.p8b_contact_warning)) },
        dismissButton = { TextButton(onClick = { warning = false }) { Text(stringResource(Res.string.p5d_cancel)) } },
        confirmButton = {
            TextButton(onClick = { warning = false; save(draft.trimmed()) }) { Text(stringResource(Res.string.p8b_save_anyway)) }
        })
    conflict?.let { value ->
        AlertDialog(onDismissRequest = { if (!busy) conflict = null },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(Res.string.p8b_prefix_conflict))
                    ProfileText(individual, Res.string.p8b_individual_prefix, !busy) { individual = it }
                    ProfileText(consolidated, Res.string.p8b_consolidated_prefix, !busy) { consolidated = it }
                    if (failed) SettingsStatus(stringResource(Res.string.p8b_save_failed))
                }
            },
            dismissButton = { TextButton(onClick = { conflict = null }, enabled = !busy) {
                Text(stringResource(Res.string.p5d_cancel))
            } },
            confirmButton = { TextButton(enabled = !busy && individual.isNotBlank() && consolidated.isNotBlank(),
                onClick = { save(value, individual.trim() to consolidated.trim()) }) {
                Text(stringResource(Res.string.oc_save))
            } })
    }
    pendingImage?.let { (kind, input) ->
        CropProfileImage(input, busy, onCancel = { if (!busy) pendingImage = null }) { crop ->
            busy = true
            scope.launch {
                try {
                    runEditorAction({
                        val optimized = input.optimize(crop, kind == IssuerImageKind.SIGNATURE)
                        val asset = withContext(Dispatchers.Default) {
                            IssuerImage.checked(optimized.mimeType, optimized.width, optimized.height, optimized.bytes)
                                .also { it.requireValidFor(kind) }
                        }
                        draft = when (kind) {
                            IssuerImageKind.LOGO -> draft.copy(logo = asset)
                            IssuerImageKind.SIGNATURE -> draft.copy(signature = asset)
                        }
                    }) { imageError = true }
                } finally {
                    busy = false
                    pendingImage = null
                }
            }
        }
    }
}

@Composable
private fun ProfileText(value: String, label: StringResource, enabled: Boolean, update: (String) -> Unit) {
    OutlinedTextField(value, { if (it.length <= 512) update(it) }, Modifier.fillMaxWidth(),
        enabled = enabled, label = { Text(stringResource(label)) })
}

@Composable
private fun ProfileImage(image: IssuerImage?, label: StringResource, canPick: Boolean, canRemove: Boolean, pick: () -> Unit, remove: () -> Unit) {
    Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
    val bitmap by produceState<ImageBitmap?>(null, image) {
        value = null
        if (image != null) runEditorAction({ value = withContext(Dispatchers.Default) { image.bitmap() } }) {}
    }
    bitmap?.let { Image(it, stringResource(label), Modifier.heightIn(max = 112.dp).fillMaxWidth()) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (canPick) TextButton(onClick = pick) {
            Text(stringResource(if (image == null) Res.string.p8b_pick_image else Res.string.p8b_replace_image))
        }
        if (image != null) TextButton(onClick = remove, enabled = canRemove) { Text(stringResource(Res.string.oc_delete)) }
    }
}

@OptIn(ExperimentalResourceApi::class)
internal fun IssuerImage.bitmap() = bytes().decodeToImageBitmap()

@Composable
private fun CropProfileImage(input: IssuerImageInput, busy: Boolean, onCancel: () -> Unit, onCrop: (IssuerCrop) -> Unit) {
    var crop by remember(input) { mutableStateOf(IssuerCrop()) }
    AlertDialog(onDismissRequest = onCancel, title = { Text(stringResource(Res.string.p8b_crop)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                BoxWithConstraints(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                    val ratio = input.preview.width.toFloat() / input.preview.height
                    val width = minOf(maxWidth, maxHeight * ratio)
                    val height = width / ratio
                    Box(Modifier.size(width, height)) {
                        Image(input.preview, null, Modifier.matchParentSize())
                        Canvas(Modifier.matchParentSize()) {
                            val offset = Offset(size.width * crop.left, size.height * crop.top)
                            val area = Size(size.width * (1 - crop.left - crop.right), size.height * (1 - crop.top - crop.bottom))
                            drawRect(Color.White, offset, area, style = Stroke(3.dp.toPx()))
                            drawRect(Color.Black, offset, area, style = Stroke(1.dp.toPx()))
                        }
                    }
                }
                CropBorder(Res.string.p8b_crop_left, crop.left, busy) { crop = crop.copy(left = it) }
                CropBorder(Res.string.p8b_crop_top, crop.top, busy) { crop = crop.copy(top = it) }
                CropBorder(Res.string.p8b_crop_right, crop.right, busy) { crop = crop.copy(right = it) }
                CropBorder(Res.string.p8b_crop_bottom, crop.bottom, busy) { crop = crop.copy(bottom = it) }
            }
        },
        dismissButton = { TextButton(onClick = onCancel, enabled = !busy) { Text(stringResource(Res.string.p5d_cancel)) } },
        confirmButton = { TextButton(onClick = { onCrop(crop) }, enabled = !busy) { Text(stringResource(Res.string.p8b_crop)) } })
}

@Composable
private fun CropBorder(label: StringResource, value: Float, busy: Boolean, onChange: (Float) -> Unit) {
    Text(stringResource(label))
    Slider(value, onChange, enabled = !busy, valueRange = 0f..0.45f)
}

private fun IssuerFields.hasFormatWarnings(): Boolean =
    listOf(phone, extraPhone).any { it.isNotEmpty() && it.count(Char::isDigit) < 4 } ||
        email.isNotEmpty() && !email.matches(Regex("[^ @]+@[^ @]+[.][^ @]+")) ||
        website.isNotEmpty() && !website.contains('.') ||
        taxId.isNotEmpty() && taxId.none(Char::isLetterOrDigit) ||
        iban.isNotEmpty() && !iban.filterNot(Char::isWhitespace).uppercase().matches(Regex("[A-Z]{2}[0-9]{2}[A-Z0-9]{11,30}"))

private fun IssuerProfile.trimmed() = copy(fields = IssuerFields(
    fields.givenName.trim(),
    fields.familyName.trim(),
    fields.phone.trim(),
    fields.extraPhone.trim(),
    fields.email.trim(),
    fields.website.trim(),
    fields.address.trim(),
    fields.company.trim(),
    fields.taxId.trim(),
    fields.legalAddress.trim(),
    fields.iban.trim(),
    fields.bank.trim(),
    fields.signatureRole.trim()
))
