"""Check both bar variants and the exact reservation for the optional second date."""
from itertools import product
from pathlib import Path
from xml.etree import ElementTree as ET

a = '{http://schemas.android.com/apk/res/android}'


def weight(view):
    return float(view.get(a+'layout_weight'))


count = 0
for path in Path('patch/res/layout').glob('specific_weather_clock_4x2*.xml'):
    root = ET.parse(path).getroot()

    def node(name):
        return root.find(f".//*[@{a}id='@id/{name}']")

    left, right = node('temp_info_block')
    assert [weight(left),weight(right)] == [60,40]
    assert [left[0],left[1][0],left[2]] == [node('week_date'),node('city_name'),node('condition_text')]
    assert sum(map(weight, left[:3])) == 100
    top, extremes = right
    date, current = top
    assert date == node('week_date_right') and current[0][0] == node('temperature')
    assert extremes[0] == node('high_temperature') and weight(top)+weight(extremes) == 100
    assert node('image_layout')[0] == node('sun')
    for height, scale, dual in product([51,55.48,58,67,111.47,133.67],[.78,.9,1],[True,False]):
        available = height*weight(top)/100
        date_height = available*weight(date)/(weight(date)+weight(current)) if dual else 0
        number = height*scale*(.368 if dual else .59)
        assert number*1.17 <= available-date_height
        assert height*.252*scale <= height*weight(extremes)/100
        if dual:
            assert height*.226*scale <= date_height
        count += 1
assert count == 72
print(count,'row allocation checks passed')
