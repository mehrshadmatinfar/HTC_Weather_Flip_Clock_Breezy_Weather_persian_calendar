"""Install the new layouts using the existing HTC resource IDs referenced by DEX."""
from pathlib import Path
import re
import xml.etree.ElementTree as ET
from zipfile import ZipFile

ns = 'http://schemas.android.com/apk/res/android'
ET.register_namespace('android', ns)
p = Path('patch/res/layout')
# Retain the original resource table. These three file entries are empty in
# the pinned Breezy release. Never overwrite an asset on an upstream change.
slots = {
    'xml/one_widget.xml': 'xml/weather_trans_clock_4x1.xml',
    'layout/one_widget.xml': 'layout/specific_local_theme0_digital_rotate.xml',
    'layout/one_preview.xml': 'layout/specific_local_theme0_digital_rotate_down.xml',
}
with ZipFile(next(Path('.').glob('HTC-WeatherClock*.apk'))) as apk:
    for source, slot in slots.items():
        assert 'res/' + slot not in apk.namelist(), slot
        target = Path('patch/res') / slot
        target.write_bytes((Path('../res') / source).read_bytes())

# FlipStyle.layout4x2 selects these exact resources, including for partial updates.
for suffix in ('', '_for_5x5'):
    name = 'specific_weather_clock_4x2' + suffix + '.xml'
    tree = ET.parse(Path('base/res/layout') / name)
    root = tree.getroot()
    original = root.find(f"./*[@{{{ns}}}id='@id/temp_info_block']")
    position = list(root).index(original)
    root.remove(original)
    root.insert(position, ET.parse('../res/layout/flip_bar.xml').getroot())
    # Animate the existing weather image in place. The former overlay had its own sun.
    attr = '{' + ns + '}'
    frame = next(el for el in root.iter('FrameLayout') if el.find(f"./*[@{attr}id='@id/sun']") is not None)
    icon = frame.find(f"./*[@{attr}id='@id/sun']")
    holder = ET.Element('ViewFlipper', {attr+'id':'@id/image_layout', attr+'layout_width':'match_parent',
        attr+'layout_height':'match_parent', attr+'inAnimation':'@anim/minute_in', attr+'animateFirstView':'true'})
    frame.insert(list(frame).index(icon), holder)
    frame.remove(icon)
    holder.append(icon)
    tree.write(p / name, encoding='utf-8', xml_declaration=True)

ids = {(r.get('type'),r.get('name')):r.get('id') for r in ET.parse('base/res/values/public.xml').getroot()}
from resources import EXTRA
from widget_layouts import generate
generate()
ids.update(EXTRA)
for kind, name in EXTRA:
    file = Path(kind) / (name + '.xml')
    target = Path('patch/res') / file
    if (Path('../res') / file).exists():
        target.parent.mkdir(exist_ok=True, parents=True)
        target.write_bytes((Path('../res') / file).read_bytes())
    assert target.exists(), target
rays = Path('patch/res/drawable/abc_ratingbar_small_material.xml')
rays.parent.mkdir(exist_ok=True)
rays.write_bytes(Path('../res/drawable/sun_rays.xml').read_bytes())
refs = set()
files = [rays] + list(Path('patch/res/anim').glob('*.xml')) + list(p.glob('*.xml')) + list(Path('patch/res/xml').glob('*.xml'))
for path in files + [Path('patch/AndroidManifest.xml')]:
    refs.update(re.findall(r'@(\w+)/(\w+)', path.read_text()))
defined = {(path.parent.name, path.stem) for path in files}
resources = ET.Element('resources')
for typ, name in sorted(refs | defined):
    attrs = dict(type=typ, name=name)
    ET.SubElement(resources, 'public', **attrs, id=ids[typ,name])
    if (typ,name) not in defined:
        ET.SubElement(resources, 'item', **attrs)
ET.ElementTree(resources).write('patch/res/values/refs.xml')
