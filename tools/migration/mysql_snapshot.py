"""Temporary migration CLI. Artifacts and credentials must stay outside Git."""
import argparse
import hashlib
import json
from pathlib import Path
import datetime
import re
import subprocess
import sys
import tempfile
import shutil
import secrets
import time


IMAGE = 'mysql@sha256:32e5836cf9530d670b55a27114f647c7d6bca27efacb87b47f83b41e7362c378'
DOCKER = shutil.which('docker') or 'docker'
CONTAINER = 'jotdown-migration-mysql-rehearsal'
VOLUME = CONTAINER + '-data'


def execute(command, stage='external command', **kwargs):
    result = subprocess.run(command, stderr=subprocess.PIPE, **kwargs)
    if result.returncode:
        # Server errors can contain SQL, user values or credentials. Keep them private.
        raise ValueError(stage + ' failed (exit ' + str(result.returncode) + ')')
    return result.stdout


def digest(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def outside_repository(path):
    resolved = path.resolve()
    root = Path(__file__).resolve().parents[2]
    if resolved == root or root in resolved.parents:
        raise ValueError('artifacts and credentials must be outside the repository')


def stamp():
    return datetime.datetime.now(datetime.timezone.utc).isoformat()


def verify(path):
    manifest = json.loads(path.read_text(encoding='utf-8'))
    dump = path.parent / manifest['dump']
    if not dump.is_file():
        raise ValueError('missing dump')
    if Path(manifest['dump']).name != manifest['dump']:
        raise ValueError('dump must be a sibling file')
    if digest(dump) != manifest['sha256']:
        raise ValueError('SHA-256 mismatch')
    return manifest, dump


def backup(args):
    if args.mode == 'final':
        if not args.stop_receipt:
            raise ValueError('final snapshot requires a write and DDL stop receipt')
        receipt = json.loads(args.stop_receipt.read_text(encoding='utf-8'))
        if not all(receipt.get(key) for key in ('all_writers_stopped_at', 'ddl_stopped_at', 'operator', 'sources_checked')):
            raise ValueError('incomplete write and DDL stop receipt')
    outside_repository(args.output)
    outside_repository(args.credentials)
    args.output.mkdir(parents=True, exist_ok=False)
    config = {}
    for line in args.credentials.read_text(encoding='utf-8-sig').splitlines():
        if line.strip() and not line.startswith('#'):
            key, value = line.split('=', 1)
            config[key.strip()] = value.strip().strip('"').strip("'")
    def option(value):
        return '"' + value.replace('\\', '\\\\').replace('"', '\\"').replace('\n', '\\n').replace('\r', '\\r') + '"'
    started = stamp()
    with tempfile.TemporaryDirectory(dir=args.output) as temporary:
        client = Path(temporary) / 'client.cnf'
        client.write_text('[client]\n' + ''.join(key + '=' + option(config[value]) + '\n' for key, value in [('host', 'DB_HOST'), ('port', 'DB_PORT'), ('user', 'DB_USERNAME'), ('password', 'DB_PASSWORD')]) + 'ssl-mode=REQUIRED\n', encoding='utf-8')
        prefix = [DOCKER, 'run', '--rm', '--mount', 'type=bind,source=' + str(client.resolve()) + ',target=/run/client.cnf,readonly', '--entrypoint', 'sh', IMAGE, '-c', 'cp /run/client.cnf /tmp/client.cnf && chmod 600 /tmp/client.cnf && exec "$@"', 'client']
        # Refuse a snapshot whose nontransactional tables cannot be protected by MVCC.
        engines = execute(prefix + ['mysql', '--defaults-extra-file=/tmp/client.cnf', '--batch', '--skip-column-names', '-e', "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA IN ('jotdown','defaultdb') AND TABLE_TYPE='BASE TABLE' AND ENGINE <> 'InnoDB'"], stdout=subprocess.PIPE)
        if engines.strip() != b'0':
            raise ValueError('nontransactional tables require a different snapshot strategy')
        dump = args.output / 'snapshot.sql'
        with dump.open('xb') as stream:
            execute(prefix + ['mysqldump', '--defaults-extra-file=/tmp/client.cnf', '--single-transaction', '--quick', '--skip-lock-tables', '--routines', '--triggers', '--events', '--no-tablespaces', '--set-gtid-purged=OFF', '--column-statistics=0', '--hex-blob', '--skip-extended-insert', '--default-character-set=utf8mb4', '--tz-utc', '--databases', 'jotdown', 'defaultdb'], stdout=stream)
    tables, objects = {}, {'triggers': [], 'routines': [], 'events': []}
    schema = None
    with dump.open(encoding='utf-8') as stream:
        for line in stream:
            match = re.match(r'USE `([^`]+)`;', line)
            if match:
                schema = match[1]
            match = re.match(r'CREATE TABLE `([^`]+)`', line)
            if match:
                tables[schema + '.' + match[1]] = 0
            match = re.match(r'INSERT INTO `([^`]+)` VALUES ', line)
            if match:
                tables[schema + '.' + match[1]] += 1
            if not line.startswith('INSERT INTO'):
                match = re.search(r'\b(TRIGGER|PROCEDURE|FUNCTION|EVENT)\s+`([^`]+)`', line)
                if match:
                    group = {'TRIGGER': 'triggers', 'PROCEDURE': 'routines', 'FUNCTION': 'routines', 'EVENT': 'events'}[match[1]]
                    name = schema + '.' + match[2]
                    if name not in objects[group]:
                        objects[group].append(name)
    if len(tables) != 17 or len(objects['triggers']) != 4 or len(objects['routines']) != 21:
        raise ValueError('dump scope mismatch: expected 17 tables, 4 triggers, 21 routines; no manifest published')
    manifest = {'format': 1, 'mode': args.mode, 'started_at': started, 'completed_at': stamp(), 'image': IMAGE, 'dump': dump.name, 'sha256': digest(dump), 'bytes': dump.stat().st_size, 'schemas': ['jotdown', 'defaultdb'], 'table_rows': tables, **objects, 'consistency': 'single InnoDB transaction; concurrent DDL must be prohibited', 'stop_receipt_sha256': digest(args.stop_receipt) if args.stop_receipt else None}
    (args.output / 'manifest.json').write_text(json.dumps(manifest, indent=2) + '\n', encoding='utf-8')


def restore(args):
    manifest, dump = verify(args.manifest)
    outside_repository(args.manifest)
    if manifest.get('format') != 1 or len(manifest.get('table_rows', {})) != 17 or len(manifest.get('triggers', [])) != 4 or len(manifest.get('routines', [])) != 21:
        raise ValueError('invalid manifest scope')
    for resource, name in [('container', CONTAINER), ('volume', VOLUME)]:
        result = subprocess.run([DOCKER, resource, 'inspect', name], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        if result.returncode == 0:
            raise ValueError('refusing to overwrite existing rehearsal ' + resource)
    secret = args.manifest.parent / 'restore-root.secret'
    with secret.open('x', encoding='utf-8') as stream:
        stream.write(secrets.token_urlsafe(36))
    execute([DOCKER, 'run', '--detach', '--name', CONTAINER, '--label', 'jotdown.migration=rehearsal', '--publish', '127.0.0.1::3306', '--mount', 'type=volume,source=' + VOLUME + ',target=/var/lib/mysql', '--mount', 'type=bind,source=' + str(secret.resolve()) + ',target=/run/secrets/root,readonly', '--env', 'MYSQL_ROOT_PASSWORD_FILE=/run/secrets/root', IMAGE, '--event-scheduler=OFF'], stdout=subprocess.PIPE)
    client = [DOCKER, 'exec', '-i', CONTAINER, 'sh', '-c', 'MYSQL_PWD="$(cat /run/secrets/root)" exec mysql --user=root --batch --skip-column-names "$@"', 'client']
    for attempt in range(120):
        result = subprocess.run(client + ['-e', 'SELECT 1'], capture_output=True)
        if result.returncode == 0:
            break
        time.sleep(1)
    else:
        raise ValueError('isolated MySQL readiness timeout; rehearsal resources retained')
    # Rebind only DDL definers locally. Original backup remains byte-identical.
    with tempfile.TemporaryFile() as restored:
        with dump.open('rb') as source:
            for line in source:
                if not line.startswith(b'INSERT INTO'):
                    line = re.sub(rb'DEFINER=`(?:``|[^`])*`@`(?:``|[^`])*`', b'DEFINER=CURRENT_USER', line)
                restored.write(line)
        restored.seek(0)
        execute(client, stage='restore SQL', stdin=restored, stdout=subprocess.PIPE)
    actual = {}
    for table, expected in manifest['table_rows'].items():
        qualified = '.'.join('`' + name.replace('`', '``') + '`' for name in table.split('.'))
        actual[table] = int(execute(client + ['-e', 'SELECT COUNT(*) FROM ' + qualified], stdout=subprocess.PIPE).strip())
        if actual[table] != expected:
            raise ValueError('restored row count mismatch: ' + table)
    for group, query in {
        'triggers': "SELECT CONCAT(TRIGGER_SCHEMA,'.',TRIGGER_NAME) FROM information_schema.TRIGGERS WHERE TRIGGER_SCHEMA IN ('jotdown','defaultdb')",
        'routines': "SELECT CONCAT(ROUTINE_SCHEMA,'.',ROUTINE_NAME) FROM information_schema.ROUTINES WHERE ROUTINE_SCHEMA IN ('jotdown','defaultdb')",
        'events': "SELECT CONCAT(EVENT_SCHEMA,'.',EVENT_NAME) FROM information_schema.EVENTS WHERE EVENT_SCHEMA IN ('jotdown','defaultdb')",
    }.items():
        names = execute(client + ['-e', query], stdout=subprocess.PIPE).decode().splitlines()
        if sorted(names) != sorted(manifest[group]):
            raise ValueError('restored object mismatch: ' + group)
    names = execute(client + ['-e', "SELECT CONCAT(TABLE_SCHEMA,'.',TABLE_NAME) FROM information_schema.TABLES WHERE TABLE_SCHEMA IN ('jotdown','defaultdb') AND TABLE_TYPE='BASE TABLE'"], stdout=subprocess.PIPE).decode().splitlines()
    if sorted(names) != sorted(manifest['table_rows']):
        raise ValueError('restored table scope mismatch')
    receipt = {'completed_at': stamp(), 'mode': manifest['mode'], 'snapshot_sha256': manifest['sha256'], 'container': CONTAINER, 'volume': VOLUME, 'table_rows': actual, 'triggers': len(manifest['triggers']), 'routines': len(manifest['routines']), 'definers': 'rebound to restore root only in isolated copy', 'events': 'scheduler disabled', 'status': 'PASS'}
    (args.manifest.parent / 'restore-receipt.json').write_text(json.dumps(receipt, indent=2) + '\n', encoding='utf-8')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest='command', required=True)
    check = commands.add_parser('verify')
    check.add_argument('--manifest', type=Path, required=True)
    export = commands.add_parser('backup')
    export.add_argument('--credentials', type=Path, required=True)
    export.add_argument('--output', type=Path, required=True)
    export.add_argument('--mode', choices=['rehearsal', 'final'], default='rehearsal')
    export.add_argument('--stop-receipt', type=Path)
    load = commands.add_parser('restore')
    load.add_argument('--manifest', type=Path, required=True)
    args = parser.parse_args()
    try:
        if args.command == 'backup':
            backup(args)
            print('backup complete')
        elif args.command == 'restore':
            restore(args)
            print('restore and scope/row-count comparison complete')
        else:
            verify(args.manifest)
            print('verified')
        return 0
    except (OSError, ValueError, KeyError) as error:
        print(str(error), file=sys.stderr)
        return 1


if __name__ == '__main__':
    sys.exit(main())
