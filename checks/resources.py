"""Offline checks for installed identity, backup boundaries and formatted labels."""
from pathlib import Path
import xml.etree.ElementTree as ET
import re
main=Path('app/src/main')
res=main/'res'
app=ET.parse(main/'AndroidManifest.xml').find('application')
android='{http://schemas.android.com/apk/res/android}'
def require(condition,label):
    if not condition: raise SystemExit('Resource check failed: '+label)
require(app.get(android+'allowBackup')=='false','backups')
require(app.get(android+'dataExtractionRules')=='@xml/no_transfer','transfer reference')
require(app.get(android+'fullBackupContent')=='@xml/no_backup','backup reference')
domains=set('root file database sharedpref external device_root device_file device_database device_sharedpref'.split())
rules=ET.parse(res/'xml/no_transfer.xml')
for section in (rules.find('cloud-backup'),rules.find('device-transfer'),ET.parse(res/'xml/no_backup.xml').getroot()):
    require(section is not None and len(section)==len(domains),'missing rule')
    require({e.get('domain') for e in section if e.tag=='exclude' and e.get('path')=='.'}==domains,section.tag)
for scale in ('mdpi','hdpi','xhdpi','xxhdpi','xxxhdpi'):
    for img in ('icon.webp','banner.png'):
        require((res/('drawable-'+scale)/img).stat().st_size>0,scale+'/'+img)
formats={}
for xml in sorted(res.glob('values*/strings.xml')):
    mapping={}
    for e in ET.parse(xml).getroot().findall('string'):
        if e.get('formatted')=='false' or '%' not in e.text:continue
        text=e.text.replace('%%','')
        pattern=r'%(\d+)\$([sd])'
        require('%' not in re.sub(pattern,'',text),e.get('name'))
        mapping[e.get('name')]=sorted(re.findall(pattern,text))
    require(len(mapping)>=15 and (not formats or mapping==formats),str(xml))
    formats=mapping
print('OK: formatted placeholders, five densities and 27 backup exclusions')
