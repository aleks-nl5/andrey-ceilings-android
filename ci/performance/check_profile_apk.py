import argparse
import hashlib
import json
from pathlib import Path
import zipfile

parser = argparse.ArgumentParser()
parser.add_argument("apk", type=Path)
parser.add_argument("--control", action="store_true")
parser.add_argument("--control-receipt", type=Path)
args = parser.parse_args()
result = {"apk_sha256": hashlib.sha256(args.apk.read_bytes()).hexdigest(),
          "apk_bytes": args.apk.stat().st_size, "profiles": {}}
with zipfile.ZipFile(args.apk) as archive:
    for name in ("baseline.prof", "baseline.profm"):
        key = "assets/dexopt/" + name
        if key not in archive.namelist():
            if args.control:
                continue
            raise ValueError(f"Missing {key}")
        info = archive.getinfo(key)
        data = archive.read(key)
        if not args.control:
            if not data or info.compress_type != zipfile.ZIP_STORED:
                raise ValueError(f"Empty or compressed {key}")
            if name == "baseline.prof" and len(data) >= 1_500_000:
                raise ValueError("Binary profile exceeds Android size limit")
        result["profiles"][name] = {"bytes": len(data), "sha256": hashlib.sha256(data).hexdigest(),
                                     "compression": info.compress_type}
if args.control_receipt:
    control = json.loads(args.control_receipt.read_text())
    previous = control["profiles"].get("baseline.prof", {}).get("sha256")
    if result["profiles"]["baseline.prof"]["sha256"] == previous:
        raise ValueError("Candidate binary profile identical to library-only control")
print(json.dumps(result, indent=2))
