"""Verify the runtime inventory for this source tag, before packaging assets."""
from pathlib import Path
from hashlib import sha256
root = Path(__file__).resolve().parents[1]
def row(line):
    coordinate, filename = line.split('\t', 1)
    path = Path(filename)
    return '\t'.join((coordinate, path.name, sha256(path.read_bytes()).hexdigest()))
expected = set((root/'docs/runtime-sha256.tsv').read_text().splitlines())
actual = {row(line) for line in set((root/'build/verify/notice-artifacts.tsv').read_text().splitlines())}
if not expected or actual != expected:
    raise SystemExit('Runtime dependencies changed. Verify provenance and licences first.\n' +
                     '\n'.join(sorted(actual ^ expected)))
print('OK: SHA-256 verified for', len(actual), 'distinct Android runtime archives')
