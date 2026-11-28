# Edge Navigation

Edge Navigation is a small Android app for using swipe navigation with a third-party launcher such as Niagara on Xiaomi HyperOS. It uses Android's Accessibility service to perform Back, Home and Recents from three small touch areas. It targets Android 17 (API 37) and installs on Android 16 (API 36) and newer. The Xiaomi 17 Ultra originally shipped with Android 16 and HyperOS 3. [Xiaomi 17 Ultra FAQ](https://www.mi.com/global/support/faq/details/KA-667490/)

Leave HyperOS in **Buttons** mode. The system navigation buttons stay visible and usable. Home goes to your default launcher, and Recents opens the overview provided by HyperOS when that action is available. Gesture transitions follow the system's behavior. [Niagara gesture navigation help](https://help.niagaralauncher.app/article/7-gesture-navigation) · [Android accessibility actions](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#performGlobalAction(int))

| Gesture | Action |
| --- | --- |
| Swipe inward from the middle of either side | Back |
| Swipe up from the bottom center, just above the navigation buttons, and release | Home |
| Swipe up from the same area and hold briefly | Recents |

The new Gradle build uses `app/src/main`. The upstream repository contains an exported manifest and decompiled code for FNG 2.0-beta11 with an API 27 target. The new app has its own application ID and implements the three gestures above. FNG settings and other FNG features are outside this implementation. [Upstream FNG snapshot](https://github.com/Coolboyrajat/Fluid-Navigation-Gesture/tree/8143ea94bb1703577ac038cf88583ed66f4165bf)

## Build and install

Use JDK 17 or newer and install Android SDK Platform 37 and Android SDK Build-Tools 36.0.0. Set `ANDROID_HOME` or configure the SDK in Android Studio. [Android 17 SDK setup](https://developer.android.com/about/versions/17/setup-sdk) · [Android Gradle plugin 9.3 tool requirements](https://developer.android.com/build/releases/agp-9-3-0-release-notes)

```sh
./gradlew :app:assembleDebug :app:lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

You can also transfer `app-debug.apk` to the phone and open it there. The version is shown directly below **Edge Navigation** on the main screen.

## Set up on the Xiaomi 17 Ultra

1. Set Niagara as the default Home app and select **Buttons** under system navigation.
2. Open **Edge Navigation**, tap **Open Accessibility settings**, and enable its service under the installed or downloaded apps list. If Android blocks the toggle after a local APK install, use **App info → ⋮ → Allow restricted settings**, if offered, and return to Accessibility. [Android restricted settings help](https://support.google.com/android/answer/12623953)
3. Temporarily turn on **Show swipe areas** to find the three touch zones. Test Back inside an app, Home to Niagara, and Recents from a running app. Also check typing, landscape, screen lock and unlock, and a reboot.
4. If gestures stop after backgrounding or locking the phone, check HyperOS **Background autostart** and the app's battery setting (**No restrictions**). If your build offers a Recents lock for apps, that is another option to try. Setting names and availability can vary. [Xiaomi background autostart](https://www.mi.com/uk/support/faq/details/KA-507608/) · [Xiaomi background app settings](https://www.mi.com/global/support/faq/details/KA-694584/)

Touches that start inside a swipe area are handled by Edge Navigation, including taps. The areas move above the on-screen keyboard while it is open. Use **Pause gestures** to remove them immediately, or disable the Accessibility service in Android Settings. The app requests no Internet access or screen-content retrieval capability.

Under **Swipe zones**, turn the left, right, or bottom zone on or off independently. Tap **Size** next to a zone to adjust its width and height in dp. Changes save automatically. Turn on **Show swipe areas** to see the result. The app can shrink a zone to fit the available screen space and keep it clear of other zones.
