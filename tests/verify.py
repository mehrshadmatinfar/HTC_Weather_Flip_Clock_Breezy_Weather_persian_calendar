"""Validate the packaged resources and binary interfaces, without a phone."""
from pathlib import Path
import re
from subprocess import check_output, DEVNULL
import sys
import xml.etree.ElementTree as ET
from zipfile import ZipFile
from dex_api import verify_bridge, api

apk = sys.argv[2] if len(sys.argv) > 2 else 'unsigned.apk'
a = '{http://schemas.android.com/apk/res/android}'


def dump(path):
    return check_output(['./aapt2', 'dump', 'xmltree', apk, '--file', path],
                        stderr=DEVNULL, text=True)


with ZipFile(sys.argv[1]) as upstream, ZipFile(apk) as built:
    assert len(built.namelist()) == len(set(built.namelist()))
    assert built.testzip() is None
    for name in ['classes.dex', 'classes2.dex']:
        before, _ = api(upstream.read(name))
        after, calls = api(built.read(name))
        assert before == after, name
        assert any(owner.endswith(b'/ClockPrefs;') and method==b'is24HourFormat' for owner, method, _ in calls)
    retained = []
    retained.extend(n for n in upstream.namelist() if n.startswith('assets/'))
    for name in retained:
        assert upstream.read(name) == built.read(name), name
    scenes = [name for name in retained if name.endswith('.hws')]
    assert len(scenes) == 44
    verify_bridge(upstream, built)
    dex = built.read('classes3.dex')
    for cls in ('LauncherActivity', 'NewsWidget', 'NewsService', 'FullWidget', 'ClockPrefs', 'WeatherSource', 'WeatherBarStyle', 'OneWidget', 'OneIcon',
                'WeatherSettingsActivity', 'WeatherAnim', 'OpenMeteoBridge', 'FlipAnimV3'):
        assert ('Lcom/htc/widget/weatherclock/openmeteo/' + cls + ';').encode() in dex, cls

manifest = dump('AndroidManifest.xml')
assert 'openmeteo.WeatherSettingsActivity' not in manifest
assert 'openmeteo.ClockPinned' in manifest
assert manifest.count('="android.intent.category.LAUNCHER"')==1
assert b'Classic clocks & effects' not in dex
assert b'feeds.bbci.co.uk' not in dex
assert b'ichef.bbci.co.uk' not in dex
assert dump('res/layout/news_story.xml').count('E: ImageView ')==2
rays = dump('res/drawable/abc_ratingbar_small_material.xml')
assert 'E: vector ' in rays and 'E: path ' in rays and 'android:drawable(' not in rays
assert 'android.permission.INTERNET' in manifest
assert 'org.breezyweather.READ_PROVIDER' in manifest
assert 'com.byagowi.persiancalendar' in manifest
assert 'android.intent.category.LAUNCHER' in manifest
assert re.search(r'versionName\(.*?\)="1\.3\.1"', manifest)
assert manifest.count('="android.appwidget.provider"') == 9
assert '.openmeteo.OneWidget' in manifest and '@0x7f070007' in manifest
metadata = dump('res/xml/weather_trans_clock_4x1.xml')
assert '@0x7f04008f' in metadata and '@0x7f040090' in metadata
layout = 'res/layout/specific_local_theme0_digital_rotate.xml'
widget = dump(layout)
assert widget.count('E: TextClock ') == 5
assert 'E: ViewFlipper ' in widget and re.search(r'autoStart\(.*?\)=true', widget)
frame_ids = [node.get(a+'id') for node in ET.parse('patch/' + layout).find(f".//ViewFlipper[@{a}id='@id/icon_group']")]
assert len(set(frame_ids)) == len(frame_ids) == 12
assert all(frame_id.replace('@id/', 'R.id.') in Path('../src/OneIcon.kt').read_text() for frame_id in frame_ids)
for suffix in ('', '_for_5x5'):
    bar = dump('res/layout/specific_weather_clock_4x2' + suffix + '.xml')
    assert '0x7f11013a' in bar and '0x7f11017d' in bar
for path in ('res/layout/news_widget.xml','res/layout/news_m9.xml'):
    news = dump(path)
    assert 'E: ListView ' in news and 'E: TextClock ' in news
assert 'E: ViewFlipper ' in dump('res/layout/full_widget.xml')
assert 'E: translate ' in dump('res/anim/minute_in.xml')
def table(path):
    report = check_output(['./aapt2','dump','resources',path],text=True,stderr=DEVNULL)
    return dict(re.findall(r'resource (0x[0-9a-f]+) (\S+)',report))
old, new = table(sys.argv[1]), table(apk)
assert old.items() <= new.items() and len(new)==len(old)+11
print(f'Preserved {len(old)} original IDs and validated 9 widget providers, both date layouts, 12 icon frames and {len(scenes)} animation scenes.')
