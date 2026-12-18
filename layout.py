from pathlib import Path
import re
p=Path('patch/res/layout')
prefix='specific_weather_clock_4x2_'
def layout(body,side):
 return f'''<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android" android:layout_width="{'match_parent' if side=='Left' else 'wrap_content'}" android:layout_height="match_parent" android:orientation="vertical" android:padding{side}="8dp" android:paddingTop="3dp" android:paddingBottom="2dp" android:gravity="{side.lower()}" android:layoutDirection="ltr">{body}</LinearLayout>'''
def txt(id,weight,size,align='left',width='match_parent',auto=True,extra=''):
 a=f'android:autoSizeTextType="uniform" android:autoSizeMinTextSize="7dp" android:autoSizeMaxTextSize="{size+3}dp" android:autoSizeStepGranularity="0.5dp"' if auto else ''
 if id in ('condition_text','city_name'): extra+=' android:fontFamily="sans-serif" android:textStyle="normal"'
 if id=='condition_text': align='left|top'
 if id=='city_name': align='left|bottom'
 if id=='high_temperature': align='right|bottom'
 if '|' not in align: align+='|center_vertical'
 return f'''<TextView android:id="@id/{id}" android:layout_width="{width}" android:layout_height="{'0dp' if weight else 'match_parent'}" android:layout_weight="{weight}" android:gravity="{align}" android:includeFontPadding="false" android:ellipsize="end" android:maxLines="1" android:textColor="#ffffffff" android:textSize="{size}dp" {a} {extra}/>'''
left=txt('week_date',28,11,width='match_parent',extra='android:maxWidth="116dp"')
left+='<FrameLayout android:layout_width="match_parent" android:layout_height="0dp" android:layout_weight="36">'+txt('city_name',0,15, width='match_parent',extra='android:maxWidth="152dp"')+'<FrameLayout android:id="@id/city_name_t" android:layout_width="match_parent" android:layout_height="match_parent"/></FrameLayout>'
left+=txt('condition_text',36,15)
left+='<LinearLayout android:id="@id/calendar_block" android:orientation="vertical" android:visibility="gone" android:layout_width="match_parent" android:layout_height="wrap_content"><ImageView android:id="@id/calendar_icon" android:layout_width="0dp" android:layout_height="0dp"/>'+''.join(f'<TextView android:id="@id/{n}" android:layout_width="match_parent" android:layout_height="14dp" android:textColor="#ffffffff" android:textSize="10dp" android:maxLines="1" android:ellipsize="end"/>' for n in ('calendar_title','calendar_when'))+'</LinearLayout>'
right=txt('week_date_right',27,11,'right','match_parent',extra='android:visibility="gone"')
right+='<LinearLayout android:layout_width="wrap_content" android:layout_height="0dp" android:layout_weight="45" android:orientation="horizontal" android:gravity="right|center_vertical"><FrameLayout android:layout_width="wrap_content" android:layout_height="match_parent">'+txt('temperature',0,20,'right','wrap_content',False)
right+='<ViewFlipper android:id="@id/action_menu_presenter" android:visibility="gone" android:layout_width="match_parent" android:layout_height="match_parent" android:inAnimation="@anim/abc_slide_out_top">'+txt('split_action_bar',0,20,'right','match_parent',False)+'</ViewFlipper></FrameLayout>'+txt('temperature_degree',0,13,'right','wrap_content',False)+'</LinearLayout>'
right+='<LinearLayout android:id="@id/high_low_temp" android:orientation="horizontal" android:gravity="right" android:layout_width="match_parent" android:layout_height="0dp" android:layout_weight="28">'+txt('high_temperature',0,11,'right')+''.join(txt(n,0,10,'right','wrap_content',False,'android:visibility="gone"') for n in ['high_temperature_degree','temperature_seperator','low_temperature','low_temperature_degree'])+'</LinearLayout>'
def col(body,side,id,weight):
 s=layout(body,side)
 return re.sub(r'<LinearLayout .*?android:layout_height=',f'<LinearLayout android:id="@id/{id}" android:layout_width="0dp" android:layout_weight="{weight}" android:layout_height=',s,count=1)
columns=col(left,'Left','info_block',60)+col(right,'Right','temp_block',40)
refs=Path('patch/AndroidManifest.xml').read_text()
for suff,alias in [('', 'down'),('_for_5x5','up')]:
 original=Path('base/res/layout/specific_weather_clock_4x2'+suff+'.xml').read_text()
 start=original.index('<RelativeLayout android:id="@id/temp_info_block"')
 end=original.index('</RelativeLayout>',start)+len('</RelativeLayout>')
 root=original[:start]+'''<LinearLayout android:id="@id/temp_info_block" android:layout_width="match_parent" android:layout_height="@dimen/weatherclock_base_height" android:layout_alignRight="@id/background_panel" android:layout_alignBottom="@id/background_panel" android:orientation="horizontal" android:layoutDirection="ltr" android:baselineAligned="false">
 '''+columns+'</LinearLayout>'+original[end:]
 (p/('specific_local_theme0_digital_rotate_'+alias+'.xml')).write_text(root.replace('><','>\n<'))
 refs+=root
pub=Path('base/res/values/public.xml').read_text()
res='<resources>'
for typ,name in sorted(set(re.findall('@(\\w+)/(\\w+)',refs))):
 id=re.search(f'type="{typ}" name="{name}" id="(.*?)"',pub)[1]
 res+=f'<public type="{typ}" name="{name}" id="{id}"/><item type="{typ}" name="{name}"/>'
Path('patch/res/values/refs.xml').write_text(res+'</resources>')
