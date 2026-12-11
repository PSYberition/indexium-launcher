package com.psyberition.indexium.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.psyberition.indexium.data.CallStep
import com.psyberition.indexium.data.ContactCalls
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.psyberition.indexium.R
import com.psyberition.indexium.data.ContactDetails
import com.psyberition.indexium.data.ContactEntry
import com.psyberition.indexium.data.ContactPhone
import com.psyberition.indexium.data.ActionOption
import com.psyberition.indexium.data.ActionStep
import com.psyberition.indexium.data.ContactAction
import com.psyberition.indexium.data.ContactActionOptions

/**
 * The mini contact card: a big picture and name, a call and a message button per number, the
 * email, everything linked to the contact as chips (tap to open, x to unlink), and Open in
 * Contacts / Link / photo-chooser actions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContactCardDialog(
    contact: ContactEntry,
    dir: Directory,
    vm: AppListViewModel,
    onDismiss: () -> Unit,
    onLink: () -> Unit,
    onChoosePhoto: () -> Unit,
) {
    val linked = dir.links.childrenOf(contact.key).filter { dir.labelOf(it) != null }
    val choice = dir.links.photoChoice[contact.key]?.takeIf { it in linked }

    // The contact's own numbers and emails, plus those of contacts linked to it, without repeats.
    val details by produceState(ContactDetails(emptyList(), emptyList()), contact.key, linked) {
        val all = listOf(contact) + linked.mapNotNull { dir.contact(it) }
        val phones = ArrayList<ContactPhone>()
        val emails = ArrayList<String>()
        for (c in all) {
            val d = vm.contactDetails(c)
            for (p in d.phones) if (phones.none { it.number.filter(Char::isDigit) == p.number.filter(Char::isDigit) }) phones += p
            for (e in d.emails) if (emails.none { it.equals(e, ignoreCase = true) }) emails += e
        }
        value = ContactDetails(phones, emails)
    }

    // Direct calling: ACTION_CALL when CALL_PHONE is granted; otherwise ask once, and fall back to
    // the dialer if it's denied. The number waiting for the permission result.
    var pendingCall by remember(contact.key) { mutableStateOf<String?>(null) }
    val callPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val number = pendingCall
        pendingCall = null
        if (number != null) {
            when (ContactCalls.afterPermissionResult(granted)) {
                CallStep.PlaceDirect -> vm.placeCall(contact, number)
                else -> vm.openDialer(contact, number)
            }
            onDismiss()
        }
    }
    /** Returns true when the card can close now (false while the permission dialog is up). */
    fun call(number: String): Boolean = when (ContactCalls.onTap(vm.hasCallPermission())) {
        CallStep.PlaceDirect -> {
            vm.placeCall(contact, number)
            true
        }
        else -> {
            pendingCall = number
            callPermission.launch(android.Manifest.permission.CALL_PHONE)
            false
        }
    }

    /**
     * Runs [option] for [action]: a shortcut of an app, the direct-call flow, or the SMS app. Returns
     * true when the card can close now.
     */
    fun perform(option: ActionOption, action: ContactAction, number: String): Boolean = when {
        option.shortcutKey != null -> vm.launchContactShortcut(contact, option.shortcutKey)
        action == ContactAction.Call -> call(number)
        else -> vm.launchContactAction(contact, Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null)))
    }

    // The Call/Message chooser waiting for an answer, when the contact has more than one way to do it
    // and no saved default applies.
    var pendingChoice by remember(contact.key) { mutableStateOf<PendingChoice?>(null) }

    /** A tap on Call or Message: one option launches at once, a saved default launches, otherwise ask. */
    fun start(action: ContactAction, number: String): Boolean {
        val options = vm.contactActionOptions(action, dir, contact)
        return when (val step = ContactActionOptions.decide(options, vm.launcherDefaults.value.packageFor(action))) {
            is ActionStep.Launch -> perform(step.option, action, number)
            is ActionStep.Choose -> {
                pendingChoice = PendingChoice(action, number, step.options)
                false
            }
        }
    }

    pendingChoice?.let { pending ->
        ActionChooserSheet(
            title = if (pending.action == ContactAction.Call) "Call with" else "Message with",
            options = pending.options,
            vm = vm,
            onChoose = { option, always ->
                pendingChoice = null
                if (always) vm.setLauncherDefault(pending.action, option.packageName)
                if (perform(option, pending.action, pending.number)) onDismiss()
            },
            onDismiss = { pendingChoice = null },
        )
    }

    LauncherDialog(onDismiss) {
        Column(
            Modifier
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box {
                BigPicture(contact, choice, vm)
                if (linked.isNotEmpty()) {
                    RoundIconButton(
                        iconRes = R.drawable.ic_image,
                        description = "Choose photo",
                        onClick = onChoosePhoto,
                        modifier = Modifier.align(Alignment.BottomEnd),
                        size = 34.dp,
                        iconSize = 18.dp,
                    )
                }
            }
            Spacer(Modifier.size(12.dp))
            Text(
                contact.name,
                color = LocalSurface.current.content,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.size(12.dp))
            for (phone in details.phones) {
                ContactLine(
                    title = phone.number,
                    subtitle = phone.label,
                    actions = {
                        RoundIconButton(R.drawable.ic_call, "Call ${phone.number}", {
                            if (start(ContactAction.Call, phone.number)) onDismiss()
                        })
                        Spacer(Modifier.width(8.dp))
                        RoundIconButton(R.drawable.ic_sms, "Message ${phone.number}", {
                            if (start(ContactAction.Message, phone.number)) onDismiss()
                        })
                    },
                )
            }
            for (email in details.emails) {
                ContactLine(
                    title = email,
                    subtitle = "Email",
                    actions = {
                        RoundIconButton(R.drawable.ic_mail, "Email $email", {
                            if (vm.launchContactAction(contact, Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", email, null)))) onDismiss()
                        })
                    },
                )
            }

            if (linked.isNotEmpty()) {
                Spacer(Modifier.size(14.dp))
                Text("Linked", Modifier.fillMaxWidth(), color = LocalSurface.current.contentMuted, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.size(6.dp))
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (key in linked) {
                        LinkedChip(
                            key = key,
                            label = dir.labelOf(key).orEmpty(),
                            vm = vm,
                            onOpen = {
                                vm.openLinked(key, contact.key)
                                onDismiss()
                            },
                            onUnlink = { vm.unlink(key) },
                        )
                    }
                }
            }

            Spacer(Modifier.size(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
                PillButton("Open in Contacts", {
                    if (vm.launchContactAction(contact, Intent(Intent.ACTION_VIEW, contact.lookupUri))) onDismiss()
                }, iconRes = R.drawable.ic_open_in_new)
                PillButton("Link", onLink, iconRes = R.drawable.ic_link)
            }
        }
    }
}

/** A Call or Message tap that needs the user to pick an app. */
private data class PendingChoice(val action: ContactAction, val number: String, val options: List<ActionOption>)

@Composable
private fun BigPicture(contact: ContactEntry, choice: String?, vm: AppListViewModel) {
    if (choice != null) {
        KeyIcon(choice, vm, 96.dp, fallbackRes = R.drawable.ic_link)
        return
    }
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, contact.key) {
        value = vm.contactBigAvatar(contact).asImageBitmap()
    }
    val shown = bitmap
    if (shown != null) {
        Image(shown, contentDescription = contact.name, modifier = Modifier.size(96.dp).clip(CircleShape))
    } else {
        Spacer(Modifier.size(96.dp))
    }
}

@Composable
private fun ContactLine(title: String, subtitle: String, actions: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = LocalSurface.current.content, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = LocalSurface.current.contentMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        actions()
    }
}

@Composable
private fun LinkedChip(key: String, label: String, vm: AppListViewModel, onOpen: () -> Unit, onUnlink: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(22.dp))
            .background(LocalSurface.current.control)
            .clickable(onClick = onOpen)
            .padding(start = 8.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KeyIcon(key, vm, 28.dp, fallbackRes = R.drawable.ic_link)
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            Modifier.padding(end = 4.dp).widthIn(max = 140.dp),
            color = LocalSurface.current.content, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Box(
            Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onUnlink),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painterResource(R.drawable.ic_close), "Unlink $label",
                colorFilter = ColorFilter.tint(LocalSurface.current.contentMuted), modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** Chooses the picture a contact shows: its own photo or the icon of something linked to it. */
@Composable
fun PhotoChooserDialog(
    contact: ContactEntry,
    dir: Directory,
    vm: AppListViewModel,
    onChoose: (linkedKey: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val linked = dir.links.childrenOf(contact.key).filter { dir.labelOf(it) != null }
    val choice = dir.links.photoChoice[contact.key]?.takeIf { it in linked }
    SettingsDialogFrame(title = "Contact picture", onDismiss = onDismiss) {
        DialogOptionRow("Contact photo", choice == null, { onChoose(null) }) {
            KeyIcon(contact.key, vm, 32.dp)
        }
        for (key in linked) {
            DialogOptionRow(dir.labelOf(key).orEmpty(), choice == key, { onChoose(key) }) {
                KeyIcon(key, vm, 32.dp, fallbackRes = R.drawable.ic_link)
            }
        }
    }
}
