# LCARdS Voice Skin

**Enter the final frontier with the  interactive [LCARdS](https://github.com/snootched/LCARdS) voice interface for your Kiosk Satellite voice assistant.**

While active, you get the full treatment: your question, the answer, a live voice level and the assistant's state, all framed in classic or Picard-era LCARS.

Since it's part of the [LCARdS](https://github.com/snootched/LCARdS) project, you get tight integration with your dashboard's theme: colours, fonts and responsive alert modes you have come to expect.

![Six of the LCARdS Voice Skin looks, each answering a question: Comm wave, Vital scan, Helix and Console full screen, and the Header bar and Pill bar docked looks, in Picard blue and classic LCARS colours](docs/voice-skin-looks.png)

## What you get

- **Eleven presets** for the full screen and docked looks, from Picard-style comm waves to classic consoles. Mix and match their parts if you want something of your own, and hit **Preview** in Remote Admin to see it on the kiosk right away.
- **Your dashboard's colours:** with LCARdS on the same kiosk, the skin matches your theme and follows the alert mode. Red alert on the dashboard means red alert on the voice screen too.
- **Your fonts:** Antonio is built in, or use any TTF or OTF font you've added in LCARdS Config > Fonts.
- **Who's talking:** with Kiosk Satellite Ground Control's Voice Match, it shows the name of the person speaking.

## Installation

### Community Plugins (Recommended)

LCARdS Voice Skin is listed in [Community Plugins](https://kiosksatellite.com/plugins/). Use the button below to open it in your Kiosk Satellite and install it.

[![Install in Kiosk Satellite](https://kiosksatellite.com/img/badges/plugin-add.svg)](https://kiosksatellite.com/redirect/plugin/?repository=snootched/lcards-ks-voice-skin)

Or search for `LCARdS Voice Skin` in **Settings > Plugin Manager > Browse plugins** in Kiosk Satellite.

### Manual

1. Open **Settings > Plugin Manager** in Kiosk Satellite and turn on **Enable Plugins**.
2. Choose **Add plugin**, paste `https://github.com/snootched/lcards-ks-voice-skin` and choose **Preview**.
3. Review the plugin and choose **Trust and install**.

Once it's installed, pick **LCARdS Voice Skin** in **Voice Satellite > Appearance > Assistant 1 skin**, choose a preset, and say the wake word.

## Try it first

Want to see the looks before setting up a kiosk? Play with every preset and setting right in your browser, with a conversation running:

- **[Voice Skin Preview](https://lcards.unimatrix01.ca/configuration/kiosk-satellite/voice-skin-preview):** every preset, part and colour, live, plus the list of settings to copy into Kiosk Satellite.
- **[Voice Skin docs](https://lcards.unimatrix01.ca/configuration/kiosk-satellite/voice-skin):** what each setting does, the colour link to your dashboard, and the Kiosk Satellite settings that change the skin too.

## Settings

Everything lives on the plugin's settings page, grouped so you only see what you need:

| Group | What's there |
|---|---|
| Full screen | Preset, **Change parts of the preset** (frame, voice level, scope, state, command, answer, tools), number decoration, title, **Preview** |
| Docked | Preset, **Change parts of the preset** (frame, voice level, state, answer), **Preview** |
| Font | Antonio (built in) or one of your LCARdS fonts |
| Colours | The LCARdS device name, and each colour from the dashboard, another dashboard colour or one of your own |
| Who is talking | Show who is talking, and the Speaker sensor |

## Requirements

- Kiosk Satellite 2026.12.1 or newer.
- A Home Assistant Assist pipeline with speech to text and text to speech. Any pipeline works; the skin just draws the conversation.
- [LCARdS](https://github.com/snootched/LCARdS) 2026.12 or newer in Home Assistant for your dashboard's colours and fonts. Without it, you get Antonio and the LCARdS default colours.

**Colours not matching your dashboard?** The skin finds your dashboard's colours by the kiosk's name. If your LCARdS device has a different name, press **Use kiosk name** in LCARdS Config > Users & Devices on that kiosk, or type the LCARdS name into **LCARdS device name**.

## Your data

The skin only talks to your own Home Assistant, through Kiosk Satellite's connection. It reads your dashboard's colours and font list from LCARdS and the Speaker sensor, and downloads the font you pick into the plugin's storage on the kiosk. Nothing goes anywhere else.

## Credits and thanks

- **[Kiosk Satellite](https://github.com/jxlarrea/kiosk-satellite)** by jxlarrea: the skin is built from its [plugin template and SDK](https://github.com/jxlarrea/kiosk-satellite-plugins) (Apache-2.0).
- **[Hovi](https://github.com/dlarkinsponderosa/hovi-voice-skin)** by Ponderosa (Apache-2.0): the font loading, the overlay transition and a few settings follow its code. None of Hovi's artwork is used.
- **[Antonio](https://github.com/googlefonts/antonioFont)** by The Antonio Project Authors, the built-in font (SIL Open Font License, `assets/fonts/OFL.txt`).
- **[LCARdS](https://github.com/snootched/lcards)** (MIT): the LCARS look and the colours and fonts it reads at run time.

What each one covers, and the files, are in [NOTICE](NOTICE); the plugin package carries it as `assets/NOTICE.txt`.

## License

Apache-2.0 (`LICENSE`). Development notes: [CONTRIBUTING.md](CONTRIBUTING.md).

This project is a non-commercial fan production. Star Trek and all related marks, logos, and characters are solely owned by CBS Studios Inc. This fan production is not endorsed by, sponsored by, nor affiliated with CBS, Paramount Pictures, or any other Star Trek franchise.
