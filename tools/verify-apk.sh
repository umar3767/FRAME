#!/usr/bin/env bash
# Verify the exact APK supplied to the installer and write public evidence only.
set -euo pipefail
apk=${1:?APK path}
package=${2:?expected application ID}
report=${3:?report directory}
mkdir -p "$report"
sdk="${ANDROID_HOME:?}/build-tools/35.0.0"
"$sdk/apksigner" verify --verbose --print-certs "$apk" > "$report/signature.txt"
"$sdk/aapt" dump badging "$apk" > "$report/manifest.txt"
grep -F "package: name='$package'" "$report/manifest.txt" >/dev/null
grep '^native-code:' "$report/manifest.txt" | grep -F "'arm64-v8a'" | grep -F "'x86_64'" >/dev/null
"$sdk/zipalign" -c -P 16 4 "$apk"
if [[ "$package" == com.frame.eclipse ]] && grep -q '^application-debuggable' "$report/manifest.txt"; then
    echo 'Release APK is debuggable' >&2
    exit 1
fi
(cd "$(dirname "$apk")" && sha256sum "$(basename "$apk")") > "$report/SHA256SUMS.txt"
python3 - "$apk" > "$report/native-alignment.txt" <<'PY'
import io, struct, sys, zipfile
def inspect(name, data):
    if data.startswith(b'PK\x03\x04'):
        with zipfile.ZipFile(io.BytesIO(data)) as archive:
            for member in archive.infolist():
                if not member.is_dir():
                    inspect(name + '/' + member.filename, archive.read(member))
    elif data.startswith(b'\x7fELF'):
        if data[4:6] != b'\x02\x01':
            raise ValueError('Unexpected ELF class or byte order: '+name)
        offset = struct.unpack_from('<Q', data, 32)[0]
        size, count = struct.unpack_from('<HH', data, 54)
        alignments = [struct.unpack_from('<Q', data, pos+48)[0]
                      for pos in range(offset, offset+size*count, size)
                      if struct.unpack_from('<I', data, pos)[0] == 1]
        if not alignments or min(alignments) < 16384:
            raise ValueError('Unsupported LOAD alignment: '+name)
        print(name, hex(min(alignments)))
with zipfile.ZipFile(sys.argv[1]) as archive:
    for name in archive.namelist():
        if name.startswith(('lib/arm64-v8a/','lib/x86_64/')):
            inspect(name,archive.read(name))
PY
