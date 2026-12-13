# XStream

Independent Android IPTV player project. The interface will be rebuilt as an original implementation informed by the user's Aura TV screenshots; no proprietary Aura code or assets are copied.

## Current status

Initial project setup:
- Android app scaffold
- AndroidX Media3 ExoPlayer
- HLS and DASH playback modules
- GitHub Actions workflow for a debug APK

Planned work:
- Portrait player and channel grid
- Landscape fullscreen controls and slide-in channel panel
- M3U/M3U8 and Xtream Codes playlist import
- EPG, logos, favorites, and saved channel/group position
- Integration and verification of the current mySTREAM playback/codec engine

This is a starter project, not a feature-complete player. Full mySTREAM codec parity is not claimed until the current source is integrated and tested.

## Build

Run **Build XStream APK** from the Actions tab. The debug APK is uploaded as the `xstream-debug-apk` artifact.
