#!/usr/bin/env python3
"""Prepare the real Google Material 1.12.0 + AndroidX JVM dependency closure.

Run after prepare_sdk.py. Uses only Python's standard library; no Gradle,
Maven executable, host SDK, signing material or user captures are downloaded.
Only Google Maven and Maven Central are consulted. POMs and binaries are
verified against repository checksums and the resulting SHA-256 lock makes
subsequent preparation/builds offline and detects modified cached inputs.

This is deliberately a restricted Maven resolver for this pinned release,
not a general Gradle replacement: fixed releases, POM parents/properties,
dependencyManagement/BOM imports, compile/runtime scopes and exclusions are
supported. Unsupported classifiers/ranges/native AARs fail closed.

Usage:
  python3 tools/prepare_material.py
  python3 tools/prepare_material.py --verify-only
  python3 tools/prepare_material.py --check-aapt2 [--aapt2 /path/to/aapt2]

A modern native host aapt2 (including XML macro support) is required by
build.py. Set AAPT2 or use .tools/aapt2; otherwise PATH is searched. This script
never downloads or executes an arbitrary host binary. Library manifests are
inspected, NOT merged: the app's explicit zero-permission manifest is the only
manifest used by the APK build. Optional AndroidX Startup/EmojiCompat providers
are therefore not installed automatically.
"""
from pathlib import Path, PurePosixPath
import argparse
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import urllib.error
import urllib.request
import xml.etree.ElementTree as ET
import zipfile

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / '.tools' / 'material'
LOCK = BASE / 'lock.json'
ROOT_COORDINATE = 'com.google.android.material:material:1.12.0'
SCHEMA = 2
GOOGLE = 'https://dl.google.com/dl/android/maven2/'
CENTRAL = 'https://repo.maven.apache.org/maven2/'
# The release's official build imports kotlin-bom:1.8.22. Maven POM runtime
# closure selection does not otherwise propagate a root platform's constraints.
KOTLIN_PINS = {('org.jetbrains.kotlin', name): '1.8.22' for name in (
    'kotlin-stdlib', 'kotlin-stdlib-common', 'kotlin-stdlib-jdk7', 'kotlin-stdlib-jdk8')}
ANDROID = '{http://schemas.android.com/apk/res/android}'
NAME = re.compile(r'^[A-Za-z0-9_.-]+$')
PACKAGE = re.compile(r'^[A-Za-z_]\w*(?:\.[A-Za-z_]\w*)+$')


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def atomic_write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    temporary = path.with_name(path.name + '.partial')
    temporary.write_bytes(data)
    temporary.replace(path)


def fetch(url, optional=False):
    error = None
    for attempt in range(3):
        try:
            request = urllib.request.Request(url, headers={'User-Agent': 'FriendHAR-Build/1.1.0'})
            with urllib.request.urlopen(request, timeout=90) as response:
                # Redirects may remain within the two official repositories only.
                if not any(response.geturl().startswith(repo) for repo in (GOOGLE, CENTRAL)):
                    raise RuntimeError('Unexpected repository redirect: ' + response.geturl())
                data = response.read(96 * 1024 * 1024 + 1)
                if len(data) > 96 * 1024 * 1024:
                    raise RuntimeError('Build dependency exceeds download limit')
                return data
        except urllib.error.HTTPError as exc:
            if exc.code == 404:
                if optional:
                    return None
                raise RuntimeError('Dependency missing from official repository: ' + url) from exc
            error = exc
        except (OSError, urllib.error.URLError) as exc:
            error = exc
        print('Download retry', attempt + 1, url.rsplit('/', 1)[-1], flush=True)
    raise RuntimeError('Cannot download official dependency: ' + url) from error


class Resolver:
    def __init__(self):
        self.models = {}
        self.loading = set()
        self.records = {}

    def artifact(self, coordinate, extension):
        group, artifact, version = coordinate
        if not all(NAME.fullmatch(part) for part in coordinate):
            raise RuntimeError('Unsafe or dynamic Maven coordinate: ' + ':'.join(coordinate))
        relative = '/'.join((group.replace('.', '/'), artifact, version, artifact + '-' + version + '.' + extension))
        repository = GOOGLE if group.startswith(('androidx.', 'com.google.android.material', 'com.android.')) else CENTRAL
        url = repository + relative
        path = BASE / 'maven' / relative
        local_checksum = path.with_name(path.name + '.verified-sha256')
        if path.is_file() and local_checksum.is_file():
            data = path.read_bytes()
            if sha256(data) != local_checksum.read_text(encoding='ascii').strip():
                raise RuntimeError('Modified cached Maven dependency: ' + relative)
        else:
            expected = None
            for algorithm in ('sha256', 'sha1'):
                content = fetch(url + '.' + algorithm, optional=True)
                if content is None:
                    continue
                match = re.search(rb'\b([0-9a-fA-F]{' + str(hashlib.new(algorithm).digest_size * 2).encode('ascii') + rb'})\b', content)
                if not match:
                    raise RuntimeError('Invalid repository checksum for ' + url)
                expected = match.group(1).decode('ascii').lower()
                break
            if expected is None:
                raise RuntimeError('Repository publishes no supported checksum: ' + url)
            data = fetch(url)
            if hashlib.new(algorithm, data).hexdigest() != expected:
                raise RuntimeError('Repository checksum mismatch: ' + url)
            atomic_write(path, data)
            atomic_write(local_checksum, (sha256(data) + '\n').encode('ascii'))
        self.records[path.relative_to(BASE).as_posix()] = {
            'path': path.relative_to(BASE).as_posix(), 'sha256': sha256(data), 'url': url}
        return path

    @staticmethod
    def plain_tree(path):
        try:
            tree = ET.fromstring(path.read_bytes())
        except ET.ParseError as exc:
            raise RuntimeError('Invalid XML dependency: ' + str(path)) from exc
        for node in tree.iter():
            node.tag = node.tag.rsplit('}', 1)[-1]
        return tree

    def model(self, coordinate):
        if coordinate in self.models:
            return self.models[coordinate]
        if coordinate in self.loading:
            raise RuntimeError('Cyclic POM parent/BOM: ' + ':'.join(coordinate))
        self.loading.add(coordinate)
        tree = self.plain_tree(self.artifact(coordinate, 'pom'))
        parent_node = tree.find('parent')
        parent = None
        if parent_node is not None:
            parent_coordinate = tuple((parent_node.findtext(tag) or '').strip() for tag in ('groupId', 'artifactId', 'version'))
            if any('${' in part for part in parent_coordinate):
                raise RuntimeError('Property-based parent coordinates are unsupported')
            parent = self.model(parent_coordinate)
        properties = dict(parent['properties']) if parent else {}
        properties.update({node.tag: (node.text or '').strip() for node in tree.findall('properties/*')})
        group, artifact, version = coordinate
        for prefix in ('project.', 'pom.'):
            properties.update({prefix + 'groupId': group, prefix + 'artifactId': artifact, prefix + 'version': version})
            if parent:
                pg, pa, pv = parent['coordinate']
                properties.update({prefix + 'parent.groupId': pg, prefix + 'parent.artifactId': pa, prefix + 'parent.version': pv})

        def expand(value):
            value = value.strip()
            for _ in range(20):
                changed = re.sub(r'\$\{([^}]+)\}', lambda match: properties.get(match.group(1), match.group(0)), value)
                if changed == value:
                    break
                value = changed
            if '${' in value:
                raise RuntimeError('Unresolved POM property in ' + ':'.join(coordinate) + ': ' + value)
            return value

        # Maven parents may themselves contain expressions resolved in the child.
        managed = dict(parent['managed']) if parent else {}
        managed_nodes = tree.findall('dependencyManagement/dependencies/dependency')
        # Imported BOMs supply defaults; explicitly declared entries take priority.
        for node in managed_nodes:
            if node.findtext('scope') == 'import':
                if node.findtext('type', 'jar') != 'pom':
                    raise RuntimeError('Non-POM imported dependency')
                bom = tuple(expand(node.findtext(tag, '')) for tag in ('groupId', 'artifactId', 'version'))
                for key, entry in self.model(bom)['managed'].items():
                    managed.setdefault(key, entry)
        for node in managed_nodes:
            if node.findtext('scope') == 'import':
                continue
            key = tuple(expand(node.findtext(tag, '')) for tag in ('groupId', 'artifactId'))
            managed[key] = {'version': expand(node.findtext('version', '')),
                            'type': expand(node.findtext('type', 'jar'))}
        dependencies = {tuple(dep['coordinate'][:2]): dep for dep in parent['dependencies']} if parent else {}
        for node in tree.findall('dependencies/dependency'):
            if node.findtext('optional', 'false').strip().lower() == 'true':
                continue
            if node.findtext('scope', 'compile').strip() not in ('compile', 'runtime'):
                continue
            if node.findtext('classifier', '').strip():
                raise RuntimeError('Unsupported dependency classifier in ' + ':'.join(coordinate))
            key = tuple(expand(node.findtext(tag, '')) for tag in ('groupId', 'artifactId'))
            defaults = managed.get(key, {})
            dependency_version = expand(node.findtext('version', defaults.get('version', '')))
            if not dependency_version:
                raise RuntimeError('Dependency without a fixed version: ' + ':'.join(key))
            kind = expand(node.findtext('type', defaults.get('type', 'jar')))
            if kind not in ('jar', 'aar', 'pom'):
                raise RuntimeError('Unsupported dependency type: ' + kind)
            excluded = [tuple(expand(ex.findtext(tag, '')) for tag in ('groupId', 'artifactId'))
                        for ex in node.findall('exclusions/exclusion')]
            dependencies[key] = {'coordinate': key + (dependency_version,), 'type': kind, 'excluded': excluded}
        model = {'coordinate': coordinate, 'properties': properties, 'managed': managed,
                 'dependencies': list(dependencies.values()),
                 'packaging': expand(tree.findtext('packaging', 'jar'))}
        self.models[coordinate] = model
        self.loading.remove(coordinate)
        return model


def version_key(version):
    # This release's graph is numeric stable versions only; fail rather than
    # guessing Maven qualifier ordering or resolving mutable latest metadata.
    if not re.fullmatch(r'\d+(?:\.\d+)*', version):
        raise RuntimeError('Only fixed numeric release versions are supported: ' + version)
    return tuple(int(part) for part in version.split('.'))


def required_version(spec):
    if spec.startswith('[') and spec.endswith(']') and ',' not in spec:
        spec = spec[1:-1]
    elif any(char in spec for char in '[],()+'):
        raise RuntimeError('Unpinned dependency version range: ' + spec)
    version_key(spec)
    return spec


def excluded(key, exclusions):
    return any((group == '*' or group == key[0]) and (artifact == '*' or artifact == key[1])
               for group, artifact in exclusions)


def resolve(resolver):
    root = tuple(ROOT_COORDINATE.split(':'))
    selected = {root[:2]: root[2]}
    # Recompute reachable edges every round, removing dependencies only present
    # in superseded versions. This avoids accidentally shipping two JVM variants.
    for _ in range(32):
        requests = {root[:2]: [root[2]]}
        constraints = {}
        edges = {}
        seen = set()

        def visit(coordinate, exclusions=()):
            key = coordinate[:2]
            request_version = required_version(coordinate[2])
            requests.setdefault(key, []).append(request_version)
            chosen = selected.get(key, KOTLIN_PINS.get(key, request_version))
            state = (key, chosen, tuple(sorted(exclusions)))
            if state in seen:
                return
            seen.add(state)
            model = resolver.model(key + (chosen,))
            # AndroidX publishes Gradle family-alignment constraints in POM
            # dependencyManagement. Apply them only to already reachable modules;
            # importing a BOM must never pull every BOM member into the APK.
            for managed_key, managed_entry in model['managed'].items():
                if managed_entry.get('version'):
                    constraints.setdefault(managed_key, []).append(managed_entry['version'])
            edges.setdefault(key, set())
            for dependency in model['dependencies']:
                child = dependency['coordinate']
                if excluded(child[:2], exclusions):
                    continue
                edges[key].add(child[:2])
                visit(child, tuple(sorted(set(exclusions) | set(dependency['excluded']))))
        visit(root)
        updated = {}
        for key, versions in requests.items():
            versions = versions + [required_version(value) for value in constraints.get(key, ())]
            chosen = max(versions, key=version_key)
            if key in KOTLIN_PINS:
                pin = KOTLIN_PINS[key]
                if version_key(chosen) > version_key(pin):
                    raise RuntimeError('Pinned Kotlin BOM is older than dependency requirement')
                chosen = pin
            updated[key] = chosen
        if updated == selected:
            break
        selected = updated
    else:
        raise RuntimeError('Dependency resolution did not converge')
    ordered = []
    visiting, visited = set(), set()

    def topo(key):
        if key in visited:
            return
        if key in visiting:
            # Kotlin's published POMs may contain benign cycles. Each selected
            # artifact is still emitted exactly once; resources have no cycles.
            return
        visiting.add(key)
        for child in sorted(edges.get(key, ())):
            topo(child)
        visiting.remove(key)
        visited.add(key)
        ordered.append(key + (selected[key],))
    topo(root[:2])
    return ordered


def inspect_aar(source, destination):
    files, jars, package, permissions, components = [], [], None, [], []
    symbols = None
    resource_dir = None
    assets = None
    with zipfile.ZipFile(source) as archive:
        if sum(info.file_size for info in archive.infolist()) > 192 * 1024 * 1024:
            raise RuntimeError('AAR expands beyond allowed size: ' + source.name)
        for info in archive.infolist():
            name = info.filename
            parts = PurePosixPath(name).parts
            if name.startswith('/') or '..' in parts or '\\' in name or ((info.external_attr >> 16) & 0o170000) == 0o120000:
                raise RuntimeError('Unsafe AAR member: ' + name)
            if name.startswith(('jni/', 'prefab/')) and not info.is_dir():
                raise RuntimeError('Unexpected native dependency in portable app: ' + source.name)
            wanted = name in ('AndroidManifest.xml', 'R.txt', 'classes.jar', 'proguard.txt') or name.startswith(('res/', 'assets/')) or (name.startswith('libs/') and name.endswith('.jar'))
            if info.is_dir() or not wanted:
                continue
            path = destination.joinpath(*parts)
            data = archive.read(info)
            atomic_write(path, data)
            files.append({'path': path.relative_to(BASE).as_posix(), 'sha256': sha256(data)})
            if name == 'classes.jar' or (name.startswith('libs/') and name.endswith('.jar')):
                jars.append(path.relative_to(BASE).as_posix())
            elif name == 'R.txt':
                symbols = path.relative_to(BASE).as_posix()
            elif name.startswith('res/'):
                resource_dir = (destination / 'res').relative_to(BASE).as_posix()
            elif name.startswith('assets/'):
                assets = (destination / 'assets').relative_to(BASE).as_posix()
            elif name == 'AndroidManifest.xml':
                try:
                    manifest = ET.fromstring(data)
                except ET.ParseError as exc:
                    raise RuntimeError('AAR manifest is not plain XML: ' + source.name) from exc
                package = manifest.get('package')
                if package and not PACKAGE.fullmatch(package):
                    raise RuntimeError('Invalid AAR Java package: ' + str(package))
                sdk = manifest.find('uses-sdk')
                if sdk is not None:
                    minimum = sdk.get(ANDROID + 'minSdkVersion', '1')
                    if not minimum.isdigit() or int(minimum) > 26:
                        raise RuntimeError('Dependency requires newer Android than API 26: ' + source.name)
                permissions = [node.get(ANDROID + 'name', '') for node in manifest
                               if node.tag.startswith('uses-permission')]
                application = manifest.find('application')
                if application is not None:
                    components = [node.tag + ':' + node.get(ANDROID + 'name', '') for node in application]
    if resource_dir and (not package or not symbols):
        raise RuntimeError('Resource AAR has no package/R.txt: ' + source.name)
    return {'jars': jars, 'package': package, 'symbols': symbols, 'res': resource_dir,
            'assets': assets, 'files': files, 'omitted_permissions': permissions,
            'omitted_manifest_components': components}


def prepare():
    resolver = Resolver()
    coordinates = resolve(resolver)
    artifacts = []
    for coordinate in coordinates:
        model = resolver.model(coordinate)
        kind = model['packaging']
        if kind == 'pom':
            continue
        if kind not in ('aar', 'jar'):
            raise RuntimeError('Unsupported published packaging: ' + kind)
        source = resolver.artifact(coordinate, kind)
        entry = {'coordinate': ':'.join(coordinate), 'kind': kind,
                 'archive': source.relative_to(BASE).as_posix(), 'sha256': sha256(source.read_bytes())}
        if kind == 'aar':
            destination = BASE / 'unpacked' / coordinate[0] / coordinate[1] / coordinate[2]
            entry.update(inspect_aar(source, destination))
        else:
            with zipfile.ZipFile(source) as archive:
                if archive.testzip() is not None:
                    raise RuntimeError('Corrupt dependency jar: ' + source.name)
            entry.update({'jars': [source.relative_to(BASE).as_posix()], 'files': []})
        artifacts.append(entry)
        print('Prepared', entry['coordinate'], kind, flush=True)
    lock = {'schema': SCHEMA, 'root': ROOT_COORDINATE, 'repositories': [GOOGLE, CENTRAL],
            'resolution': [':'.join(value) for value in coordinates], 'artifacts': artifacts,
            'metadata': sorted(resolver.records.values(), key=lambda value: value['path']),
            'manifest_policy': 'app-only; no dependency manifest merging; no permissions added'}
    # Write the lock last so an interrupted preparation is never considered ready.
    atomic_write(LOCK, (json.dumps(lock, ensure_ascii=False, indent=2, sort_keys=True) + '\n').encode('utf-8'))
    sums = {}
    for record in lock['metadata']:
        sums[record['path']] = record['sha256']
    sums['lock.json'] = sha256(LOCK.read_bytes())
    atomic_write(BASE / 'SHA256SUMS', ''.join(sums[path] + '  ' + path + '\n' for path in sorted(sums)).encode('ascii'))
    return verify_lock()


def checked_path(relative):
    if not isinstance(relative, str) or PurePosixPath(relative).is_absolute() or '..' in PurePosixPath(relative).parts:
        raise RuntimeError('Invalid path in Material dependency lock')
    path = BASE / relative
    if BASE.resolve() not in path.resolve().parents:
        raise RuntimeError('Dependency path escapes cache')
    return path


def verify_lock():
    if not LOCK.is_file():
        raise RuntimeError('Run python3 tools/prepare_material.py to prepare Material dependencies')
    try:
        lock = json.loads(LOCK.read_text(encoding='utf-8'))
    except (ValueError, OSError) as exc:
        raise RuntimeError('Unreadable Material lock; inspect .tools/material before preparing again') from exc
    if lock.get('schema') != SCHEMA or lock.get('root') != ROOT_COORDINATE:
        raise RuntimeError('Material lock does not match pinned build configuration; run tools/prepare_material.py --refresh-lock')
    records = list(lock['metadata'])
    for entry in lock['artifacts']:
        records.append({'path': entry['archive'], 'sha256': entry['sha256']})
        records.extend(entry['files'])
        for field in ('res', 'assets', 'symbols'):
            if entry.get(field):
                checked_path(entry[field])
        for jar in entry['jars']:
            checked_path(jar)
    for record in records:
        path = checked_path(record['path'])
        if not path.is_file() or sha256(path.read_bytes()) != record['sha256']:
            raise RuntimeError('Missing/modified locked dependency: ' + record['path'])
    required = {
        'com/google/android/material/button/MaterialButton.class',
        'com/google/android/material/card/MaterialCardView.class',
        'com/google/android/material/textfield/TextInputLayout.class',
        'com/google/android/material/snackbar/Snackbar.class',
        'com/google/android/material/navigation/NavigationBarView.class',
        'androidx/appcompat/app/AppCompatActivity.class',
        'androidx/lifecycle/Lifecycle.class',
        'androidx/savedstate/SavedStateRegistry.class',
        'kotlin/jvm/internal/Intrinsics.class',
    }
    for entry in lock['artifacts']:
        for jar in entry['jars']:
            with zipfile.ZipFile(checked_path(jar)) as archive:
                required.difference_update(archive.namelist())
    if required:
        raise RuntimeError('Incomplete Material runtime closure: ' + ', '.join(sorted(required)))
    return lock


def dependency_notices(lock):
    """Describe the exact bundled libraries using their verified official POMs."""
    metadata = {record['path']: record for record in lock['metadata']}
    license_cache = {}

    def licenses_from_pom(relative):
        if relative in license_cache:
            return license_cache[relative]
        if relative not in metadata:
            raise RuntimeError('License POM missing from verified lock: ' + relative)
        tree = Resolver.plain_tree(checked_path(relative))
        licenses = [{'name': node.findtext('name', '').strip(),
                     'url': node.findtext('url', '').strip()}
                    for node in tree.findall('licenses/license')]
        if not licenses:
            parent = tree.find('parent')
            if parent is not None:
                group, artifact, version = tuple((parent.findtext(tag) or '').strip()
                                                 for tag in ('groupId', 'artifactId', 'version'))
                if all(NAME.fullmatch(value) for value in (group, artifact, version)):
                    parent_path = '/'.join(('maven', group.replace('.', '/'), artifact, version,
                                            artifact + '-' + version + '.pom'))
                    licenses = licenses_from_pom(parent_path)
        if not licenses:
            raise RuntimeError('Runtime dependency has no declared license: ' + relative)
        license_cache[relative] = licenses
        return licenses

    lines = ['FriendHAR 1.1.0 - third-party runtime dependency notices',
             '', 'The following official libraries are bundled in this APK.',
             'Apache License 2.0 text is included in Apache-2.0.txt.',
             'Upstream LICENSE/NOTICE entries, where supplied, are in dependencies/.',
             'Material Symbols icon attribution is included separately.', '']
    for entry in lock['artifacts']:
        relative = entry['archive'].rsplit('.', 1)[0] + '.pom'
        artifact_record = metadata.get(entry['archive'])
        if artifact_record is None:
            raise RuntimeError('Artifact source URL missing from verified lock')
        lines.extend([entry['coordinate'], 'Source: ' + artifact_record['url'],
                      'SHA-256: ' + entry['sha256']])
        for license_info in licenses_from_pom(relative):
            lines.append('License: ' + license_info['name'] + ' - ' + license_info['url'])
        lines.append('')
    return '\n'.join(lines) + '\n'


def find_aapt2(configured=None):
    explicit = configured or os.environ.get('AAPT2')
    if explicit:
        candidate = Path(explicit).expanduser()
        if candidate.is_file():
            return str(candidate.resolve())
        located = shutil.which(explicit)
        if located:
            return located
        raise RuntimeError('Configured AAPT2 is missing: ' + explicit)
    local = ROOT / '.tools' / 'aapt2'
    if local.is_file():
        return str(local)
    located = shutil.which('aapt2')
    if located:
        return located
    raise RuntimeError('A modern native host aapt2 is required. Set AAPT2=/path/to/aapt2; no x86 binary is downloaded automatically.')


def check_aapt2(configured=None):
    executable = find_aapt2(configured)
    try:
        version = subprocess.check_output([executable, 'version'], text=True, stderr=subprocess.STDOUT).strip()
        with tempfile.TemporaryDirectory(prefix='friendhar-aapt2-') as temporary:
            temporary = Path(temporary)
            values = temporary / 'res' / 'values'
            values.mkdir(parents=True)
            (values / 'macro.xml').write_text('<resources><macro name="friendhar_macro">#123456</macro><color name="friendhar_probe">@macro/friendhar_macro</color><color name="friendhar_framework34_probe">@android:color/system_background_dark</color><color name="friendhar_framework34_error_probe">@android:color/system_error_dark</color><color name="friendhar_framework34_light_probe">@android:color/system_primary_light</color></resources>', encoding='utf-8')
            compiled = temporary / 'probe.zip'
            result = subprocess.run([executable, 'compile', '--dir', str(temporary / 'res'), '-o', str(compiled)], capture_output=True, text=True)
            if result.returncode:
                raise RuntimeError('Installed aapt2 cannot compile Material3 XML macros. Use a modern ARM64-native aapt2 via AAPT2. Details: ' + (result.stdout + result.stderr).strip()[-3000:])
            (temporary / 'AndroidManifest.xml').write_text('<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="app.offline.friendhar.probe"><uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35"/><application/></manifest>', encoding='utf-8')
            errors = []
            # API 33 is intentionally not a fallback: Material 1.12's values-v34
            # resources refer to framework colors introduced in Android 14.
            for framework in (ROOT / '.tools' / 'android.jar', ROOT / '.tools' / 'android-res34.jar'):
                if not framework.is_file():
                    continue
                result = subprocess.run([executable, 'link', '-I', str(framework), '--manifest', str(temporary / 'AndroidManifest.xml'), '-o', str(temporary / 'probe.apk'), str(compiled)], capture_output=True, text=True)
                if result.returncode == 0:
                    return executable, framework, version
                errors.append(framework.name + ': ' + (result.stdout + result.stderr).strip()[-2000:])
            raise RuntimeError('AAPT2 cannot link Material3 macro/API34 color probe; run python3 tools/prepare_sdk.py to prepare android-res34.jar, or select a newer native AAPT2. ' + ' | '.join(errors))
    except OSError as exc:
        raise RuntimeError('Cannot execute native host AAPT2: ' + executable) from exc


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--verify-only', action='store_true', help='Verify all locked inputs without network access')
    parser.add_argument('--refresh-lock', action='store_true', help='Resolve the same pinned root again, reusing verified Maven cache')
    parser.add_argument('--check-aapt2', action='store_true', help='Also compile/link a Material3 XML macro probe')
    parser.add_argument('--aapt2', help='Native aapt2 executable (or set AAPT2)')
    args = parser.parse_args()
    if args.verify_only and args.refresh_lock:
        parser.error('--verify-only and --refresh-lock cannot be combined')
    if args.verify_only or (LOCK.is_file() and not args.refresh_lock):
        lock = verify_lock()
    else:
        lock = prepare()
    print('MATERIAL READY:', ROOT_COORDINATE, len(lock['artifacts']), 'verified runtime artifacts; builds are offline')
    if args.check_aapt2:
        executable, framework, version = check_aapt2(args.aapt2)
        print('AAPT2 READY:', executable, version, 'framework=' + framework.name)
    else:
        print('Native aapt2 macro/API probe runs during build.py; use --check-aapt2 to check now.')


if __name__ == '__main__':
    try:
        main()
    except (OSError, ValueError, KeyError, zipfile.BadZipFile, RuntimeError, subprocess.CalledProcessError) as error:
        print('MATERIAL PREPARATION FAILED:', error, file=sys.stderr)
        sys.exit(1)
