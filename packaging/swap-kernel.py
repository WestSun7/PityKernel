#!/usr/bin/env python3
"""Replace only the kernel in a known-good boot.img (header version 2).

usage: swap-kernel.py <template boot.img> <Image.gz> <output boot.img>

Every header field, the ramdisk and the dtb stay as they are in the template;
only kernel_size and the image id change.
"""
import hashlib
import struct
import sys


def pad(b, page):
    return b + b"\0" * (-len(b) % page)


def image_id(parts):
    h = hashlib.sha1()
    for p in parts:
        h.update(p)
        h.update(struct.pack("<I", len(p)))
    return h.digest().ljust(32, b"\0")


tpl = open(sys.argv[1], "rb").read()
kernel = open(sys.argv[2], "rb").read()
assert tpl[:8] == b"ANDROID!", "not a boot image"
ksize, _, rsize, _, ssize, _, _, page, version = struct.unpack("<9I", tpl[8:44])
assert version == 2, "header version 2 expected"
dtbo_size = struct.unpack("<I", tpl[1632:1636])[0]
hdr_size, dtb_size = struct.unpack("<II", tpl[1644:1652])
assert hdr_size == 1660

off, sections = page, []
for size in (ksize, rsize, ssize, dtbo_size, dtb_size):
    sections.append(tpl[off:off + size])
    assert len(sections[-1]) == size, "template is truncated"
    off += size + (-size % page)
# Prove the layout is understood before relying on it. (The id field is no
# help here: the one in the v1.4 image does not match its contents.)
assert off == len(tpl), "unexpected data after the last section"
assert sections[1][:2] == b"\x1f\x8b", "gzip ramdisk expected"
assert sections[4][:4] == b"\xd0\x0d\xfe\xed", "no dtb where one should be"

sections[0] = kernel
hdr = bytearray(tpl[:page])
hdr[8:12] = struct.pack("<I", len(kernel))
hdr[576:608] = image_id(sections)
out = pad(bytes(hdr), page) + b"".join(pad(s, page) for s in sections)
open(sys.argv[3], "wb").write(out)
print("kernel %d -> %d bytes, image %d bytes" % (ksize, len(kernel), len(out)))
