#!/usr/bin/env python3
"""Emit release metadata directly from the packaged LearnUp APK."""

import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess


def manifest(apk: Path, aapt: Path) -> dict:
    if not re.fullmatch(r"[a-zA-Z0-9._-]+\.apk", apk.name):
        raise ValueError("Use a release asset name with ASCII letters, digits, dots, underscores and hyphens.")
    badging = subprocess.run(
        [str(aapt), "dump", "badging", str(apk)], check=True, text=True, capture_output=True
    ).stdout
    package = re.search(
        r"^package: name='([^']+)' versionCode='([0-9]+)' versionName='([^']+)'",
        badging,
        re.M,
    )
    minimum = re.search(r"^sdkVersion:'([0-9]+)'", badging, re.M)
    if not package or not minimum or package[1] != "br.com.learnup.app":
        raise ValueError("This is not a LearnUp APK with valid package metadata.")
    if not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+(?:-[0-9A-Za-z.-]+)?", package[3]):
        raise ValueError("Version name must match the release tag format without the v prefix.")

    with apk.open("rb") as stream:
        checksum = hashlib.file_digest(stream, "sha256").hexdigest()
    return {
        "applicationId": package[1],
        "version": package[3],
        "versionCode": int(package[2]),
        "minSdk": int(minimum[1]),
        "apk": apk.name,
        "size": apk.stat().st_size,
        "sha256": checksum,
    }


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--aapt", type=Path, required=True)
    args = parser.parse_args()
    print(json.dumps(manifest(args.apk, args.aapt), indent=2))


if __name__ == "__main__":
    main()
