#!/usr/bin/env python3
"""Build the pinned Xash3D Android Dedicated Engine as libxash_ded.so."""

from pathlib import Path
import argparse
import os
import shutil
import subprocess
import sys


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--source", required=True, type=Path)
    parser.add_argument("--build", required=True, type=Path)
    parser.add_argument("--ndk", required=True, type=Path)
    parser.add_argument("--abi", default="arm64-v8a")
    parser.add_argument("--min-sdk", default="26")
    args = parser.parse_args()

    source = args.source.resolve()
    build = args.build.resolve()
    ndk = args.ndk.resolve()
    waf = source / "waf"

    if not waf.is_file() or not (source / "engine" / "wscript").is_file():
        raise SystemExit(f"Invalid Xash3D source tree: {source}")
    if not ndk.is_dir():
        raise SystemExit(f"Android NDK not found: {ndk}")

    build.mkdir(parents=True, exist_ok=True)
    env = os.environ.copy()
    env["ANDROID_NDK"] = str(ndk)
    env["ANDROID_NDK_HOME"] = str(ndk)
    # Keep GoldSrc's filesystem interfaces on 64-bit offsets on every ABI.
    env["CFLAGS"] = (env.get("CFLAGS", "") + " -D_FILE_OFFSET_BITS=64 -D_LARGEFILE_SOURCE=1").strip()
    env["CXXFLAGS"] = (env.get("CXXFLAGS", "") + " -D_FILE_OFFSET_BITS=64 -D_LARGEFILE_SOURCE=1").strip()
    env["WAFLOCK"] = f".lock-waf_android_{args.abi}_xashds"

    command = [
        sys.executable, str(waf), "configure",
        "-t", str(source),
        "-o", str(build),
        "-T", "release",
        f"--android={args.abi},,{args.min_sdk}",
        "--dedicated",
        "--enable-bundled-deps",
        "--disable-werror",
    ]
    print("Configuring and building Xash3D Dedicated Engine:")
    print(" ".join(command))
    try:
        subprocess.run(command, cwd=source, env=env, check=True)
    except subprocess.CalledProcessError:
        config_log = build / "config.log"
        if config_log.is_file():
            print("\n===== Xash3D Waf config.log =====", file=sys.stderr)
            print(config_log.read_text(encoding="utf-8", errors="replace"), file=sys.stderr)
            print("===== end config.log =====\n", file=sys.stderr)
        raise

    # Use Waf's native build runner. Its Ninja backend in this pinned revision
    # omits the generated build_vcs object rule on Android.
    build_command = [
        sys.executable, str(waf), "build",
        "-t", str(source),
        "-o", str(build),
    ]
    print("Building Xash3D Dedicated Engine:")
    print(" ".join(build_command))
    subprocess.run(build_command, cwd=source, env=env, check=True)

    shared_objects = sorted(build.rglob("*.so"))
    names = {item.name for item in shared_objects}
    required = {"libxash_ded.so", "libfilesystem_stdio.so"}
    missing = required - names
    if missing:
        raise SystemExit(f"Dedicated engine runtime libraries are missing: {sorted(missing)}")

    destination_dir = Path("app/src/main/jniLibs") / args.abi
    destination_dir.mkdir(parents=True, exist_ok=True)
    for source_library in shared_objects:
        name = source_library.name
        if name.startswith(("libclient", "libref_", "libxash.so")):
            raise SystemExit(f"Client-only library appeared in dedicated build output: {source_library}")
        shutil.copy2(source_library, destination_dir / name)
        print(f"Packaged dedicated runtime library: {destination_dir / name}")


if __name__ == "__main__":
    main()
