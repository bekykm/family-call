package com.familycall.launcher.ui

import android.Manifest
import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.familycall.launcher.FamilyCallApp
import com.familycall.launcher.data.Child
import com.familycall.launcher.domain.ChatReason
import com.familycall.launcher.domain.LaunchPlan
import com.familycall.launcher.domain.PhoneNumbers
import com.familycall.launcher.domain.TelegramAction
import com.familycall.launcher.domain.TelegramRow
import com.familycall.launcher.domain.TelegramTarget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What is ready on this phone. Shown as a checklist in Setup. */
data class Readiness(
    val defaultLauncher: Boolean = false,
    val telegramPackage: String? = null,
    val contacts: Boolean = false,
    val phone: Boolean = false,
    val overlay: Boolean = false,
)

/** The child being added or edited. */
data class Draft(
    val original: Child? = null,
    val name: String = "",
    val photoFile: String? = null,
    val telegram: String = "",
    val linkedUserId: Long? = null,
    val linkedName: String? = null,
    val action: TelegramAction = TelegramAction.VOICE,
    val phone: String = "",
    val photoFailed: Boolean = false,
    val saving: Boolean = false,
) {
    val target: TelegramTarget? get() = TelegramTarget.parse(telegram)
    val telegramValid: Boolean get() = target != null || (telegram.isBlank() && linkedUserId != null)
    val phoneValid: Boolean get() = phone.isBlank() || PhoneNumbers.clean(phone) != null
    val canSave: Boolean get() = name.isNotBlank() && telegramValid && phoneValid && !saving

    fun toChild() = (original ?: Child(name = "", telegram = "")).copy(
        name = name.trim(),
        photoFile = photoFile,
        telegram = telegram.trim(),
        linkedUserId = linkedUserId,
        action = action,
        phone = PhoneNumbers.clean(phone),
    )
}

class AdminViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as FamilyCallApp

    private val _readiness = MutableStateFlow(Readiness())
    val readiness: StateFlow<Readiness> = _readiness.asStateFlow()

    private val _draft = MutableStateFlow(Draft())
    val draft: StateFlow<Draft> = _draft.asStateFlow()

    /** Result of "Check direct call" for the current draft. */
    private val _check = MutableStateFlow<LaunchPlan?>(null)
    val check: StateFlow<LaunchPlan?> = _check.asStateFlow()

    /** Telegram contacts to choose from. Null while the list is closed. */
    private val _people = MutableStateFlow<List<TelegramRow>?>(null)
    val people: StateFlow<List<TelegramRow>?> = _people.asStateFlow()

    fun refreshReadiness() {
        _readiness.value = Readiness(
            defaultLauncher = app.device.isDefaultLauncher(),
            telegramPackage = app.telegram.installedPackage(),
            contacts = app.telegram.has(Manifest.permission.READ_CONTACTS),
            phone = app.telegram.has(Manifest.permission.CALL_PHONE),
            overlay = app.phoneHint.canShow(),
        )
    }

    fun startDraft(child: Child?) {
        _check.value = null
        _people.value = null
        _draft.value = if (child == null) Draft() else Draft(
            original = child,
            name = child.name,
            photoFile = child.photoFile,
            telegram = child.telegram,
            linkedUserId = child.linkedUserId,
            action = child.action,
            phone = child.phone.orEmpty(),
        )
    }

    fun edit(change: (Draft) -> Draft) {
        _check.value = null
        _draft.update(change)
    }

    fun importPhoto(uri: Uri) {
        viewModelScope.launch {
            val file = app.photos.import(uri)
            _draft.update { if (file == null) it.copy(photoFailed = true) else it.copy(photoFile = file, photoFailed = false) }
        }
    }

    fun openPeople() {
        viewModelScope.launch { _people.value = app.telegram.syncedPeople() }
    }

    fun closePeople() {
        _people.value = null
    }

    fun link(person: TelegramRow) {
        edit {
            it.copy(
                linkedUserId = person.userId,
                linkedName = person.name,
                name = it.name.ifBlank { person.name },
                phone = it.phone.ifBlank { person.phone.orEmpty() },
            )
        }
        closePeople()
    }

    /** Looks up what a tap would do right now, without opening anything. */
    fun checkDirectCall() {
        viewModelScope.launch { _check.value = app.telegram.planFor(_draft.value.toChild()) }
    }

    fun save(onSaved: (Child) -> Unit) {
        val draft = _draft.value
        if (!draft.canSave) return
        _draft.update { it.copy(saving = true) }
        viewModelScope.launch {
            var child = draft.toChild()
            if (draft.original == null) {
                child = child.copy(position = app.children.nextPosition())
                child = child.copy(id = app.children.insert(child))
            } else {
                app.children.update(child)
            }
            removeUnusedPhotos()
            onSaved(child)
        }
    }

    fun delete(child: Child, onDeleted: () -> Unit) {
        viewModelScope.launch {
            app.children.delete(child)
            removeUnusedPhotos()
            onDeleted()
        }
    }

    fun move(child: Child, by: Int) {
        viewModelScope.launch { app.children.move(child.id, by) }
    }

    fun setSosNumber(value: String) {
        viewModelScope.launch { app.settings.setSosNumber(value) }
    }

    fun setKeepScreenOn(value: Boolean) {
        viewModelScope.launch { app.settings.setKeepScreenOn(value) }
    }

    fun setKeepVolumeMax(value: Boolean) {
        viewModelScope.launch { app.settings.setKeepVolumeMax(value) }
    }

    private suspend fun removeUnusedPhotos() {
        app.photos.deleteUnused(app.children.getAll().mapNotNull { it.photoFile }.toSet())
    }
}

/** Plain explanation of a [LaunchPlan] for the admin. */
fun LaunchPlan.explain(): String = when (this) {
    LaunchPlan.TelegramMissing -> "Telegram is not installed."
    is LaunchPlan.RequestCall ->
        "Ready. One tap asks Telegram to start the ${if (video) "video" else "voice"} call. Use \"Save and test\" to confirm it really rings."
    is LaunchPlan.OpenChat -> when (reason) {
        ChatReason.REQUESTED -> "One tap opens the Telegram chat. No call is started."
        ChatReason.NEEDS_CONTACTS_PERMISSION ->
            "Opens the chat only. For direct calls, allow Contacts in Setup."
        ChatReason.NEEDS_PHONE_PERMISSION ->
            "Opens the chat only. For direct calls, allow Phone in Setup."
        ChatReason.NO_CALL_SHORTCUT ->
            "Opens the chat only, then Mom taps the phone icon. Telegram has no call shortcut for this person yet. " +
                "Save the child as a contact in Mom's Telegram, turn on contact syncing, then link the child here."
    }
}
