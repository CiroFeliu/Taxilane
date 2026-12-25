#!/usr/bin/env python3
import os
import re
import signal
import subprocess
import sys
import xml.etree.ElementTree as ElementTree
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
METADATA = ROOT / "gradle" / "verification-metadata.xml"
NAMESPACE = {"v": "https://schema.gradle.org/dependency-verification"}
COMPONENTS = re.compile(r"<components>.*</components>", re.DOTALL)
RESOLVE_EVERYTHING = ROOT / "scripts" / "resolve-every-configuration.init.gradle.kts"
GRADLE_ARGUMENTS = [
    "--init-script",
    str(RESOLVE_EVERYTHING),
    "--write-verification-metadata",
    "sha256",
    "--no-configuration-cache",
    "help",
    "resolveEveryConfiguration",
    ":desktopApp:resolveUndiscoveredDependencies",
]


class ChecksumChanged(Exception):
    pass


class NothingRecorded(Exception):
    pass


def recorded_checksums(content):
    checksums = {}
    for component in ElementTree.fromstring(content.encode()).iterfind("v:components/v:component", NAMESPACE):
        module = ":".join(component.get(part, "") for part in ("group", "name", "version"))
        for artifact in component.iterfind("v:artifact", NAMESPACE):
            accepted = artifact.findall("v:sha256", NAMESPACE) + artifact.findall("v:sha256/v:also-trust", NAMESPACE)
            if accepted:
                checksums[f"{module} {artifact.get('name')}"] = {checksum.get("value") for checksum in accepted}
    return checksums


def changed_checksums(before, after):
    return [
        f"{artifact}: {', '.join(sorted(before[artifact]))} -> {', '.join(sorted(after[artifact]))}"
        for artifact in sorted(before.keys() & after.keys())
        if after[artifact] - before[artifact]
    ]


def update(file, generate, committed=None):
    original = file.read_text(encoding="utf-8")
    baselines = [original] if committed is None else [original, committed]
    try:
        file.write_text(COMPONENTS.sub("<components/>", original), encoding="utf-8")
        generate()
        recorded = recorded_checksums(file.read_text(encoding="utf-8"))
        if not recorded:
            raise NothingRecorded("Gradle recorded no checksum.")
        changed = sorted(
            {line for baseline in baselines for line in changed_checksums(recorded_checksums(baseline), recorded)}
        )
        if changed:
            raise ChecksumChanged(
                "These artifacts have another checksum for a version already recorded:\n" + "\n".join(changed)
            )
    except BaseException:
        file.write_text(original, encoding="utf-8")
        raise


def committed_metadata():
    shown = subprocess.run(
        ["git", "show", f"HEAD:{METADATA.relative_to(ROOT).as_posix()}"], cwd=ROOT, capture_output=True
    )
    return shown.stdout.decode() if shown.returncode == 0 else None


def stop_on_signals():
    for name in ("SIGTERM", "SIGHUP"):
        if hasattr(signal, name):
            signal.signal(getattr(signal, name), lambda number, _: sys.exit(128 + number))


def run_gradle():
    wrapper = ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew")
    subprocess.run([str(wrapper), *GRADLE_ARGUMENTS], cwd=ROOT, check=True)


def main():
    stop_on_signals()
    try:
        update(METADATA, run_gradle, committed_metadata())
    except (ChecksumChanged, NothingRecorded, subprocess.CalledProcessError) as error:
        print(f"{error}\n{METADATA.relative_to(ROOT)} was left as it was.", file=sys.stderr)
        return 1
    print(f"Updated {METADATA.relative_to(ROOT)}. Review its diff before committing it.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
