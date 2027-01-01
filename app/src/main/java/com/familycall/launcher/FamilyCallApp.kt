package com.familycall.launcher

import android.app.Application
import com.familycall.launcher.data.AppDatabase
import com.familycall.launcher.data.PhotoStore
import com.familycall.launcher.data.SettingsStore
import com.familycall.launcher.system.DeviceControls
import com.familycall.launcher.telegram.PhoneHintOverlay
import com.familycall.launcher.telegram.TelegramGateway

/** Creates the few objects the app shares. Small enough not to need a dependency injection library. */
class FamilyCallApp : Application() {
    val children by lazy { AppDatabase.create(this).children() }
    val settings by lazy { SettingsStore(this) }
    val photos by lazy { PhotoStore(this) }
    val telegram by lazy { TelegramGateway(this) }
    val device by lazy { DeviceControls(this) }
    val phoneHint by lazy { PhoneHintOverlay(this) }
}
