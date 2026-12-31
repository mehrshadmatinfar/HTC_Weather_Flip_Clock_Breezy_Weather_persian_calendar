"""Generate the launcher variants from one clock, icon and feed template."""
from copy import deepcopy
from pathlib import Path
import xml.etree.ElementTree as ET

a = '{http://schemas.android.com/apk/res/android}'
out = Path('patch/res/layout')


def save(root, name):
    ET.indent(root)
    ET.ElementTree(root).write(out/(name+'.xml'), encoding='utf-8', xml_declaration=True)


def view(root, name):
    return root.find(f".//*[@{a}id='@id/{name}']")


def generate():
    one = ET.parse('../res/layout/one_widget.xml').getroot()
    icon = view(one, 'weather_block')
    for day in range(4):
        for part in ('day', 'icon', 'temp'):
            image = deepcopy(icon[0])
            image.set(a+'id', f'@id/fc_{part}_{day}')
            icon[1].append(image)
    clock = view(one, 'clock_area')[0]
    for pattern, name in [('hh:mm','digital_clock_left'), ('HH:mm','digital_clock_right')]:
        forced = deepcopy(clock[0])
        forced.set(a+'visibility','gone')
        forced.set(a+'id','@id/'+name)
        forced.set(a+'format12Hour',pattern)
        forced.set(a+'format24Hour',pattern)
        clock.append(forced)
    label = deepcopy(clock[1])
    label.set(a+'id','@id/location_text')
    label.set(a+'format24Hour','a')
    label.set(a+'visibility','gone')
    clock.append(label)

    for m9 in (False, True):
        if m9:
            one[1][:] = one[1][::-1]
            info = one[1][1][1]
            info[:] = info[::-1]
            for digit in [clock[0],clock[2],clock[3]]:
                digit.set(a+'textStyle','italic')
                digit.set(a+'gravity','bottom|center_horizontal')
        save(one, 'one_m9' if m9 else 'specific_local_theme0_digital_rotate')
        news = ET.parse('../res/templates/news.xml').getroot()
        news[0].append(one)
        save(news, 'news_m9' if m9 else 'news_widget')

    news[0][0] = ET.parse('../res/layout/one_preview.xml').getroot()
    news[1][:] = [ET.parse('../res/layout/news_story.xml').getroot()]
    view(news,'text').set(a+'text','WORLD NEWS')
    view(news,'item_text').set(a+'text','Headlines from around the world')
    view(news,'text2').set(a+'text','TECHNOLOGY')
    view(news,'title').set(a+'text','Science and innovation')
    save(news,'news_preview')
    full = ET.parse('../res/templates/full_widget.xml').getroot()
    full[0][1][1][0] = deepcopy(icon)
    full[0][1][1][0].attrib.update({a+'layout_width':'0dp',a+'layout_height':'match_parent',a+'layout_weight':'1'})
    save(full,'full_widget')
    full[0].set(a+'background','#367D9D')
    for name,value in [('temperature','23°'),('week_date','Mon, Jun 1'),('condition_text','Sunny'),
                       ('city_name','HTC Weather'),('high_temperature','26° / 18°')]:
        view(full,name).set(a+'text',value)
    for name in ['Tue','Wed','Thu','Fri']:
        item = ET.parse('../res/layout/forecast_day.xml').getroot()
        item[0].set(a+'text',name)
        item[1].tag='TextView'
        item[1].attrib.update({a+'text':'☀',a+'gravity':'center',a+'textColor':'#CC8917',a+'textSize':'20dp'})
        item[2].set(a+'text','24° / 18°')
        full[1].append(item)
    save(full,'full_preview')
