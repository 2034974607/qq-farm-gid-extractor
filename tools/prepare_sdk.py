#!/usr/bin/env python3
"""Download build-only jars from Google. The APK itself has no network code."""
from pathlib import Path
import concurrent.futures
import hashlib
import io
import urllib.request
import zipfile

ROOT = Path(__file__).resolve().parents[1]
SDK = ROOT / '.tools'
PLATFORM_URL = 'https://dl.google.com/android/repository/platform-35_r02.zip'
PLATFORM_SHA1 = '0bb560a90a7a2cbd0dd8348224d518b638fe7949'
# Ubuntu's native ARM64 AAPT does not read API 35's compact resource table.
# Keep the API 33 archive for the original build's compatibility/cache. Material
# 1.12.0 additionally requires the API 34 system dynamic-color resources below.
RESOURCE_URL = 'https://dl.google.com/android/repository/platform-33-ext3_r03.zip'
RESOURCE_SHA1 = '394bc86d8d3452aa4d419b67743025a6fb2cd9d0'
# Official repository2-1.xml: Android SDK Platform 34, revision 3, 63180081 bytes.
# Pinned archive/checksum, never a mutable latest SDK resolution.
MATERIAL_RESOURCE_URL = 'https://dl.google.com/android/repository/platform-34-ext7_r03.zip'
MATERIAL_RESOURCE_SHA1 = '1f2e9478d6a7601425ceaa553311dc43191f103d'
R8_VERSION = '8.13.25'
R8_URL = 'https://dl.google.com/dl/android/maven2/com/android/tools/r8/' + R8_VERSION + '/r8-' + R8_VERSION + '.jar'


def fetch(url):
    last = None
    for attempt in range(3):
        try:
            request = urllib.request.Request(url, headers={'User-Agent': 'FriendHAR-Build/1.0'})
            with urllib.request.urlopen(request, timeout=90) as response:
                return response.read()
        except (OSError, urllib.error.URLError) as error:
            last = error
            print('Download retry', attempt + 1, type(error).__name__, flush=True)
    raise RuntimeError('Cannot download build dependency: ' + url) from last


def platform():
    target = SDK / 'android.jar'
    if target.exists():
        return 'android.jar already available'
    data = fetch(PLATFORM_URL)
    if hashlib.sha1(data).hexdigest() != PLATFORM_SHA1:
        raise RuntimeError('Google Android platform archive checksum mismatch')
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        names = [n for n in archive.namelist() if n.endswith('/android.jar') and n.count('/') == 1]
        if len(names) != 1:
            raise RuntimeError('Unexpected Android platform archive')
        target.write_bytes(archive.read(names[0]))
    return 'Android API 35 compiler jar ready'


def resource():
    target = SDK / 'android-res.jar'
    if target.exists():
        return 'android-res.jar already available'
    data = fetch(RESOURCE_URL)
    if hashlib.sha1(data).hexdigest() != RESOURCE_SHA1:
        raise RuntimeError('Google Android resource archive checksum mismatch')
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        names = [n for n in archive.namelist() if n.endswith('/android.jar') and n.count('/') == 1]
        if len(names) != 1:
            raise RuntimeError('Unexpected Android resource platform archive')
        target.write_bytes(archive.read(names[0]))
    return 'Android API 33 compatible framework resource jar ready'


def material_resource():
    target = SDK / 'android-res34.jar'
    if target.exists():
        return 'android-res34.jar already available'
    data = fetch(MATERIAL_RESOURCE_URL)
    if hashlib.sha1(data).hexdigest() != MATERIAL_RESOURCE_SHA1:
        raise RuntimeError('Google Android API 34 resource archive checksum mismatch')
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        names = [n for n in archive.namelist() if n.endswith('/android.jar') and n.count('/') == 1]
        if len(names) != 1:
            raise RuntimeError('Unexpected Android API 34 resource platform archive')
        temporary = target.with_name(target.name + '.partial')
        temporary.write_bytes(archive.read(names[0]))
        temporary.replace(target)
    return 'Android API 34 framework jar ready, including Material3 v34 dynamic colors'


def r8():
    target = SDK / 'r8.jar'
    if target.exists():
        return 'r8.jar already available'
    expected = fetch(R8_URL + '.sha1').decode('ascii').strip().split()[0]
    data = fetch(R8_URL)
    if hashlib.sha1(data).hexdigest() != expected:
        raise RuntimeError('Google D8/R8 jar checksum mismatch')
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        if 'com/android/tools/r8/D8.class' not in archive.namelist():
            raise RuntimeError('D8 class missing')
    target.write_bytes(data)
    return 'D8/R8 ' + R8_VERSION + ' compiler jar ready'


if __name__ == '__main__':
    SDK.mkdir(parents=True, exist_ok=True)
    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
        futures = [pool.submit(platform), pool.submit(resource), pool.submit(material_resource), pool.submit(r8)]
        for future in concurrent.futures.as_completed(futures):
            print(future.result(), flush=True)
    rows = []
    for name in ('android.jar', 'android-res.jar', 'android-res34.jar', 'r8.jar'):
        path = SDK / name
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        rows.append(digest + '  ' + name)
    (SDK / 'SHA256SUMS').write_text('\n'.join(rows) + '\n', encoding='utf-8')
    print('Build dependency SHA-256 checksums written to .tools/SHA256SUMS')
