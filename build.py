#!/usr/bin/env python3
"""Build the signed Android 8+ app with real Material Components, without Gradle.

Prepare SDK jars with tools/prepare_sdk.py and the pinned, checksum-verified
Material/AndroidX closure with tools/prepare_material.py. A modern native host
AAPT2 is required (AAPT2 env, .tools/aapt2, or PATH). The normal build is offline.
Library manifests are never merged; only our explicit permission-free manifest
is packaged. Preserve .build/local-signing.* for compatible app upgrades.
"""
from pathlib import Path
import argparse
import hashlib
import json
import os
import secrets
import shutil
import subprocess
import sys
import zipfile

from tools.prepare_material import checked_path, check_aapt2, dependency_notices, verify_lock
from tools.resource_symbols import parse_symbols, resolve_library_symbols, runtime_r_references

ROOT = Path(__file__).resolve().parent
BUILD = ROOT / '.build'
TOOLS = ROOT / '.tools'
DIST = ROOT / 'dist'
APP_PACKAGE = 'app.offline.friendhar'
APP_VERSION = '1.1.8'
APP_VERSION_CODE = '10'


def command(args, **kwargs):
    print('>', args[0], ' '.join(str(x) for x in args[1:5]), flush=True)
    subprocess.run([str(x) for x in args], check=True, **kwargs)


def java_tool(name):
    configured = os.environ.get('JAVA_HOME')
    if configured and (Path(configured) / 'bin' / name).is_file():
        return str(Path(configured) / 'bin' / name)
    arm = Path('/usr/lib/jvm/java-17-openjdk-arm64/bin') / name
    if arm.is_file():
        return str(arm)
    path = shutil.which(name)
    if not path:
        raise RuntimeError('Missing build tool: ' + name)
    return path


def clean_outputs(directory, suffix):
    directory.mkdir(parents=True, exist_ok=True)
    for file in directory.rglob('*' + suffix):
        resolved = file.resolve()
        if directory.resolve() not in resolved.parents or not file.is_file() or file.is_symlink():
            raise RuntimeError('Unexpected compiler output path')
        file.unlink()


def run_tests(test_har):
    command([sys.executable, '-m', 'unittest', 'discover', '-s', ROOT / 'tests',
             '-p', 'test_resource_symbols.py'])
    test_classes = BUILD / 'tests'
    clean_outputs(test_classes, '.class')
    sources = [ROOT / 'src/app/offline/friendhar/Core.java',
               ROOT / 'src/app/offline/friendhar/SecurityDisplay.java',
               ROOT / 'src/app/offline/friendhar/ImportText.java',
               ROOT / 'src/app/offline/friendhar/ResultText.java',
               ROOT / 'src/app/offline/friendhar/ImportFingerprint.java',
               ROOT / 'src/app/offline/friendhar/ImportStatus.java',
               ROOT / 'tests/ImportFingerprintTest.java',
               ROOT / 'tests/ImportStatusTest.java',
               ROOT / 'tests/PolicyTest.java',
               ROOT / 'tests/CoreTest.java', ROOT / 'tests/OfflineTest.java']
    history_test = ROOT / 'tests/HistoryStoreTest.java'
    if history_test.is_file():
        history_source = ROOT / 'src/app/offline/friendhar/HistoryStore.java'
        if not history_source.is_file():
            raise RuntimeError('HistoryStoreTest exists without HistoryStore.java')
        sources.extend([history_source, history_test])
        # Give the optional new suite the same socket-denying environment as
        # OfflineTest, without modifying the source test harness.
        runner = BUILD / 'test-generated' / 'HistoryStoreOfflineTest.java'
        runner.parent.mkdir(parents=True, exist_ok=True)
        runner.write_text('''import java.net.SocketPermission;
import java.security.Permission;
@SuppressWarnings("removal")
public final class HistoryStoreOfflineTest {
    public static void main(String[] args) throws Exception {
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission p) {
                if (p instanceof SocketPermission) throw new SecurityException("Network disabled");
            }
            @Override public void checkPermission(Permission p, Object c) { checkPermission(p); }
        });
        HistoryStoreTest.main(args);
        System.out.println("OFFLINE PASS: HistoryStoreTest ran with SocketPermission denied.");
    }
}
''', encoding='utf-8')
        sources.append(runner)
    command([java_tool('javac'), '--release', '8', '-encoding', 'UTF-8', '-d', test_classes] + sources)
    java = [java_tool('java'), '-Xmx384m', '-Djava.security.manager=allow', '-cp', test_classes]
    test_args = java + ['OfflineTest']
    if test_har:
        test_args.append(test_har.resolve())
    command(test_args)
    if history_test.is_file():
        command(java + ['HistoryStoreOfflineTest'])


def write_library_r(lock, generated, linked_symbols):
    """Use final sorted styleable arrays and their corresponding final indices.

    Old transitive R.txt fields may be absent after dependency version selection.
    Audit exact Fieldrefs across ALL jars before omitting any such field; never
    fabricate an ID or silently discard a runtime reference. AndroidX/Material
    styleable indices are read with getstatic, so copying original R.txt index
    values while using linked IDs would select the wrong attributes.
    """
    merged = parse_symbols(linked_symbols)
    libraries = []
    for entry in lock['artifacts']:
        if not entry.get('symbols') or not entry.get('package'):
            continue
        package = entry['package']
        if package == APP_PACKAGE:
            raise RuntimeError('Dependency unexpectedly uses the application resource package')
        libraries.append((package, parse_symbols(checked_path(entry['symbols']))))
    references, audit = runtime_r_references(dependency_jars(lock))
    package_symbols, resolution = resolve_library_symbols(libraries, merged, references)
    audit.update(resolution)
    (BUILD / 'resource-audit.json').write_text(json.dumps(audit, indent=2, sort_keys=True) + '\n', encoding='utf-8')
    print('R field audit:', json.dumps(audit, sort_keys=True), flush=True)
    for package, symbols in sorted(package_symbols.items()):
        grouped = {}
        for (resource_type, name), (java_type, value) in symbols.items():
            grouped.setdefault(resource_type, []).append('        public static final ' + java_type + ' ' + name + ' = ' + value + ';')
        lines = ['package ' + package + ';', 'public final class R {', '    private R() {}']
        for resource_type, fields in sorted(grouped.items()):
            lines.extend(['    public static final class ' + resource_type + ' {'] + sorted(fields) + ['    }'])
        lines.append('}')
        destination = generated.joinpath(*package.split('.')) / 'R.java'
        destination.parent.mkdir(parents=True, exist_ok=True)
        destination.write_text('\n'.join(lines) + '\n', encoding='utf-8')
    return len(package_symbols)


def compile_resources(lock, generated, aapt2, framework):
    compiled_dir = BUILD / 'compiled-resources'
    compiled_dir.mkdir(exist_ok=True)
    compiled = []
    packages = set()
    for index, entry in enumerate(lock['artifacts']):
        if not entry.get('res'):
            continue
        destination = compiled_dir / ('dependency-' + str(index) + '.zip')
        command([aapt2, 'compile', '--dir', checked_path(entry['res']), '-o', destination])
        compiled.append(destination)
        packages.add(entry['package'])
    app_resources = compiled_dir / 'application.zip'
    command([aapt2, 'compile', '--dir', ROOT / 'res', '-o', app_resources])
    compiled.append(app_resources)
    resources = BUILD / 'resources.apk'
    symbols = BUILD / 'linked-R.txt'
    link = [aapt2, 'link', '-o', resources, '-I', framework,
            '--manifest', ROOT / 'AndroidManifest.xml', '--java', generated,
            '--custom-package', APP_PACKAGE, '--auto-add-overlay',
            '--min-sdk-version', '26', '--target-sdk-version', '35',
            '--version-code', APP_VERSION_CODE, '--version-name', APP_VERSION,
            '--output-text-symbols', symbols]
    if packages:
        link.extend(['--extra-packages', ':'.join(sorted(packages))])
    # Dependencies come first, app resources last: existing app overrides win.
    for archive in compiled:
        link.extend(['-R', archive])
    command(link)
    count = write_library_r(lock, generated, symbols)
    print('Generated', count, 'library R namespaces with audited final styleable arrays/indices', flush=True)
    return resources


def dependency_jars(lock):
    return [checked_path(jar) for entry in lock['artifacts'] for jar in entry['jars']]


def audit_class_duplicates(jars):
    seen = set()
    required = {
        'com/google/android/material/button/MaterialButton.class',
        'com/google/android/material/card/MaterialCardView.class',
        'com/google/android/material/textfield/TextInputLayout.class',
        'com/google/android/material/snackbar/Snackbar.class',
        'com/google/android/material/navigation/NavigationBarView.class',
    }
    for jar in jars:
        with zipfile.ZipFile(jar) as archive:
            for name in archive.namelist():
                if not name.endswith('.class') or name.endswith('module-info.class') or name.startswith('META-INF/versions/'):
                    continue
                if name in seen:
                    raise RuntimeError('Duplicate runtime class: ' + name)
                seen.add(name)
                required.discard(name)
    if required:
        raise RuntimeError('Official Material class missing: ' + ', '.join(sorted(required)))


def valid_zip_path(name):
    return not (name.startswith('/') or '\\' in name or '..' in Path(name).parts)


def add_license_assets(resources, jars, lock):
    license_directory = ROOT / 'licenses'
    if not license_directory.is_dir():
        raise RuntimeError('Missing project licenses directory')
    apache = None
    for file in sorted(license_directory.rglob('*')):
        if not file.is_file():
            continue
        if file.is_symlink() or license_directory.resolve() not in file.resolve().parents:
            raise RuntimeError('Unexpected license asset path')
        data = file.read_bytes()
        if len(data) > 2 * 1024 * 1024:
            raise RuntimeError('License asset is unexpectedly large')
        name = 'assets/licenses/' + file.relative_to(license_directory).as_posix()
        resources[name] = data
        text = data.decode('utf-8', errors='replace')
        if apache is None and 'Apache License' in text and 'Version 2.0, January 2004' in text and 'END OF TERMS AND CONDITIONS' in text:
            apache = data
    if apache is None:
        raise RuntimeError('Include the complete Apache-2.0 license in licenses/ before packaging Material/AndroidX/Kotlin')
    resources['assets/licenses/Apache-2.0.txt'] = apache
    resources['assets/licenses/DEPENDENCIES.txt'] = dependency_notices(lock).encode('utf-8')
    # Preserve any additional upstream attribution verbatim, from the actual
    # checksum-verified archives rather than an assumed common license alone.
    archives = [(entry['coordinate'], checked_path(entry['archive'])) for entry in lock['artifacts']]
    archives.extend(('runtime-jar-' + str(index), jar) for index, jar in enumerate(jars))
    for identity, source in archives:
        with zipfile.ZipFile(source) as archive:
            for info in archive.infolist():
                name = info.filename
                basename = Path(name).name.lower()
                is_notice = any(token in basename for token in ('license', 'notice', 'copying'))
                if info.is_dir() or not is_notice or not valid_zip_path(name):
                    continue
                if info.file_size > 2 * 1024 * 1024:
                    raise RuntimeError('Oversized upstream license/notice')
                # Avoid putting a nested binary into assets merely because its
                # package name contains the word "license".
                if basename.endswith(('.class', '.jar', '.aar', '.dex')):
                    continue
                destination = 'assets/licenses/dependencies/' + identity.replace(':', '-') + '/' + name
                resources[destination] = archive.read(info)


def append_runtime_files(apk, jars, lock):
    # Kotlin/coroutines need real Java resources (including service descriptors).
    # D8 only emits dex; omitting these resources can break runtime discovery.
    resources = {}
    services = {}
    for index, jar in enumerate(jars):
        with zipfile.ZipFile(jar) as archive:
            for info in archive.infolist():
                name = info.filename
                if info.is_dir() or name.endswith('.class') or name.startswith('META-INF/versions/'):
                    continue
                if not valid_zip_path(name):
                    raise RuntimeError('Unsafe jar member: ' + name)
                upper = name.upper()
                if upper == 'META-INF/MANIFEST.MF' or upper.endswith(('.SF', '.RSA', '.DSA', '.EC')) or upper.startswith('META-INF/SIG-'):
                    continue
                if name.endswith(('.har', '.p12', '.pass', '.keystore')):
                    raise RuntimeError('Unexpected private-looking dependency resource')
                data = archive.read(info)
                if name.startswith('META-INF/services/'):
                    providers = services.setdefault(name, [])
                    for line in data.decode('utf-8').splitlines():
                        provider = line.partition('#')[0].strip()
                        if provider and provider not in providers:
                            providers.append(provider)
                    continue
                if name in resources and resources[name] != data:
                    if name.startswith('META-INF/'):
                        name = 'META-INF/dependency-notices/' + str(index) + '/' + name[len('META-INF/'):]
                    else:
                        raise RuntimeError('Conflicting Java runtime resource: ' + name)
                resources[name] = data
    resources.update({name: ('\n'.join(providers) + '\n').encode('utf-8') for name, providers in services.items()})
    for entry in lock['artifacts']:
        if entry.get('assets'):
            directory = checked_path(entry['assets'])
            for file in sorted(directory.rglob('*')):
                if file.is_file():
                    name = 'assets/' + file.relative_to(directory).as_posix()
                    data = file.read_bytes()
                    if name in resources and resources[name] != data:
                        raise RuntimeError('Conflicting dependency asset: ' + name)
                    resources[name] = data
    app_assets = ROOT / 'assets'
    if app_assets.is_dir():
        for file in sorted(app_assets.rglob('*')):
            if file.is_file():
                resources['assets/' + file.relative_to(app_assets).as_posix()] = file.read_bytes()
    add_license_assets(resources, jars, lock)
    with zipfile.ZipFile(apk, 'a', zipfile.ZIP_DEFLATED) as output:
        existing = set(output.namelist())
        for name, data in sorted(resources.items()):
            if name in existing:
                raise RuntimeError('Runtime file conflicts with linked APK: ' + name)
            output.writestr(name, data)
        for file in sorted((BUILD / 'dex').glob('*.dex')):
            output.write(file, file.name)


def sign_and_audit(unsigned, aapt2):
    aligned = BUILD / 'aligned.apk'
    command(['zipalign', '-p', '-f', '4', unsigned, aligned])
    key = BUILD / 'local-signing.p12'
    password = BUILD / 'local-signing.pass'
    if not key.exists():
        if password.exists():
            raise RuntimeError('Signing password exists without key; inspect .build before generating a new key')
        password.write_text(secrets.token_hex(24) + '\n', encoding='ascii')
        password.chmod(0o600)
        command([java_tool('keytool'), '-genkeypair', '-keystore', key, '-storetype', 'PKCS12',
                 '-storepass:file', password, '-alias', 'friendhar', '-keyalg', 'RSA', '-keysize', '2048',
                 '-validity', '10000', '-dname', 'CN=Friend HAR Offline,OU=Local Build,O=Offline Tools,C=CN'])
        key.chmod(0o600)
    if not password.exists():
        raise RuntimeError('Signing password file missing; preserve original key to maintain app upgrades')
    apk = DIST / ('FriendHAR-Offline-' + APP_VERSION + '.apk')
    env = dict(os.environ)
    env['JAVA_HOME'] = str(Path(java_tool('java')).resolve().parent.parent)
    command(['apksigner', 'sign', '--ks', key, '--ks-pass', 'file:' + str(password),
             '--ks-key-alias', 'friendhar', '--v1-signing-enabled', 'true', '--v2-signing-enabled', 'true',
             '--v3-signing-enabled', 'true', '--out', apk, aligned], env=env)
    command(['apksigner', 'verify', '--verbose', apk], env=env)
    command(['zipalign', '-c', '4', apk])
    badging = subprocess.check_output([aapt2, 'dump', 'badging', str(apk)], text=True)
    if ("package: name='" + APP_PACKAGE + "'") not in badging or ("versionCode='" + APP_VERSION_CODE + "'") not in badging or ("versionName='" + APP_VERSION + "'") not in badging:
        raise RuntimeError('Unexpected app identity/version')
    if "sdkVersion:'26'" not in badging:
        raise RuntimeError('Unexpected minimum Android version')
    permissions = subprocess.check_output([aapt2, 'dump', 'permissions', str(apk)], text=True)
    if 'uses-permission:' in permissions or 'uses-permission-sdk-' in permissions:
        raise RuntimeError('Standalone offline app unexpectedly requests permissions')
    with zipfile.ZipFile(apk) as archive:
        names = archive.namelist()
        if archive.testzip() is not None or len(names) != len(set(names)):
            raise RuntimeError('APK ZIP integrity/duplicate-entry audit failed')
        if 'classes.dex' not in names or any(n.lower().endswith(('.har', '.keystore', '.p12', '.pass')) for n in names):
            raise RuntimeError('APK contents privacy audit failed')
        if any(name.startswith('lib/') and name.endswith('.so') for name in names):
            raise RuntimeError('Unexpected native library in architecture-independent APK')
        for notice in ('assets/licenses/Apache-2.0.txt', 'assets/licenses/DEPENDENCIES.txt'):
            if notice not in names:
                raise RuntimeError('Missing runtime dependency license/attribution asset')
    checksum = hashlib.sha256(apk.read_bytes()).hexdigest()
    (DIST / ('FriendHAR-Offline-' + APP_VERSION + '-SHA256SUMS.txt')).write_text(
        checksum + '  ' + apk.name + '\n', encoding='ascii')
    print('BUILD PASSED:', apk.name, apk.stat().st_size, 'bytes; real Material 1.12.0; zero requested permissions')
    print('SHA-256:', checksum)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--test-har', type=Path, help='Optional private HAR for local acceptance tests (never bundled)')
    parser.add_argument('--test-only', action='store_true')
    parser.add_argument('--aapt2', help='Native host aapt2 executable (or set AAPT2)')
    args = parser.parse_args()
    for directory in (BUILD, DIST):
        directory.mkdir(parents=True, exist_ok=True)
    run_tests(args.test_har)
    if args.test_only:
        return
    for name in ('zipalign', 'apksigner'):
        if not shutil.which(name):
            raise RuntimeError('Missing tool: ' + name + '. Install host packages described in README.md')
    for jar in ('android.jar', 'r8.jar'):
        if not (TOOLS / jar).is_file():
            raise RuntimeError('Run python3 tools/prepare_sdk.py before building')
    lock = verify_lock()
    aapt2, framework, version = check_aapt2(args.aapt2)
    print('AAPT2:', version, '; resource framework:', framework.name, flush=True)
    generated, classes, dex = (BUILD / name for name in ('generated', 'classes', 'dex'))
    for directory, suffix in ((generated, '.java'), (classes, '.class'), (dex, '.dex')):
        clean_outputs(directory, suffix)
    resources = compile_resources(lock, generated, aapt2, framework)
    jars = dependency_jars(lock)
    sources = sorted((ROOT / 'src').rglob('*.java')) + sorted(generated.rglob('*.java'))
    command([java_tool('javac'), '--release', '8', '-encoding', 'UTF-8', '-cp',
             os.pathsep.join(str(path) for path in [TOOLS / 'android.jar'] + jars), '-d', classes] + sources)
    program_jar = BUILD / 'program.jar'
    with zipfile.ZipFile(program_jar, 'w', zipfile.ZIP_DEFLATED) as output:
        for file in sorted(classes.rglob('*.class')):
            output.write(file, file.relative_to(classes).as_posix())
    audit_class_duplicates([program_jar] + jars)
    command([java_tool('java'), '-Xmx768m', '-cp', TOOLS / 'r8.jar', 'com.android.tools.r8.D8',
             '--release', '--min-api', '26', '--lib', TOOLS / 'android.jar', '--output', dex, program_jar] + jars)
    unsigned = BUILD / 'unsigned.apk'
    shutil.copyfile(resources, unsigned)
    append_runtime_files(unsigned, jars, lock)
    sign_and_audit(unsigned, aapt2)


if __name__ == '__main__':
    try:
        main()
    except (OSError, ValueError, KeyError, zipfile.BadZipFile, subprocess.CalledProcessError, RuntimeError) as error:
        print('BUILD FAILED:', error, file=sys.stderr)
        sys.exit(1)
