from pathlib import Path
import xml.etree.ElementTree as ET
import re
main = Path('app/src/main')
base = None
for lang in ('en', 'de', 'es', 'ru', 'cs', 'sk', 'pl', 'fr'):
    path = main / 'res' / ('values' if lang == 'en' else 'values-'+lang) / 'strings.xml'
    rows = ET.parse(path).findall('string')
    keys = {row.attrib['name'] for row in rows}
    if len(keys) != len(rows):
        raise SystemExit('Duplicate resource in '+lang)
    for row in rows:
        key = row.attrib['name']
        if not (row.text or '').strip('" ').strip() and key not in ('ui__23', 'ui__223'):
            raise SystemExit('Empty resource in '+lang+' '+key)
    if base is None:
        base = keys
    if keys != base:
        raise SystemExit('Resource mismatch in '+lang+' '+repr(sorted(keys ^ base)))
used = set()
for path in (main / 'java').rglob('*.java'):
    used.update(re.findall(r'(?<!\.)\bR\.string\.(\w+)', path.read_text(encoding='utf-8')))
if used - base:
    raise SystemExit('Unresolved resource '+repr(sorted(used-base)))
print('OK: 8 locales with %d matching string keys each, %d references checked' % (len(base),len(used)))

# Post-build check. All localised resources must survive resource packaging.
import sys
if len(sys.argv) > 1:
    name = None
    got = {k: set() for k in base}
    wanted = {'', 'de', 'es', 'ru', 'cs', 'sk', 'pl', 'fr'}
    with open(sys.argv[1], encoding='utf-8') as dump:
        for line in dump:
            if line.lstrip().startswith('resource '):
                m = re.match(r'^\s*resource \S+ string/(\w+)\b', line)
                name = m[1] if m else None
            if name in got:
                lang = re.match(r'^\s+\(([^)]*)\)', line)
                if lang:
                    got[name].add(lang[1])
    missing = {k:sorted(wanted-v) for k,v in got.items() if not wanted <= v}
    if missing:
        raise SystemExit('APK locale resources missing '+repr(list(missing.items())[:5]))
    print('OK: %d translated entries in the compiled APK' % (len(got)*len(wanted)))
