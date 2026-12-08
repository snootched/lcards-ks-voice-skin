#!/usr/bin/env python3
"""Credits and licences: everything this plugin did not write is credited in NOTICE,
the package carries NOTICE, LICENSE and the font licence, and each file that comes
from or follows another project says so in its header (Apache-2.0 section 4)."""
import re
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import community_plugins as cp

ROOT = Path(__file__).resolve().parents[1]
TEMPLATE = 'jxlarrea/kiosk-satellite-plugins'
HOVI = 'dlarkinsponderosa/hovi-voice-skin'
# Tools written for this plugin; every other tools/*.py came from the template.
OWN_TOOLS = {'release_notes.py', 'test_release_notes.py', 'test_notice.py'}


class NoticeTest(unittest.TestCase):
    def setUp(self):
        self.notice = (ROOT / 'NOTICE').read_text()

    def test_notice_credits_every_source(self):
        for must in (f'https://github.com/{TEMPLATE}', f'https://github.com/{HOVI}', 'Ponderosa',
                     'ART-LICENSE.md', 'The Antonio Project Authors', 'assets/fonts/OFL.txt',
                     'https://github.com/snootched/lcards', 'CBS Studios'):
            self.assertIn(must, self.notice)
        self.assertNotIn('—', self.notice, 'no em dashes')

    def test_the_package_carries_notice_licence_and_font_licence(self):
        build = (ROOT / 'tools/build.py').read_text()
        self.assertIn("add(archive, 'LICENSE'", build)
        self.assertIn("add(archive, 'assets/NOTICE.txt', (plugin / 'NOTICE')", build)
        # Kiosk Satellite accepts it there (PluginPackage.kt's rule, in community_plugins.py)
        self.assertTrue(cp.valid_asset_path('NOTICE.txt'))
        self.assertTrue((ROOT / 'assets/fonts/OFL.txt').exists())
        self.assertFalse((ROOT / 'assets/NOTICE.txt').exists(), 'the build writes it; no stale copy in assets/')

    def test_template_tools_name_the_template(self):
        for f in sorted((ROOT / 'tools').glob('*.py')):
            if f.name in OWN_TOOLS:
                continue
            head = '\n'.join(f.read_text().splitlines()[:3])
            self.assertIn(f'From the Kiosk Satellite plugin template ({TEMPLATE}, Apache-2.0)', head, f.name)
            self.assertRegex(head, r'unchanged|modified for this plugin', f.name)

    def test_sources_that_follow_another_project_say_so_and_are_in_notice(self):
        follows = re.compile(r'\b(follows?|from|based on)\b[^\n]*(' + re.escape(TEMPLATE) + '|' + re.escape(HOVI) + r'|Hovi)', re.I)
        for f in sorted([*(ROOT / 'src').rglob('*.java'), *(ROOT / 'tests').glob('*.java'), *(ROOT / 'sdk/src').rglob('*.java')]):
            text = f.read_text()
            self.assertTrue(text.startswith('// SPDX-License-Identifier: Apache-2.0'), f.name)
            for line in text.splitlines()[:6]:
                if follows.search(line):
                    self.assertTrue(TEMPLATE in line or HOVI in line or 'Hovi by Ponderosa' in line, f'{f.name}: names the project')

    def test_no_hovi_artwork(self):
        for name in ('art.pak',):
            self.assertEqual(list(ROOT.rglob(name)), [], f'{name} (Hovi artwork) must never be in this repo')


if __name__ == '__main__':
    unittest.main()
