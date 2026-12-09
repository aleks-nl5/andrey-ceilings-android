"""Verify the PERF pair and expose exact DEX and packaged profile identities."""
import hashlib
import json
from pathlib import Path
import sys
import zipfile

root = Path(sys.argv[1])
result = {}
for mode in ("control", "profiled"):
    with zipfile.ZipFile(root / f"libellaro-perf-{mode}.apk") as apk:
        entries = {}
        for name in apk.namelist():
            if name.startswith("META-INF/") or name.endswith("/"):
                continue
            data = apk.read(name)
            entries[name] = hashlib.sha256(data).hexdigest()
        result[mode] = entries

control, profiled = result["control"], result["profiled"]
changed = sorted(name for name in control.keys() | profiled.keys()
                 if control.get(name) != profiled.get(name))
dex = lambda name: name.startswith("classes") and name.endswith(".dex") and "/" not in name
unexpected = [name for name in changed if not dex(name) and not name.startswith("assets/dexopt/")]
if unexpected:
    raise ValueError(f"Unexpected APK payload differences: {unexpected}")
if "assets/dexopt/baseline.prof" not in changed:
    raise ValueError("No treatment difference in packaged profile")
report = {
    "changed_entries": changed,
    "dex_payloads_identical": not any(dex(name) for name in changed),
    "control_profile_sha256": control["assets/dexopt/baseline.prof"],
    "profiled_profile_sha256": profiled["assets/dexopt/baseline.prof"],
    "note": "DEX differences can reflect startup layout; not proof of optimal layout or speed."
}
(root / "pair-evidence.json").write_text(json.dumps(report, indent=2) + "\n")
print(json.dumps(report, indent=2))
