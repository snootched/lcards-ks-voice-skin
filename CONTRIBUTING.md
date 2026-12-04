# Contributing to the LCARdS Voice Skin

## Development

The plugin is a native Android canvas with no WebView. The browser preview in `preview/` draws the same frames, modules and presets with the same sizes, so a look can be worked out there first (`python3 -m http.server`, then open `preview/frames.html`). The LCARdS docs run a copy of it.

```bash
ANDROID_HOME=~/Android/Sdk python3 tools/test.py    # plugin and tooling tests
ANDROID_HOME=~/Android/Sdk python3 tools/build.py   # dist/lcards-voice-skin-<version>.zip
```

The Android SDK needs `platforms;android-35` and `build-tools;35.0.0`.

- **Icon:** `assets/icon.png` (256 by 256) is rendered from `tools/icon/icon.svg`. Change the SVG and render it again at 256 by 256 with any SVG renderer.
- **Community Plugins check:** `tools/community_plugins.py` is Kiosk Satellite's own submission check, copied from [kiosk-satellite-plugins](https://github.com/jxlarrea/kiosk-satellite-plugins). Run `python3 tools/community_plugins.py check https://github.com/snootched/lcards-ks-voice-skin` after a stable release.

## Branches and releases

Work happens on `dev` and is promoted to `main`. The version lives in `kiosk-satellite-plugin.json` and follows LCARdS: `YYYY.MM.SEQ` (the sequence starts at `0` each month), with `-dev.N` on `dev` (`2026.12.0-dev.1`) and without it on `main` (`2026.12.0`). Releases are made by the Release workflow (Actions > Release > Run workflow): on `dev` a pre-release with the ZIP to install by hand, on `main` the stable release that Kiosk Satellite's plugin directory installs. Release files must come from that workflow; the directory refuses files uploaded by hand.

## Credits

Started from the Kiosk Satellite Hello World plugin template (Apache-2.0); `sdk/` holds the Kiosk Satellite plugin interfaces from it. The skin controller and its test follow the template's `VoiceSkinDemo` and `OverlayDemo` examples, and the font download into plugin storage its `StorageDemo`. The font loading, the overlay transition helper and a few state fields follow [Hovi](https://github.com/dlarkinsponderosa/hovi-voice-skin) by Ponderosa (Apache-2.0); none of Hovi's artwork is used. Each file names what it follows in its header.
