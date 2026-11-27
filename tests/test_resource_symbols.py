"""Independent pure-Python regression checks; no Android SDK/JVM/network needed."""
import struct
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from tools.resource_symbols import (array_values, class_r_references, parse_symbols,
                                    resolve_library_symbols, runtime_r_references,
                                    validate_linked_styleables)


def class_file(fields=(), strings=(), wide=False, handle=False):
    """Build a small classfile/constant pool without invoking javac."""
    pool = []

    def add(tag, payload):
        pool.append(bytes([tag]) + payload)
        index = len(pool)
        if tag in (5, 6):
            pool.append(b'')
        return index

    def utf8(text):
        data = text.encode('utf-8')
        return add(1, struct.pack('>H', len(data)) + data)

    def klass(name):
        return add(7, struct.pack('>H', utf8(name)))

    this_class = klass('test/Caller')
    super_class = klass('java/lang/Object')
    if wide:
        add(5, b'\x00' * 8)
        add(6, b'\x00' * 8)
    for text in strings:
        add(8, struct.pack('>H', utf8(text)))
    for owner, name, descriptor in fields:
        owner_id = klass(owner)
        name_id, descriptor_id = utf8(name), utf8(descriptor)
        pair = add(12, struct.pack('>HH', name_id, descriptor_id))
        field = add(9, struct.pack('>HH', owner_id, pair))
        if handle:
            add(15, struct.pack('>BH', 2, field))  # REF_getStatic
    header = b'\xca\xfe\xba\xbe' + struct.pack('>HHH', 0, 52, len(pool) + 1)
    # public class; no interfaces, fields, methods or attributes.
    trailer = struct.pack('>HHHHHHH', 0x21, this_class, super_class, 0, 0, 0, 0)
    return header + b''.join(pool) + trailer


def fixtures():
    # AAR arrays may be unsorted, and multiple attrs may have placeholder ID 0.
    # Original indices therefore cannot be kept, nor can old IDs identify attrs.
    local = {
        ('bool', 'obsolete_transitive'): ('int', '0x7f050002'),
        ('attr', 'first'): ('int', '0x00000000'),
        ('attr', 'second'): ('int', '0x00000000'),
        ('styleable', 'Widget'): ('int[]', '{ 0x0, 0x01010000, 0x0 }'),
        ('styleable', 'Widget_second'): ('int', '0'),
        ('styleable', 'Widget_android_theme'): ('int', '1'),
        ('styleable', 'Widget_first'): ('int', '2'),
    }
    merged = {
        ('attr', 'first'): ('int', '0x7f040001'),
        ('attr', 'second'): ('int', '0x7f040002'),
        ('attr', 'third'): ('int', '0x7f040003'),
        ('styleable', 'Widget'): ('int[]', '{ 0x01010000, 0x7f040001, 0x7f040002, 0x7f040003 }'),
        ('styleable', 'Widget_android_theme'): ('int', '0'),
        ('styleable', 'Widget_first'): ('int', '1'),
        ('styleable', 'Widget_second'): ('int', '2'),
        ('styleable', 'Widget_third'): ('int', '3'),
    }
    return local, merged


class ConstantPoolTest(unittest.TestCase):
    def test_exact_fieldrefs_include_arrays_handles_and_wide_slots(self):
        data = class_file([('library/pkg/R$styleable', 'Widget', '[I'),
                           ('library/pkg/R$styleable', 'Widget_first', 'I'),
                           ('other/Class', 'not_an_r_field', 'I')], wide=True, handle=True)
        self.assertEqual(class_r_references(data), {
            ('library.pkg', 'styleable', 'Widget', 'int[]'),
            ('library.pkg', 'styleable', 'Widget_first', 'int'),
        })

    def test_unrelated_strings_do_not_become_fieldrefs(self):
        self.assertEqual(class_r_references(class_file(strings=[
            'library/pkg/R$bool', 'obsolete_transitive'])), set())

    def test_malformed_pool_fails_closed(self):
        data = class_file([('library/pkg/R$bool', 'enabled', 'I')])
        for bad in (b'', data[:9], data[:15], data[:10] + b'\xff' + data[11:]):
            with self.subTest(size=len(bad)), self.assertRaises(RuntimeError):
                class_r_references(bad)

    def test_unsupported_r_descriptor_fails_closed(self):
        with self.assertRaisesRegex(RuntimeError, 'descriptor'):
            class_r_references(class_file([('library/pkg/R$bool', 'enabled', 'J')]))

    def test_cross_aar_references_are_not_scoped_to_owning_jar(self):
        with tempfile.TemporaryDirectory() as directory:
            first, second = [Path(directory) / name for name in ('first.jar', 'second.jar')]
            with zipfile.ZipFile(first, 'w') as jar:
                jar.writestr('owner/Empty.class', class_file())
            with zipfile.ZipFile(second, 'w') as jar:
                jar.writestr('caller/Caller.class', class_file([
                    ('owner/pkg/R$bool', 'obsolete_transitive', 'I')]))
                jar.writestr('META-INF/versions/9/Ignore.class', b'not part of runtime inputs')
            refs, audit = runtime_r_references([first, second])
            self.assertIn(('owner.pkg', 'bool', 'obsolete_transitive', 'int'), refs)
            self.assertEqual(audit['scanned_classes'], 2)
            local, merged = fixtures()
            with self.assertRaisesRegex(RuntimeError, 'Missing linked runtime resource'):
                resolve_library_symbols([('owner.pkg', local)], merged, refs)


class ResourceResolutionTest(unittest.TestCase):
    def resolve(self, local=None, merged=None, refs=()):
        default_local, default_merged = fixtures()
        return resolve_library_symbols([('library.pkg', default_local if local is None else local)],
                                       default_merged if merged is None else merged, refs)

    def test_unused_missing_legacy_symbol_is_omitted(self):
        output, audit = self.resolve()
        self.assertNotIn(('bool', 'obsolete_transitive'), output['library.pkg'])
        self.assertEqual(audit['omitted_unreferenced_legacy_fields'], 1)

    def test_used_missing_legacy_symbol_fails(self):
        with self.assertRaisesRegex(RuntimeError, 'Missing linked runtime resource'):
            self.resolve(refs={('library.pkg', 'bool', 'obsolete_transitive', 'int')})

    def test_final_arrays_and_indices_are_a_single_abi(self):
        local, merged = fixtures()
        output, audit = self.resolve(refs={('library.pkg', 'styleable', 'Widget', 'int[]'),
                                          ('library.pkg', 'styleable', 'Widget_second', 'int')})
        resolved = output['library.pkg']
        self.assertEqual(resolved[('styleable', 'Widget')], merged[('styleable', 'Widget')])
        self.assertEqual(resolved[('styleable', 'Widget_second')], ('int', '2'))
        self.assertEqual(resolved[('styleable', 'Widget_third')], ('int', '3'))
        self.assertEqual(audit['styleable_index_remaps'], 3)
        for key in (('attr', 'first'), ('attr', 'second')):
            self.assertEqual(resolved[key], merged[key])
        values = array_values(resolved[('styleable', 'Widget')][1])
        for attr in ('first', 'second', 'third'):
            index = int(resolved[('styleable', 'Widget_' + attr)][1], 0)
            self.assertEqual(values[index], merged[('attr', attr)][1])

    def test_missing_unused_transitive_styleable_is_omitted_as_unit(self):
        local, _ = fixtures()
        local.update({('styleable', 'Old'): ('int[]', '{ 0 }'),
                      ('styleable', 'Old_removed'): ('int', '0')})
        output, audit = self.resolve(local=local)
        self.assertNotIn(('styleable', 'Old'), output['library.pkg'])
        self.assertEqual(audit['omitted_unreferenced_legacy_fields'], 3)
        with self.assertRaisesRegex(RuntimeError, 'Missing linked runtime resource'):
            self.resolve(local=local, refs={('library.pkg', 'styleable', 'Old', 'int[]')})

    def test_live_field_absent_from_old_rtxt_is_still_generated(self):
        local, _ = fixtures()
        del local[('attr', 'first')]
        output, _ = self.resolve(local=local, refs={('library.pkg', 'attr', 'third', 'int')})
        self.assertEqual(output['library.pkg'][('attr', 'third')], ('int', '0x7f040003'))

    def test_live_index_adds_complete_final_array_even_without_old_declaration(self):
        _, merged = fixtures()
        output, _ = self.resolve(local={}, refs={('library.pkg', 'styleable', 'Widget_first', 'int')})
        for key, value in merged.items():
            if key[0] == 'styleable':
                self.assertEqual(output['library.pkg'][key], value)

    def test_wrong_runtime_descriptor_fails(self):
        with self.assertRaisesRegex(RuntimeError, 'type mismatch'):
            self.resolve(refs={('library.pkg', 'attr', 'first', 'int[]')})

    def test_framework_namespace_is_external_but_unknown_dependency_is_not(self):
        self.resolve(refs={('android', 'attr', 'theme', 'int')})
        with self.assertRaisesRegex(RuntimeError, 'namespace'):
            self.resolve(refs={('unlocked.pkg', 'attr', 'first', 'int')})

    def test_unsorted_duplicate_and_zero_final_ids_fail(self):
        for values in ('{ 0x7f040001, 0x01010000, 0x7f040002, 0x7f040003 }',
                       '{ 0x01010000, 0x7f040001, 0x7f040001, 0x7f040003 }',
                       '{ 0, 0x7f040001, 0x7f040002, 0x7f040003 }'):
            _, merged = fixtures()
            merged[('styleable', 'Widget')] = ('int[]', values)
            with self.subTest(values=values), self.assertRaisesRegex(RuntimeError, 'sorted final IDs'):
                self.resolve(merged=merged)

    def test_bad_linked_indices_fail(self):
        for bad in ('-1', '4', '1'):
            _, merged = fixtures()
            merged[('styleable', 'Widget_second')] = ('int', bad)
            with self.subTest(index=bad), self.assertRaises(RuntimeError):
                self.resolve(merged=merged)

    def test_missing_index_fails(self):
        _, merged = fixtures()
        del merged[('styleable', 'Widget_third')]
        with self.assertRaisesRegex(RuntimeError, 'Incomplete styleable'):
            self.resolve(merged=merged)

    def test_wrong_attr_remap_fails(self):
        _, merged = fixtures()
        merged[('attr', 'second')] = ('int', '0x7f040099')
        with self.assertRaisesRegex(RuntimeError, 'attr ID mismatch'):
            self.resolve(merged=merged)

    def test_wrong_framework_id_remap_fails(self):
        _, merged = fixtures()
        merged[('styleable', 'Widget')] = ('int[]', '{ 0x01010001, 0x7f040001, 0x7f040002, 0x7f040003 }')
        with self.assertRaisesRegex(RuntimeError, 'Framework styleable ID changed'):
            self.resolve(merged=merged)

    def test_overlapping_styleable_names_use_longest_owner(self):
        merged = {
            ('attr', 'a'): ('int', '0x7f040001'),
            ('attr', 'b'): ('int', '0x7f040002'),
            ('styleable', 'Foo'): ('int[]', '{ 0x7f040001 }'),
            ('styleable', 'Foo_a'): ('int', '0'),
            ('styleable', 'Foo_Bar'): ('int[]', '{ 0x7f040002 }'),
            ('styleable', 'Foo_Bar_b'): ('int', '0'),
        }
        output, _ = self.resolve(local=merged, merged=merged)
        self.assertEqual(output['library.pkg'], merged)

    def test_shared_namespace_uses_one_consistent_final_abi(self):
        local, merged = fixtures()
        other = dict(local)
        other[('styleable', 'Widget')] = ('int[]', '{ 0x01010000, 0, 0 }')
        other[('styleable', 'Widget_android_theme')] = ('int', '0')
        other[('styleable', 'Widget_second')] = ('int', '1')
        output, _ = resolve_library_symbols([('library.pkg', local), ('library.pkg', other)], merged, set())
        self.assertEqual(output['library.pkg'][('styleable', 'Widget')], merged[('styleable', 'Widget')])

    def test_empty_styleable_is_valid(self):
        merged = {('styleable', 'Empty'): ('int[]', '{ }')}
        self.assertEqual(validate_linked_styleables(merged)[0], {'Empty': []})


class SymbolParserTest(unittest.TestCase):
    def test_conflicting_or_malformed_rtxt_fails(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / 'R.txt'
            for text in ('int attr first 0\nint attr first 1\n', 'bad symbol\n'):
                path.write_text(text)
                with self.assertRaises(RuntimeError):
                    parse_symbols(path)


if __name__ == '__main__':
    unittest.main()
