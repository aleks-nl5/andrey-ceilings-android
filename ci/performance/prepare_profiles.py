#!/usr/bin/env python3
"""Verify AndroidX profile collection and prepare candidate source profiles."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import xml.etree.ElementTree as ET

RULE = re.compile(r"([HSP]*)(L[^;]+;(?:->.+)?)")
OWNED = "Lcom/libellaro/"
LEGACY_OWNED = "Lcom/andreyceilings/"
PINNED = {
    "rootNavigation-baseline": "570634e580fd397cef8a5a260a04bc1d36a57705786812472849cc4741f3b70a",
    "startup-startup": "ddfe9d55c7830a0e5af64ef0902f0a7b637390cf9fed5a849ad2d35f33528ac0",
}


def exactly_one(paths):
    paths = sorted(paths)
    if len(paths) != 1:
        raise ValueError(f"Expected exactly one file, found {paths}")
    return paths[0]


def digest(data):
    return hashlib.sha256(data).hexdigest()


def read_rules(path, owned=OWNED):
    data = path.read_bytes()
    rules = {}
    for line in data.decode("utf-8").splitlines():
        if not line.strip() or line.startswith("#"):
            continue
        match = RULE.fullmatch(line)
        if not match:
            raise ValueError(f"Invalid profile rule in {path.name}")
        flags, descriptor = match.groups()
        if "BenchmarkFixtureActivity" in descriptor or descriptor.startswith(f"{owned}performance/"):
            raise ValueError("Benchmark-only code in profile")
        if owned == OWNED and (LEGACY_OWNED in descriptor or "$AndreyCeilings_shared(" in descriptor):
            raise ValueError(f"Stale Android namespace or module name in {path.name}")
        rules.setdefault(descriptor, set()).update(flags)
    if not any(key.startswith(owned) for key in rules):
        raise ValueError(f"No app-owned rules: {path.name}")
    return data, rules


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, required=True)
    parser.add_argument("--source", required=True)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--recover-run-5", action="store_true")
    args = parser.parse_args()
    receipt = dict(line.split("=", 1) for line in
                   (args.root / "performance-receipt/source.txt").read_text().splitlines())
    if receipt != {"source": args.source, "operation": "generate", "fixture": "benchmark-rectangle-v1"}:
        raise ValueError("Unexpected generation source/operation/fixture")
    if args.recover_run_5 and args.source != "9015609447500b4b9bf012afd0943806768c2a44":
        raise ValueError("Unexpected recovery source")
    # Keep the original inputs and output reproducible for the pinned historical receipt.
    owned = LEGACY_OWNED if args.recover_run_5 else OWNED
    test_class = f"{owned[1:-1].replace('/', '.')}.performance.GenerateProfiles"
    build = args.root / "performance/build/outputs"
    xml = exactly_one((build / "androidTest-results").rglob("TEST-*.xml"))
    suite = ET.parse(xml).getroot()
    cases = list(suite.iter("testcase"))
    if len(cases) != 2 or {c.get("name") for c in cases} != {"startup", "rootNavigation"}:
        raise ValueError("Missing or unexpected generation tests")
    for case in cases:
        if case.get("classname") != test_class or len(case):
            raise ValueError("Failed/skipped generation testcase")
    for node in suite.iter():
        if node.tag in ("testsuite", "testsuites") and any(int(node.get(k, 0)) for k in ("failures", "errors", "skipped")):
            raise ValueError("Generation test report not green")
    output = build / "connected_android_test_additional_output"
    inventories = {}
    profiles = {}
    for name in PINNED:
        path = exactly_one(output.rglob(f"GenerateProfiles_{name}-prof.txt"))
        data, rules = read_rules(path, owned)
        sha = digest(data)
        if args.recover_run_5 and sha != PINNED[name]:
            raise ValueError(f"Recovery SHA mismatch: {path.name}")
        profiles[name] = (data, rules)
        inventories[name] = {"sha256": sha, "rules": len(rules),
                             "app_owned_rules": sum(k.startswith(owned) for k in rules)}
    startup_data, startup = profiles["startup-startup"]
    _, baseline = profiles["rootNavigation-baseline"]
    missing = len(startup.keys() - baseline.keys())
    for descriptor, flags in startup.items():
        baseline.setdefault(descriptor, set()).update(flags)
    merged = ("\n".join("".join(f for f in "HSP" if f in flags) + descriptor
                        for descriptor, flags in sorted(baseline.items())) + "\n").encode()
    candidate = args.out / "candidate-profiles"
    candidate.mkdir(parents=True, exist_ok=True)
    (candidate / "baseline-prof.txt").write_bytes(merged)
    (candidate / "startup-prof.txt").write_bytes(startup_data)
    report = {"source": args.source, "fixture": receipt["fixture"], "tests": 2,
              "recovered_run": 48189752326 if args.recover_run_5 else None,
              "inputs": inventories, "startup_descriptors_missing_from_interaction": missing,
              "candidate": {"baseline_rules": len(baseline), "baseline_sha256": digest(merged),
                            "startup_rules": len(startup), "startup_sha256": digest(startup_data)}}
    args.out.mkdir(parents=True, exist_ok=True)
    (args.out / "prepared-profile-inventory.json").write_text(json.dumps(report, indent=2) + "\n")
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    main()
