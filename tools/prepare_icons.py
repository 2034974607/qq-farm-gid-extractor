#!/usr/bin/env python3
"""Fetch only the used, official Apache-2.0 Material Symbols Rounded vectors."""
from pathlib import Path
import hashlib
import json
import urllib.request
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent.parent
ICONS = ('home', 'history', 'settings', 'content_copy', 'upload_file', 'play_arrow',
         'content_paste', 'delete', 'more_horiz', 'download', 'arrow_back', 'info',
         'close', 'code', 'check_circle', 'search', 'dark_mode', 'palette', 'shield')
BASE = 'https://raw.githubusercontent.com/google/material-design-icons/master/'
ANDROID = 'http://schemas.android.com/apk/res/android'


def fetch(url, maximum):
    failure = None
    for attempt in range(5):
        try:
            request = urllib.request.Request(url, headers={'User-Agent': 'FriendHAR-local-build/1.1'})
            with urllib.request.urlopen(request, timeout=90) as response:
                return response.read(maximum)
        except (OSError, urllib.error.URLError) as error:
            failure = error
    raise failure


def main():
    destination = ROOT / 'res/drawable'
    destination.mkdir(parents=True, exist_ok=True)
    cache = ROOT / '.tools/material-symbols'
    cache.mkdir(parents=True, exist_ok=True)
    manifest = {}
    for name in ICONS:
        url = BASE + f'symbols/web/{name}/materialsymbolsrounded/{name}_24px.svg'
        raw_path = cache / (name + '.svg')
        if raw_path.exists():
            raw = raw_path.read_bytes()
        else:
            raw = fetch(url, 128000)
            raw_path.write_bytes(raw)
        svg = ET.fromstring(raw)
        bounds = [float(v) for v in svg.attrib.get('viewBox', '0 0 24 24').split()]
        if len(bounds) != 4 or bounds[2] <= 0 or bounds[3] <= 0:
            raise RuntimeError('Unexpected SVG viewport for ' + name)
        paths = [p.attrib['d'] for p in svg.iter() if p.tag.rsplit('}', 1)[-1] == 'path' and p.attrib.get('d')]
        if not paths:
            raise RuntimeError('No path for ' + name)
        vector = ET.Element('vector', {'xmlns:android': ANDROID, 'android:width': '24dp',
            'android:height': '24dp', 'android:viewportWidth': str(bounds[2]),
            'android:viewportHeight': str(bounds[3])})
        group = ET.SubElement(vector, 'group', {'android:translateX': str(-bounds[0]),
            'android:translateY': str(-bounds[1])})
        for path in paths:
            ET.SubElement(group, 'path', {'android:fillColor': '#FF000000', 'android:pathData': path})
        output = destination / ('ic_' + name + '.xml')
        data = b'<?xml version="1.0" encoding="utf-8"?>\n' + ET.tostring(vector, encoding='utf-8') + b'\n'
        if output.exists() and output.read_bytes() != data:
            raise RuntimeError('Refusing to replace an existing different vector: ' + str(output))
        output.write_bytes(data)
        manifest[name] = {'source': url, 'sha256': hashlib.sha256(raw).hexdigest()}
        print('Material Symbols Rounded:', name, flush=True)
    license_path = ROOT / 'licenses/Material-Symbols-LICENSE.txt'
    license_path.parent.mkdir(exist_ok=True)
    license_data = fetch(BASE + 'LICENSE', 50000)
    if license_path.exists() and license_path.read_bytes() != license_data:
        raise RuntimeError('Existing Material Symbols license differs; inspect before updating')
    license_path.write_bytes(license_data)
    lock = ROOT / 'tools/material-symbols-sources.json'
    data = json.dumps(manifest, ensure_ascii=False, indent=2) + '\n'
    if lock.exists() and lock.read_text(encoding='utf-8') != data:
        raise RuntimeError('Existing icon source manifest differs; inspect before updating')
    lock.write_text(data, encoding='utf-8')


if __name__ == '__main__':
    main()
