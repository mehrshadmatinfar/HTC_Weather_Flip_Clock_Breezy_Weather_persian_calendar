"""Check calls from the retained HTC DEX files to the rebuilt bridge.

DEX method IDs include external references. Filter those by the original
bridge's class definitions to catch a renamed class or Kotlin signature.
"""
from struct import unpack_from


def api(data):
    def table(offset, fmt):
        count, start = unpack_from('<II', data, offset)
        from struct import calcsize
        return [unpack_from(fmt, data, start + i * calcsize(fmt)) for i in range(count)]

    def string(pos):
        while data[pos] & 128:
            pos += 1
        return data[pos + 1:data.index(b'\0', pos + 1)]

    def args(pos):
        if not pos:
            return ()
        count, = unpack_from('<I', data, pos)
        return tuple(types[i] for i in unpack_from(f'<{count}H', data, pos + 4))

    strings = [string(pos) for pos, in table(56, '<I')]
    types = [strings[index] for index, in table(64, '<I')]
    prototypes = [(types[ret], args(params)) for _, ret, params in table(72, '<III')]
    classes = {types[row[0]] for row in table(96, '<8I')}
    methods = {(types[owner], strings[name], prototypes[proto])
               for owner, proto, name in table(88, '<HHI')}
    return classes, methods


def verify_bridge(upstream, built):
    classes, _ = api(upstream.read('classes3.dex'))
    rebuilt, methods = api(built.read('classes3.dex'))
    calls = set()
    for name in ('classes.dex', 'classes2.dex'):
        _, refs = api(upstream.read(name))
        calls.update(ref for ref in refs if ref[0] in classes)
    assert calls, 'Expected references to the Breezy bridge'
    assert all(call[0] in rebuilt for call in calls)
    assert calls <= methods, calls - methods
    print(f'Checked {len(calls)} cross-DEX method signatures.')
