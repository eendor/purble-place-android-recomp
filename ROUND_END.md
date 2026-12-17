# v1.0.3: End-of-round dialogs

After finishing a challenge, the original game can request a Windows results dialog. That dialog path was missing from the Android port. The local v1.0.3 build now shows an Android results dialog for the standard and alternate win/loss templates in Purble Pairs, Comfy Cakes, and Purble Shop. It preserves Play Again, Main Menu, and Exit, without displaying placeholder scores. The v1.0.1 audio fix is unchanged.

The maintainer verified on an Android phone that the previously reported exit after completing a round no longer occurred. This does not establish compatibility on every phone or in every difficulty mode.

This public snapshot includes the generic native dialog-template reader. It does not include the title-specific runtime mappings, translated game code, original assets, signing material, or an APK. It is not a standalone build tree. The published APK is attached to the GitHub release.
