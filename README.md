# LCARdS Voice Skin

An LCARS voice assistant screen for [Kiosk Satellite](https://kiosksatellite.com), from the [LCARdS](https://github.com/snootched/LCARdS) project. It draws what you said, the answer, the assistant's state (listening, processing, responding) and a live voice level, in the colours of your LCARdS dashboard.

![The Comm wave preset](assets/voice-skin.png)

- **Presets for both looks:** full screen (Comm wave, Crystal lattice, Briefing, Helix, Vital scan, Matrix scan, Console) and docked (Header bar, Bracket bar, Pill bar, Strip). Every part of a preset can be changed on its own.
- **Your dashboard's colours:** with LCARdS on the same kiosk, the skin follows the dashboard's theme and alert mode, so a red alert turns the voice screen red too. Each colour can also be set by hand.
- **Drawn natively,** with the Antonio font bundled, so it works with no network fonts.
- **Your fonts:** the **Font** setting lists the fonts in LCARdS Config > Fonts (TTF or OTF), yours included; the chosen font downloads once and stays on the kiosk.

> Early development: settings may still change between releases.

## Requirements

- Kiosk Satellite 2026.11.14 or later.
- For the dashboard's colours: [LCARdS](https://github.com/snootched/LCARdS) 2026.12 or later, on a dashboard that the kiosk shows. Without it the skin uses the LCARdS default colours.
- For another font than Antonio: LCARdS 2026.12 or later and Kiosk Satellite 2026.12.1 or later (plugin storage).
- A Home Assistant Assist pipeline with speech to text and text to speech. The skin only draws the conversation; any pipeline works.

## Installing

- **From Kiosk Satellite's plugin directory** (once listed): Remote Admin > Plugin Manager > Browse plugins.
- **A release ZIP:** download `lcards-voice-skin-<version>.zip` from [Releases](../../releases), then in Remote Admin open Plugin Manager > Developer Tools > Install from ZIP. Pre-releases (`-dev.N`) are test builds.

Then pick **LCARdS Voice Skin** in Voice Satellite > Appearance > **Assistant 1 skin**, and choose presets and colours under Plugin Manager > LCARdS Voice Skin.

## Settings

The LCARdS docs describe every setting, the colour link and the Kiosk Satellite voice settings that also change the skin, and have a live preview that draws each preset with a conversation playing:

- [Voice Skin](https://lcards.unimatrix01.ca/dev/configuration/kiosk-satellite/voice-skin)
- [Voice Skin Preview](https://lcards.unimatrix01.ca/dev/configuration/kiosk-satellite/voice-skin-preview)

**Colours not following the dashboard?** The skin finds the dashboard's colours by the kiosk's name. If the LCARdS device name differs, use **Use kiosk name** in the LCARdS Config Panel > Users & Devices on that kiosk, or enter the LCARdS name in the plugin's **LCARdS device name** setting.

## Development

The plugin is a native Android canvas with no WebView. The browser preview in `preview/` draws the same frames, modules and presets with the same sizes, so a look can be worked out there first (`python3 -m http.server`, then open `preview/frames.html`). The LCARdS docs run a copy of it.

```bash
ANDROID_HOME=~/Android/Sdk python3 tools/test.py    # plugin and tooling tests
ANDROID_HOME=~/Android/Sdk python3 tools/build.py   # dist/lcards-voice-skin-<version>.zip
```

The Android SDK needs `platforms;android-35` and `build-tools;35.0.0`.

**Branches and releases:** work happens on `dev` and is promoted to `main`. The version lives in `kiosk-satellite-plugin.json` and follows LCARdS: `YYYY.MM.SEQ` (the sequence starts at `0` each month), with `-dev.N` on `dev` (`2026.12.0-dev.1`) and without it on `main` (`2026.12.0`). Releases are made by the Release workflow (Actions > Release > Run workflow): on `dev` a pre-release with the ZIP to install by hand, on `main` the stable release that Kiosk Satellite's plugin directory installs. Release files must come from that workflow; the directory refuses files uploaded by hand.

## License

Apache-2.0 (`LICENSE`). Started from the Kiosk Satellite Hello World plugin template (Apache-2.0); `sdk/` holds the Kiosk Satellite plugin interfaces from it. The skin controller and its test follow the template's `VoiceSkinDemo` and `OverlayDemo` examples. The font download into plugin storage follows the template's `StorageDemo`. The font loading, the overlay transition helper and a few state fields follow [Hovi](https://github.com/dlarkinsponderosa/hovi-voice-skin) by Ponderosa (Apache-2.0); none of Hovi's artwork is used. The bundled Antonio font is under the SIL Open Font License (`assets/fonts/OFL.txt`).

This project is a non-commercial fan production. Star Trek and all related marks, logos, and characters are solely owned by CBS Studios Inc. This fan production is not endorsed by, sponsored by, nor affiliated with CBS, Paramount Pictures, or any other Star Trek franchise.
