"""Check that the 64-bit native libraries in an APK are ready for 16 KB-page devices.

Newer Android devices use 16 KB memory pages. A native library that is not
built for them can crash the app when it loads, and Google Play warns about an
app that ships one. The app has no native code of its own; its libraries come
from dependencies (CameraX, ML Kit's barcode scanner), so a dependency update
is what changes them.

For each library under lib/arm64-v8a/ and lib/x86_64/ (16 KB pages are 64-bit
only), this checks:

- every loadable segment is aligned to at least 16 KB;
- the library is stored uncompressed at a 16 KB-aligned offset in the APK, so
  Android can map it straight from the file;
- the NDK it was built with, read from its .note.android.ident note, is at
  least MIN_NDK. Libraries built with an older NDK can still crash on a 16 KB
  device even when aligned, which is what Play warned about for CameraX 1.4.1's
  libraries (NDK r25c).

Usage: python3 check-native-libs.py path/to/app.apk [...]
Exits non-zero and names each library that fails.
"""

from __future__ import annotations

import re
import struct
import sys
import zipfile

PAGE = 16 * 1024
ABIS = ("arm64-v8a", "x86_64")
# The oldest NDK accepted. CameraX 1.5 and later and ML Kit's barcode scanner
# 17.3.0 are built with r27.
MIN_NDK = (27, "")
PT_LOAD = 1


def ndk_version(text: str):
    """'r27' -> (27, ''), 'r25c' -> (25, 'c'); None for anything else."""
    match = re.fullmatch(r"r(\d+)([a-z]?)", text)
    return (int(match.group(1)), match.group(2)) if match else None


def elf64_sections(data: bytes):
    """{section name: (offset, size)} of a little-endian 64-bit ELF file."""
    shoff, = struct.unpack_from("<Q", data, 0x28)
    shentsize, shnum, shstrndx = struct.unpack_from("<HHH", data, 0x3A)
    headers = [struct.unpack_from("<IIQQQQIIQQ", data, shoff + i * shentsize) for i in range(shnum)]
    names_at = headers[shstrndx][4]
    sections = {}
    for header in headers:
        start = names_at + header[0]
        name = data[start:data.index(b"\0", start)].decode("ascii", "replace")
        sections[name] = (header[4], header[5])
    return sections


def load_alignments(data: bytes):
    """The alignment of each loadable segment of a little-endian 64-bit ELF file."""
    phoff, = struct.unpack_from("<Q", data, 0x20)
    phentsize, phnum = struct.unpack_from("<HH", data, 0x36)
    aligns = []
    for i in range(phnum):
        at = phoff + i * phentsize
        p_type, = struct.unpack_from("<I", data, at)
        if p_type == PT_LOAD:
            aligns.append(struct.unpack_from("<Q", data, at + 0x30)[0])
    return aligns


def ndk_of(data: bytes):
    """The NDK version text the library's .note.android.ident note records, or None."""
    note = elf64_sections(data).get(".note.android.ident")
    if note is None:
        return None
    body = data[note[0]:note[0] + note[1]]
    namesz, descsz, _ = struct.unpack_from("<III", body, 0)
    desc = body[12 + (namesz + 3) // 4 * 4:][:descsz]
    # The description is the API level (4 bytes), then the NDK version and build number (64 bytes each).
    return desc[4:68].split(b"\0", 1)[0].decode("ascii", "replace") if len(desc) >= 68 else None


def data_offset(apk: zipfile.ZipFile, info: zipfile.ZipInfo) -> int:
    """Where an entry's bytes start in the APK: after its local header, name and extra field."""
    apk.fp.seek(info.header_offset)
    header = apk.fp.read(30)
    name_len, extra_len = struct.unpack_from("<HH", header, 26)
    return info.header_offset + 30 + name_len + extra_len


LIBRARY = re.compile(r"lib/(?:arm64-v8a|x86_64)/[^/]+\.so")


def alignment_problems(data: bytes):
    low = min(load_alignments(data), default=0)
    return [] if low >= PAGE else [f"segments aligned to {low} bytes, not 16 KB"]


def storage_problems(apk: zipfile.ZipFile, info: zipfile.ZipInfo):
    if info.compress_type != zipfile.ZIP_STORED:
        return ["compressed in the APK, so it cannot be mapped from the file"]
    return [] if data_offset(apk, info) % PAGE == 0 else ["stored at an offset that is not a multiple of 16 KB"]


def ndk_problems(data: bytes):
    text = ndk_of(data)
    version = ndk_version(text) if text else None
    if version is None:
        return [f"records no NDK version ({text!r})"]
    return [] if version >= MIN_NDK else [f"built with NDK {text}, older than r{MIN_NDK[0]}{MIN_NDK[1]}"]


def library_problems(apk: zipfile.ZipFile, info: zipfile.ZipInfo):
    """Each way one library is not ready for 16 KB pages."""
    data = apk.read(info)
    if data[:6] != b"\x7fELF\x02\x01":
        return ["not a little-endian 64-bit ELF library"]
    return [*alignment_problems(data), *storage_problems(apk, info), *ndk_problems(data)]


def problems(path: str):
    """(each problem, named by its library; how many 64-bit libraries were checked)."""
    with zipfile.ZipFile(path) as apk:
        libraries = [info for info in apk.infolist() if LIBRARY.fullmatch(info.filename)]
        found = [f"{info.filename}: {problem}" for info in libraries for problem in library_problems(apk, info)]
    if not libraries:
        found.append(f"no 64-bit native libraries found in {path}")
    return found, len(libraries)


def main(argv) -> int:
    if not argv:
        print(__doc__.strip().splitlines()[-2], file=sys.stderr)
        return 2
    failed = False
    for path in argv:
        found, checked = problems(path)
        for line in found:
            print(f"{path}: {line}")
        if found:
            failed = True
        else:
            print(f"{path}: {checked} 64-bit native libraries ready for 16 KB pages")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
