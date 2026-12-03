"""Starts a real (production) Forge client for testing the mod.

    python platforms/forge/tools/run_forge_client.py <minecraft version> [<mod jar>]

Forge is installed once per version with the official installer into forge-runtime/ (repository root)
(its own launcher folder: versions, libraries); missing vanilla libraries are fetched from the URLs in the
version files. Assets come from Loom's cache. The game runs offline in forge-runtime/game-<version>, so no
launcher profile, world or account is touched. The mod jar (default: dist/forge-<version>/...) is copied
into that game's mods folder on every start; other jars already there (test companion mods) are kept.

Set PUBERTY_JVM_ARGS for extra JVM options (e.g. -Dpuberty.debugPhysics=true).
"""
import glob
import json
import os
import shutil
import subprocess
import sys
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]           # repository root
RUNTIME = ROOT / "forge-runtime"
FORGE = {
    "1.21.1": "1.21.1-52.1.21", "1.21.4": "1.21.4-54.1.22", "1.21.6": "1.21.6-56.0.9",
    "1.21.10": "1.21.10-60.1.18", "1.21.11": "1.21.11-61.2.5", "26.1": "26.1-62.0.9",
    "26.1.2": "26.1.2-64.1.6", "26.2": "26.2-65.1.6", "26.3": "26.3-66.1.9",
}
ASSETS = Path.home() / ".gradle" / "caches" / "fabric-loom" / "assets"
# JDK 25 from JAVA_HOME (as for the build). Java 21 for 1.21.x: PUBERTY_JAVA21 (path to java.exe),
# else the one the Modrinth App installs, else JDK 25.
JDK25 = os.path.join(os.environ["JAVA_HOME"], "bin", "java.exe") if os.environ.get("JAVA_HOME") else "java"
JDK21 = os.environ.get("PUBERTY_JAVA21") or next(iter(glob.glob(os.path.expandvars(
    r"%APPDATA%\ModrinthApp\meta\java_versions\zulu21*\bin\java.exe"))), None)


def download(url, target):
    target.parent.mkdir(parents=True, exist_ok=True)
    request = urllib.request.Request(url, headers={"User-Agent": "puberty-test-launcher"})
    with urllib.request.urlopen(request) as response, open(target, "wb") as out:
        shutil.copyfileobj(response, out)


def install(mc, forge):
    version_id = None
    for path in (RUNTIME / "versions").glob("*/*.json") if (RUNTIME / "versions").exists() else []:
        data = json.loads(path.read_text(encoding="utf-8"))
        if data.get("inheritsFrom") == mc and forge.split("-", 1)[1] in data["id"]:
            version_id = data["id"]
    if version_id:
        return version_id
    RUNTIME.mkdir(parents=True, exist_ok=True)
    profiles = RUNTIME / "launcher_profiles.json"
    if not profiles.exists():
        profiles.write_text('{"profiles": {}}', encoding="utf-8")
    installer = RUNTIME / "installers" / f"forge-{forge}-installer.jar"
    if not installer.exists():
        url = f"https://maven.minecraftforge.net/net/minecraftforge/forge/{forge}/forge-{forge}-installer.jar"
        print("Downloading", url)
        download(url, installer)
    print("Installing Forge", forge)
    # The 1.21.1 installer fails on Java 25, so 1.21.x installs use Java 21 when it is there.
    java = JDK25 if mc.startswith("26.") or not JDK21 else JDK21
    subprocess.run([java, "-jar", str(installer), "--installClient", str(RUNTIME)], check=True, cwd=RUNTIME)
    return install(mc, forge)


def allowed(rules):
    if not rules:
        return True
    result = False
    for rule in rules:
        os_rule = rule.get("os")
        if rule.get("features"):
            matches = False
        elif os_rule:
            matches = os_rule.get("name") in (None, "windows") and os_rule.get("arch") in (None, "x86_64", "x86-64")
        else:
            matches = True
        if matches:
            result = rule["action"] == "allow"
    return result


def library_file(lib):
    artifact = lib.get("downloads", {}).get("artifact")
    if artifact and artifact.get("path"):
        return RUNTIME / "libraries" / artifact["path"], artifact.get("url")
    group, name, version, *classifier = lib["name"].split(":")
    file = f"{name}-{version}" + (f"-{classifier[0]}" if classifier else "") + ".jar"
    rel = f"{group.replace('.', '/')}/{name}/{version}/{file}"
    base = lib.get("url", "https://libraries.minecraft.net/")
    return RUNTIME / "libraries" / rel, base.rstrip("/") + "/" + rel


def load(version_id):
    data = json.loads((RUNTIME / "versions" / version_id / f"{version_id}.json").read_text(encoding="utf-8"))
    parent_id = data.get("inheritsFrom")
    if not parent_id:
        return data
    parent_path = RUNTIME / "versions" / parent_id / f"{parent_id}.json"
    if not parent_path.exists():
        manifest = json.load(urllib.request.urlopen("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"))
        url = next(v["url"] for v in manifest["versions"] if v["id"] == parent_id)
        download(url, parent_path)
    parent = load(parent_id)
    merged = dict(parent)
    merged.update({k: v for k, v in data.items() if k not in ("libraries", "arguments")})
    merged["libraries"] = data.get("libraries", []) + parent.get("libraries", [])
    args = {"jvm": parent.get("arguments", {}).get("jvm", []) + data.get("arguments", {}).get("jvm", []),
            "game": parent.get("arguments", {}).get("game", []) + data.get("arguments", {}).get("game", [])}
    merged["arguments"] = args
    merged["vanilla_id"] = parent_id
    return merged


def main():
    mc = sys.argv[1]
    forge = FORGE[mc]
    version_id = install(mc, forge)
    spec = load(version_id)

    classpath, seen = [], set()
    for lib in spec["libraries"]:
        if not allowed(lib.get("rules")):
            continue
        name = lib["name"]
        if "natives-" in name and not name.endswith("natives-windows") and ":natives-windows" not in name:
            continue
        key = ":".join(name.split(":")[:2] + name.split(":")[3:])
        if key in seen:
            continue
        seen.add(key)
        path, url = library_file(lib)
        if not path.exists() and url:
            try:
                download(url, path)
            except Exception as e:
                print("Could not download", name, e)
                continue
        if path.exists():
            classpath.append(str(path))
    vanilla = spec["vanilla_id"]
    client_jar = RUNTIME / "versions" / vanilla / f"{vanilla}.jar"
    if not client_jar.exists():
        download(spec["downloads"]["client"]["url"], client_jar)
    # Like the official launcher (and Modrinth), the version jar goes last on the classpath.
    classpath.append(str(client_jar))

    game_dir = RUNTIME / f"game-{mc}"
    mods = game_dir / "mods"
    mods.mkdir(parents=True, exist_ok=True)
    mod_jar = Path(sys.argv[2]) if len(sys.argv) > 2 else next((ROOT / "dist" / f"forge-{mc}").glob("*.jar"))
    for old in mods.glob("Puberty-forge-*.jar"):
        old.unlink()
    shutil.copy2(mod_jar, mods / mod_jar.name)

    natives = RUNTIME / "natives" / version_id
    natives.mkdir(parents=True, exist_ok=True)
    values = {
        "natives_directory": str(natives), "launcher_name": "puberty-test", "launcher_version": "1",
        "classpath": ";".join(classpath), "classpath_separator": ";", "library_directory": str(RUNTIME / "libraries"),
        "version_name": version_id, "auth_player_name": "Dev", "game_directory": str(game_dir),
        "assets_root": str(ASSETS), "assets_index_name": spec["assetIndex"]["id"],
        "auth_uuid": "380df991f603344ca090369bad2a924a", "auth_access_token": "0", "clientid": "0",
        "auth_xuid": "0", "user_type": "msa", "version_type": "release",
    }

    def expand(args):
        out = []
        for arg in args:
            if isinstance(arg, dict):
                if allowed(arg.get("rules")):
                    value = arg["value"]
                    out += value if isinstance(value, list) else [value]
            else:
                out.append(arg)
        result = []
        for arg in out:
            for key, value in values.items():
                arg = arg.replace("${" + key + "}", value)
            result.append(arg)
        return result

    java = JDK25 if mc.startswith("26.") or not JDK21 else JDK21
    extra = os.environ.get("PUBERTY_JVM_ARGS", "").split()
    command = [java, "-Xmx3G"] + extra + expand(spec["arguments"]["jvm"]) + [spec["mainClass"]] + expand(spec["arguments"]["game"])
    log = open(game_dir / "launch.log", "w", encoding="utf-8")
    process = subprocess.Popen(command, cwd=game_dir, stdout=log, stderr=subprocess.STDOUT)
    print(f"Forge {forge} started (pid {process.pid}); output in {game_dir / 'launch.log'}")
    sys.exit(process.wait())


if __name__ == "__main__":
    main()
