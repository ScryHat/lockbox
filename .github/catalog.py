"""Validate Gradle's two runtime jars and optionally update a local catalog checkout."""

import argparse
import datetime
import json
from pathlib import Path
import re
import shutil
import tomllib
import zipfile


ROOT = Path(__file__).resolve().parents[1]
SOURCE = "https://github.com/ScryHat/lockbox"
SUMMARY = "Map-authored chest locks, skeleton keys and a timed lockpicking game."
LOADERS = ("fabric", "neoforge")


def require(condition, message):
    if not condition:
        raise SystemExit(message)


def version_key(value):
    return tuple(map(int, value.split(".")))


def read_properties(path):
    return dict(line.split("=", 1) for line in path.read_text().splitlines() if line and not line.startswith("#"))


def lines():
    """The Minecraft lines this source builds jars for, oldest first."""
    return sorted((path.stem for path in (ROOT / "versions").glob("*.properties")), key=version_key)


def patches(props):
    """The patches the jars also run on, oldest first."""
    found = sorted(filter(None, props.get("patches", "").split(",")), key=version_key)
    newest = props.get("newestMinecraftVersion")
    require(not newest or newest in found, f"List {newest} under patches for Minecraft {props['minecraftVersion']}")
    return found


def supported(props):
    """The Minecraft versions the jars run on, for people to read: "26.1, 26.1.1 and 26.1.2"."""
    *others, last = [props["minecraftVersion"], *patches(props)]
    return f"{', '.join(others)} and {last}" if others else last


def validate(line):
    props = read_properties(ROOT / "gradle.properties") | read_properties(ROOT / f"versions/{line}.properties")
    mc, version = props["minecraftVersion"], props["modVersion"]
    for value in (mc, version):
        require(re.fullmatch(r"\d+(?:\.\d+)+", value), f"Expected a dotted numeric version: {value}")
    folder = ROOT / "build/release" / mc
    jars = [folder / f"lockbox_{mc}_{loader}_{version}.jar" for loader in LOADERS]
    require(set(folder.glob("*.jar")) == set(jars), f"Expected exactly {jars}")
    for loader, path in zip(LOADERS, jars):
        with zipfile.ZipFile(path) as jar:
            require(jar.testzip() is None and "io/github/product17/lockbox/Lockbox.class" in jar.namelist(),
                    f"Not a Lockbox runtime jar: {path}")
            if loader == "fabric":
                meta = json.loads(jar.read("fabric.mod.json"))
                require(meta["id"] == "lockbox" and meta["version"] == version
                        and meta["depends"]["minecraft"] == "~" + mc
                        and meta["depends"]["fabricloader"] == ">=" + props["fabricLoaderVersion"]
                        and meta["depends"]["fabric-api"] == ">=" + props["fabricApiVersion"]
                        and meta["depends"]["java"] == ">=" + props["javaVersion"], f"Wrong Fabric metadata: {path}")
            else:
                meta = tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode())
                deps = {dep["modId"]: dep["versionRange"] for dep in meta["dependencies"]["lockbox"]}
                require(meta["mods"][0]["modId"] == "lockbox" and meta["mods"][0]["version"] == version
                        and deps["minecraft"] == f"[{mc},{props['minecraftUpperBound']})"
                        and deps["neoforge"] == f"[{props['neoForgeVersion']},)", f"Wrong NeoForge metadata: {path}")
    return props, jars


def table_row(text, header, prefix, row):
    """Replace our row or append it to the specified Markdown table. Leave other rows alone."""
    lines = text.splitlines(keepends=True)
    require(lines.count(header + "\n") == 1, f"Missing or ambiguous catalog table: {header}")
    start = lines.index(header + "\n") + 2
    end = start
    while end < len(lines) and lines[end].startswith("|"):
        end += 1
    matches = [i for i in range(start, end) if lines[i].startswith(prefix)]
    require(len(matches) <= 1, f"Duplicate release row: {prefix}")
    if matches:
        lines[matches[0]] = row + "\n"
    else:
        lines.insert(end, row + "\n")
    return "".join(lines)


def publish(catalog, props, jars):
    mc, version = props["minecraftVersion"], props["modVersion"]
    mods = catalog / "mods"
    require(mods.is_dir() and not mods.is_symlink(), f"Expected a catalog checkout with a mods/ directory: {catalog}")
    mod = mods / "lockbox"
    folder = mod / mc
    root_doc, mod_doc, version_doc = (path / "README.md" for path in (catalog, mod, folder))
    metadata = mod / "mod.json"
    targets = [folder / jar.name for jar in jars]
    for path in (mod, folder, root_doc, mod_doc, version_doc, metadata, *targets):
        require(not path.is_symlink(), f"Refusing symlink: {path}")
    for jar, target in zip(jars, targets):
        require(not target.exists() or target.read_bytes() == jar.read_bytes(),
                f"Refusing to overwrite a different release: {target}. Bump modVersion.")

    changes = (ROOT / "CHANGELOG.md").read_text()
    section = re.search(rf"^## {re.escape(version)}\n(.+?)(?=^## |\Z)", changes, re.M | re.S)
    require(section and section[1].strip(), f"Add a ## {version} section to CHANGELOG.md")
    notes = section[1].strip()
    releases = {(mc, version)}
    for path in mod.glob("*/*.jar"):
        match = re.fullmatch(r"lockbox_(\d+(?:\.\d+)+)_(fabric|neoforge)_(\d+(?:\.\d+)+)\.jar", path.name)
        require(match and match[1] == path.parent.name, f"Unexpected catalog layout: {path}")
        releases.add((match[1], match[3]))
    versions = sorted({game for game, _ in releases}, key=version_key, reverse=True)
    latest = max((v for _, v in releases), key=version_key)
    site = json.loads(metadata.read_text()) if metadata.exists() else {
        "name": "Lockbox", "description": SUMMARY, "source": SOURCE, "side": "both", "requirements": {}
    }
    # The site stores one set of requirements per Minecraft version, not per mod release.
    if version == max((v for game, v in releases if game == mc), key=version_key):
        java = {"name": "Java", "min": props["javaVersion"]}
        site["requirements"][mc] = {
            "fabric": [{"name": "Fabric Loader", "min": props["fabricLoaderVersion"]},
                       {"name": "Fabric API", "min": props["fabricApiVersion"]}, java],
            "neoforge": [{"name": "NeoForge", "min": props["neoForgeVersion"]}, java],
        }
    # Patches this folder's jars also run on, so the site offers them there. Ones added by earlier releases stay.
    works_on = {*site.get("worksOn", {}).get(mc, []), *patches(props)}
    if works_on:
        site.setdefault("worksOn", {})[mc] = sorted(works_on, key=version_key)
    root = table_row(root_doc.read_text(), "| Mod | What it does | Minecraft | Loaders | Latest |",
                     "| [Lockbox](mods/lockbox/)",
                     f"| [Lockbox](mods/lockbox/) (`lockbox`) | {SUMMARY} | {', '.join(versions)} | Fabric, NeoForge | {latest} |")

    mod_header = "| Minecraft | Mod version | Fabric | NeoForge | Changes |"
    overview = mod_doc.read_text() if mod_doc.exists() else (
        f"# Lockbox (`lockbox`)\n\n{SUMMARY}\n\n- **Source code:** <{SOURCE}>\n"
        "- **Loaders:** Fabric and NeoForge (use one)\n- **Side:** server and every client\n\n"
        f"## Downloads\n\n{mod_header}\n|---|---|---|---|---|\n\n"
        "See each version's README for requirements and the [installation guide](../../README.md#fabric-or-neoforge).\n")
    links = " | ".join(f"[{label}]({mc}/{jar.name}?raw=1)"
                       for label, jar in zip(("Fabric", "NeoForge"), jars))
    overview = table_row(overview, mod_header, f"| {mc} | {version} |",
                         f"| {mc} | {version} | {links} | [Changes]({mc}/README.md) |")

    header = "| Mod version | Fabric | NeoForge | Java |"
    details = version_doc.read_text() if version_doc.exists() else (
        f"# Lockbox for Minecraft {mc}\n\nInstall one loader's jar on both the server and every client. "
        "Back to [Lockbox](../README.md).\n\n## Downloads and requirements\n\n"
        f"{header}\n|---|---|---|---|\n\n"
        "Installation: [Fabric](../../../README.md#installing-a-fabric-mod) or "
        "[NeoForge](../../../README.md#installing-a-neoforge-mod).\n\n## Changelog\n")
    details = table_row(details, header, f"| {version} |",
                        f"| {version} | [jar]({jars[0].name}?raw=1) · Fabric Loader {props['fabricLoaderVersion']}+, "
                        f"Fabric API {props['fabricApiVersion']} or newer for your Minecraft version | [jar]({jars[1].name}?raw=1) · "
                        f"NeoForge {props['neoForgeVersion']}+ | {props['javaVersion']}+ |")
    require(details.count("## Changelog\n") == 1, f"Missing changelog in {version_doc}")
    if f"### {version} (" not in details:
        date = datetime.datetime.now(datetime.timezone.utc).date()
        details = details.replace("## Changelog\n", f"## Changelog\n\n### {version} ({date})\n"
                                  f"Works on Minecraft {supported(props)}.\n\n{notes}\n")

    folder.mkdir(parents=True, exist_ok=True)
    for jar, target in zip(jars, targets):
        if not target.exists():
            shutil.copyfile(jar, target)
    for path, text in ((root_doc, root), (mod_doc, overview), (version_doc, details)):
        path.write_text(text)
    metadata.write_text(json.dumps(site, indent=2, ensure_ascii=False) + "\n")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--catalog", type=Path, help="Update this local catalog copy; never commits or pushes")
    parser.add_argument("--mc", action="append", choices=lines(), help="Only this Minecraft line; repeatable")
    args = parser.parse_args()
    # Validate every line before publishing any.
    releases = [validate(line) for line in args.mc or lines()]
    print(f"version={releases[0][0]['modVersion']}")
    if args.catalog:
        for properties, artifacts in releases:
            publish(args.catalog, properties, artifacts)
