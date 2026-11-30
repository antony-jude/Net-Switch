# NetSwitch
One-tap network preference selection for Phone 0 on a stock Moto G45 5G running Android 15. The 5G button selects **NR only**. The 4G button selects **NR/LTE**, which permits both LTE and NR.

## Install using your phone
1. Open [the latest release](https://github.com/antony-jude/Net-Switch/releases/latest) in your mobile browser and tap **NetSwitch-debug.apk** under Assets. Alternatively open the successful [Android APK run](https://github.com/antony-jude/Net-Switch/actions), download NetSwitch-debug under Artifacts while signed in, and extract the ZIP.
2. Tap the APK in Files. If prompted, allow the installing app to install unknown apps. Install NetSwitch and open it. You can turn that installer permission off afterward.
3. Tap **Accessibility settings**, open **NetSwitch** under downloaded apps, enable **Use NetSwitch**, review Android’s disclosure, and return. If Android marks the switch restricted, review the app and its origin. On devices offering it, open Settings → Apps → NetSwitch → overflow → Allow restricted settings, authenticate and return to Accessibility. If device policy blocks it, the service cannot run.
4. Optionally allow phone permission to display the default data subscription’s current radio technology. The mode switch works without this permission.
5. Keep the device unlocked and the system interface in English. Tap one mode and leave the Testing screen in front. Use **Cancel switch** on that screen to stop. The dashboard reports success only after consecutive matching readings from the closed network selector, separated by at least 950 ms.
6. To add the tile, expand Quick Settings, tap Edit, and drag **NetSwitch** to the active area. The tile reads the live Phone 0 preference, switches NR only to NR/LTE, and switches any other recognized mode to NR only.

## Device validation and limitations
* On first use, compare the dashboard result with the Phone 0 selector reached manually through the stock dialer using `*#*#4636#*#*`. Try both directions, repeat the already active mode, then use Restore. Restore uses the starting value of the last verified change. A no-op leaves it intact.
* The dashboard shows the last verified preference. External changes can make it stale. A live radio reading refers to the default data subscription and can differ from Phone 0 or the status-bar 5G indicator. A selected preference does not guarantee registration, coverage, voice service or a particular data speed.
* If NR only disrupts service, select NR/LTE or restore manually from Phone information. A cancelled or timed-out operation can already have applied the new mode. Check the selector before retrying.
* Some firmware builds protect the Testing activity or hide the selector from accessibility. An unavailable activity, an unrecognized selector/label, an absent mode, or a rejected change produces an error. There is no root, dialer injection or privileged telephony fallback.
* Screen matching targets the Android Settings/Phone packages, AOSP resource IDs and English labels. A vendor-specific UI or a different language can require an adapter update. If reporting a failure, provide the exact error and relevant selector labels. Crop out personal and SIM identifiers.
* No internet permission, account, analytics, device ID reads or automated background switching. The previous and last verified modes stay in app-private DataStore. No accessibility tree dumps are retained.
* Debug builds from separate clean runners may use different signing keys. For an install conflict, uninstall the old debug app first if you accept losing local history, then install and enable accessibility again.

## Build and tests
The wrapper pins Gradle 8.9. CI uses JDK 17, Android Gradle Plugin 8.7.3, Kotlin 2.0.21, compile/target SDK 35 and min SDK 26. Kotlin implements the UI, MVVM dashboard, DataStore, services and Android view adapter. A small JVM state machine is shared between the accessibility service and deterministic tests.

GitHub Actions runs the controller scenarios, builds the debug APK, verifies its APK signature, and uploads the APK and SHA-256 checksum. A successful push build on main also publishes them in Releases.

Controller tests simulate both switches, no-op, disabled service, repeated requests, missing radio screen, inaccessible dropdown, missing option, timeout, restore, failed readback, Phone 1 to Phone 0, tile toggle and cancellation. Those tests do not exercise Motorola firmware, carrier behavior, Android permission UI, or actual accessibility windows. Physical Moto G45 validation is pending.
