#!/usr/bin/env python3
"""tools/release_notes.py: page checks, the GitHub body, dev builds and the stable gate."""
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import release_notes as rn

PAGE = '''---
version: "{v}"
status: {status}
{date}summary: "One line."
---

# LCARdS Voice Skin {v}

Notes for {v}.
'''


def page(directory, v, status='released', date='date: 2026-12-04\n', body=None):
    path = Path(directory) / f'{v}.md'
    path.write_text(body if body is not None else PAGE.format(v=v, status=status, date=date), encoding='utf-8')
    return path


class ReleaseNotes(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.dir = Path(self.tmp.name)
        self.saved = rn.PAGES
        rn.PAGES = self.dir

    def tearDown(self):
        rn.PAGES = self.saved
        self.tmp.cleanup()

    def test_released_page_exports_without_its_title(self):
        page(self.dir, '2026.12.0')
        code, body = rn.export('2026.12.0', self.dir)
        self.assertEqual(code, 0)
        self.assertEqual(body, 'Notes for 2026.12.0.\n')

    def test_dev_build_uses_its_base_page_with_the_dev_note(self):
        page(self.dir, '2026.12.1', 'testing', '')
        code, body = rn.export('2026.12.1-dev.2', self.dir)
        self.assertEqual(code, 0)
        self.assertTrue(body.startswith('> **Dev build**'))
        self.assertIn('Notes for 2026.12.1.', body)

    def test_stable_release_needs_a_released_page(self):
        self.assertEqual(rn.export('2026.12.1', self.dir)[0], 2)
        page(self.dir, '2026.12.1', 'testing', '')
        self.assertEqual(rn.export('2026.12.1', self.dir)[0], 3)

    def test_check_finds_each_problem(self):
        page(self.dir, '2026.12.0')
        self.assertEqual(rn.check('2026.12.0'), [])
        self.assertIn('no releases/2026.12.1.md', ' '.join(rn.check('2026.12.1-dev.1')))
        page(self.dir, '2026.12.1', 'testing', 'date: 2026-12-20\n')
        self.assertTrue(any('no date yet' in p for p in rn.check('2026.12.1-dev.1')))
        page(self.dir, '2026.12.1', 'testing', '')
        page(self.dir, '2026.12.2', 'testing', '')
        self.assertTrue(any('only one page may be in testing' in p for p in rn.check('2026.12.2-dev.1')))
        page(self.dir, '2026.12.3', body='---\nversion: "2026.12.3"\nstatus: released\nsummary: "x"\n---\n\n# LCARdS Voice Skin 2026.12.3\n\nA — dash.\n')
        problems = ' '.join(rn.check_page(self.dir / '2026.12.3.md'))
        self.assertIn('needs date', problems)
        self.assertIn('no em dashes', problems)
        page(self.dir, '2026.12.4', body='---\nversion: "2026.12.5"\nstatus: released\ndate: 2026-12-04\nsummary: "x"\n---\n\nNo title.\n')
        problems = ' '.join(rn.check_page(self.dir / '2026.12.4.md'))
        self.assertIn('is not the file name', problems)
        self.assertIn('needs the title', problems)

    def test_the_repository_pages_pass(self):
        rn.PAGES = self.saved
        self.assertEqual(rn.check(), [])


if __name__ == '__main__':
    unittest.main()
