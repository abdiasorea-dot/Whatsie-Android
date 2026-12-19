# Whatsie for Android (initial WebView port)

This Android application is a separate Android target. It does not compile the original Qt/C++ desktop application for Android; it provides a native Android shell around WhatsApp Web while the desktop source remains unchanged.

## Build

Requirements: JDK 17, Android SDK platform 35 and Gradle 8.9.

```sh
gradle --no-daemon clean assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

The GitHub Actions workflow `.github/workflows/android-apk.yml` builds the debug APK and publishes it as the `whatsie-android-debug-apk` artifact.

## Current scope and limitations

- Android WebView wrapper for `https://web.whatsapp.com/`.
- Persistent cookies and DOM storage for the WhatsApp Web session.
- Back, forward, reload, progress indicator and file downloads.
- Runtime permission bridge for camera and microphone.
- Responsive WebView viewport for phones and tablets.
- This initial port does not yet reproduce the desktop app's full settings, app lock, proxy UI, system tray, native WhatsApp notification bridge, or desktop calling/screen-sharing integrations. Android notification permission alone does not make WebView web-push notifications work.
- WhatsApp/Meta may restrict WebView clients or change compatibility at any time. Test login and media features on the target device.
