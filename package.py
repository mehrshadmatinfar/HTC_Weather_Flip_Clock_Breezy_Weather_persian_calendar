"""Replace only the manifest, selected XML and bridge DEX in a verified APK."""
import hashlib
from pathlib import Path
import sys
from zipfile import ZIP_STORED, ZipFile

source = Path(sys.argv[1])
assert hashlib.sha256(source.read_bytes()).hexdigest() == '2c058547fd47272ac4fd7f4a9f4b6b825ec5cbfdc8f03d3ea9443339a7b3b098'
with ZipFile('layouts.apk') as res:
    changes = {name: res.read(name) for name in res.namelist()
               if name.startswith(('res/layout/', 'res/xml/', 'res/anim/', 'res/drawable/')) or name == 'AndroidManifest.xml'}
assert list(Path('dex').glob('*.dex')) == [Path('dex/classes.dex')]
changes['classes3.dex'] = Path('dex/classes.dex').read_bytes()

from resources import extend
with ZipFile('clocks.apk') as clocks, ZipFile(source) as original:
    changes['resources.arsc'] = extend(original.read('resources.arsc'))
    for name in ('classes.dex', 'classes2.dex'):
        changes[name] = clocks.read(name)

with ZipFile(source) as original, ZipFile('unsigned.apk', 'w') as output:
    for name in sorted(set(changes) - set(original.namelist())):
        output.writestr(name, changes[name])
    for entry in original.infolist():
        name = entry.filename
        if name.startswith('META-INF/') and name.endswith(('.RSA', '.DSA', '.SF', '.MF', '.EC')):
            continue
        data = changes[name] if name in changes else original.read(name)
        method = ZIP_STORED if name.endswith(('.dex', '.arsc')) else entry.compress_type
        output.writestr(entry, data, compress_type=method)
