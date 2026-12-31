"""Fetch pinned Android test libraries, then generate deterministic offline fixtures."""
from concurrent.futures import ThreadPoolExecutor
from hashlib import sha256
import json
from pathlib import Path
from subprocess import run
from zipfile import ZipFile


def library(line):
    digest, url = line.split()
    target = Path('lib') / url.split('/')[-1]
    if not target.is_file():
        temp = target.with_suffix('.part')
        run(['curl', '-fsSL', '--retry', '3', url, '-o', temp], check=True)
        temp.replace(target)
    assert sha256(target.read_bytes()).hexdigest() == digest, target
    if target.suffix == '.aar':
        with ZipFile(target) as archive:
            target.with_suffix('.jar').write_bytes(archive.read('classes.jar'))


with ThreadPoolExecutor(6) as pool:
    list(pool.map(library, Path(__file__).with_name('dependencies').read_text().splitlines()))

start = 1798662600
current = dict(time=1798701300, temperature_2m=7, apparent_temperature=5,
               relative_humidity_2m=74, wind_speed_10m=3.3, wind_direction_10m=200, weather_code=2)
daily = dict(time=[start+86400*i for i in range(7)], temperature_2m_max=[7, 7, 8, 9, 8, 10, 12],
             temperature_2m_min=[2, 1, 0, 0, 1, 1, 2], weather_code=[2, 3, 3, 2, 3, 61, 0],
             precipitation_probability_max=[35, 40, 8, 0, 8, 81, 0])
hourly = dict(time=[start+i*3600 for i in range(48)], temperature_2m=[7]*48,
              weather_code=[2]*48, visibility=[16000]*48,
              precipitation_probability=[25]*48, is_day=[int(7 <= i%24 <= 17) for i in range(48)])
Path('forecast.json').write_text(json.dumps(dict(current=current, daily=daily, hourly=hourly)))

for source, domain in [('news', 'www.theguardian.com'), ('google', 'news.google.com')]:
    rows = ''.join(f'<item><title>Test headline {i}</title><link>https://{domain}/news/{i}</link>'
                   f'<source>Example news</source></item>' for i in range(8))
    Path(source+'.xml').write_text('<rss><channel>'+rows+'</channel></rss>')
