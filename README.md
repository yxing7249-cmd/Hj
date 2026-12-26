# NEXUS TV MOUSE

Native Android phone-to-TV mouse system.

## Targets
- Phone: Android 8.0+ (arm/arm64)
- TV receiver: Android 9+, ARMv7 (armeabi-v7a), including Skyworth TVs
- No Google Play dependency
- Wi-Fi LAN transport (TCP control channel + UDP discovery)

## Modules
- `phone/`: phone touchpad controller
- `tv/`: TV receiver service and mouse injection bridge

## Build
GitHub Actions builds both APKs on every push to `main`.
Download the APKs from the workflow run's Artifacts section.

## Connection
Install the TV APK and start its receiver service. Connect the phone and TV to the same Wi-Fi network, then use the phone app to discover and connect to the TV.

## Input support
Touchpad movement, left/right click, scrolling, drag, and text input. Mouse injection on Android TV requires the TV-side accessibility service to be enabled; device/vendor restrictions may affect injection support.
