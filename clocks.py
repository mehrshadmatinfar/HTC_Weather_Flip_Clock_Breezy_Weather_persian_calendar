"""Route only the HTC widget clock's system-format checks through the user preference."""
from pathlib import Path
old = 'Landroid/text/format/DateFormat;->is24HourFormat(Landroid/content/Context;)Z'
new = 'Lcom/htc/widget/weatherclock/openmeteo/ClockPrefs;->is24HourFormat(Landroid/content/Context;)Z'
files = 0
for folder in ('smali', 'smali_classes2'):
    for path in (Path('code')/folder/'com/htc/widget/weatherclock').rglob('*.smali'):
        text = path.read_text()
        if old in text:
            path.write_text(text.replace(old, new))
            files += 1
assert files == 12, files
