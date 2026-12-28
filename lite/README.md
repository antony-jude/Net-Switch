# NetSwitch Lite
Free shortcut for Android 8 and newer. Open the NetSwitch Lite icon or add its tile using Quick Settings → Edit. Choose Phone information if the Testing menu opens. Check Phone 0, then choose NR only (5G) or NR/LTE (4G and 5G) in Set preferred network type. The shortcut never chooses or reads the value. Firmware can restrict access to these screens.

Lite uses a separate package and requests no permissions. It cannot change the original app’s accessibility setting. If the original NetSwitch service is enabled, disable it in Settings → Accessibility → Downloaded apps. This build has no Google Pay certification.

Build with ./gradlew :lite:assembleDebug. The GitHub release includes NetSwitch-Lite.apk and its SHA-256 checksum.
