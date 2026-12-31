from pathlib import Path
import io, re, zipfile
root=Path(__file__).resolve().parent
rows=(root/'build/verify/notice-artifacts.tsv').read_text().splitlines()
assert rows, 'Runtime inventory empty'
lines=['JusTVH – Third-party inventory','Automatically collected from resolved runtime archives.', 'Not a complete legal clearance: source provenance, missing notices, native components and source distribution obligations require manual review.', '']
seen=set()
def scan(z, prefix, depth=0):
    for name in sorted(z.namelist()):
        base=name.rsplit('/',1)[-1]
        if re.match(r'(?i)^(license|licence|notice|copying|copyright|third.party)([._-].*|s)?$',base) and not name.endswith('/'):
            data=z.read(name)
            if len(data)>2000000 or b'\x00' in data: continue
            text=data.decode('utf-8',errors='replace')
            if text not in seen:
                seen.add(text);lines.extend([prefix+'/'+name,text,''])
        elif depth==0 and name.endswith('.jar'):
            with zipfile.ZipFile(io.BytesIO(z.read(name))) as inner: scan(inner,prefix+'/'+name,1)
for row in rows:
    coord,path=row.split('\t',1)
    lines.extend(['=== '+coord+' ===',''])
    if zipfile.is_zipfile(path):
        before=len(seen)
        with zipfile.ZipFile(path) as z: scan(z,coord)
        if len(seen)==before: lines.append('No additional unique notice text found in this archive; review upstream license.')
    else: lines.append('Non-archive artifact; review upstream license.')
    lines.append('')
licences=root/'app/src/main/assets/licenses'
for path in sorted(licences.glob('*.txt')):
    lines.extend(['--- '+path.stem+' ---',path.read_text(encoding='utf-8'),''])
output=root/'app/src/main/assets/third-party-notices.txt'
output.parent.mkdir(parents=True,exist_ok=True)
output.write_text('\n'.join(lines),encoding='utf-8')
