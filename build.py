#!/usr/bin/env python3
"""Manual native APK build (no Gradle): aapt2 -> kotlinc -> d8 ->
zipalign -> apksigner. Zero dependencies / zero native libs, so the same
APK runs on arm64 phones and x86_64 LDPlayer.
Signing key: keys/fixitworkshop-release.jks (generated once, never
published; passwords in keys/key.properties, read into env vars only).
First builds a minimal smoke APK with the same package/signing/packaging
to prove the pipeline, then the game, then verifies signature, zipalign
and badging.
"""
import os, shutil, subprocess, sys, zipfile
from pathlib import Path

ROOT = Path(__file__).parent
HOME = Path.home()
JDK = HOME / "workspace/tools/jdk-17.0.21.1+2"
SDK = HOME / "workspace/android-sdk"
BT = SDK / "build-tools/35.0.0"
ANDROID_JAR = SDK / "platforms/android-35/android.jar"
KOTLINC = HOME / "workspace/tools/kotlinc/bin/kotlinc"
KOTLIN_STDLIB = HOME / "workspace/tools/kotlinc/lib/kotlin-stdlib.jar"
KEY_PROPS = ROOT / "keys/key.properties"
WORK = ROOT / "build"
VERSION_CODE = "2"
VERSION_NAME = "0.2.0"
MIN_SDK = "26"
TARGET_SDK = "35"

TMP = WORK / "tmp"
TMP.mkdir(parents=True, exist_ok=True)
ENV = {**os.environ, "JAVA_HOME": str(JDK), "TMPDIR": str(TMP),
       "JAVA_TOOL_OPTIONS": f"-Djava.io.tmpdir={TMP}",
       "PATH": str(JDK / "bin") + ":" + os.environ.get("PATH", "")}

def run(cmd, env=None):
    print("+", " ".join(str(c) for c in cmd[:6]), "..." if len(cmd) > 6 else "")
    r = subprocess.run([str(c) for c in cmd], capture_output=True,
                       text=True, env=env or ENV)
    if r.returncode != 0:
        print(r.stdout[-4000:]); print(r.stderr[-4000:], file=sys.stderr)
        raise SystemExit(f"FAILED: {cmd[0]}")
    return r

def build_apk(name, kotlin_sources, out_apk):
    work = WORK / name
    shutil.rmtree(work, ignore_errors=True)
    work.mkdir(parents=True)
    res_dir = ROOT / "app/src/main/res"
    manifest = ROOT / "app/src/main/AndroidManifest.xml"
    compiled = work / "res.zip"
    run([BT / "aapt2", "compile", "--dir", res_dir, "-o", compiled])
    linked = work / "linked.apk"
    gen = work / "gen"; gen.mkdir()
    run([BT / "aapt2", "link", "-o", linked, "-I", ANDROID_JAR,
         "--manifest", manifest, "--java", gen,
         "--min-sdk-version", MIN_SDK, "--target-sdk-version", TARGET_SDK,
         "--version-code", VERSION_CODE, "--version-name", VERSION_NAME,
         compiled])
    classes = work / "classes"; classes.mkdir()
    r_sources = list(gen.rglob("R.java"))
    run([KOTLINC, "-classpath", f"{ANDROID_JAR}:{KOTLIN_STDLIB}",
         "-d", classes, "-jvm-target", "1.8"] + kotlin_sources + r_sources)
    if r_sources:
        run([JDK / "bin/javac", "-classpath", str(ANDROID_JAR),
             "-d", classes] + r_sources)
    app_jar = work / "app-classes.jar"
    with zipfile.ZipFile(app_jar, "w") as z:
        for f in classes.rglob("*.class"):
            z.write(f, str(f.relative_to(classes)))
    dexdir = work / "dex"; dexdir.mkdir()
    run([BT / "d8", "--release", "--min-api", MIN_SDK, "--lib", ANDROID_JAR,
         "--output", dexdir, app_jar, KOTLIN_STDLIB])
    unsigned = work / "unsigned.apk"
    with zipfile.ZipFile(linked) as zin, zipfile.ZipFile(
            unsigned, "w", zipfile.ZIP_DEFLATED) as zout:
        for item in zin.infolist():
            # Preserve aapt2 compression: resources.arsc and res/raw/*.wav
            # must stay STORED (install rule + SoundPool requirement).
            ctype = item.compress_type
            if item.filename == "resources.arsc":
                ctype = zipfile.ZIP_STORED
            zout.writestr(item.filename, zin.read(item.filename),
                          compress_type=ctype)
        for dex in sorted(dexdir.glob("classes*.dex")):
            zout.write(dex, dex.name)
    with zipfile.ZipFile(unsigned) as z:
        for item in z.infolist():
            if item.filename == "resources.arsc" or (
                    item.filename.startswith("res/raw/") and item.filename.endswith(".wav")):
                assert item.compress_type == zipfile.ZIP_STORED, \
                    f"{item.filename} must be STORED, got {item.compress_type}"
    print("STORED-ENTRY CHECK OK (resources.arsc + res/raw/*.wav)")
    aligned = work / "aligned.apk"
    run([BT / "zipalign", "-f", "-p", "4", unsigned, aligned])
    props = {}
    for line in KEY_PROPS.read_text().splitlines():
        if "=" in line:
            k, v = line.split("=", 1)
            props[k.strip()] = v.strip()
    env2 = dict(ENV)
    env2["FIW_STORE_PW"] = props["storePassword"]
    env2["FIW_KEY_PW"] = props["keyPassword"]
    run([BT / "apksigner", "sign", "--ks", ROOT / props["storeFile"],
         "--ks-key-alias", props["keyAlias"],
         "--ks-pass", "env:FIW_STORE_PW", "--key-pass", "env:FIW_KEY_PW",
         "--out", out_apk, aligned], env=env2)
    print("APK:", out_apk, out_apk.stat().st_size // 1024, "KB")
    return out_apk

def main():
    WORK.mkdir(exist_ok=True)
    smoke_src = WORK / "smoke-src"
    shutil.rmtree(smoke_src, ignore_errors=True)
    smoke_src.mkdir(parents=True)
    (smoke_src / "MainActivity.kt").write_text(
        "package com.arybishal.fixitworkshop\n"
        "import android.app.Activity\n"
        "import android.os.Bundle\n"
        "import android.widget.TextView\n"
        "class MainActivity : Activity() {\n"
        "  override fun onCreate(b: Bundle?) { super.onCreate(b)\n"
        "    val t = TextView(this); t.text = \"Fix-It Workshop smoke OK\"\n"
        "    t.textSize = 24f; setContentView(t) }\n"
        "}\n")
    smoke_apk = build_apk("smoke", [smoke_src / "MainActivity.kt"], WORK / "smoke.apk")
    run([BT / "apksigner", "verify", "--verbose", smoke_apk])
    run([BT / "zipalign", "-c", "-p", "4", smoke_apk])
    print("SMOKE PIPELINE OK (static):", smoke_apk)

    sources = sorted((ROOT / "app/src/main/kotlin").rglob("*.kt"))
    print("sources:", [s.name for s in sources])
    out = HOME / f"workspace/FixItWorkshop-v{VERSION_NAME}.apk"
    build_apk("game", sources, out)
    r = run([BT / "apksigner", "verify", "--verbose", out])
    print(r.stdout)
    run([BT / "zipalign", "-c", "-p", "4", out])
    print("ZIPALIGN OK")
    r = run([BT / "aapt", "dump", "badging", out])
    print(r.stdout)

if __name__ == "__main__":
    main()
