"""Register the new widget without modifying or renaming existing providers."""
from pathlib import Path
import xml.etree.ElementTree as ET

ns = 'http://schemas.android.com/apk/res/android'
ET.register_namespace('android', ns)
a = '{' + ns + '}'
manifest = ET.parse('base/AndroidManifest.xml')
root = manifest.getroot()
root.set(a+'versionName', '1.3')
root.set(a+'versionCode', '663091327')
assert root.find('uses-sdk') is None
root.insert(0, ET.Element('uses-sdk', {a+'minSdkVersion':'24', a+'targetSdkVersion':'36'}))
ET.SubElement(root.find('queries'), 'package', {a+'name':'com.byagowi.persiancalendar'})
root.insert(1, ET.Element('uses-permission', {a+'name':'android.permission.INTERNET'}))
app = root.find('application')
app.set(a+'label', 'HTC Weather')
for entry in ET.parse('../res/components.xml').getroot():
    app.append(entry)
ET.indent(manifest)
manifest.write('patch/AndroidManifest.xml', encoding='utf-8', xml_declaration=True)
