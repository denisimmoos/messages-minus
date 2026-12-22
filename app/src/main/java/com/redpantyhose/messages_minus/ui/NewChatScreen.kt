package com.redpantyhose.messages_minus.ui

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.AddressIdentity
import com.redpantyhose.messages_minus.ui.theme.startChatContainer
import com.redpantyhose.messages_minus.ui.theme.startChatContent
import com.redpantyhose.messages_minus.ui.theme.startChatField
import com.redpantyhose.messages_minus.ui.theme.startChatFieldBorder
import com.redpantyhose.messages_minus.ui.theme.startChatListRow
import com.redpantyhose.messages_minus.ui.theme.startChatPage

data class Contact(val name: String, val number: String, val workProfile: Boolean = false)

/**
 * The shape of one row in a start-chat list: one result is a pill, and a run of
 * them rounds its outer corners only, so the list reads as one card that wraps
 * at the ends. Shared with the group picker, which drew it first.
 */
internal fun startChatRowShape(index: Int, total: Int): androidx.compose.ui.graphics.Shape = when {
    total <= 1 -> RoundedCornerShape(14.dp)
    index == 0 -> RoundedCornerShape(
        topStart = 14.dp, topEnd = 14.dp, bottomStart = 2.dp, bottomEnd = 2.dp
    )
    index == total - 1 -> RoundedCornerShape(
        topStart = 2.dp, topEnd = 2.dp, bottomStart = 14.dp, bottomEnd = 14.dp
    )
    else -> RoundedCornerShape(2.dp)
}

/**
 * Google Messages matches a word start, not a substring: "T" finds "Prize Team"
 * and "T1", but not "Dr. Patel Clinic". The matched letters are painted in the
 * primary colour, so the row shows why it matched.
 */
internal fun highlightedName(
    name: String,
    query: String,
    color: Color
): AnnotatedString {
    val q = query.trim()
    val start = if (q.isEmpty()) -1 else wordStartOf(name, q)
    return if (start < 0) AnnotatedString(name) else buildAnnotatedString {
        append(name)
        addStyle(SpanStyle(color = color), start, start + q.length)
    }
}

/** Where a word of [name] begins that [q] matches from, or -1. [q] may run on
 *  into the next words, so a full name finds its contact. */
private fun wordStartOf(name: String, q: String): Int = name.indices.firstOrNull { i ->
    (i == 0 || name[i - 1] == ' ') && name.startsWith(q, i, ignoreCase = true)
} ?: -1

internal fun contactMatchesQuery(name: String, number: String, query: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    if (wordStartOf(name, q) >= 0) return true
    // A number is only matched by a digits-only query. "t1" is a name search:
    // reading its "1" as a number filter listed every contact whose number
    // contains a 1, which is most of an address book.
    if (q.any { it.isLetter() }) return false
    val digits = q.filter { it.isDigit() }
    return digits.isNotEmpty() && number.filter { it.isDigit() }.contains(digits)
}

/** The bar of the three start-chat screens, painted like their page. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StartChatTopBar(title: String, onBack: () -> Unit) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = { BackButton(onBack) },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.startChatPage
        )
    )
}

/** The one-line "To" row: its label, then the [field]. */
@Composable
internal fun ToRow(field: @Composable RowScope.() -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .padding(start = 20.dp, end = 18.dp)
    ) {
        Text(
            stringResource(R.string.new_chat_to),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(18.dp))
        field()
    }
}

/** A one-line field without a frame. The [hint] sits behind the input, so the
 *  caret is still painted while the field is empty. */
@Composable
internal fun HintedTextField(
    state: TextFieldState,
    hint: String,
    modifier: Modifier = Modifier,
    inputTransformation: InputTransformation? = null,
    hintMaxLines: Int = Int.MAX_VALUE
) {
    BasicTextField(
        state = state,
        inputTransformation = inputTransformation,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = MaterialTheme.colorScheme.onSurface
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorator = { inner ->
            Box {
                if (state.text.isEmpty()) {
                    Text(
                        hint,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = hintMaxLines,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                inner()
            }
        },
        modifier = modifier
    )
}

/** The number under a contact's name in the two pickers. */
@Composable
internal fun ContactNumberText(number: String) {
    Text(
        stringResource(R.string.contact_mobile, formatPhoneNumber(number)),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

/**
 * Google Messages' New conversation, not a contact browser: the "To" field is
 * the whole screen. Typing filters people; a typed number offers "Send to" as
 * the first row. "Create group" opens the group picker, which is the only path
 * to a group here.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatScreen(
    vm: com.redpantyhose.messages_minus.AppViewModel,
    onBack: () -> Unit,
    onPick: (String, String?) -> Unit,
    onNewGroup: () -> Unit = {}
) {
    val queryState = remember { TextFieldState() }
    val query by queryState
    val context = androidx.compose.ui.platform.LocalContext.current
    BackHandler(onBack = onBack)
    val contacts by vm.contacts.collectAsStateWithLifecycle()

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val typed = query.trim()
    val filtered = if (typed.isBlank()) emptyList() else contacts.filter {
        contactMatchesQuery(it.name, it.number, typed) ||
            (isPhoneNumber(typed) && AddressIdentity.matchesNumber(it.number, typed))
    }
    val canSendTo = isPhoneNumber(typed) && filtered.none { it.number == typed }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.startChatPage,
        topBar = { StartChatTopBar(stringResource(R.string.new_chat_title), onBack) }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Surface(
                color = MaterialTheme.colorScheme.startChatField,
                shape = RoundedCornerShape(28.dp),
                border = MaterialTheme.colorScheme.startChatFieldBorder?.let {
                    androidx.compose.foundation.BorderStroke(1.dp, it)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            ) {
                ToRow {
                    HintedTextField(
                        queryState,
                        stringResource(R.string.new_chat_hint),
                        Modifier.weight(1f).focusRequester(focusRequester)
                    )
                }
            }

            if (typed.isBlank()) {
                Spacer(Modifier.height(15.dp))
                Surface(
                    onClick = onNewGroup,
                    color = MaterialTheme.colorScheme.startChatContainer,
                    contentColor = MaterialTheme.colorScheme.startChatContent,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .height(40.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.contact_create_group),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            } else {
                // Weighted, padded and scrolling for the same reason as New
                // group's picker: a card that grew with its contents was taller
                // than the space above the keyboard, so the last rows were
                // unreachable and the first one slid under the field.
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 12.dp, end = 12.dp, top = 10.dp, bottom = 4.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val rowCount = filtered.size + if (canSendTo) 1 else 0
                    if (canSendTo) {
                        item(key = "send-to") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        color = MaterialTheme.colorScheme.startChatListRow,
                                        shape = startChatRowShape(0, rowCount)
                                    )
                                    .clickable { onPick(typed, null) }
                                    .padding(start = 16.dp, end = 20.dp, top = 14.dp, bottom = 14.dp)
                            ) {
                                PersonAvatar("#", size = 40.dp)
                                Spacer(Modifier.width(16.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = context.getString(
                                            R.string.new_chat_send_to,
                                            formatPhoneNumber(typed)
                                        ),
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        text = typed,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    itemsIndexed(filtered, key = { _, contact -> contact.number }) { index, contact ->
                        val row = index + if (canSendTo) 1 else 0
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                                .background(
                                    color = MaterialTheme.colorScheme.startChatListRow,
                                    shape = startChatRowShape(row, rowCount)
                                )
                                .clickable { onPick(contact.number, contact.name) }
                                .padding(start = 16.dp, end = 20.dp, top = 14.dp, bottom = 14.dp)
                        ) {
                            PersonAvatar(
                                contact.number,
                                size = 40.dp,
                                initials = avatarInitials(contact.name)
                            )
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = highlightedName(
                                            contact.name,
                                            typed,
                                            MaterialTheme.colorScheme.primary
                                        ),
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    if (contact.workProfile) {
                                        Spacer(Modifier.width(6.dp))
                                        WorkProfileBadge()
                                    }
                                }
                                ContactNumberText(contact.number)
                            }
                        }
                    }
                }
            }
        }
    }
}
