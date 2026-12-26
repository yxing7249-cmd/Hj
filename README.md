# NEXUS TV MOUSE

Native Android phone controller for Android TV devices over wireless ADB.

## Targets
- Phone: Android 8.0+
- TV: Android 9+ (tested target includes Skyworth Android 9 / ARMv7)
- No Google Play dependency
- ADB TCP transport (default port 5555), RSA key authentication

## Phone app
The phone app acts as an ADB host, stores its RSA key pair in app-private storage, connects to the TV's adbd service, and sends shell input commands. On first connection, accept the RSA debugging authorization prompt on the TV and select "Always allow" if desired.

## TV setup
Enable ADB over TCP on the TV. On rooted devices, one possible setup is:
```sh
su
setprop service.adb.tcp.port 5555
stop adbd
start adbd
```
The TV and phone must be on the same trusted Wi-Fi network. Keep wireless debugging disabled when not needed; ADB grants powerful shell access.

## Input behavior and limitations
- Touchpad movement is implemented using ADB `input swipe` touch gestures.
- Left click uses `input tap`; right click is approximated by a long press.
- Back and Home use Android key events.
- Text entry uses `input text`; behavior is best for basic Latin letters and numbers. Complex IME input and CJK text may not work.
- This is touch injection, not a true hardware mouse device. It does not create a persistent Android mouse cursor or guarantee mouse-hover/right-button semantics.

## Build
GitHub Actions builds both APKs on pushes to `main`. Download the phone and TV APK artifacts from the workflow run.
