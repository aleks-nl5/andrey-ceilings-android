#!/usr/bin/env python3
"""Collect Android launch observations on a device with a synthetic dataset."""

import argparse
import hashlib
import json
import re
import subprocess
import sys
import time
from datetime import datetime, timezone
from pathlib import Path

PACKAGE = "com.andreyceilings.app"
ACTIVITY = f"{PACKAGE}/.MainActivity"
LAUNCH_FLAGS = {"cold": "0x10200000", "warm": "0x10008000", "hot": "0x10200000"}


class Adb:
    def __init__(self, serial):
        self.command = ["adb", "-s", serial]

    def run(self, *args, allowed=(0,)):
        result = subprocess.run(
            [*self.command, *args], capture_output=True, text=True, timeout=90
        )
        if result.returncode not in allowed:
            raise RuntimeError(f"ADB command failed ({args[0]}, exit {result.returncode})")
        return result.stdout.strip()

    def shell(self, *args, allowed=(0,)):
        return self.run("shell", *args, allowed=allowed)

    def pid(self):
        value = self.shell("pidof", PACKAGE, allowed=(0, 1))
        if value and not value.isdecimal():
            raise RuntimeError("The package has multiple processes. Isolate the test instance.")
        return int(value) if value else None

    def thermal_status(self):
        output = self.shell("dumpsys", "thermalservice")
        match = re.search(r"^\s*Thermal Status:\s*(\d+)\s*$", output, re.MULTILINE)
        return int(match[1]) if match else None

    def pss_kib(self):
        output = self.shell("dumpsys", "meminfo", "-s", PACKAGE)
        match = re.search(r"\bTOTAL PSS:\s*(\d+)\b", output)
        return int(match[1]) if match else None

    def launch(self, flags):
        output = self.shell(
            "am", "start", "-W", "--user", "current",
            "-a", "android.intent.action.MAIN",
            "-c", "android.intent.category.LAUNCHER",
            "-f", flags, "-n", ACTIVITY,
        )
        fields = dict(re.findall(r"^(\w+):[ \t]*(.+)$", output, re.MULTILINE))
        if fields.get("Status") != "ok":
            raise RuntimeError("Android did not report a successful Activity launch.")
        times = {}
        for label in ("ThisTime", "TotalTime", "WaitTime"):
            value = fields.get(label, "").strip()
            times[label] = int(value) if value.isdecimal() else None
        state = fields.get("LaunchState", "").strip().upper()
        return (state if state in {"COLD", "WARM", "HOT"} else None), times


def verify_apk(adb, apk):
    with apk.open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    installed = adb.shell("pm", "path", "--user", "current", PACKAGE)
    match = re.fullmatch(r"package:(/[A-Za-z0-9_./~=+@-]+\.apk)", installed)
    if not match:
        raise RuntimeError("Install the supplied single APK in the active Android user.")
    installed_digest = adb.shell("sha256sum", match[1]).split()
    if not installed_digest or installed_digest[0] != digest:
        raise RuntimeError("The installed APK differs from the supplied APK.")
    return digest


def measure(adb, mode):
    if mode == "cold":
        adb.shell("am", "force-stop", "--user", "current", PACKAGE)
    else:
        adb.launch(LAUNCH_FLAGS["hot"])
        time.sleep(5)
        adb.shell("input", "keyevent", "KEYCODE_HOME")

    time.sleep(2)
    thermal_before = adb.thermal_status()
    before = adb.pid()
    if (before is None) != (mode == "cold"):
        raise RuntimeError(f"Could not prepare the process for a {mode} launch.")

    state, times = adb.launch(LAUNCH_FLAGS[mode])
    after = adb.pid()
    time.sleep(5)
    pss = adb.pss_kib() if after is not None and adb.pid() == after else None
    process_matches = after is not None and (before is None or before == after)
    return {
        "requested_state": mode.upper(),
        "android_launch_state": state,
        "process_matches": process_matches,
        "matches_requested_state": state == mode.upper() and process_matches,
        "am_start_times_ms": times,
        "pss_after_5s_kib": pss,
        "thermal_status_before": thermal_before,
        "thermal_status_after": adb.thermal_status(),
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", required=True, help="Target from adb devices")
    parser.add_argument("--apk", required=True, type=Path, help="The installed single APK")
    parser.add_argument("--source", required=True, help="Full source SHA from the APK receipt")
    parser.add_argument("--dataset", required=True, choices=["small-v1", "project-15-v1"])
    parser.add_argument("--mode", required=True, choices=LAUNCH_FLAGS)
    parser.add_argument("--iterations", type=int, default=10)
    parser.add_argument("--refresh-hz", required=True, type=int, help="Observed display mode in Hz")
    parser.add_argument("--out", required=True, type=Path, help="New JSON report path")
    parser.add_argument("--synthetic-only", required=True, action="store_true",
                        help="Confirm this install contains only the synthetic test dataset")
    args = parser.parse_args()
    if not re.fullmatch(r"[a-fA-F0-9]{40}", args.source):
        parser.error("--source must be a full Git SHA")
    if not 1 <= args.iterations <= 50 or args.refresh_hz < 1:
        parser.error("--iterations must be 1–50 and --refresh-hz must be positive")

    adb = Adb(args.serial)
    report = {
        "schema": 1,
        "source_sha_from_receipt": args.source.lower(),
        "apk_sha256": verify_apk(adb, args.apk),
        "started_utc": datetime.now(timezone.utc).isoformat(),
        "dataset": args.dataset,
        "requested_state": args.mode.upper(),
        "device_model": adb.shell("getprop", "ro.product.model"),
        "android_api": adb.shell("getprop", "ro.build.version.sdk"),
        "android_build": adb.shell("getprop", "ro.build.version.incremental"),
        "observed_refresh_hz": args.refresh_hz,
        "requested_iterations": args.iterations,
        "samples": [],
    }

    with args.out.open("x", encoding="utf-8") as output:
        try:
            for index in range(args.iterations):
                sample = measure(adb, args.mode)
                report["samples"].append({"iteration": index + 1, **sample})
                result = sample["android_launch_state"] or "unclassified"
                print(f"{index + 1}/{args.iterations}: {result}", flush=True)
        except (RuntimeError, OSError, subprocess.SubprocessError):
            report["collection_interrupted"] = True
            raise
        finally:
            json.dump(report, output, ensure_ascii=False, indent=2)
            output.write("\n")

    if not all(sample["matches_requested_state"] for sample in report["samples"]):
        print("Review launch states before comparing samples.", file=sys.stderr)


if __name__ == "__main__":
    try:
        main()
    except (RuntimeError, OSError, subprocess.SubprocessError) as failure:
        sys.exit(f"Startup capture failed: {failure}")
