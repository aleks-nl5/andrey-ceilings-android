"""D0A disposable interoperability test. Requires JDK and Python cryptography."""
import base64
import hashlib
import pathlib
import subprocess
import tempfile
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec

DOMAIN = b"LIBELLARO-D0A-LICENSE-V1\0"

def b64(b):
    return base64.urlsafe_b64encode(b).rstrip(b"=").decode("ascii")

def decode(s):
    return base64.urlsafe_b64decode(s + "=" * (-len(s) % 4))

def public(k):
    return k.public_key().public_bytes(serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo)

def payload(issuer, device):
    return DOMAIN + hashlib.sha256(issuer).digest() + hashlib.sha256(device).digest() + bytes(range(16))

def main():
    with tempfile.TemporaryDirectory() as tmp:
        src = pathlib.Path(__file__).with_name("LicenseProbe.java")
        subprocess.run(["javac", "-d", tmp, str(src)], check=True)
        def java(*args):
            return subprocess.check_output(["java", "-cp", tmp, "LicenseProbe", *args], text=True).strip()
        i, d, token = java("emit").splitlines()
        _, p, s = token.split(".")
        data = decode(p)
        assert data[:-16] == payload(decode(i), decode(d))[:-16]
        serialization.load_der_public_key(decode(i)).verify(decode(s), data, ec.ECDSA(hashes.SHA256()))
        print("PASS Java -> Python and Java possession self-check")
        issuer, device, foreign = [ec.generate_private_key(ec.SECP256R1()) for _ in range(3)]
        ib, db, fb = map(public, (issuer, device, foreign))
        data = payload(ib, db)
        sig = issuer.sign(data, ec.ECDSA(hashes.SHA256()))
        token = "D0A1." + b64(data) + "." + b64(sig)
        def expect(name, candidate, expected, i=ib, d=db):
            result = java("verify", b64(i), b64(d), candidate)
            if result != expected:
                raise AssertionError(name + ": " + result)
            print("PASS " + name)
        expect("Python -> Java", token, "VALID")
        expect("foreign device", token, "INVALID", d=fb)
        expect("foreign issuer", token, "INVALID", i=fb)
        expect("payload tamper", "D0A1." + b64(data[:-1] + b"\xff") + "." + b64(sig), "INVALID")
        expect("signature tamper", "D0A1." + b64(data) + "." + b64(sig[:-1] + bytes([sig[-1] ^ 1])), "INVALID")
        expect("wrong version", token.replace("D0A1.", "D0A2.", 1), "INVALID")
        expect("noncanonical padding", token + "=", "INVALID")
        expect("extra field", token + ".x", "INVALID")
        expect("oversized", "x" * 513, "INVALID")
        expect("malformed", "D0A1.!.", "INVALID")
        expect("empty", "", "INVALID")

if __name__ == "__main__":
    main()
