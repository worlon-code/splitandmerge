"""Writes videosplitter-version.json, which the app reads to look for updates, and the release notes."""
import hashlib, json, pathlib, re, sys

apk, notes_file = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2])
gradle = pathlib.Path("app/build.gradle.kts").read_text(encoding="utf-8")
name = re.search(r'versionName\s*=\s*"([^"]+)"', gradle)[1]
code = int(re.search(r"versionCode\s*=\s*(\d+)", gradle)[1])
log = pathlib.Path("AI/CHANGELOG.md").read_text(encoding="utf-8")
entry = re.search(rf"(?ms)^## \[{re.escape(name)}\][^\n]*\n(.*?)(?=^## \[|\Z)", log)
if not entry:
    sys.exit(f"AI/CHANGELOG.md has no entry for {name}")
notes = entry[1].strip().removesuffix("---").strip()
# Pictures go on the release page only. The app shows the changelog as plain text
pictures = pathlib.Path(f"docs/release/{name}.md")
page = notes + ("\n\n" + pictures.read_text(encoding="utf-8").strip() if pictures.exists() else "")
notes_file.write_text(page + "\n", encoding="utf-8")
manifest = {
    "versionName": name,
    "versionCode": code,
    "sha256": hashlib.sha256(apk.read_bytes()).hexdigest().upper(),
    "apkUrl": f"https://github.com/worlon-code/splitandmerge/releases/download/v{name}/app-release.apk",
    "changelog": [line.strip() for line in notes.splitlines() if line.strip()],
    "sizeBytes": apk.stat().st_size,
}
pathlib.Path("videosplitter-version.json").write_text(json.dumps(manifest, indent=4, ensure_ascii=False) + "\n", encoding="utf-8")
print(name, code, manifest["sha256"], manifest["sizeBytes"])
