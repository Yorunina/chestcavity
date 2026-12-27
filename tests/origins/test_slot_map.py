import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

TOOL = Path(__file__).resolve().parents[2] / 'tools/origin_slot_map.py'


class SlotMapTest(unittest.TestCase):
    def run_tool(self, old, new, *moves):
        with tempfile.TemporaryDirectory() as root:
            folder = Path(root) / 'demo/cc_inventory_types'
            folder.mkdir(parents=True)
            for name, xs in [('a', old), ('b', new)]:
                slots = [{'x': x, 'y': 10} for x in xs]
                (folder / (name + '.json')).write_text(json.dumps({'slotDefinitions': slots}), encoding='utf-8-sig')
            return subprocess.run([sys.executable, TOOL, 'demo:a', 'demo:b', *moves],
                                  cwd=root, capture_output=True, text=True, encoding='utf-8')

    def test_only_write_exceptions(self):
        result = self.run_tool([10, 20], [0, 10, 30], '1:2')
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(json.loads(result.stdout), {
            'type': 'chestcavity:init_chest_cavity', 'mode': 'expand',
            'from_inventory_type': 'demo:a', 'inventory_type': 'demo:b', 'slot_map': [1, 2]})

    def test_append_needs_no_map(self):
        self.assertNotIn('slot_map', json.loads(self.run_tool([10], [10, 20]).stdout))

    def test_refuse_ambiguous_or_lossy_map(self):
        for target, moves in [([10], []), ([10, 30], []), ([10, 10, 20], []),
                              ([10, 20], ['0:1']), ([10, 20], ['0:0', '0:1']),
                              ([10, 20], ['2:0']), ([10, 20], ['0:2']), ([10, 20], ['0:-1'])]:
            with self.subTest(target=target, moves=moves):
                result = self.run_tool([10, 20], target, *moves)
                self.assertNotEqual(result.returncode, 0)
                self.assertEqual(result.stdout, '')
                self.assertNotIn('Traceback', result.stderr)


if __name__ == '__main__':
    unittest.main()
