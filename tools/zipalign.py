#!/usr/bin/env python3
"""Aligns uncompressed ZIP entries (such as resources.arsc) to 4-byte boundaries."""

import struct
import sys
import zipfile


def align_apk(src_path: str, dst_path: str) -> None:
    with zipfile.ZipFile(src_path, "r") as zin:
        entries = [(info, zin.read(info.filename)) for info in zin.infolist()]

    with zipfile.ZipFile(dst_path, "w") as zout:
        for src_info, data in entries:
            dst_info = zipfile.ZipInfo(src_info.filename, date_time=src_info.date_time)
            dst_info.compress_type = src_info.compress_type
            dst_info.external_attr = src_info.external_attr
            dst_info.create_system = src_info.create_system

            if dst_info.compress_type == zipfile.ZIP_STORED:
                # Compute offset where file payload will start:
                # current stream pos + 30 (LFH fixed) + encoded filename length
                current_pos = zout.fp.tell()
                name_bytes = dst_info.filename.encode("utf-8")
                base_data_offset = current_pos + 30 + len(name_bytes)
                pad = (4 - (base_data_offset % 4)) % 4
                if pad:
                    dst_info.extra = b"\x00" * pad

            zout.writestr(dst_info, data)

    # Verify alignment of every stored entry in the generated APK
    with open(dst_path, "rb") as f:
        blob = f.read()

    pos = 0
    while pos + 4 <= len(blob):
        sig = struct.unpack_from("<I", blob, pos)[0]
        if sig != 0x04034B50:
            break
        (_, _, _, comp_method, _, _, _, comp_size, _, name_len, extra_len) = struct.unpack_from(
            "<IHHHHHIIIHH", blob, pos
        )
        data_offset = pos + 30 + name_len + extra_len
        name = blob[pos + 30 : pos + 30 + name_len].decode("utf-8", errors="replace")
        if comp_method == 0 and (data_offset % 4) != 0:
            raise RuntimeError(f"Alignment failed for {name}: offset {data_offset}")
        pos = data_offset + comp_size


if __name__ == "__main__":
    if len(sys.argv) != 3:
        print(f"Usage: {sys.argv[0]} <input.apk> <aligned.apk>", file=sys.stderr)
        sys.exit(1)
    align_apk(sys.argv[1], sys.argv[2])
