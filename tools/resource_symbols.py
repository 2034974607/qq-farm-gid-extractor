"""Pure-Python checks for rebuilding R classes from precompiled Android AARs.

An AAR's R.txt may contain stale transitive symbols and temporary/unsorted
styleable arrays. Only the final AAPT2 link knows the actual IDs and ordering.
Precompiled AndroidX/Material code reads non-final R fields via Fieldref, so
styleable arrays AND their index fields must come from that same final link.
"""
import re
import struct
import zipfile


def parse_symbols(path):
    symbols = {}
    for line in path.read_text(encoding='utf-8').splitlines():
        if not line.strip():
            continue
        match = re.fullmatch(r'(int(?:\[\])?)\s+(\w+)\s+(\w+)\s+(.+)', line.strip())
        if not match:
            raise RuntimeError('Unsupported resource symbol in ' + str(path) + ': ' + line[:160])
        java_type, resource_type, name, value = match.groups()
        key = (resource_type, name)
        if key in symbols and symbols[key] != (java_type, value):
            raise RuntimeError('Conflicting resource symbol in ' + str(path) + ': ' + name)
        symbols[key] = (java_type, value)
    return symbols


def array_values(value):
    if not (value.startswith('{') and value.endswith('}')):
        raise RuntimeError('Malformed styleable resource array')
    return [part.strip() for part in value[1:-1].split(',') if part.strip()]


def class_r_references(data):
    """Return exact (package, resource type, field, Java type) Fieldrefs.

    Read the constant-pool structure, not a text search: a field name may occur
    in an unrelated class/string, and callers may live in a DIFFERENT AAR from
    the R namespace. MethodHandle Fieldrefs are covered as well. Unknown or
    truncated pools fail closed. Multi-release entries are handled by the jar
    caller in the same way as our D8/class-duplicate inputs.
    """
    offset = 0

    def take(size):
        nonlocal offset
        end = offset + size
        if end > len(data):
            raise RuntimeError('Truncated Java class constant pool')
        value = data[offset:end]
        offset = end
        return value

    def u1():
        return take(1)[0]

    def u2():
        return struct.unpack('>H', take(2))[0]

    if take(4) != b'\xca\xfe\xba\xbe':
        raise RuntimeError('Invalid Java class header')
    take(4)  # minor and major versions
    count = u2()
    pool = [None] * count
    index = 1
    while index < count:
        tag = u1()
        if tag == 1:
            # Modified UTF-8 differs for NUL/surrogates only. Resource owner,
            # field and descriptor names are ASCII; unrelated strings may use
            # modified UTF-8 and do not participate in R lookup.
            pool[index] = (tag, take(u2()).decode('utf-8', errors='replace'))
        elif tag in (3, 4):
            take(4)
        elif tag in (5, 6):
            take(8)
            index += 1
            if index >= count:
                raise RuntimeError('Invalid two-slot Java constant')
        elif tag in (7, 8, 16, 19, 20):
            pool[index] = (tag, u2())
        elif tag in (9, 10, 11, 12, 17, 18):
            pool[index] = (tag, u2(), u2())
        elif tag == 15:
            pool[index] = (tag, u1(), u2())
        else:
            raise RuntimeError('Unsupported Java constant-pool tag: ' + str(tag))
        index += 1

    def item(index, tag):
        if not 0 < index < count or pool[index] is None or pool[index][0] != tag:
            raise RuntimeError('Invalid Java constant-pool reference')
        return pool[index]

    references = set()
    for constant in pool:
        if constant is None or constant[0] != 9:
            continue
        owner = item(item(constant[1], 7)[1], 1)[1]
        match = re.fullmatch(r'(.+)/R\$(\w+)', owner)
        if not match:
            continue
        name_and_type = item(constant[2], 12)
        name = item(name_and_type[1], 1)[1]
        descriptor = item(name_and_type[2], 1)[1]
        java_type = {'I': 'int', '[I': 'int[]'}.get(descriptor)
        if java_type is None:
            raise RuntimeError('Unsupported R field descriptor: ' + owner + '.' + name)
        references.add((match[1].replace('/', '.'), match[2], name, java_type))
    return references


def runtime_r_references(jars):
    references = set()
    classes = 0
    for jar in jars:
        with zipfile.ZipFile(jar) as archive:
            for info in archive.infolist():
                name = info.filename
                if not name.endswith('.class') or name.endswith('module-info.class') or name.startswith('META-INF/versions/'):
                    continue
                try:
                    references.update(class_r_references(archive.read(info)))
                except RuntimeError as error:
                    raise RuntimeError('Cannot audit R references in ' + str(jar) + ':' + name + ': ' + str(error)) from error
                classes += 1
    return references, {'scanned_jars': len(jars), 'scanned_classes': classes,
                        'runtime_r_fields': len(references)}


def styleable_members(symbols):
    """Associate index names with their longest declared array prefix."""
    arrays = {}
    for (kind, name), (java_type, value) in symbols.items():
        if java_type == 'int[]':
            if kind != 'styleable':
                raise RuntimeError('Unexpected non-styleable array: ' + kind + '.' + name)
            arrays[name] = [int(item, 0) for item in array_values(value)]
    names = sorted(arrays, key=len, reverse=True)
    members = {name: {} for name in arrays}
    for (kind, name), (java_type, value) in symbols.items():
        if kind != 'styleable' or java_type != 'int':
            continue
        owner = next((candidate for candidate in names if name.startswith(candidate + '_')), None)
        if owner is None:
            raise RuntimeError('Styleable index has no array: ' + name)
        index = int(value, 0)
        if index < 0 or index >= len(arrays[owner]):
            raise RuntimeError('Invalid styleable index: ' + name)
        if index in members[owner]:
            raise RuntimeError('Duplicate styleable index: ' + name)
        members[owner][index] = name
    for name, values in arrays.items():
        if len(members[name]) != len(values):
            raise RuntimeError('Incomplete styleable indices: ' + name)
    return arrays, members


def validate_linked_styleables(merged):
    arrays, members = styleable_members(merged)
    for name, values in arrays.items():
        if values != sorted(set(values)) or any(value <= 0 or value > 0xffffffff for value in values):
            raise RuntimeError('Linked styleable array is not unique/sorted final IDs: ' + name)
        for index, member in members[name].items():
            attr = member[len(name) + 1:]
            resource_id = values[index]
            if attr.startswith('android_'):
                if resource_id >> 24 != 1:
                    raise RuntimeError('Linked framework styleable ID is not a framework resource: ' + member)
            else:
                expected = merged.get(('attr', attr))
                if expected is None or expected[0] != 'int' or int(expected[1], 0) != resource_id:
                    raise RuntimeError('Linked styleable/attr ID mismatch: ' + member)
    return arrays, members


def resolve_library_symbols(libraries, merged, references):
    """Resolve each namespace, pruning ONLY absent, unreferenced legacy fields.

    Every static R reference in the entire dependency closure is checked after
    resolving all namespaces. An absent live field, descriptor mismatch, or
    incoherent array/index/attr mapping is a hard build failure. Old numeric IDs
    are never used as fallbacks and index values are never copied from old R.txt.
    """
    linked_arrays, linked_members = validate_linked_styleables(merged)
    packages = {package for package, _ in libraries}
    required = {}
    for package, kind, name, java_type in references:
        if package == 'android':
            continue  # Supplied by the Android framework, not the app link.
        if package not in packages:
            raise RuntimeError('Runtime R namespace is not in dependency lock: ' + package)
        key = (kind, name)
        previous = required.setdefault(package, {}).setdefault(key, java_type)
        if previous != java_type:
            raise RuntimeError('Conflicting runtime R descriptors: ' + package + '.' + name)
    output = {package: {} for package in packages}
    omitted = set()
    index_changes = set()
    for package, local in libraries:
        old_arrays, old_members = styleable_members(local)
        for key, old in local.items():
            resolved = merged.get(key)
            if resolved is None:
                if key in required.get(package, {}):
                    raise RuntimeError('Missing linked runtime resource: ' + package + '.' + '.'.join(key))
                omitted.add((package,) + key)
                continue
            if resolved[0] != old[0]:
                raise RuntimeError('Resource type changed: ' + package + '.' + '.'.join(key))
            previous = output[package].setdefault(key, resolved)
            if previous != resolved:
                raise RuntimeError('Conflicting AAR symbols in shared package: ' + package + '.' + key[1])
            if key[0] == 'styleable' and old[0] == 'int' and int(old[1], 0) != int(resolved[1], 0):
                index_changes.add((package, key[1]))
        # A library's canonical final array can have new attributes contributed
        # by another AAR. Emit all its final index fields, ensuring complete
        # array/index pairs even when the local R.txt only declared a subset.
        arrays_to_emit = {key[1] for key, value in output[package].items() if value[0] == 'int[]'}
        arrays_to_emit.update(name for (kind, name), typ in required.get(package, {}).items() if typ == 'int[]')
        for name in arrays_to_emit:
            for member in linked_members.get(name, {}).values():
                output[package][('styleable', member)] = merged[('styleable', member)]
        # Framework IDs are stable and provide an independent check that index
        # remapping chose the same named attribute, rather than the old slot.
        for array, members in old_members.items():
            for index, member in members.items():
                original = old_arrays[array][index]
                if original >> 24 != 1 or ('styleable', member) not in output[package]:
                    continue
                linked = linked_members.get(array, {})
                new_index = next((i for i, name in linked.items() if name == member), None)
                if new_index is None or linked_arrays[array][new_index] != original:
                    raise RuntimeError('Framework styleable ID changed: ' + package + '.' + member)
    for package, fields in required.items():
        for key, java_type in fields.items():
            value = merged.get(key)
            if value is None:
                raise RuntimeError('Missing linked runtime resource: ' + package + '.' + '.'.join(key))
            if value[0] != java_type:
                raise RuntimeError('Runtime R field type mismatch: ' + package + '.' + '.'.join(key))
            output[package][key] = value
    for package, symbols in output.items():
        # Required index fields may have been absent from an old R.txt. Include
        # their final owner array too, then verify the full generated namespace.
        for name, members in linked_members.items():
            if ('styleable', name) in symbols or any(('styleable', member) in symbols for member in members.values()):
                symbols[('styleable', name)] = merged[('styleable', name)]
                for member in members.values():
                    symbols[('styleable', member)] = merged[('styleable', member)]
        validate_linked_styleables({**merged, **symbols})
        styleable_members(symbols)
    return output, {'omitted_unreferenced_legacy_fields': len(omitted),
                    'styleable_index_remaps': len(index_changes),
                    'linked_styleable_arrays': len(linked_arrays),
                    'library_namespaces': len(output)}
