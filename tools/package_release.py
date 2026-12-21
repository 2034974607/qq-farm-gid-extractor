#!/usr/bin/env python3
"""Package only app source and public notes, never captures or signing secrets."""
from pathlib import Path, PurePosixPath
import argparse
import hashlib
import re
import shutil
import xml.etree.ElementTree as ET
import zipfile

ROOT = Path(__file__).resolve().parents[1]
DIST = ROOT / 'dist'
VERSION = '1.2.0'
VERSION_CODE = '15'
PREFIX = 'FriendHAR-Offline-' + VERSION
APK = DIST / (PREFIX + '.apk')
SOURCE = DIST / (PREFIX + '-source.zip')
PREVIEW = DIST / (PREFIX + '-source-preview.zip')
REPORT = ROOT / '验收说明.md'
FORBIDDEN = {'.har', '.p12', '.pass', '.apk', '.keystore', '.jks', '.pem',
             '.key', '.aar', '.jar', '.dex', '.class', '.so'}


def digest(path):
    checksum = hashlib.sha256()
    with path.open('rb') as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b''):
            checksum.update(block)
    return checksum.hexdigest()


def check_name(name):
    relative = PurePosixPath(name)
    if (not name or relative.is_absolute() or '\\' in name or '..' in relative.parts
            or relative.as_posix() != name
            or any(part.startswith('.') for part in relative.parts) and name != '.gitignore'
            or FORBIDDEN.intersection(suffix.lower() for suffix in relative.suffixes)):
        raise RuntimeError('Unexpected private/unsafe file in source archive')


def source_entries(include_report):
    files = [ROOT / name for name in ('AndroidManifest.xml', 'build.py', 'README.md',
                                      '.gitignore', 'tools/material-symbols-sources.json')]
    if include_report:
        files.append(REPORT)
    for name in ('src', 'tests', 'tools'):
        files.extend(path for path in (ROOT / name).rglob('*')
                     if path.is_file() and path.suffix in ('.java', '.xml', '.py'))
    for name in ('res', 'licenses', 'assets'):
        files.extend(path for path in (ROOT / name).rglob('*') if path.is_file())
    entries = {}
    for path in sorted(set(files)):
        relative = path.relative_to(ROOT)
        check_name(relative.as_posix())
        if (not path.is_file() or ROOT.resolve() not in path.resolve().parents
                or any(parent.is_symlink() for parent in (path, *path.parents) if parent != ROOT)):
            raise RuntimeError('Source entry must be a regular project file')
        entries[relative.as_posix()] = path.read_bytes()
    return entries


def verified_checksums(path, expected):
    rows = {}
    for row in path.read_text(encoding='ascii').splitlines():
        match = re.fullmatch(r'([0-9a-f]{64})  (.+)', row)
        if not match or match[2] in rows or expected.get(match[2]) != match[1]:
            raise RuntimeError('Unexpected/mismatched public dependency checksum record')
        rows[match[2]] = match[1]
    if rows != expected:
        raise RuntimeError('Incomplete public dependency checksums')
    return path.read_bytes()


def dependency_entries():
    from prepare_material import dependency_notices, verify_lock, BASE as MATERIAL
    lock = verify_lock()
    lock_path = MATERIAL / 'lock.json'
    expected = {record['path']: record['sha256'] for record in lock['metadata']}
    expected['lock.json'] = digest(lock_path)
    entries = {
        'MATERIAL-DEPENDENCIES.lock.json': lock_path.read_bytes(),
        'MATERIAL-DEPENDENCIES.sha256': verified_checksums(MATERIAL / 'SHA256SUMS', expected),
        'licenses/DEPENDENCIES.txt': dependency_notices(lock).encode('utf-8'),
    }
    sdk_names = ('android.jar', 'android-res.jar', 'android-res34.jar', 'r8.jar')
    entries['BUILD-DEPENDENCIES.sha256'] = verified_checksums(
        ROOT / '.tools/SHA256SUMS', {name: digest(ROOT / '.tools' / name) for name in sdk_names})
    # The build adds notices directly to APK assets. Preserve those same public
    # upstream LICENSE/NOTICE files in source releases without copying binaries.
    for entry in lock['artifacts']:
        archives = [entry['archive']] + list(dict.fromkeys(entry['jars']))
        for index, relative in enumerate(dict.fromkeys(archives)):
            with zipfile.ZipFile(MATERIAL / relative) as archive:
                for info in archive.infolist():
                    basename = PurePosixPath(info.filename).name.lower()
                    if info.is_dir() or not any(word in basename for word in ('license', 'notice', 'copying')):
                        continue
                    if FORBIDDEN.intersection(suffix.lower() for suffix in PurePosixPath(basename).suffixes):
                        continue
                    if info.file_size > 2 * 1024 * 1024:
                        raise RuntimeError('Oversized upstream license/notice')
                    name = ('licenses/dependencies/' + entry['coordinate'].replace(':', '-')
                            + '/' + str(index) + '/' + info.filename)
                    check_name(name)
                    entries[name] = archive.read(info)
    return entries


def package_source(output, include_report):
    entries = source_entries(include_report)
    dependencies = dependency_entries()
    # Always regenerate notices from this verified lock instead of retaining a
    # potentially stale project copy from an earlier dependency closure.
    entries.update(dependencies)
    if 'licenses/Apache-2.0.txt' not in entries:
        apache = next((data for name, data in entries.items() if name.startswith('licenses/')
                       and b'Apache License' in data and b'Version 2.0, January 2004' in data
                       and b'END OF TERMS AND CONDITIONS' in data), None)
        if apache is None:
            raise RuntimeError('Missing complete Apache-2.0 license')
        entries['licenses/Apache-2.0.txt'] = apache
    for name in entries:
        check_name(name)
    # Validate everything before creating an archive, then publish it atomically.
    DIST.mkdir(parents=True, exist_ok=True)
    temporary = output.with_name(output.name + '.partial')
    try:
        with zipfile.ZipFile(temporary, 'w', zipfile.ZIP_DEFLATED) as archive:
            for name, data in sorted(entries.items()):
                archive.writestr('friendhar/' + name, data)
        with zipfile.ZipFile(temporary) as archive:
            names = archive.namelist()
            if (archive.testzip() is not None or len(names) != len(set(names))
                    or set(names) != {'friendhar/' + name for name in entries}):
                raise RuntimeError('Source archive privacy/integrity audit failed')
        temporary.replace(output)
    finally:
        if temporary.exists():
            temporary.unlink()


def validate_manifest():
    android = '{http://schemas.android.com/apk/res/android}'
    manifest = ET.fromstring((ROOT / 'AndroidManifest.xml').read_bytes())
    if (manifest.get('package') != 'app.offline.friendhar'
            or manifest.get(android + 'versionCode') != VERSION_CODE
            or manifest.get(android + 'versionName') != VERSION
            or any(node.tag.rsplit('}', 1)[-1].startswith('uses-permission') for node in manifest)):
        raise RuntimeError('Unexpected release identity/version/permissions in manifest')


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--publish-to', type=Path, help='Optional output directory; never overwrites existing user files')
    parser.add_argument('--source-only', action='store_true',
                        help='Audit a source preview without requiring APK or a finished report; never publishes')
    args = parser.parse_args()
    if args.source_only and args.publish_to:
        parser.error('--source-only cannot be published')
    validate_manifest()
    if args.source_only:
        package_source(PREVIEW, include_report=False)
        print(PREVIEW.name, PREVIEW.stat().st_size, 'bytes; preview only, rerun after final build/report')
        return
    if not APK.is_file():
        raise RuntimeError('Build APK first')
    report_text = REPORT.read_text(encoding='utf-8')
    if (VERSION not in report_text.splitlines()[0] or APK.name not in report_text
            or digest(APK) not in report_text or '待生成安装包后更新' in report_text):
        raise RuntimeError('Finish and verify the current release build report before packaging')
    package_source(SOURCE, include_report=True)
    report_copy = DIST / (PREFIX + '-acceptance.md')
    shutil.copyfile(REPORT, report_copy)
    deliverables = [APK, SOURCE, report_copy]
    checksums = DIST / (PREFIX + '-SHA256SUMS.txt')
    checksums.write_text(''.join(digest(p) + '  ' + p.name + '\n' for p in deliverables), encoding='utf-8')
    deliverables.append(checksums)
    if args.publish_to:
        target = args.publish_to.resolve()
        if str(target) != '/sdcard/Download/DSH-Go':
            raise RuntimeError('Only the explicitly documented deliverables directory is allowed')
        target.mkdir(parents=True, exist_ok=True)
        for file in deliverables:
            destination = target / file.name
            if destination.exists() and (not destination.is_file() or digest(file) != digest(destination)):
                raise RuntimeError('Refusing to overwrite existing user file: ' + file.name)
        for file in deliverables:
            destination = target / file.name
            if not destination.exists():
                shutil.copyfile(file, destination)
            if digest(file) != digest(destination):
                raise RuntimeError('Published copy checksum mismatch: ' + file.name)
            print(destination.name, destination.stat().st_size, 'bytes', flush=True)
    else:
        for file in deliverables:
            print(file.name, file.stat().st_size, 'bytes')


if __name__ == '__main__':
    main()
