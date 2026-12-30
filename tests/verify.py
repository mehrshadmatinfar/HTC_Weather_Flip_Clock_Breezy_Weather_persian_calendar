"""Validate the packaged resources and binary interfaces, without a phone."""
from pathlib import Path
import re
from subprocess import check_output, DEVNULL
import sys
import xml.etree.ElementTree as ET
from zipfile import ZipFile
from dex_api import verify_bridge

apk = sys.argv[2] if len(sys.argv) > 2 else 'unsigned.apk'
a = '{http://schemas.android.com/apk/res/android}'


def dump(path):
    return check_output(['./aapt2', 'dump', 'xmltree', apk, '--file', path],
                        stderr=DEVNULL, text=True)


with ZipFile(sys.argv[1]) as upstream, ZipFile(apk) as built:
    assert len(built.namelist()) == len(set(built.namelist()))
    assert built.testzip() is None
    retained = ['classes.dex', 'classes2.dex', 'resources.arsc']
    retained.extend(n for n in upstream.namelist() if n.startswith('assets/'))
    for name in retained:
        assert upstream.read(name) == built.read(name), name
    scenes = [name for name in retained if name.endswith('.hws')]
    assert len(scenes) == 44
    verify_bridge(upstream, built)
    dex = built.read('classes3.dex')
    for cls in ('LauncherActivity', 'WeatherBarStyle', 'OneWidget', 'OneIcon',
                'WeatherSettingsActivity', 'WeatherAnim', 'OpenMeteoBridge', 'FlipAnimV3'):
        assert ('Lcom/htc/widget/weatherclock/openmeteo/' + cls + ';').encode() in dex, cls

manifest = dump('AndroidManifest.xml')
assert 'android.permission.INTERNET' not in manifest
assert 'org.breezyweather.READ_PROVIDER' in manifest
assert 'com.byagowi.persiancalendar' in manifest
assert 'android.intent.category.LAUNCHER' in manifest
assert re.search(r'versionName\(.*?\)="1\.2"', manifest)
assert manifest.count('="android.appwidget.provider"') == 7
assert '.openmeteo.OneWidget' in manifest and '@0x7f070007' in manifest
metadata = dump('res/xml/weather_trans_clock_4x1.xml')
assert '@0x7f04008f' in metadata and '@0x7f040090' in metadata
layout = 'res/layout/specific_local_theme0_digital_rotate.xml'
widget = dump(layout)
assert widget.count('E: TextClock ') == 3
assert 'E: ViewFlipper ' in widget and re.search(r'autoStart\(.*?\)=true', widget)
frame_ids = [node.get(a+'id') for node in ET.parse('patch/' + layout).find('.//ViewFlipper')]
assert len(set(frame_ids)) == len(frame_ids) == 12
assert all(frame_id.replace('@id/', 'R.id.') in Path('../src/OneIcon.kt').read_text() for frame_id in frame_ids)
for suffix in ('', '_for_5x5'):
    bar = dump('res/layout/specific_weather_clock_4x2' + suffix + '.xml')
    assert '0x7f11013a' in bar and '0x7f11017d' in bar
print(f'Validated 7 widget providers, both date layouts, 12 icon frames and {len(scenes)} animation scenes.')
