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

## Release notes

Each release has one page, `releases/<version>.md`, as in LCARdS. The Release workflow exports it as the GitHub release body, and GitHub adds its commit list under it, so never write notes on GitHub by hand.

1. **First dev build of a new version:** create `releases/<version>.md` (the base version, `2026.12.1` for `2026.12.1-dev.1`) with `status: testing` and no `date`. Every `-dev.N` pre-release carries it with a "Dev build" note on top. A pre-release without a page gets GitHub's notes only.
2. **Every dev build:** add what changed. `python3 tools/release_notes.py commits` lists the commits since the page's `notes_through` and prints the value to set afterwards.
3. **Stable release:** set `status: released` and `date: YYYY-MM-DD` before merging `dev` into `main`. The Release workflow refuses a stable release whose page is missing or still in testing, before it builds or tags anything.

```bash
python3 tools/release_notes.py check                  # every page; also run by tools/test.py
python3 tools/release_notes.py export 2026.12.0       # the GitHub body, as the workflow makes it
python3 tools/release_notes.py commits                # what the notes don't cover yet
```

The frontmatter is `version` (quoted, the file name), `status` (`testing` or `released`), `date` (released pages), `summary` (one line) and optionally `notes_through` (the last commit the notes cover). The page starts with `# LCARdS Voice Skin <version>`, which the export drops (GitHub shows the release name). Write for people who use the skin: what's new and why it's nice, short, in the same voice as the README, with no em dashes. Pictures use absolute `https://raw.githubusercontent.com/...` URLs at the release tag.

## Credits

Started from the Kiosk Satellite Hello World plugin template (Apache-2.0); `sdk/` holds the Kiosk Satellite plugin interfaces from it. The skin controller and its test follow the template's `VoiceSkinDemo` and `OverlayDemo` examples, and the font download into plugin storage its `StorageDemo`. The font loading, the overlay transition helper and a few state fields follow [Hovi](https://github.com/dlarkinsponderosa/hovi-voice-skin) by Ponderosa (Apache-2.0); none of Hovi's artwork is used. Each file names what it follows in its header, and [NOTICE](NOTICE) lists every source (packed as `assets/NOTICE.txt`). Anything new from another project goes into NOTICE and its file header in the same change; `tools/test_notice.py` checks both.
