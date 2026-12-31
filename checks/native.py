"""Check 64-bit ELF PT_LOAD alignment separately from ZIP alignment."""
import sys
import struct
import zipfile

with zipfile.ZipFile(sys.argv[1]) as apk:
    for abi in ('armeabi-v7a', 'arm64-v8a'):
        if 'lib/' + abi + '/libvlc.so' not in apk.namelist():
            sys.exit('Missing VLC for ' + abi)
    for name in apk.namelist():
        if not (name.startswith('lib/arm64-v8a/') and name.endswith('.so')):
            continue
        data = apk.read(name)
        if data[:6] != b'\x7fELF\x02\x01':
            sys.exit('Unexpected ELF header: ' + name)
        start, = struct.unpack_from('<Q', data, 32)
        width, count = struct.unpack_from('<HH', data, 54)
        loads = []
        for off in range(start, start + count * width, width):
            ptype, _, offset, vaddr, _, _, _, align = struct.unpack_from('<IIQQQQQQ', data, off)
            if ptype == 1:
                if align < 16384 or (vaddr-offset) % 16384:
                    sys.exit('16 KiB check failed: ' + name)
                loads.append(align)
        if not loads:
            sys.exit('No loadable segment: ' + name)
        print(name, 'minimum PT_LOAD alignment', min(loads))
