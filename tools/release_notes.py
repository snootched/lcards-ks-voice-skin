#!/usr/bin/env python3
"""Release notes: one page per release, releases/<version>.md, as in LCARdS.

The page is the source of truth: the Release workflow exports it as the GitHub
release body (GitHub's own commit list goes under it), so notes are never written
on GitHub by hand.

    release_notes.py check               every page: frontmatter, one in testing at most,
                                          a page for the manifest's version
    release_notes.py export VERSION [--out FILE]
                                          the GitHub body. Exit 2: no page for that
                                          version; exit 3: a stable release whose page
                                          is still in testing
    release_notes.py commits             the commits the in-testing page doesn't cover yet
                                          (since its notes_through, else the last stable tag)

A page:

    ---
    version: "2026.12.1"        # quoted; the file name, the base version (no -dev.N)
    status: testing             # testing while dev builds go out, released at the stable release
    date: 2026-12-20            # released pages only
    summary: "One line."
    notes_through: "e264a44"    # optional: the last commit the notes cover
    ---

    # LCARdS Voice Skin 2026.12.1

    The notes, in plain markdown. No em dashes.

Only the Python standard library, like the other tools.
"""
import json
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PAGES = ROOT / 'releases'
MANIFEST = ROOT / 'kiosk-satellite-plugin.json'
VERSION_RE = re.compile(r'^\d{4}\.\d{1,2}\.\d+$')
DEV_RE = re.compile(r'^(\d{4}\.\d{1,2}\.\d+)-dev\.\d+$')
DEV_NOTE = ('> **Dev build** for testing, not the release Kiosk Satellite installs from its plugin directory. '
            'Install the ZIP by hand: Remote Admin > Plugin Manager > Developer Tools > Install from ZIP.')
EM_DASH = '—'


class PageError(ValueError):
    pass


def parse(text, name='page'):
    """(frontmatter dict, body) of a page. Flat `key: value` frontmatter only."""
    m = re.match(r'^---\n(.*?)\n---\n(.*)$', text, re.S)
    if not m:
        raise PageError(f'{name}: no frontmatter')
    meta = {}
    for line in m.group(1).splitlines():
        line = line.split(' #', 1)[0].rstrip()
        if not line.strip():
            continue
        key, sep, value = line.partition(':')
        if not sep:
            raise PageError(f'{name}: bad frontmatter line "{line}"')
        value = value.strip()
        if len(value) >= 2 and value[0] == value[-1] and value[0] in '"\'':
            value = value[1:-1]
        meta[key.strip()] = value
    return meta, m.group(2)


def check_page(path):
    """Problems with one page (empty when fine)."""
    problems = []
    try:
        meta, body = parse(path.read_text(encoding='utf-8'), path.name)
    except PageError as error:
        return [str(error)]
    version = meta.get('version', '')
    if version != path.stem:
        problems.append(f'{path.name}: version "{version}" is not the file name')
    if not VERSION_RE.match(version):
        problems.append(f'{path.name}: version must be YYYY.MM.SEQ (the base version, no -dev.N)')
    status = meta.get('status')
    if status not in ('testing', 'released'):
        problems.append(f'{path.name}: status must be testing or released')
    if status == 'released' and not re.match(r'^\d{4}-\d{2}-\d{2}$', meta.get('date', '')):
        problems.append(f'{path.name}: a released page needs date: YYYY-MM-DD')
    if status == 'testing' and meta.get('date'):
        problems.append(f'{path.name}: a page in testing has no date yet')
    if not meta.get('summary'):
        problems.append(f'{path.name}: needs a summary')
    if not re.search(rf'^# LCARdS Voice Skin {re.escape(version)}\s*$', body, re.M):
        problems.append(f'{path.name}: needs the title "# LCARdS Voice Skin {version}"')
    if EM_DASH in body or EM_DASH in json.dumps(meta, ensure_ascii=False):
        problems.append(f'{path.name}: no em dashes')
    return problems


def pages():
    return sorted(PAGES.glob('*.md')) if PAGES.is_dir() else []


def check(manifest_version=None):
    """Problems across every page, and the manifest's version against them."""
    problems = []
    testing = []
    for path in pages():
        problems += check_page(path)
        try:
            if parse(path.read_text(encoding='utf-8'))[0].get('status') == 'testing':
                testing.append(path.stem)
        except PageError:
            pass
    if len(testing) > 1:
        problems.append(f'only one page may be in testing: {", ".join(testing)}')
    if manifest_version is None:
        manifest_version = json.loads(MANIFEST.read_text(encoding='utf-8'))['version']
    base = DEV_RE.sub(r'\1', manifest_version)
    if not (PAGES / f'{base}.md').exists():
        problems.append(f'no releases/{base}.md for the manifest version {manifest_version}')
    return problems


def export(version, root=PAGES):
    """(exit code, body). 0: the body; 2: no page; 3: a stable release still in testing."""
    dev = DEV_RE.match(version)
    base = dev.group(1) if dev else version
    path = root / f'{base}.md'
    if not path.exists():
        return 2, f'no releases/{base}.md'
    meta, body = parse(path.read_text(encoding='utf-8'), path.name)
    if not dev and meta.get('status') != 'released':
        return 3, f'releases/{base}.md is still in testing: set status: released and a date before the stable release'
    body = re.sub(rf'^# LCARdS Voice Skin {re.escape(base)}\s*\n', '', body.lstrip('\n'), count=1, flags=re.M).strip('\n')
    if dev or meta.get('status') == 'testing':
        body = f'{DEV_NOTE}\n\n{body}'
    return 0, body + '\n'


def commits():
    """The commits after the in-testing page's notes_through (or the last stable tag)."""
    start = None
    for path in pages():
        meta, _ = parse(path.read_text(encoding='utf-8'), path.name)
        if meta.get('status') == 'testing':
            start = meta.get('notes_through') or None
    if start is None:
        tags = subprocess.run(['git', 'tag', '--sort=-creatordate'], cwd=ROOT, capture_output=True, text=True).stdout.split()
        start = next((t for t in tags if VERSION_RE.match(t)), None)
    rng = f'{start}..HEAD' if start else 'HEAD'
    log = subprocess.run(['git', 'log', '--reverse', '--format=## %h %ad %s%n%n%b', '--date=short', rng],
                         cwd=ROOT, capture_output=True, text=True)
    head = subprocess.run(['git', 'rev-parse', '--short=12', 'HEAD'], cwd=ROOT, capture_output=True, text=True).stdout.strip()
    return f'# Commits {rng}\n# When the notes cover these, set notes_through: "{head}"\n\n{log.stdout}'


def main(argv):
    if not argv or argv[0] in ('-h', '--help'):
        print(__doc__.strip())
        return 0
    if argv[0] == 'check':
        problems = check()
        for p in problems:
            print(p, file=sys.stderr)
        if not problems:
            print('Release pages OK.')
        return 1 if problems else 0
    if argv[0] == 'export' and len(argv) >= 2:
        code, text = export(argv[1])
        if code:
            print(text, file=sys.stderr)
            return code
        if '--out' in argv:
            Path(argv[argv.index('--out') + 1]).write_text(text, encoding='utf-8')
        else:
            sys.stdout.write(text)
        return 0
    if argv[0] == 'commits':
        sys.stdout.write(commits())
        return 0
    print(__doc__.strip(), file=sys.stderr)
    return 2


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
