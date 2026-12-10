import json, os, pathlib, subprocess, tempfile, unittest
ROOT = pathlib.Path(__file__).resolve().parent
JAVA = os.environ.get('MIGRATION_JAVA', 'java')
CP = os.environ.get('MIGRATION_CLASSPATH', '')
CONFIG = os.environ.get('MIGRATION_FIXTURE_CONFIG')
class SnapshotCliTests(unittest.TestCase):
    def cli(self, mode, config):
        result = subprocess.run([JAVA, '--class-path', CP, str(ROOT / 'SnapshotTransfer.java'), mode, config], capture_output=True, text=True)
        return result.returncode, json.loads(result.stdout)
    def test_missing_configuration_never_reports_pass(self):
        code, report = self.cli('import', str(ROOT / 'absent-private.properties'))
        self.assertNotEqual(code, 0)
        self.assertEqual(report['status'], 'FAIL')
@unittest.skipUnless(CONFIG, 'set MIGRATION_FIXTURE_CONFIG to isolated synthetic fixture properties')
class SnapshotSqlTests(SnapshotCliTests):
    def sql(self, side, sql):
        with tempfile.TemporaryDirectory() as directory:
            path = pathlib.Path(directory) / 'fixture.sql'
            path.write_text(sql, encoding='utf-8')
            result = subprocess.run([JAVA, '--class-path', CP, str(ROOT / 'SnapshotFixtureSql.java'), CONFIG, side, str(path)], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, 'fixture SQL failed; private diagnostic withheld')
    def test_extra_source_table_is_not_silently_omitted(self):
        self.sql('source', 'CREATE TABLE ticket09_unmapped(id int primary key)')
        try:
            code, report = self.cli('validate', CONFIG)
            self.assertNotEqual(code, 0)
            self.assertEqual(report['category'], 'schema')
        finally: self.sql('source', 'DROP TABLE ticket09_unmapped')
    def test_roundtrip_and_fail_closed_controls(self):
        active = ['note_labels','note_shares','note_attachments','sync_queue','labels','notes','users']
        archive = ['cache','cache_locks','failed_jobs','flyway_schema_history','job_batches','jobs','migrations','password_reset_tokens','personal_access_tokens','sessions']
        self.sql('source', ';'.join('DELETE FROM `' + t + '`' for t in active + archive))
        self.sql('target', 'TRUNCATE ' + ','.join('public.'+t for t in active) + ',' + ','.join('migration_archive.'+t for t in archive) + ' RESTART IDENTITY CASCADE')
        self.sql('source', """
INSERT INTO users(id,name,email,password,preferences,created_at,updated_at) VALUES(9007199254740993,'Fixture é ','fixture@example.invalid','fixture-hash','{"nested": [null, 1, true, {"é":"é"}]}','2001-02-03 04:05:06',NULL);
INSERT INTO notes(id,user_id,title,content,is_pinned,pinned_at,is_protected,password,version,created_at,updated_at,deleted_at) VALUES(910,9007199254740993,'Fixture title ',NULL,1,'2001-02-03 04:05:06',0,'preserve-original',2147483647,'2001-02-03 04:05:06','2002-02-03 04:05:06','2003-02-03 04:05:06');
INSERT INTO note_attachments(id,note_id,file_url,file_size,created_at,updated_at) VALUES(920,910,'https://fixture.invalid/image',4294967295,'2001-02-03 04:05:06','2001-02-03 04:05:06');
INSERT INTO jobs(id,queue,payload,attempts,reserved_at,available_at,created_at) VALUES(930,'fixture','fixture-payload',255,NULL,4294967295,4294967295);
ALTER TABLE failed_jobs AUTO_INCREMENT=4321
""")
        code, report = self.cli('import', CONFIG)
        self.assertEqual((code, report['status']), (0, 'PASS'))
        self.assertEqual(len(report['tables']), 17)
        self.assertEqual(sum(t['rows'] for t in report['tables']), 4)
        self.assertTrue(report['allColumnsCompared'])
        self.assertTrue(report['sequencesVerified'])
        with self.subTest('repeat import cannot overwrite target'):
            code, report = self.cli('import', CONFIG)
            self.assertNotEqual(code, 0)
            self.assertEqual(report['category'], 'nonempty_target')
        with self.subTest('missing row fails full keyed comparison'):
            self.sql('target', 'DELETE FROM migration_archive.jobs WHERE id=930')
            code, report = self.cli('validate', CONFIG)
            self.assertNotEqual(code, 0)
            self.assertEqual(report['category'], 'row_comparison')
            self.sql('target', "INSERT INTO migration_archive.jobs(id,queue,payload,attempts,reserved_at,available_at,created_at) VALUES(930,'fixture','fixture-payload',255,NULL,4294967295,4294967295)")
        with self.subTest('same counts but changed text fails'):
            self.sql('target', "UPDATE users SET name='different fixture' WHERE id=9007199254740993")
            code, report = self.cli('validate', CONFIG)
            self.assertNotEqual(code, 0)
            self.assertEqual(report['category'], 'row_comparison')
            self.sql('target', "UPDATE users SET name='Fixture é ' WHERE id=9007199254740993")
        with self.subTest('sequence drift fails'):
            self.sql('target', 'ALTER SEQUENCE migration_archive.failed_jobs_id_seq RESTART WITH 1')
            code, report = self.cli('validate', CONFIG)
            self.assertNotEqual(code, 0)
            self.assertEqual(report['category'], 'sequence')
            self.sql('target', 'ALTER SEQUENCE migration_archive.failed_jobs_id_seq RESTART WITH 4321')
        code, report = self.cli('validate', CONFIG)
        self.assertEqual((code, report['status']), (0, 'PASS'))
    def test_z_failed_import_rolls_back(self):
        self.sql('target', 'TRUNCATE public.users,public.notes,public.labels,public.note_labels,public.note_shares,public.note_attachments,public.sync_queue,migration_archive.jobs RESTART IDENTITY CASCADE')
        self.sql('source', 'UPDATE notes SET version=2147483648 WHERE id=910')
        code, report = self.cli('import', CONFIG)
        self.assertNotEqual(code, 0)
        self.assertEqual(report['category'], 'range_or_insert')
        self.sql('target', 'SELECT 1 / CASE WHEN (SELECT count(*) FROM users)=0 THEN 1 ELSE 0 END')
        self.sql('source', 'UPDATE notes SET version=2147483647 WHERE id=910')
        self.sql('source', "INSERT INTO users(id,name,email,password) VALUES(18446744073709551615,'overflow fixture','overflow@example.invalid','fixture-hash')")
        try:
            code, report = self.cli('import', CONFIG)
            self.assertNotEqual(code, 0)
            self.assertEqual(report['category'], 'range_or_insert')
        finally: self.sql('source', 'DELETE FROM users WHERE id=18446744073709551615; ALTER TABLE users AUTO_INCREMENT=9007199254740994')
        self.sql('target', 'ALTER TABLE notes ADD CONSTRAINT fixture_fk FOREIGN KEY(user_id) REFERENCES labels(id)')
        try:
            code, report = self.cli('import', CONFIG)
            self.assertNotEqual(code, 0)
            self.assertEqual(report['sqlState'], '23503')
            self.sql('target', 'SELECT 1 / CASE WHEN (SELECT count(*) FROM users)=0 THEN 1 ELSE 0 END')
        finally: self.sql('target', 'ALTER TABLE notes DROP CONSTRAINT fixture_fk')
        self.sql('target', "CREATE FUNCTION fixture_skip_note() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RETURN NULL; END;'; CREATE TRIGGER fixture_skip BEFORE INSERT ON notes FOR EACH ROW EXECUTE FUNCTION fixture_skip_note()")
        try:
            code, report = self.cli('import', CONFIG)
            self.assertNotEqual(code, 0)
            self.sql('target', 'SELECT 1 / CASE WHEN (SELECT count(*) FROM users)=0 THEN 1 ELSE 0 END')
        finally: self.sql('target', 'DROP TRIGGER fixture_skip ON notes; DROP FUNCTION fixture_skip_note()')
        with self.subTest('late sequence failure rolls back rows and earlier sequence restarts'):
            self.sql('target', 'ALTER SEQUENCE public.users_id_seq RESTART WITH 42')
            self.sql('source', 'ALTER TABLE failed_jobs AUTO_INCREMENT=9223372036854775808')
            try:
                code, report = self.cli('import', CONFIG)
                self.assertNotEqual(code, 0)
                self.assertEqual(report['category'], 'sequence')
                self.assertEqual(report['table'], 'failed_jobs')
                self.sql('target', '''
SELECT 1 / CASE WHEN
    (SELECT last_value=42 AND NOT is_called FROM public.users_id_seq)
    AND NOT EXISTS (
        SELECT 1 FROM public.users UNION ALL SELECT 1 FROM public.notes
        UNION ALL SELECT 1 FROM public.labels UNION ALL SELECT 1 FROM public.note_labels
        UNION ALL SELECT 1 FROM public.note_shares UNION ALL SELECT 1 FROM public.note_attachments
        UNION ALL SELECT 1 FROM public.sync_queue UNION ALL SELECT 1 FROM migration_archive.cache
        UNION ALL SELECT 1 FROM migration_archive.cache_locks UNION ALL SELECT 1 FROM migration_archive.failed_jobs
        UNION ALL SELECT 1 FROM migration_archive.flyway_schema_history UNION ALL SELECT 1 FROM migration_archive.job_batches
        UNION ALL SELECT 1 FROM migration_archive.jobs UNION ALL SELECT 1 FROM migration_archive.migrations
        UNION ALL SELECT 1 FROM migration_archive.password_reset_tokens
        UNION ALL SELECT 1 FROM migration_archive.personal_access_tokens UNION ALL SELECT 1 FROM migration_archive.sessions
    ) THEN 1 ELSE 0 END
''')
            finally: self.sql('source', 'ALTER TABLE failed_jobs AUTO_INCREMENT=4321')
        code, report = self.cli('import', CONFIG)
        self.assertEqual((code, report['status']), (0, 'PASS'))
if __name__ == '__main__': unittest.main()
