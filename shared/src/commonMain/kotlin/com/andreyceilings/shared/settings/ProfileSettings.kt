package com.andreyceilings.shared.settings

import com.andreyceilings.shared.input.formFieldFocusModifier
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.AnnotatedString
import com.andreyceilings.shared.input.CompactOutlinedStringField
import com.andreyceilings.shared.ui.ContextFeedbackIcon
import com.andreyceilings.shared.ui.ContextFeedbackKind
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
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
    var saved by store.drafts.rememberState("profile.saved") { initial }
    var draft by store.drafts.rememberState("profile.draft") { initial.value }
    var busy by remember { mutableStateOf(false) }
    var failed by store.drafts.rememberState("profile.failed") { false }
    var clear by store.drafts.rememberState("profile.clear") { false }
    var warning by store.drafts.rememberState("profile.warning") { false }
    var showFieldWarnings by store.drafts.rememberState("profile.showFieldWarnings") { false }
    var imageError by store.drafts.rememberState("profile.imageError") { false }
    var pendingImage by store.drafts.rememberState<Pair<IssuerImageKind, IssuerImageInput>?>("profile.pendingImage") { null }
    var conflict by store.drafts.rememberState<IssuerProfile?>("profile.conflict") { null }
    var individual by store.drafts.rememberState("profile.individual") { "" }
    var consolidated by store.drafts.rememberState("profile.consolidated") { "" }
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
                            showFieldWarnings = false
                        }
                        ProfileSaveResult.CHANGED -> failed = true
                        ProfileSaveResult.PREFIX_CONFLICT -> {
                            val policy = store.read { store.numbering.load().policy }
                            individual = policy.individualPrefix
                            consolidated = policy.consolidatedPrefix
                            conflict = value
                        }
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
        val warnings = if (showFieldWarnings) fields.formatWarnings() else emptySet()
        ProfileText(fields.givenName, Res.string.p8b_given_name, !busy) { draft = draft.copy(fields = fields.copy(givenName = it)) }
        ProfileText(fields.familyName, Res.string.p8b_family_name, !busy) { draft = draft.copy(fields = fields.copy(familyName = it)) }
        ProfileText(fields.phone, Res.string.oc_phone, !busy, Res.string.oc_phone in warnings) { draft = draft.copy(fields = fields.copy(phone = it)) }
        ProfileText(fields.extraPhone, Res.string.p8b_extra_phone, !busy, Res.string.p8b_extra_phone in warnings) { draft = draft.copy(fields = fields.copy(extraPhone = it)) }
        ProfileText(fields.email, Res.string.oc_email, !busy, Res.string.oc_email in warnings) { draft = draft.copy(fields = fields.copy(email = it)) }
        ProfileText(fields.website, Res.string.p8b_website, !busy, Res.string.p8b_website in warnings) { draft = draft.copy(fields = fields.copy(website = it)) }
        ProfileText(fields.address, Res.string.p8b_address, !busy) { draft = draft.copy(fields = fields.copy(address = it)) }
        ProfileText(fields.company, Res.string.p8b_company, !busy) { draft = draft.copy(fields = fields.copy(company = it)) }
        ProfileText(fields.taxId, Res.string.p8b_tax_id, !busy, Res.string.p8b_tax_id in warnings) { draft = draft.copy(fields = fields.copy(taxId = it)) }
        ProfileText(fields.legalAddress, Res.string.p8b_legal_address, !busy) { draft = draft.copy(fields = fields.copy(legalAddress = it)) }
        ProfileText(fields.iban, Res.string.p8b_iban, !busy, Res.string.p8b_iban in warnings) { draft = draft.copy(fields = fields.copy(iban = it)) }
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            TextButton(enabled = !busy && (saved.value != IssuerProfile() || dirty),
                onClick = { clear = true },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text(stringResource(Res.string.p8b_clear_profile))
            }
            Button(enabled = dirty && !busy, onClick = {
                val value = draft.trimmed()
                if (value.fields.formatWarnings().isNotEmpty()) {
                    showFieldWarnings = true
                    warning = true
                } else save(value)
            }) { Text(stringResource(Res.string.oc_save)) }
        }
    }
    val pageActive = LocalSettingsPageActive.current
    if (pageActive && clear) DocumentDestructiveConfirmation(Res.string.p8b_clear_profile_title, Res.string.p8b_clear_profile,
        { clear = false; save(IssuerProfile()) }, { clear = false })
    if (pageActive && warning) AlertDialog(onDismissRequest = { warning = false },
        title = { Text(stringResource(Res.string.p8b_contact_warning)) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            draft.trimmed().fields.formatWarnings().forEach { label -> Text(stringResource(label), color = MaterialTheme.colorScheme.error) }
        } },
        dismissButton = { TextButton(onClick = { warning = false }) { Text(stringResource(Res.string.p5d_cancel)) } },
        confirmButton = {
            TextButton(onClick = { warning = false; save(draft.trimmed()) }) { Text(stringResource(Res.string.p8b_save_anyway)) }
        })
    if (pageActive) conflict?.let { value ->
        AlertDialog(onDismissRequest = { if (!busy) conflict = null },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(Res.string.p8b_prefix_conflict))
                    val duplicate = individual.trim().equals(consolidated.trim(), ignoreCase = true)
                    fun validPrefix(text: String) = com.andreyceilings.shared.estimate.EstimateNumbering.validatePublic(
                        com.andreyceilings.shared.estimate.EstimateNumberPolicy(prefix = text.trim())).isEmpty()
                    ProfileText(individual, Res.string.p8b_individual_prefix, !busy, duplicate || !validPrefix(individual),
                        errorLabel = if (duplicate) Res.string.p8b_number_duplicate_prefix else Res.string.p8b_number_prefix_invalid) { individual = it }
                    ProfileText(consolidated, Res.string.p8b_consolidated_prefix, !busy, duplicate || !validPrefix(consolidated),
                        errorLabel = if (duplicate) Res.string.p8b_number_duplicate_prefix else Res.string.p8b_number_prefix_invalid) { consolidated = it }
                    if (failed) SettingsStatus(stringResource(Res.string.p8b_save_failed))
                }
            },
            dismissButton = { TextButton(onClick = { conflict = null }, enabled = !busy) {
                Text(stringResource(Res.string.p5d_cancel))
            } },
            confirmButton = { TextButton(enabled = !busy && com.andreyceilings.shared.estimate.EstimateNumbering.validate(
                com.andreyceilings.shared.estimate.EstimateIssuancePolicy(individualPrefix = individual.trim(), consolidatedPrefix = consolidated.trim())).isEmpty(),
                onClick = { save(value, individual.trim() to consolidated.trim()) }) {
                Text(stringResource(Res.string.oc_save))
            } })
    }
    if (pageActive) pendingImage?.let { (kind, input) ->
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
private fun ProfileText(value: String, label: StringResource, enabled: Boolean, invalid: Boolean = false,
    errorLabel: StringResource = Res.string.p8b_field_format_warning, update: (String) -> Unit) {
    val type = when (label) {
        Res.string.oc_phone, Res.string.p8b_extra_phone -> KeyboardType.Phone
        Res.string.oc_email -> KeyboardType.Email
        Res.string.p8b_website -> KeyboardType.Uri
        else -> KeyboardType.Text
    }
    val focus = LocalFocusManager.current
    val last = label == Res.string.p8b_signature_role || label == Res.string.p8b_consolidated_prefix
    val actions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Next) }, onDone = { focus.clearFocus() })
    val keys = KeyboardOptions(keyboardType = type, imeAction = if (last) ImeAction.Done else ImeAction.Next,
        capitalization = if (label == Res.string.p8b_iban) KeyboardCapitalization.Characters
            else if (type == KeyboardType.Text) KeyboardCapitalization.Sentences else KeyboardCapitalization.None)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.weight(1f)) {
    if (label == Res.string.p8b_iban) {
        OutlinedTextField(value.filterNot(Char::isWhitespace).uppercase(), { input ->
            val normalized = input.filterNot(Char::isWhitespace).uppercase()
            if (normalized.length <= 512) update(normalized)
        }, Modifier.fillMaxWidth().then(formFieldFocusModifier()), enabled = enabled, isError = invalid, singleLine = true,
            keyboardOptions = keys, keyboardActions = actions, visualTransformation = IbanGrouping, label = { Text(stringResource(label)) })
    } else CompactOutlinedStringField(value, { if (it.length <= 512) update(it) },
        stringResource(label), enabled = enabled, isError = invalid, keyboardOptions = keys, keyboardActions = actions)
    }
    if (invalid) {
        val message = stringResource(errorLabel)
        ContextFeedbackIcon(message, message, ContextFeedbackKind.ERROR)
    }
    }
}

private object IbanGrouping : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val formatted = text.text.chunked(4).joinToString(" ")
        return TransformedText(AnnotatedString(formatted), object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                (offset + (offset - 1).coerceAtLeast(0) / 4).coerceIn(0, formatted.length)
            override fun transformedToOriginal(offset: Int): Int =
                (offset - offset / 5).coerceIn(0, text.length)
        })
    }
}

@Composable
private fun ProfileImage(image: IssuerImage?, label: StringResource, canPick: Boolean, canRemove: Boolean, pick: () -> Unit, remove: () -> Unit) {
    Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
    val bitmap by produceState<ImageBitmap?>(null, image) {
        value = null
        if (image != null) runEditorAction({ value = withContext(Dispatchers.Default) { image.bitmap() } }) {}
    }
    bitmap?.let { Image(it, stringResource(label), Modifier.heightIn(max = 112.dp).fillMaxWidth()) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        if (image != null) TextButton(onClick = remove, enabled = canRemove) { Text(stringResource(Res.string.oc_delete)) }
        if (canPick) TextButton(onClick = pick) {
            Text(stringResource(if (image == null) Res.string.p8b_pick_image else Res.string.p8b_replace_image))
        }
    }
}

@OptIn(ExperimentalResourceApi::class)
internal fun IssuerImage.bitmap() = bytes().decodeToImageBitmap()

@Composable
private fun CropProfileImage(input: IssuerImageInput, busy: Boolean, onCancel: () -> Unit, onCrop: (IssuerCrop) -> Unit) {
    var crop by remember(input) { mutableStateOf(IssuerCrop()) }
    var zoom by remember(input) { mutableFloatStateOf(1f) }
    val horizontal = (1f - crop.left - crop.right) * (1f - 1f / zoom) / 2f
    val vertical = (1f - crop.top - crop.bottom) * (1f - 1f / zoom) / 2f
    val effectiveCrop = IssuerCrop(crop.left + horizontal, crop.top + vertical, crop.right + horizontal, crop.bottom + vertical)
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
                            val offset = Offset(size.width * effectiveCrop.left, size.height * effectiveCrop.top)
                            val area = Size(size.width * (1 - effectiveCrop.left - effectiveCrop.right), size.height * (1 - effectiveCrop.top - effectiveCrop.bottom))
                            drawRect(Color.White, offset, area, style = Stroke(3.dp.toPx()))
                            drawRect(Color.Black, offset, area, style = Stroke(1.dp.toPx()))
                        }
                    }
                }
                Text(stringResource(Res.string.p8b_crop_result), style = MaterialTheme.typography.labelMedium)
                CroppedImagePreview(input.preview, effectiveCrop)
                CropBorder(Res.string.p8b_crop_left, crop.left, busy) { crop = crop.copy(left = it) }
                CropBorder(Res.string.p8b_crop_top, crop.top, busy) { crop = crop.copy(top = it) }
                CropBorder(Res.string.p8b_crop_right, crop.right, busy) { crop = crop.copy(right = it) }
                CropBorder(Res.string.p8b_crop_bottom, crop.bottom, busy) { crop = crop.copy(bottom = it) }
                Text(stringResource(Res.string.p8b_crop_zoom))
                Slider(zoom, { zoom = it }, enabled = !busy, valueRange = 1f..4f)
            }
        },
        dismissButton = { TextButton(onClick = onCancel, enabled = !busy) { Text(stringResource(Res.string.p5d_cancel)) } },
        confirmButton = { TextButton(onClick = { onCrop(effectiveCrop) }, enabled = !busy) { Text(stringResource(Res.string.oc_save)) } })
}

@Composable
private fun CroppedImagePreview(image: ImageBitmap, crop: IssuerCrop) {
    val left = (image.width * crop.left).roundToInt().coerceIn(0, image.width - 1)
    val top = (image.height * crop.top).roundToInt().coerceIn(0, image.height - 1)
    val right = (image.width * (1f - crop.right)).roundToInt().coerceIn(left + 1, image.width)
    val bottom = (image.height * (1f - crop.bottom)).roundToInt().coerceIn(top + 1, image.height)
    BoxWithConstraints(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
        val ratio = (right - left).toFloat() / (bottom - top)
        val width = minOf(maxWidth, maxHeight * ratio)
        Canvas(Modifier.size(width, width / ratio)) {
            drawImage(image, srcOffset = IntOffset(left, top), srcSize = IntSize(right - left, bottom - top),
                dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)))
        }
    }
}

@Composable
private fun CropBorder(label: StringResource, value: Float, busy: Boolean, onChange: (Float) -> Unit) {
    Text(stringResource(label))
    Slider(value, onChange, enabled = !busy, valueRange = 0f..0.45f)
}

private fun IssuerFields.formatWarnings(): Set<StringResource> = buildSet {
    if (phone.isNotBlank() && phone.count(Char::isDigit) < 4) add(Res.string.oc_phone)
    if (extraPhone.isNotBlank() && extraPhone.count(Char::isDigit) < 4) add(Res.string.p8b_extra_phone)
    if (email.isNotBlank() && !email.trim().matches(Regex("[^ @]+@[^ @]+[.][^ @]+"))) add(Res.string.oc_email)
    if (website.isNotBlank() && !website.contains('.')) add(Res.string.p8b_website)
    if (taxId.isNotBlank() && taxId.none(Char::isLetterOrDigit)) add(Res.string.p8b_tax_id)
    if (iban.isNotBlank() && !iban.filterNot(Char::isWhitespace).uppercase().matches(Regex("[A-Z]{2}[0-9]{2}[A-Z0-9]{11,30}"))) add(Res.string.p8b_iban)
}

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
    fields.iban.filterNot(Char::isWhitespace).uppercase(),
    fields.bank.trim(),
    fields.signatureRole.trim()
))
