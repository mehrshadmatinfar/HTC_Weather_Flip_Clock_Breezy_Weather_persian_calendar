"""Register the new widget without modifying or renaming existing providers."""
from pathlib import Path
import xml.etree.ElementTree as ET

ns = 'http://schemas.android.com/apk/res/android'
ET.register_namespace('android', ns)
a = '{' + ns + '}'
manifest = ET.parse('base/AndroidManifest.xml')
root = manifest.getroot()
root.set(a+'versionName', '1.3.1')
root.set(a+'versionCode', '663091328')
assert root.find('uses-sdk') is None
root.insert(0, ET.Element('uses-sdk', {a+'minSdkVersion':'24', a+'targetSdkVersion':'36'}))
ET.SubElement(root.find('queries'), 'package', {a+'name':'com.byagowi.persiancalendar'})
root.insert(1, ET.Element('uses-permission', {a+'name':'android.permission.INTERNET'}))
app = root.find('application')
# The old settings entry point now only binds a widget and returns its ID.
for activity in app.findall('activity'):
    if activity.get(a+'name', '').endswith('.openmeteo.WeatherSettingsActivity'):
        app.remove(activity)
    elif '.weatherclock.setting.Config' in activity.get(a+'name', '') or activity.get(a+'name','').endswith('.HtcClockSetting'):
        # Read the same preferences as the dashboard during widget placement.
        activity.attrib.pop(a+'process',None)
app.set(a+'label', 'HTC Weather')
for entry in ET.parse('../res/components.xml').getroot():
    app.append(entry)
ET.indent(manifest)
manifest.write('patch/AndroidManifest.xml', encoding='utf-8', xml_declaration=True)
