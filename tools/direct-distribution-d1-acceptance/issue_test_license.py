"""PUBLIC DISPOSABLE D1 acceptance issuer. Never use for production licenses.

P-256 scalar 1 is intentionally public. Only the isolated
com.libellaro.app.activationtest acceptance APK trusts this issuer.
Requires Python cryptography (same as the D0 interoperability test).
"""
import argparse
import base64
import hashlib
import uuid
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec


def b64(data):
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def spki(key):
    return key.public_bytes(serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo)


def issue(request):
    if len(request) != 127 or not request.startswith("LBR1."):
        raise ValueError("Invalid request")
    encoded = request[5:]
    raw = base64.urlsafe_b64decode(encoded + "=" * (-len(encoded) % 4))
    if len(raw) != 91 or b64(raw) != encoded:
        raise ValueError("Noncanonical SPKI")
    device = serialization.load_der_public_key(raw)
    if not isinstance(device, ec.EllipticCurvePublicKey) or not isinstance(device.curve, ec.SECP256R1) or spki(device) != raw:
        raise ValueError("Invalid P-256 SPKI")
    issuer = ec.derive_private_key(1, ec.SECP256R1())
    data = (b"LIBELLARO-LICENSE-V1\0" + hashlib.sha256(spki(issuer.public_key())).digest()
            + hashlib.sha256(raw).digest() + uuid.uuid4().bytes)
    signature = issuer.sign(data, ec.ECDSA(hashes.SHA256()))
    issuer.public_key().verify(signature, data, ec.ECDSA(hashes.SHA256()))
    return "LBL1." + b64(data) + "." + b64(signature)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Issue a disposable D1 acceptance license only")
    parser.add_argument("request")
    print(issue(parser.parse_args().request))
