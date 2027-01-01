package com.familycall.launcher.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.familycall.launcher.R
import com.familycall.launcher.data.Child
import com.familycall.launcher.data.Settings
import com.familycall.launcher.domain.LaunchPlan
import com.familycall.launcher.domain.TelegramAction
import com.familycall.launcher.domain.TelegramRow
import com.familycall.launcher.domain.TelegramTarget
import com.familycall.launcher.system.InstalledApp

/** Everything the Setup screen can ask the activity to do. */
interface SetupActions {
    fun home()
    fun addChild()
    fun editChild(child: Child)
    fun moveChild(child: Child, by: Int)
    fun setSosNumber(value: String)
    fun setKeepScreenOn(value: Boolean)
    fun setKeepVolumeMax(value: Boolean)
    fun makeDefaultLauncher()
    fun telegram()
    fun telegramAndroidSettings()
    fun allowContacts()
    fun allowPhone()
    fun allowOverlay()
    fun maximizeVolume()
    fun soundSettings()
    fun otherLauncher()
    fun changeDefaultLauncher()
    fun allApps()
    fun androidSettings()
}

@Composable
fun SetupScreen(
    children: List<Child>,
    settings: Settings,
    ready: Readiness,
    loadPhoto: suspend (String) -> Bitmap?,
    actions: SetupActions,
) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar("Setup", actions::home)
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("setup-list"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Heading("Children") }
            if (children.isEmpty()) item { Text("No children yet. Add the first one.") }
            items(children, key = { it.id }) { child -> ChildRow(child, children, loadPhoto, actions) }
            item { Button(actions::addChild, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Add a child") } }

            item { Heading("Checklist") }
            item { Check("Default Home app", "So the Home button always shows the photos.", ready.defaultLauncher, "Set", actions::makeDefaultLauncher) }
            item {
                val installed = ready.telegramPackage != null
                Check("Telegram installed", "Mom's account must be signed in there.", installed, if (installed) "Open" else "Install", actions::telegram, always = true)
            }
            item { Check("Contacts permission", "Finds Telegram's call shortcuts. Needed for direct calls.", ready.contacts, "Allow", actions::allowContacts) }
            item { Check("Phone permission", "For normal calls and SOS. Telegram also requires it for direct calls.", ready.phone, "Allow", actions::allowPhone) }
            item { Check("Show hint over Telegram (optional)", "A big phone picture that points to Telegram's call icon.", ready.overlay, "Allow", actions::allowOverlay) }
            if (ready.telegramPackage != null) item {
                Text("Telegram must ring when children call. Allow its notifications, microphone, camera and contacts, and set its battery use to unrestricted.")
                OutlinedButton(actions::telegramAndroidSettings, Modifier.fillMaxWidth()) { Text("Telegram's Android settings") }
            }

            item { Heading("SOS button") }
            item { SosField(settings.sosNumber, actions::setSosNumber) }

            item { Heading("Screen and sound") }
            item { Toggle("Keep screen on while charging", settings.keepScreenOnWhileCharging, actions::setKeepScreenOn) }
            item { Toggle("Keep volume at maximum", settings.keepVolumeMax, actions::setKeepVolumeMax) }
            item { OutlinedButton(actions::maximizeVolume, Modifier.fillMaxWidth()) { Text("Turn volume up now") } }
            item { OutlinedButton(actions::soundSettings, Modifier.fillMaxWidth()) { Text("Sound settings") } }

            item { Heading("Leave this app") }
            item { OutlinedButton(actions::otherLauncher, Modifier.fillMaxWidth()) { Text("Open the normal Android home screen") } }
            item { OutlinedButton(actions::allApps, Modifier.fillMaxWidth()) { Text("All apps") } }
            item { OutlinedButton(actions::androidSettings, Modifier.fillMaxWidth()) { Text("Android settings") } }
            item { OutlinedButton(actions::changeDefaultLauncher, Modifier.fillMaxWidth()) { Text("Change the default Home app") } }
            item {
                Text(
                    stringResource(R.string.developed_by),
                    Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 32.dp),
                    color = Color.LightGray,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun TopBar(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onBack, Modifier.testTag("top-back")) { Icon(painterResource(R.drawable.ic_back), "Back") }
        Text(title, style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun Heading(text: String) {
    Text(text, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
}

@Composable
private fun ChildRow(child: Child, all: List<Child>, loadPhoto: suspend (String) -> Bitmap?, actions: SetupActions) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(TileGrey)
            .clickable(onClickLabel = "Edit") { actions.editChild(child) }.padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ChildPhoto(child.photoFile, loadPhoto, Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)))
        Column(Modifier.weight(1f)) {
            Text(child.name, style = MaterialTheme.typography.titleMedium)
            Text("${child.action.label()} · tap to edit", color = Color.LightGray)
        }
        IconButton({ actions.moveChild(child, -1) }, enabled = child.id != all.first().id) {
            Icon(painterResource(R.drawable.ic_down), "Move ${child.name} up", Modifier.rotate(180f))
        }
        IconButton({ actions.moveChild(child, 1) }, enabled = child.id != all.last().id) {
            Icon(painterResource(R.drawable.ic_down), "Move ${child.name} down")
        }
    }
}

@Composable
private fun Check(title: String, why: String, done: Boolean, button: String, onClick: () -> Unit, always: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text((if (done) "✓ " else "✗ ") + title, color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            Text(why, color = Color.LightGray)
        }
        if (!done || always) Button(onClick) { Text(button) }
    }
}

@Composable
private fun Toggle(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

@Composable
private fun SosField(saved: String, onChange: (String) -> Unit) {
    var text by remember { mutableStateOf(saved) }
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it
            onChange(it)
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("SOS phone number") },
        supportingText = {
            Text(
                "A family member's number is called straight away. For emergency numbers such as 112, Android only lets " +
                    "us open the dialer, so Mom must also press the green button. Leave empty to open an empty dialer.",
            )
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        singleLine = true,
    )
}

private fun TelegramAction.label() = when (this) {
    TelegramAction.CHAT -> "Open chat"
    TelegramAction.VOICE -> "Voice call"
    TelegramAction.VIDEO -> "Video call"
}

@Composable
fun EditChildScreen(
    draft: Draft,
    check: LaunchPlan?,
    people: List<TelegramRow>?,
    loadPhoto: suspend (String) -> Bitmap?,
    onEdit: ((Draft) -> Draft) -> Unit,
    onPickPhoto: () -> Unit,
    onOpenPeople: () -> Unit,
    onClosePeople: () -> Unit,
    onLink: (TelegramRow) -> Unit,
    onCheck: () -> Unit,
    onSave: () -> Unit,
    onSaveAndTest: () -> Unit,
    onDelete: (Child) -> Unit,
    onBack: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar(if (draft.original == null) "Add a child" else "Edit child", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ChildPhoto(draft.photoFile, loadPhoto, Modifier.size(120.dp).clip(RoundedCornerShape(20.dp)).clickable(onClick = onPickPhoto))
                Button(onPickPhoto) { Text("Choose photo") }
            }
            if (draft.photoFailed) Text("That photo could not be read. Please choose another one.", color = MaterialTheme.colorScheme.error)

            OutlinedTextField(
                value = draft.name,
                onValueChange = { value -> onEdit { it.copy(name = value) } },
                modifier = Modifier.fillMaxWidth().testTag("name"),
                label = { Text("Child's name") },
                singleLine = true,
            )

            Text("Telegram", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = draft.telegram,
                // A link belongs to one person. Typing someone else must never keep the old link.
                onValueChange = { value -> onEdit { it.copy(telegram = value, linkedUserId = null, linkedName = null) } },
                modifier = Modifier.fillMaxWidth().testTag("telegram"),
                label = { Text("Username, phone number or chat ID") },
                supportingText = { Text(draft.describeTelegram()) },
                isError = draft.telegram.isNotBlank() && draft.target == null,
                singleLine = true,
            )
            OutlinedButton(onOpenPeople, Modifier.fillMaxWidth()) {
                Text(if (draft.linkedUserId == null) "Link to a Telegram contact (best for calls)" else "Linked: ${draft.linkedName ?: "Telegram ID ${draft.linkedUserId}"}")
            }

            Text("When Mom taps the photo", style = MaterialTheme.typography.titleMedium)
            ActionChoice("Open the Telegram chat", TelegramAction.CHAT, draft, onEdit)
            ActionChoice("Try to start a voice call", TelegramAction.VOICE, draft, onEdit)
            ActionChoice("Try to start a video call", TelegramAction.VIDEO, draft, onEdit)
            OutlinedButton(onCheck, Modifier.fillMaxWidth(), enabled = draft.telegramValid) { Text("Check what one tap will do") }
            if (check != null) Text(check.explain(), color = if (check is LaunchPlan.RequestCall) MaterialTheme.colorScheme.primary else Color(0xFFFFD54F))

            OutlinedTextField(
                value = draft.phone,
                onValueChange = { value -> onEdit { it.copy(phone = value) } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Normal phone number (optional)") },
                supportingText = { Text("Used by the green Call button.") },
                isError = !draft.phoneValid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
            )

            Button(onSave, Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("save"), enabled = draft.canSave) { Text("Save") }
            OutlinedButton(onSaveAndTest, Modifier.fillMaxWidth(), enabled = draft.canSave) { Text("Save and test (may really call)") }
            if (draft.original != null) {
                TextButton({ confirmDelete = true }, Modifier.fillMaxWidth().padding(bottom = 32.dp)) {
                    Text("Remove this child", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    val original = draft.original
    if (confirmDelete && original != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Remove ${original.name}?") },
            text = { Text("The photo button disappears from Mom's screen. Telegram itself is not changed.") },
            confirmButton = { TextButton({ onDelete(original) }) { Text("Remove") } },
            dismissButton = { TextButton({ confirmDelete = false }) { Text("Keep") } },
        )
    }
    if (people != null) PeopleDialog(people, onLink, onClosePeople)
}

private fun Draft.describeTelegram(): String = when (val found = target) {
    is TelegramTarget.Username -> "Understood as username @${found.name}"
    is TelegramTarget.Phone -> "Understood as phone number +${found.digits}"
    is TelegramTarget.UserId -> "Understood as chat ID ${found.id}. For a phone number, start with + and the country code."
    null -> if (telegram.isBlank()) "For example @sara, +353871234567 or 123456789" else "Not usable. Phone numbers need + and the country code."
}

@Composable
private fun ActionChoice(text: String, action: TelegramAction, draft: Draft, onEdit: ((Draft) -> Draft) -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = draft.action == action, role = Role.RadioButton) { onEdit { it.copy(action = action) } }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RadioButton(selected = draft.action == action, onClick = null)
        Text(text)
    }
}

@Composable
private fun PeopleDialog(people: List<TelegramRow>, onLink: (TelegramRow) -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Who is this on Telegram?") },
        text = {
            if (people.isEmpty()) {
                Text(
                    "No Telegram contacts found. Check that:\n\n" +
                        "1. This app has the Contacts permission (Setup, Checklist).\n" +
                        "2. Telegram has the Contacts permission.\n" +
                        "3. In Telegram: Settings, Privacy and Security, Sync Contacts is on.\n" +
                        "4. The child is saved as a contact in Mom's Telegram.\n\n" +
                        "Then open Telegram once, wait a minute and try again.",
                )
            } else {
                LazyColumn(Modifier.heightIn(max = 400.dp)) {
                    items(people, key = { it.rowId }) { person ->
                        Column(Modifier.fillMaxWidth().clickable { onLink(person) }.padding(12.dp)) {
                            Text(person.name, style = MaterialTheme.typography.titleMedium)
                            Text(person.label, color = Color.LightGray)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text("Close") } },
    )
}

@Composable
fun AppsScreen(apps: List<InstalledApp>, onOpen: (InstalledApp) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar("All apps", onBack)
        LazyColumn(Modifier.fillMaxSize()) {
            items(apps, key = { it.component.flattenToString() }) { app ->
                Row(
                    Modifier.fillMaxWidth().clickable { onOpen(app) }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Image(app.icon.asImageBitmap(), contentDescription = null, modifier = Modifier.size(44.dp))
                    Text(app.label, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
