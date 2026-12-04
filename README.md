# LCARdS Voice Skin

An LCARS screen for your [Kiosk Satellite](https://kiosksatellite.com) voice assistant, from the [LCARdS](https://github.com/snootched/LCARdS) project. It shows what you said, the answer, the assistant's state and a live voice level, in the colours of your LCARdS dashboard.

![The LCARdS Voice Skin answering, Comm wave preset: an LCARS frame with a moving voice level along the top, the state RESPONDING, the question and the answer below](docs/voice-skin.png)

- **Presets for both looks:** full screen (Comm wave, Crystal lattice, Briefing, Helix, Vital scan, Matrix scan, Console) and docked (Header bar, Bracket bar, Pill bar, Strip). Change any part of a preset, and press **Preview** to see it on the kiosk.
- **Your dashboard's colours:** with LCARdS on the same kiosk, the skin follows the dashboard's theme and alert mode, so a red alert turns the voice screen red too.
- **Your fonts:** Antonio is built in; any TTF or OTF font from LCARdS Config > Fonts can be used instead.
- **Who is talking:** with Kiosk Satellite Ground Control's Voice Match, the name of the person talking.

## Installation

### Community Plugins (Recommended)

LCARdS Voice Skin is listed in [Community Plugins](https://kiosksatellite.com/plugins/). Use the button below to open it in your Kiosk Satellite and install it.

[![Install in Kiosk Satellite](https://kiosksatellite.com/img/badges/plugin-add.svg)](https://kiosksatellite.com/redirect/plugin/?repository=snootched/lcards-ks-voice-skin)

Or search for `LCARdS Voice Skin` in **Settings > Plugin Manager > Browse plugins** in Kiosk Satellite.

### Manual

1. Open **Settings > Plugin Manager** in Kiosk Satellite and turn on **Enable Plugins**.
2. Choose **Add plugin**, paste `https://github.com/snootched/lcards-ks-voice-skin` and choose **Preview**.
3. Review the plugin and choose **Trust and install**.

Then pick **LCARdS Voice Skin** in **Voice Satellite > Appearance > Assistant 1 skin**.

## Settings

| Group | Settings |
|---|---|
| Full screen | Preset; **Change parts of the preset** (frame, voice level, scope, state, command, answer, tools); number decoration; title; **Preview** |
| Docked | Preset; **Change parts of the preset** (frame, voice level, state, answer); **Preview** |
| Font | Antonio (built in) or a font from LCARdS Config > Fonts |
| Colours | LCARdS device name; each colour from the dashboard, another dashboard colour or a custom colour |
| Who is talking | Show who is talking; the Speaker sensor |

The [LCARdS docs](https://lcards.unimatrix01.ca/dev/configuration/kiosk-satellite/voice-skin) describe every setting, and the [Voice Skin Preview](https://lcards.unimatrix01.ca/dev/configuration/kiosk-satellite/voice-skin-preview) draws each preset in the browser.

## Requirements

- Kiosk Satellite 2026.11.14 or later; 2026.12.1 or later for a font other than Antonio.
- A Home Assistant Assist pipeline with speech to text and text to speech.
- For the dashboard's colours and your fonts: [LCARdS](https://github.com/snootched/LCARdS) 2026.12 or later in Home Assistant. Without it the skin uses Antonio and the LCARdS default colours.

**Colours not following the dashboard?** The skin finds the dashboard's colours by the kiosk's name. If the LCARdS device name differs, use **Use kiosk name** in LCARdS Config > Users & Devices on that kiosk, or enter the LCARdS name in **LCARdS device name**.

## Your data

The skin talks only to your own Home Assistant, through Kiosk Satellite's connection: it reads the dashboard's colours and the font list from LCARdS, the Speaker sensor, and downloads the font you pick from Home Assistant into the plugin's storage on the kiosk. It sends nothing anywhere else.

## License

Apache-2.0 (`LICENSE`). Built from the Kiosk Satellite Hello World plugin template (Apache-2.0); a few pieces follow [Hovi](https://github.com/dlarkinsponderosa/hovi-voice-skin) by Ponderosa (Apache-2.0), with none of its artwork. The bundled Antonio font is under the SIL Open Font License (`assets/fonts/OFL.txt`). Development notes: [CONTRIBUTING.md](CONTRIBUTING.md).

This project is a non-commercial fan production. Star Trek and all related marks, logos, and characters are solely owned by CBS Studios Inc. This fan production is not endorsed by, sponsored by, nor affiliated with CBS, Paramount Pictures, or any other Star Trek franchise.
