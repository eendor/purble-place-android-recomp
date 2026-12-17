# Purble Place Android Recomp

An unofficial Android port of the original Purble Place for Windows, built by statically recompiling the x86 game for ARM. The collection contains Purble Pairs, Comfy Cakes, and Purble Shop.

[Download v1.0.3 APK](https://github.com/eendor/purble-place-android-recomp/releases/tag/v1.0.3) · [End-of-round changes](ROUND_END.md) · [v1.0.1 sound update](AUDIO.md)

## Playing on Android

- Requires Android 8.0 (API 26) or later, OpenGL ES 3, and an ARM64 device or an ARMv7 device with NEON.
- The game stretches to fill the landscape play area. Touch maps directly onto the stretched image. The mouse cursor stays hidden, while selection marks and the text caret stay visible.
- A two-finger tap opens the original menu. Use a three-finger gesture to request the Android keyboard if it has not opened automatically.

The original engine's 30 Hz simulation is unchanged. The Android surface requests 60 Hz where supported; that does not mean the game produces 60 distinct frames per second. Compatibility across all devices and modes has not been established.

## About this source snapshot

This repository includes selected Android integration code for the activity, touchscreen/keyboard behavior, guest dialogs, image/text services, and Android policy handling, plus the native presentation-timing adapter. It is not the entire build tree and does not rebuild the APK on its own. Original game data, generated translated code, build outputs, and signing keys are not checked into Git. See [NOTICE.md](NOTICE.md) for attribution.

The APK is a GitHub release asset, not part of the Git source tree. This project is not affiliated with or endorsed by Microsoft.
