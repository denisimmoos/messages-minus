package com.redpantyhose.messages_minus.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.redpantyhose.messages_minus.AppViewModel
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.CopyConfig
import com.redpantyhose.messages_minus.data.CopyPatterns
import com.redpantyhose.messages_minus.data.CopyType
import com.redpantyhose.messages_minus.data.CopyableDetector
import com.redpantyhose.messages_minus.data.OtpRule
import com.redpantyhose.messages_minus.data.OwnLinks
import com.redpantyhose.messages_minus.data.OwnPattern
import com.redpantyhose.messages_minus.data.SensitiveClipboard

/** What each built-in one-time code rule is called and an example of what it copies. */
internal object OtpRuleLabels {
    fun title(rule: OtpRule): Int = when (rule) {
        OtpRule.KEYWORD_BEFORE -> R.string.otp_rule_keyword_before
        OtpRule.KEYWORD_AFTER -> R.string.otp_rule_keyword_after
        OtpRule.WEAK_BEFORE -> R.string.otp_rule_weak_before
        OtpRule.WEAK_AFTER -> R.string.otp_rule_weak_after
        OtpRule.GROUPED -> R.string.otp_rule_grouped
        OtpRule.GOOGLE -> R.string.otp_rule_google
        OtpRule.MTAN -> R.string.otp_rule_mtan
        OtpRule.LETTER_DASH -> R.string.otp_rule_letter_dash
        OtpRule.SIX_DIGITS -> R.string.otp_rule_six_digits
        OtpRule.LETTERS_AND_DIGITS -> R.string.otp_rule_letters_digits
        OtpRule.LONE_NUMBER -> R.string.otp_rule_lone_number
    }

    fun example(rule: OtpRule): Int = when (rule) {
        OtpRule.KEYWORD_BEFORE -> R.string.otp_rule_keyword_before_desc
        OtpRule.KEYWORD_AFTER -> R.string.otp_rule_keyword_after_desc
        OtpRule.WEAK_BEFORE -> R.string.otp_rule_weak_before_desc
        OtpRule.WEAK_AFTER -> R.string.otp_rule_weak_after_desc
        OtpRule.GROUPED -> R.string.otp_rule_grouped_desc
        OtpRule.GOOGLE -> R.string.otp_rule_google_desc
        OtpRule.MTAN -> R.string.otp_rule_mtan_desc
        OtpRule.LETTER_DASH -> R.string.otp_rule_letter_dash_desc
        OtpRule.SIX_DIGITS -> R.string.otp_rule_six_digits_desc
        OtpRule.LETTERS_AND_DIGITS -> R.string.otp_rule_letters_digits_desc
        OtpRule.LONE_NUMBER -> R.string.otp_rule_lone_number_desc
    }
}

/** The other copyable types (#29): title, description and the sheet's note. */
internal object CopyTypeLabels {
    fun title(type: CopyType): Int = when (type) {
        CopyType.PHONE -> R.string.copy_phone_title
        CopyType.IBAN -> R.string.copy_iban_title
        CopyType.TRACKING -> R.string.copy_tracking_title
        CopyType.FLIGHT -> R.string.copy_flight_title
    }

    fun description(type: CopyType): Int = when (type) {
        CopyType.PHONE -> R.string.copy_phone_desc
        CopyType.IBAN -> R.string.copy_iban_desc
        CopyType.TRACKING -> R.string.copy_tracking_desc
        CopyType.FLIGHT -> R.string.copy_flight_desc
    }

    fun note(type: CopyType): Int = when (type) {
        CopyType.PHONE -> R.string.copy_phone_sheet_note
        CopyType.IBAN -> R.string.copy_iban_sheet_note
        CopyType.TRACKING -> R.string.copy_tracking_sheet_note
        CopyType.FLIGHT -> R.string.copy_flight_sheet_note
    }
}

/** A list of named regexes shown in the long-press sheet. */
internal data class PatternSheetContent(val title: String, val note: String, val patterns: List<Pair<String, String>>)

/** Settings › Inbox settings › Tap to copy (#3). */
@Composable
fun TapToCopyRoute(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val config by vm.copyConfig.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.loadCopySettings() }
    var showOtp by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<OwnPattern?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<OwnPattern?>(null) }
    var sheet by remember { mutableStateOf<PatternSheetContent?>(null) }

    val otpSheet = PatternSheetContent(
        title = stringResource(R.string.copy_otp_title),
        note = stringResource(R.string.copy_sheet_builtin),
        patterns = OtpRule.entries.flatMap { rule ->
            val name = stringResource(OtpRuleLabels.title(rule))
            com.redpantyhose.messages_minus.ui.OtpDetector.patternsOf(rule).map { name to it }
        }
    )
    val typeSheets = CopyType.entries.associateWith { type ->
        PatternSheetContent(
            title = stringResource(CopyTypeLabels.title(type)),
            note = stringResource(R.string.copy_sheet_builtin_note, stringResource(CopyTypeLabels.note(type))),
            patterns = CopyableDetector.patternsOf(type)
        )
    }
    val ownSheetNote = stringResource(R.string.copy_own_desc)
    val ownTitle = stringResource(R.string.copy_section_own)

    if (showOtp) {
        BackHandler { showOtp = false }
        OtpPatternsScreen(
            off = config.otpOff,
            onBack = { showOtp = false },
            onToggle = vm::setOtpRuleEnabled,
            onLongPress = { sheet = otpSheet }
        )
    } else {
        BackHandler(onBack = onBack)
        TapToCopyScreen(
            config = config,
            onBack = onBack,
            onOpenOtp = { showOtp = true },
            onOtpLongPress = { sheet = otpSheet },
            onAutoCopy = vm::setCopyAuto,
            onTypeToggle = vm::setCopyTypeEnabled,
            onTypeLongPress = { sheet = typeSheets.getValue(it) },
            onOwnLongPress = {
                sheet = PatternSheetContent(ownTitle, ownSheetNote, config.own.map { it.name to it.regex })
            },
            onAdd = { adding = true },
            onEdit = { editing = it },
            onToggle = vm::setCopyPatternEnabled,
            onDelete = { deleting = it }
        )
    }

    if (adding || editing != null) {
        OwnPatternDialog(
            initial = editing,
            onSave = { name, regex, link ->
                vm.saveCopyPattern(editing?.id, name, regex, link)
                adding = false; editing = null
            },
            onDismiss = { adding = false; editing = null }
        )
    }
    deleting?.let { pattern ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.copy_own_delete_confirm, pattern.name)) },
            confirmButton = {
                TextButton(onClick = { vm.deleteCopyPattern(pattern.id); deleting = null }) {
                    Text(stringResource(R.string.common_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
    sheet?.let { content ->
        PatternSheet(
            content = content,
            onCopy = {
                SensitiveClipboard.copySensitive(
                    context, content.title,
                    content.patterns.joinToString("\n") { (name, regex) -> "$name: $regex" }
                )
                Toast.makeText(context, context.getString(R.string.copy_patterns_copied), Toast.LENGTH_SHORT).show()
            },
            onDismiss = { sheet = null }
        )
    }
}

@Composable
internal fun TapToCopyScreen(
    config: CopyConfig,
    onBack: () -> Unit,
    onOpenOtp: () -> Unit,
    onOtpLongPress: () -> Unit,
    onAutoCopy: (Boolean) -> Unit,
    onTypeToggle: (CopyType, Boolean) -> Unit,
    onTypeLongPress: (CopyType) -> Unit,
    onOwnLongPress: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (OwnPattern) -> Unit,
    onToggle: (Long, Boolean) -> Unit,
    onDelete: (OwnPattern) -> Unit,
) {
    SettingsScaffold(title = stringResource(R.string.copy_title), onBack = onBack) {
        SettingsFooter(stringResource(R.string.copy_intro))
        Spacer(Modifier.height(SettingsLayout.ROW_GAP))
        SettingsRow(
            title = stringResource(R.string.copy_auto_title),
            subtitle = stringResource(R.string.copy_auto_desc),
            checked = config.autoCopy,
            onChecked = onAutoCopy
        )
        SettingsSectionHeader(stringResource(R.string.copy_section_types))
        SettingsRow(
            title = stringResource(R.string.copy_otp_title),
            subtitle = stringResource(R.string.copy_otp_desc),
            position = RowPosition.FIRST,
            onClick = onOpenOtp,
            onLongClick = onOtpLongPress,
            trailing = { ChangeAffordance() }
        )
        val types = CopyType.entries
        types.forEachIndexed { i, type ->
            SettingsRow(
                title = stringResource(CopyTypeLabels.title(type)),
                subtitle = stringResource(CopyTypeLabels.description(type)),
                position = if (i == types.lastIndex) RowPosition.LAST else RowPosition.MIDDLE,
                checked = type in config.types,
                onChecked = { onTypeToggle(type, it) },
                onLongClick = { onTypeLongPress(type) }
            )
        }
        OwnPatternsSection(config.own, onOwnLongPress, onAdd, onEdit, onToggle, onDelete)
    }
}

@Composable
internal fun OwnPatternsSection(
    own: List<OwnPattern>,
    onLongPress: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (OwnPattern) -> Unit,
    onToggle: (Long, Boolean) -> Unit,
    onDelete: (OwnPattern) -> Unit,
) {
    SettingsSectionHeader(stringResource(R.string.copy_section_own))
    SettingsFooter(stringResource(R.string.copy_own_desc))
    own.forEachIndexed { i, pattern ->
        SettingsRow(
            title = pattern.name,
            position = rowPosition(i, own.size),
            onClick = { onEdit(pattern) },
            onLongClick = onLongPress,
            preview = {
                Column {
                    PatternText(pattern.regex)
                    pattern.link?.let { PatternLink(it) }
                }
            },
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = pattern.enabled, onCheckedChange = { onToggle(pattern.id, it) })
                    IconButton(onClick = { onDelete(pattern) }) {
                        Icon(Icons.Rounded.Delete, stringResource(R.string.copy_own_delete))
                    }
                }
            }
        )
    }
    Spacer(Modifier.height(SettingsLayout.ROW_GAP))
    val canAdd = CopyPatterns.canAdd(own.size)
    OutlinedButton(onClick = onAdd, enabled = canAdd, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Rounded.Add, contentDescription = null)
        Spacer(Modifier.padding(start = 6.dp))
        Text(stringResource(R.string.copy_own_add))
    }
    SettingsFooter(
        if (canAdd) stringResource(R.string.copy_own_count, own.size, CopyPatterns.MAX_OWN)
        else stringResource(R.string.copy_own_full, CopyPatterns.MAX_OWN)
    )
}

internal fun rowPosition(index: Int, size: Int): RowPosition = when {
    size == 1 -> RowPosition.SINGLE
    index == 0 -> RowPosition.FIRST
    index == size - 1 -> RowPosition.LAST
    else -> RowPosition.MIDDLE
}

@Composable
private fun linkProblemText(link: String?, regex: String, problem: OwnLinks.Problem?): String? = when (problem) {
    null -> null
    OwnLinks.Problem.NOT_WEB -> stringResource(R.string.copy_own_link_err_web)
    OwnLinks.Problem.HOST_FROM_TEXT -> stringResource(R.string.copy_own_link_err_host)
    OwnLinks.Problem.MISSING_GROUP ->
        stringResource(R.string.copy_own_link_err_group, OwnLinks.missingGroup(link.orEmpty(), regex) ?: 0)
}

/** The "Open as link" address under an own pattern (#32). */
@Composable
internal fun PatternLink(link: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Icon(
            Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = stringResource(R.string.copy_own_link),
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            OwnLinks.shown(link),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            maxLines = 2
        )
    }
}

@Composable
internal fun PatternText(regex: String) {
    Text(
        regex,
        style = MaterialTheme.typography.bodySmall,
        fontFamily = FontFamily.Monospace,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    )
}

/** Settings › Tap to copy › One-time codes: the built-in rules, each with a switch (#3). */
@Composable
internal fun OtpPatternsScreen(
    off: Set<OtpRule>,
    onBack: () -> Unit,
    onToggle: (OtpRule, Boolean) -> Unit,
    onLongPress: () -> Unit,
) {
    SettingsScaffold(title = stringResource(R.string.otp_patterns_title), onBack = onBack) {
        SettingsFooter(stringResource(R.string.otp_patterns_intro))
        val rules = OtpRule.entries
        rules.forEachIndexed { i, rule ->
            SettingsRow(
                title = stringResource(OtpRuleLabels.title(rule)),
                subtitle = stringResource(OtpRuleLabels.example(rule)),
                position = rowPosition(i, rules.size),
                checked = rule !in off,
                onChecked = { onToggle(rule, it) },
                onLongClick = onLongPress,
                preview = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OtpDetector.shortPatternsOf(rule).forEach { PatternText(it) }
                    }
                }
            )
        }
        SettingsFooter(
            stringResource(
                R.string.otp_keywords_footer,
                OtpDetector.STRONG_WORDS.take(12).joinToString(", "),
                OtpDetector.WEAK_WORDS.take(8).joinToString(", ")
            )
        )
    }
}

/** Add or edit an own pattern, with a test field that shows what it would copy. */
@Composable
internal fun OwnPatternDialog(
    initial: OwnPattern?,
    onSave: (String, String, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var regex by rememberSaveable { mutableStateOf(initial?.regex ?: "") }
    var link by rememberSaveable { mutableStateOf(initial?.link ?: "") }
    var sample by rememberSaveable { mutableStateOf("") }
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showLinkHelp by rememberSaveable { mutableStateOf(false) }
    val cleaned = CopyPatterns.clean(regex)
    val problem = CopyPatterns.problemOf(cleaned)
    val url = OwnLinks.normalize(link)
    val linkProblem = url?.let { OwnLinks.problemOf(it, cleaned) }
    val copied = when {
        problem != null || sample.isEmpty() -> null
        url != null -> if (linkProblem == null) OwnLinks.sample(sample, cleaned, url) else null
        else -> CopyPatterns.sample(sample, cleaned)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (initial == null) R.string.copy_own_new_title else R.string.copy_own_edit_title))
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(40) },
                    label = { Text(stringResource(R.string.copy_own_name)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = regex, onValueChange = { regex = it.take(500) },
                    label = { Text(stringResource(R.string.copy_own_regex)) },
                    isError = regex.isNotEmpty() && problem != null,
                    supportingText = problemText(regex, problem)?.let { { Text(it) } },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = link, onValueChange = { link = it.take(OwnLinks.MAX_LENGTH) },
                    label = { Text(stringResource(R.string.copy_own_link)) },
                    isError = linkProblem != null,
                    supportingText = {
                        Text(linkProblemText(url, cleaned, linkProblem) ?: stringResource(R.string.copy_own_link_hint))
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sample, onValueChange = { sample = it.take(500) },
                    label = { Text(stringResource(R.string.copy_own_sample)) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                )
                if (problem == null && linkProblem == null && sample.isNotEmpty()) {
                    Text(
                        when {
                            copied == null -> stringResource(R.string.copy_own_no_match)
                            url != null -> stringResource(R.string.copy_own_opens, copied)
                            else -> stringResource(R.string.copy_own_result, copied)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (copied != null) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { showHelp = !showHelp }) { Text(stringResource(R.string.copy_own_help_title)) }
                if (showHelp) {
                    Text(
                        stringResource(R.string.copy_own_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { showLinkHelp = !showLinkHelp }) {
                    Text(stringResource(R.string.copy_own_link_help_title))
                }
                if (showLinkHelp) {
                    Text(
                        stringResource(R.string.copy_own_link_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name.ifBlank { cleaned }, cleaned, url) }, enabled = problem == null && linkProblem == null) {
                Text(stringResource(R.string.copy_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}

@Composable
private fun problemText(regex: String, problem: CopyPatterns.Problem?): String? = when {
    regex.isEmpty() || problem == null -> null
    problem == CopyPatterns.Problem.INVALID -> stringResource(R.string.copy_own_err_invalid)
    problem == CopyPatterns.Problem.MATCHES_EMPTY -> stringResource(R.string.copy_own_err_matches_empty)
    problem == CopyPatterns.Problem.TOO_SLOW -> stringResource(R.string.copy_own_err_too_slow)
    else -> stringResource(R.string.copy_own_err_empty)
}

/** The long-press sheet: the patterns behind an entry, read-only, with a Copy button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PatternSheet(content: PatternSheetContent, onCopy: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
        ),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        PatternSheetBody(content, onCopy, onDismiss)
    }
}

@Composable
internal fun PatternSheetBody(content: PatternSheetContent, onCopy: () -> Unit, onDismiss: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(content.title, style = MaterialTheme.typography.titleLarge)
        Text(content.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content.patterns.forEach { (name, regex) ->
            Text(name, style = MaterialTheme.typography.titleSmall)
            PatternText(regex)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (content.patterns.isNotEmpty()) {
                TextButton(onClick = onCopy) { Text(stringResource(R.string.copy_sheet_copy)) }
            }
            Button(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
        }
    }
}

/** Tapping a phone number in a chat (#29): copy it, call it or text it. */
@Composable
internal fun PhoneNumberActionsDialog(number: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(number) },
        text = {
            Column {
                TextButton(onClick = {
                    SensitiveClipboard.copySensitive(context, context.getString(R.string.chat_copied), number)
                    Toast.makeText(context, context.getString(R.string.chat_copied), Toast.LENGTH_SHORT).show()
                    onDismiss()
                }) { Text(stringResource(R.string.copy_phone_copy)) }
                TextButton(onClick = {
                    val _ = runCatching {
                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:$number")))
                    }
                    onDismiss()
                }) { Text(stringResource(R.string.copy_phone_call)) }
                TextButton(onClick = {
                    val _ = runCatching {
                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_SENDTO, android.net.Uri.parse("smsto:$number")))
                    }
                    onDismiss()
                }) { Text(stringResource(R.string.copy_phone_message)) }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}
