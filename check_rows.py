from xml.etree import ElementTree as E
from pathlib import Path
from itertools import product
import re
count=0
for path in Path('patch/res/layout').glob('specific_weather_clock_4x2*.xml'):
 root=E.parse(path).getroot()
 a='{http://schemas.android.com/apk/res/android}'
 def node(name):return root.find(".//*[@"+a+"id='@id/"+name+"']")
 def weight(n):return float(n.get(a+'layout_weight'))
 l,r=node('temp_info_block')
 assert weight(l)==60 and weight(r)==40
 assert r[0]==node('week_date_right') and r[1][0][0]==node('temperature') and r[2][0]==node('high_temperature')
 assert l[0]==node('week_date') and l[1][0]==node('city_name') and l[2]==node('condition_text')
 assert l[1][0].get(a+'fontFamily')==l[2].get(a+'fontFamily')=='sans-serif'
 assert 'bottom' in l[1][0].get(a+'gravity') and 'top' in l[2].get(a+'gravity') and 'bottom' in r[2][0].get(a+'gravity')
 assert weight(l[0])+weight(l[1])+weight(l[2])==100
 for h,factor,on in product([51,55.48,58,67],[.78,.90,1],[True,False]):
  rows=list(r) if on else list(r)[1:]
  total=sum(map(weight,rows))
  heights=[h*weight(row)/total for row in rows]
  assert abs(sum(heights)-h)<.01
  assert h*factor*(.36 if on else .49)*1.2 <= heights[-2]
  assert h*.28*factor*.78*1.2<=heights[-1]
  count+=1
assert count == 48
print(count,'row allocation checks passed')
