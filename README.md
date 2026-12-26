# NEXUS TV MOUSE

A native Android phone app that controls an Android TV as a **real system mouse**, not as touch gestures.

## Target setup
- Phone: Android 8.0+
- TV: rooted Android 9 / ARMv7 (Skyworth target)
- Wireless ADB: TV IP, default port 5555
- Virtual mouse event bridge: TCP 43822, started by the authenticated ADB session
- Root access is required on the TV. On first use, approve the Magisk root request for the ADB shell.

## How it works
1. The phone connects to the TV's ADB daemon and authenticates with its stored ADB RSA key.
2. The phone uploads the ARMv7 native helper to `/data/local/tmp` through an ADB shell stream.
3. The helper runs as root, opens `/dev/uinput`, and registers a Linux virtual mouse named **NEXUS Wireless Mouse**.
4. The phone connects to the helper over the TV's Wi-Fi address. A fresh random 192-bit token authenticates the control channel.
5. Relative pointer movement, left/right/middle buttons and wheel events are emitted as Linux input events. Android should show its normal system mouse cursor when the kernel input stack and framework accept the device.

## Controls
- Swipe on the phone touch surface: move the system mouse cursor.
- Tap: left click.
- Hold still briefly, then move: hold left button and drag; release to drop.
- Right button and vertical wheel buttons are provided below the touch surface.
- Back and Home remain available as navigation shortcuts.

## Compatibility notes
- This requires a working `/dev/uinput` device and kernel support for uinput.
- Some Android TV vendor builds filter external input devices or do not display a pointer. If the device is created but no cursor appears, inspect `/data/local/tmp/nexus_uinput_mouse.log`, `dmesg`, and the TV's input-device list.
- Root approval must be granted on the TV. Keep ADB enabled only on a trusted private network.
- The helper listens on TCP port 43822 and requires a per-session random authentication token. Do not expose this port to the public internet.
- The helper is currently built for ARMv7 Android API 21+ and bundled into the phone APK by GitHub Actions.

## Build
GitHub Actions installs the Android NDK, compiles `native/uinput_mouse.c` for ARMv7, bundles it into the phone APK, and builds the Android projects.

Download the APK artifact from the latest successful run:
https://github.com/yxing7249-cmd/Hj/actions
