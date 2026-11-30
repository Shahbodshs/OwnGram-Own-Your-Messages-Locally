"""Generate matching Android and Teamgram public authentication configuration."""

import argparse
import re
import subprocess
from hashlib import sha1
from pathlib import Path


def openssl(executable, pem, *args):
    return subprocess.run(
        [executable, "rsa", "-RSAPublicKey_in", *args],
        input=pem, check=True, stdout=subprocess.PIPE,
    ).stdout


def tl_bytes(value):
    length = len(value)
    prefix = bytes([length]) if length < 254 else b"\xfe" + length.to_bytes(3, "little")
    encoded = prefix + value
    return encoded + bytes(-len(encoded) % 4)


def read_public_key(executable, pem):
    if not re.fullmatch(
        rb"-----BEGIN RSA PUBLIC KEY-----\r?\n[A-Za-z0-9+/=\r\n]+-----END RSA PUBLIC KEY-----\s*",
        pem,
    ):
        raise ValueError("Supply only a PKCS#1 RSA PUBLIC KEY PEM.")
    canonical = openssl(executable, pem, "-RSAPublicKey_out").decode("ascii").replace("\r\n", "\n")
    details = openssl(executable, pem, "-noout", "-text", "-modulus").decode("ascii").replace("\r\n", "\n")
    modulus_line = re.search(r"^Modulus=([0-9A-F]+)$", details, re.MULTILINE)
    exponent_line = re.search(r"^Exponent:\s+(\d+)", details, re.MULTILINE | re.IGNORECASE)
    if modulus_line is None or exponent_line is None:
        raise ValueError("OpenSSL did not return an RSA modulus and exponent.")
    modulus = int(modulus_line[1], 16)
    exponent = int(exponent_line[1])
    if modulus.bit_length() != 2048 or exponent != 65537:
        raise ValueError("This MTProto client requires a 2048-bit RSA key with exponent 65537.")
    encoded = tl_bytes(modulus.to_bytes(256, "big")) + tl_bytes(exponent.to_bytes(3, "big"))
    # MTProto RSA fingerprint: the last eight bytes of SHA-1 over the two TL byte strings.
    return canonical, int.from_bytes(sha1(encoded).digest()[-8:], "little")


def gateway_config(template, fingerprint):
    template = re.sub(r"(?m)^Telemetry:\s*\n(?:[ \t]+[^\n]*\n)*", "", template)
    template = template.replace('Level: debug', 'Level: error')
    template, key_entries = re.subn(
        r'(?m)^([ \t]*(?:- )?KeyFile:)[ \t]*[^\n]+$',
        r'\1 "/app/etc/server_pkcs1.key"', template,
    )
    template, fingerprint_entries = re.subn(
        r'(?m)^([ \t]*KeyFingerprint:)[ \t]*[^\n]+$',
        lambda match: f'{match[1]} "{fingerprint}"', template,
    )
    if key_entries != 2 or fingerprint_entries != 2:
        raise ValueError("Expected the pinned Teamgram gateway template with both key settings.")
    return template


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("public_key", type=Path)
    parser.add_argument("template", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    _, fingerprint = read_public_key("openssl", args.public_key.read_bytes())
    args.output.write_text(gateway_config(args.template.read_text(), fingerprint), newline="\n")
    print(f"MTProto fingerprint: {fingerprint:016x}")
