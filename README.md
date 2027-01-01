# Baruu Call: a photo launcher for Mom

Developed by Bekan Kitaw

Mom sees big photos of her children. She taps one and Telegram opens. Everything is stored on the phone: no account, no ads, no cloud, and the app has no internet permission.

> **Test status.** The app builds, its 14 logic tests pass, and its main screens were run on virtual phones with Android 8 and 14, with the real Telegram app installed. One automatic test of the phone-icon hint fails on Android 14, although the hint shows correctly in the app. **A real Telegram call has not been tested**, so do the phone test below before giving it to Mom.

## 1. Can it start a Telegram call by itself?

**Sometimes, but it is not guaranteed.** Telegram has no official API or link for starting a private call. Its [documented links](https://core.telegram.org/api/links) only open chats.

There is an unofficial way. When contact syncing is on, Telegram adds "Telegram Voice Call" and "Telegram Video Call" lines to the phone's contacts. Opening such a line makes Telegram place the call. This was checked by reading Telegram's published Android source code, version 13.5.0. Telegram can remove it in any update.

| What the app tries | How | Result |
|---|---|---|
| Voice or video call | Opens Telegram's own contact line | Telegram starts the call, if every condition below is met |
| Chat by contact line | Telegram's "profile" contact line | Opens the right chat |
| Chat by username | `tg://resolve?domain=…`, then `https://t.me/…` | Opens the chat |
| Chat by phone number | `tg://resolve?phone=…`, then `https://t.me/+…` | Opens the chat if the child's privacy settings allow being found by number |
| Chat by chat ID | `tg://openmessage?user_id=…`, then `tg://user?id=…` | Works only if Mom's Telegram already knows that person |

**All of these are needed for a direct call**

1. Mom's Telegram is signed in, and the child is saved as a contact in it.
2. Telegram has the Contacts permission, and Sync Contacts is on (Settings, Privacy and Security).
3. Telegram has the Microphone permission, and Camera for video.
4. This app has the Contacts and Phone permissions.
5. The child is linked with "Link to a Telegram contact". A phone number also works if Telegram shows it.
6. The child's privacy settings allow Mom to call.

**If any of 1, 2, 4 or 5 is missing,** the app opens the child's chat and shows a huge phone icon with an arrow to the top right, where Telegram's own phone icon is. Mom then needs one more tap. That icon is missing in Telegram if the child does not allow calls.

**The app never claims that a call started.** Telegram does not report back, so the app only says "Opening Telegram…".

### Why there is no accessibility automation

An accessibility service could press Telegram's button automatically, but it is deliberately not used:

- It would be able to read everything on the screen, including private messages and bank apps.
- It breaks when Telegram moves or renames a button, and it could press the wrong one.
- Android and Google Play restrict it, and some phones switch it off silently.

## 2. Get the APK

**With a computer**

1. Install the newest Android Studio and open this folder.
2. Wait for the sync. Accept any SDK download it offers (Android 37.1).
3. Choose Build, then Build APK(s). Or run `./gradlew testDebugUnitTest assembleDebug`.
4. The file is `app/build/outputs/apk/debug/app-debug.apk`.

**Without Android Studio, using GitHub**

1. Create a private GitHub repository and upload the contents of this folder, including the hidden `.github` folder.
2. Open the Actions tab and run "Build APK".
3. Download the APK from the finished run.

GitHub signs each build with a new key. Android then refuses to update the installed app, and uninstalling it deletes the children you set up. For lasting use, build on one computer, or create your own signing key in Android Studio (Build, Generate Signed App Bundle or APK).

## 3. Install and set up

1. Copy the APK to Mom's phone and open it. Allow "install unknown apps" when asked.
2. Open **Baruu Call** and tap the small grey menu at the top right.
3. Go through the **Checklist** until the needed lines are ticked.
4. Add the children.

**Set as the default launcher:** Setup, Checklist, Default Home app, **Set**. If no question appears, choose Baruu Call in Android's Home app settings. Some brands hide this under Apps, Default apps.

**If Android says a setting is restricted** (mostly for "Show hint over Telegram"): open Android's page for Baruu Call, tap the three dots, choose "Allow restricted settings", then try again. That permission is optional.

### Children

- **Add:** Setup, Add a child. Choose a photo, type the name and the Telegram details, pick what a tap does, then Save.
- **Edit:** Setup, tap the child.
- **Reorder:** use the arrows beside the child.
- **Remove:** Setup, tap the child, Remove this child.

Telegram details can be `@sara`, `t.me/sara`, `+353871234567` or a numeric chat ID. Phone numbers need `+` and the country code. Groups are not supported. Changing these details removes the contact link, so that an old link can never call the wrong person.

There is no limit on the number of children.

### Leave the app

Setup, "Leave this app": open the normal home screen, all apps, Android settings, or change the default Home app.

## 4. Test with Telegram

1. Edit a child, then tap **Check what one tap will do**. It says "Ready" or explains what is missing.
2. Tap **Save and test**. This may really call the child, so warn them first.
3. Confirm that the child's phone rings. "Ready" alone is not proof.
4. Repeat for every child, and again after each Telegram update.
5. Let a child call Mom while the photos are showing, and again while the screen is locked.

## 5. What works and what does not

| Feature | Status |
|---|---|
| Photo grid, any number of children | Yes. A big arrow button scrolls for her |
| Default Home app | Yes, after you confirm Android's question |
| Open the child's Telegram chat | Yes, when Telegram can find the person |
| Start the call with one tap | Only with the conditions in section 1 |
| Know whether the call started or was answered | **No** |
| Put a Telegram call on loudspeaker | **No.** Telegram controls that |
| Normal calls to a saved number | Yes, directly, with the Phone permission |
| SOS to a family member | Yes, directly, with the Phone permission |
| SOS to 112, 911 and similar | **Opens the dialer only.** Android blocks direct emergency calls by ordinary apps, so Mom must press the green button |
| Incoming Telegram and phone calls | Untouched. Telegram and the phone app handle them |
| Screen on while charging | Only while Mom's photos or Setup are showing |
| Maximum volume | Each time the app returns to the front. Do Not Disturb can block it |
| Stop Mom from leaving the app or opening Setup | **No.** Setup is open, as requested |

**If Telegram does not ring:** in Setup open "Telegram's Android settings", allow notifications (and full-screen notifications if listed), and set battery use to unrestricted.

## 6. Permissions

| Permission | Why |
|---|---|
| `CALL_PHONE` | Normal calls and SOS. Telegram also demands it from any app that opens its call lines |
| `READ_CONTACTS` | Finds Telegram's call lines. Contacts are never changed or sent anywhere |
| `SYSTEM_ALERT_WINDOW` (optional) | Shows the phone-icon hint on top of Telegram. Without it, the hint appears just before Telegram opens |

Photos use Android's photo picker, which needs no permission. `<queries>` in the manifest lets Android 11+ show us whether Telegram is installed (`org.telegram.messenger`, or `org.telegram.messenger.web` from telegram.org).

## 7. Architecture

MVVM, with one activity and no network layer.

```
Compose screens  ->  HomeViewModel / AdminViewModel (StateFlow)  ->  Room, DataStore, PhotoStore
                                      |
                     TelegramGateway, PhoneCaller, DeviceControls  ->  Android and Telegram
                                      |
                     domain/ (plain Kotlin rules, covered by unit tests)
```

| Folder | Contents |
|---|---|
| `domain/` | Reads Telegram details, decides between call and chat, grid and number rules |
| `data/` | Children (Room), settings (DataStore), private photo copies |
| `telegram/` | Everything that talks to Telegram, and the hint shown over it |
| `system/` | Normal calls, volume, default launcher, settings pages |
| `ui/` | Mom's screens, Setup, view models |

## 8. Tests

**Automatic**

- `./gradlew testDebugUnitTest`: 14 logic tests, no phone needed.
- `./gradlew connectedDebugAndroidTest`: database and screen tests, on a connected phone or emulator. The "Phone test" action on GitHub runs them too, when started by hand.

**By hand on Mom's phone**

| Do this | Expect |
|---|---|
| Add 1, 2 and 10 children, then restart the phone | All photos are still there, and the arrow scrolls |
| Tap a linked child | "Opening Telegram…", then the child's phone rings |
| Remove the Contacts permission and tap again | Chat opens, with the big phone-icon hint |
| Tap a photo five times quickly | Telegram opens once |
| Uninstall Telegram and tap | Big "Telegram is not installed" message |
| Press Home inside Telegram | Back to the photos |
| Tap the green Call button, then a photo | Normal phone call |
| Set SOS to a family number and tap it | That person is called |
| Set SOS to 112 and tap it, **but do not press the green button** | Dialer opens with 112 filled in |
| Plug in the charger | The screen stays on |
| Receive a Telegram call and a normal call, also on the lock screen | Both ring and can be answered |
| Turn on aeroplane mode and tap a child | Telegram shows its own "offline" message |
