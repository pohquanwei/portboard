# PortBoard

A foreground Android keyboard for a Galaxy Z Fold running Android 9 or newer. The iPad mini uses its built-in Bluetooth keyboard support. All input comes from the phone's on-screen buttons. Android's public BluetoothHidDevice API registers a classic Bluetooth HID keyboard. The manifest requests Bluetooth permissions only. There is no network permission, analytics SDK, text field, clipboard access, key history, or application logging.

## Physical device checklist

1. Install PortBoard-debug.apk on the Fold only. Open **PortBoard → Enable keyboard**. Allow Nearby devices and turn on Bluetooth if prompted. Keep the app visible. If the profile fails to register, note the message and the Fold's Android and One UI versions.
2. Tap **Pair a new iPad** and approve the 120-second discovery window. On the iPad mini, open **Settings → Bluetooth**, select the Fold under Other Devices (look for the phone's Bluetooth name), and follow the system prompts on both devices. Record the exact prompt if pairing stops.
3. On the Fold tap **Select paired host**, choose the iPad and wait for **Typing into…**. Open a blank note in Notes. For predictable punctuation choose a US hardware keyboard layout on the iPad. Tap Shift, t, e, s, t, Space, 1, 2, Return. Try typing and deleting a letter on the next line. Allow for the iPad's text correction settings.
4. Tap **⌘** then **a** to select the note's text. Tap **x**. It should replace the selection once. Tap **y** to confirm that Command released. Modifiers are one-shot and can be combined.
5. Tap **Disconnect**. Confirm the keys are disabled. Choose the same iPad again and type into Notes without repeating pairing. Repeat after closing and reopening PortBoard. Record the Fold and iPad models, OS versions, and which step first differed.

## Build a local debug APK

Requirements on Linux are JDK 17 or 21, Bash, zip, and Google's Android command-line tools. Install the SDK packages using sdkmanager and review its license prompt.

```sh
sdkmanager 'platforms;android-34' 'build-tools;34.0.0' 'platform-tools'
export ANDROID_HOME=/path/to/your/Android/Sdk
export D8="$ANDROID_HOME/cmdline-tools/latest/bin/d8"  # Tested with D8 8.9.27
bash build.sh
```

The script creates a local debug key under build/, compiles the public SDK sources, packages DEX, aligns the APK, signs it, verifies its signature and prints its package and launcher details. The result is build/PortBoard-debug.apk. If the Fold is already set up for USB debugging, install with `adb install -r build/PortBoard-debug.apk`. Launcher activity is xiaoke.portboard/.KeyboardActivity.

## Verification in this workspace

Both production classes compiled against Robolectric's Android 14 framework jar with Java 21.0.13.1. A JVM test passed 608 letter, digit and punctuation key/modifier combinations plus two failures (one for each report in a tap). Two JUnit launcher-activity tests passed on simulated Android 14 using Robolectric 4.14.1. They exercised initial button states and permission requests, the discovery intent, host selection, key press and release, disconnect, and reconnection. The Bluetooth service, bond and connection callbacks were simulated. Physical discovery, pairing, iPadOS Notes input, reconnect and Samsung firmware support remain unverified.

To repeat the report tests:

```sh
mkdir -p build/test
javac -d build/test src/xiaoke/portboard/Keyboard.java test/KeyboardTest.java
java -cp build/test xiaoke.portboard.KeyboardTest
```

To repeat the launcher tests, use Maven 3.9+, JDK 21 and unzip. Use Maven Central artifacts org.robolectric:android-all:14-robolectric-10818077 for ANDROID_FRAMEWORK_JAR and org.robolectric:android-all-instrumented versions 14-robolectric-10818077-i7 and 15-robolectric-12650502-i7 in .tools/robo-sdk/ (keep original filenames). Robolectric uses the latter as compile-time resources. With these files in place:

```sh
mkdir -p .tools
mvn -f test/pom.xml dependency:build-classpath -Dmdep.outputFile="$PWD/.tools/test-cp"
export ANDROID_FRAMEWORK_JAR=/path/to/android-all-14-robolectric-10818077.jar
bash test/run-ui.sh
```

## iPhone investigation

Apple DTS explicitly rules out publishing HID over GATT (HOGP) from iOS apps. External Accessory covers communication with supported hardware accessories. Universal Control requires a Mac. The BT Keys developer describes ordinary Bluetooth pairing and a different same-account flow, but does not document a public API for implementing either. No supported iPhone-only implementation was identified for this prototype.

- [Apple DTS on HID over GATT](https://developer.apple.com/forums/thread/858265)
- [External Accessory](https://developer.apple.com/documentation/externalaccessory)
- [Universal Control requirements](https://support.apple.com/en-us/102459)
- [BT Keys developer setup guide](https://apopov.de/btkeys/)
- [Android BluetoothHidDevice API](https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice)
