import json
import hashlib
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest


CLI = Path(__file__).with_name('mysql_snapshot.py')


class SnapshotPipelineTests(unittest.TestCase):
    @unittest.skipUnless(os.name == 'nt', 'Windows Docker process-boundary fixture')
    def test_restore_sql_failure_is_reported_and_never_claims_success(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            dump = root / 'snapshot.sql'
            dump.write_text('invalid sql;')
            (root / 'manifest.json').write_text(json.dumps({'format': 1, 'dump': dump.name, 'sha256': hashlib.sha256(dump.read_bytes()).hexdigest(), 'table_rows': {f'jotdown.t{i}': 0 for i in range(17)}, 'triggers': ['a'] * 4, 'routines': ['b'] * 21}))
            # Docker is the external process boundary; no application internals are mocked.
            (root / 'docker.cmd').write_text(f'@"{sys.executable}" "{root / "docker_fixture.py"}" %*\n')
            (root / 'docker_fixture.py').write_text('import sys\na=sys.argv[1:]\nif "inspect" in a: sys.exit(1)\nif a[0]=="exec" and "-e" not in a: sys.exit(12)\nsys.exit(0)\n')
            env = dict(os.environ, PATH=str(root) + os.pathsep + os.environ['PATH'])
            result = subprocess.run([sys.executable, str(CLI), 'restore', '--manifest', str(root / 'manifest.json')], capture_output=True, text=True, env=env)
            self.assertEqual(result.returncode, 1)
            self.assertIn('restore SQL failed', result.stderr)
            self.assertFalse((root / 'restore-receipt.json').exists())

    def test_restore_checks_integrity_before_starting_a_database(self):
        with tempfile.TemporaryDirectory() as directory:
            manifest = Path(directory) / 'manifest.json'
            manifest.write_text(json.dumps({'dump': 'snapshot.sql', 'sha256': '0' * 64}))
            (manifest.parent / 'snapshot.sql').write_text('corrupted')
            result = subprocess.run([sys.executable, str(CLI), 'restore', '--manifest', str(manifest)], capture_output=True, text=True)
            self.assertEqual(result.returncode, 1)
            self.assertIn('SHA-256 mismatch', result.stderr)

    def test_final_snapshot_requires_a_write_and_ddl_stop_receipt(self):
        with tempfile.TemporaryDirectory() as directory:
            result = subprocess.run([sys.executable, str(CLI), 'backup', '--mode', 'final', '--credentials', str(Path(directory) / 'absent.env'), '--output', directory], capture_output=True, text=True)
            self.assertEqual(result.returncode, 1)
            self.assertIn('stop receipt', result.stderr)

    def test_changed_dump_cannot_be_restored(self):
        with tempfile.TemporaryDirectory() as directory:
            manifest = Path(directory) / 'manifest.json'
            manifest.write_text(json.dumps({'dump': 'snapshot.sql', 'sha256': '0' * 64}))
            (manifest.parent / 'snapshot.sql').write_text('corrupted')
            result = subprocess.run([sys.executable, str(CLI), 'verify', '--manifest', str(manifest)], capture_output=True, text=True)
            self.assertEqual(result.returncode, 1)
            self.assertIn('SHA-256 mismatch', result.stderr)

    def test_missing_dump_is_reported_without_a_traceback(self):
        with tempfile.TemporaryDirectory() as directory:
            manifest = Path(directory) / 'manifest.json'
            manifest.write_text(json.dumps({'dump': 'missing.sql', 'sha256': '0' * 64}))
            result = subprocess.run([sys.executable, str(CLI), 'verify', '--manifest', str(manifest)], capture_output=True, text=True)
            self.assertEqual(result.returncode, 1)
            self.assertIn('missing dump', result.stderr)
            self.assertNotIn('Traceback', result.stderr)


if __name__ == '__main__':
    unittest.main()
