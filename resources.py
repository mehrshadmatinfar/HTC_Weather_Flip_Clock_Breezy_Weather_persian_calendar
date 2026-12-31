"""Append XML entries to the pinned HTC resource table without renumbering its DEX references."""
from struct import pack, pack_into, unpack_from

# Append-only. IDs start immediately after the final public ID in each original type.
ADDITIONS = {
    0x7f0400d8: ('layout', ['one_m9', 'news_widget', 'news_m9', 'news_story', 'full_widget', 'forecast_day', 'news_preview', 'full_preview']),
    0x7f050036: ('anim', ['minute_in']),
    0x7f070008: ('xml', ['news_widget', 'full_widget']),
}
EXTRA = {(kind, name): hex(start+i) for start, (kind, names) in ADDITIONS.items()
         for i, name in enumerate(names)}


def u32(b, pos):
    return unpack_from('<I', b, pos)[0]


def set32(b, pos, value):
    pack_into('<I', b, pos, value)


def sized(chunk):
    set32(chunk, 4, len(chunk))
    return chunk


def chunks(parent):
    pos = unpack_from('<H', parent, 2)[0]
    while pos < len(parent):
        size = u32(parent, pos + 4)
        assert 8 <= size <= len(parent)-pos
        yield unpack_from('<H', parent, pos)[0], parent[pos:pos+size]
        pos += size


def strings(pool, new):
    # Existing bytes and style spans remain at the same offsets within their sections.
    count, _, flags, start, styles = unpack_from('<5I', pool, 8)
    end = styles or len(pool)
    extra = bytearray()
    offsets = bytearray()
    for s in new:
        assert s.isascii() and len(s) < 128
        offsets += pack('<I', end-start+len(extra))
        if flags & 256:
            extra += bytes([len(s)] * 2) + s.encode() + b'\0'
        else:
            extra += pack('<H', len(s)) + s.encode('utf-16le') + b'\0\0'
    extra += bytes(-len(extra) % 4)
    at = 28 + count*4
    set32(pool, 8, count+len(new))
    set32(pool, 16, flags & ~1)
    set32(pool, 20, start+len(offsets))
    if styles:
        set32(pool, 24, end+len(offsets)+len(extra))
    return sized(pool[:at]+offsets+pool[at:end]+extra+pool[end:])


def extend(data):
    table = bytearray(data)
    (one, paths), (two, package) = chunks(table)
    assert (one, two) == (1, 0x200)
    (k, types), (l, keys), *rest = chunks(package)
    assert (k, l) == (1, 1)
    path_base, key_base = u32(paths, 8), u32(keys, 8)
    paths = strings(paths, ['res/%s/%s.xml' % item for item in EXTRA])
    keys = strings(keys, [name for kind, name in EXTRA])
    result = package[:unpack_from('<H', package, 2)[0]] + types + keys
    entries = {}
    for i, value in enumerate(EXTRA.values()):
        rid = int(value, 16)
        entries.setdefault((rid >> 16) & 255, []).append((rid & 65535, i))
    added = set()
    for tag, block in rest:
        if tag in (0x201, 0x202) and block[8] in entries:
            rows = entries[block[8]]
            n = len(rows)
            count = u32(block, 12)
            assert count == rows[0][0], (block[8], count)
            set32(block, 12, count+n)
            if tag == 0x202:
                block += pack('<I', 0x40000000)*n
            else:
                h = unpack_from('<H', block, 2)[0]
                start = u32(block, 16)
                assert block[9] == 0 and h+4*count == start
                default = not any(block[24:h])
                offsets = bytearray()
                for _, i in rows:
                    offsets += pack('<I', len(block)-start if default else 0xffffffff)
                    if default:
                        added.add(i)
                        block += pack('<HHIHBBI', 8, 2, key_base+i, 8, 0, 3, path_base+i)
                set32(block, 16, start+4*n)
                block = block[:start]+offsets+block[start:]
        result += sized(block)
    assert len(added) == len(EXTRA)
    return sized(table[:12]+paths+sized(result))
