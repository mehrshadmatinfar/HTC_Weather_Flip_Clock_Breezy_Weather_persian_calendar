from zipfile import ZipFile,ZIP_STORED
import glob,hashlib
from pathlib import Path
src=Path(glob.glob('HTC-WeatherClock*.apk')[0])
assert hashlib.sha256(src.read_bytes()).hexdigest()=='2c058547fd47272ac4fd7f4a9f4b6b825ec5cbfdc8f03d3ea9443339a7b3b098'
with ZipFile('layouts.apk') as res:
 replace={k:res.read(k) for k in res.namelist() if k.startswith('res/layout/')}
replace['classes3.dex']=Path('dex/classes.dex').read_bytes()
with ZipFile(src) as original, ZipFile('unsigned.apk','w') as new:
 replace['AndroidManifest.xml']=ZipFile('layouts.apk').read('AndroidManifest.xml')
 for n in set(replace)-set(original.namelist()):new.writestr(n,replace[n])
 for info in original.infolist():
  n=info.filename
  if n.startswith('META-INF/') and n.endswith(('.RSA','.DSA','.SF','.MF','.EC')):continue
  new.writestr(n,replace[n] if n in replace else original.read(n),compress_type=ZIP_STORED if n.endswith(('.dex','.arsc')) else info.compress_type)
