#!/usr/bin/env python3
"""Whole-file OTA signature for a recovery zip, as AOSP's signapk -w makes it.

usage: sign-zip.py <in.zip> <out.zip> <key.pk8> <cert.x509.pem>
       sign-zip.py --verify <zip> <cert.x509.pem>

LineageOS test builds accept AOSP's public testkey
(platform/build, target/product/security/testkey). Anyone can sign with it, so
it stops recovery's warning but proves nothing about who made the zip.
Needs openssl.
"""
import os
import struct
import subprocess
import sys
import tempfile

EOCD = b"PK\x05\x06"


def run(*args):
    return subprocess.run(args, check=True, capture_output=True).stdout


def sign(src, dst, key, cert):
    data = open(src, "rb").read()
    assert data[-22:-18] == EOCD and data[-2:] == b"\0\0", "zip already has a comment"
    body = data[:-2]  # everything up to the comment length is signed
    with tempfile.TemporaryDirectory() as d:
        pem, msg = os.path.join(d, "k.pem"), os.path.join(d, "m")
        run("openssl", "pkcs8", "-inform", "DER", "-nocrypt", "-in", key, "-out", pem)
        open(msg, "wb").write(body)
        # recovery picks the digest from the certificate's own signature algorithm
        text = run("openssl", "x509", "-in", cert, "-noout", "-text").decode()
        md = "sha256" if "sha256With" in text else "sha1"
        # and reads a bare RSA signature, so no signed attributes
        sig = run("openssl", "cms", "-sign", "-binary", "-noattr", "-md", md,
                  "-signer", cert, "-inkey", pem, "-outform", "DER", "-in", msg)
    comment = b"signed by SignApk\0" + sig
    total = len(comment) + 6
    comment += struct.pack("<HHH", len(sig) + 6, 0xFFFF, total)
    assert EOCD not in comment
    open(dst, "wb").write(body + struct.pack("<H", total) + comment)


def verify(path, cert):
    data = open(path, "rb").read()
    start, magic, total = struct.unpack("<HHH", data[-6:])
    assert magic == 0xFFFF, "no whole-file signature"
    eocd = len(data) - total - 22
    assert data[eocd:eocd + 4] == EOCD and data.find(EOCD, eocd + 4) < 0, "bad zip end"
    with tempfile.TemporaryDirectory() as d:
        msg, sig = os.path.join(d, "m"), os.path.join(d, "s")
        open(msg, "wb").write(data[:eocd + 20])
        open(sig, "wb").write(data[-start:-6])
        run("openssl", "cms", "-verify", "-binary", "-inform", "DER", "-in", sig,
            "-content", msg, "-certfile", cert, "-nointern", "-noverify", "-out", os.devnull)
        info = run("openssl", "cms", "-cmsout", "-print", "-inform", "DER", "-in", sig).decode()
    assert "signedAttrs:\n          <ABSENT>" in info, "has signed attributes"
    print("signature OK:", path)


if sys.argv[1] == "--verify":
    verify(*sys.argv[2:])
else:
    sign(*sys.argv[1:])
