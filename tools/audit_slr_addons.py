"""Inspect official SLR addon archives without loading or publishing their code."""
from __future__ import annotations

import argparse
import hashlib
import io
import json
from pathlib import Path
import re
import tomllib
from urllib.parse import quote, unquote, urlsplit
from urllib.request import HTTPRedirectHandler, Request, build_opener
import zipfile

CANDIDATES = {
    "auras": (1679372, 8794713, "SLR Aura - 1.0.0.jar", "slr-auras"),
    "hunterlife": (1755377, 10027175, "SLR-HunterLife-1.3.0.jar", "hunter-life-slr"),
}
MAX_JAR = 32 * 1024 * 1024
MAX_METADATA = 65536
METADATA = "META-INF/neoforge.mods.toml"


def artifact_path(role: str) -> str:
    _, file_id, filename, _ = CANDIDATES[role]
    return f"/files/{file_id // 1000}/{file_id % 1000:03d}/{filename}"


def official_url(role: str) -> str:
    return "https://edge.forgecdn.net" + quote(artifact_path(role))


def check_url(role: str, url: str) -> None:
    parsed = urlsplit(url)
    if (parsed.scheme != "https"
            or parsed.netloc not in {"edge.forgecdn.net", "media.forgecdn.net", "mediafilez.forgecdn.net"}
            or unquote(parsed.path) != artifact_path(role)
            or parsed.query or parsed.fragment):
        raise ValueError(f"Artifact URL does not match the official file identity: role={role}, "
                         f"scheme={parsed.scheme!r}, host={parsed.hostname!r}, "
                         f"same_path={unquote(parsed.path) == artifact_path(role)}, "
                         f"query_present={bool(parsed.query)}")


class ArtifactRedirects(HTTPRedirectHandler):
    def __init__(self, role: str):
        self.role = role

    def redirect_request(self, req, fp, code, msg, headers, newurl):
        check_url(self.role, newurl)
        return super().redirect_request(req, fp, code, msg, headers, newurl)


def fetch(role: str) -> bytes:
    url = official_url(role)
    check_url(role, url)
    request = Request(url, headers={"User-Agent": "HuntersAndGates-addon-audit/1.0"})
    with build_opener(ArtifactRedirects(role)).open(request, timeout=45) as response:
        check_url(role, response.geturl())
        raw = response.read(MAX_JAR + 1)
    if not 0 < len(raw) <= MAX_JAR:
        raise ValueError("Invalid candidate archive size")
    return raw


def read_metadata(jar: zipfile.ZipFile, name: str) -> str:
    entries = [entry for entry in jar.infolist() if entry.filename == name]
    if len(entries) != 1 or not 0 < entries[0].file_size <= MAX_METADATA:
        raise ValueError("Missing, ambiguous or oversized metadata: " + name)
    return jar.read(entries[0]).decode("utf-8")


def inspect(role: str, raw: bytes, source: str) -> dict:
    if not 0 < len(raw) <= MAX_JAR:
        raise ValueError("Invalid candidate archive size")
    project_id, file_id, filename, slug = CANDIDATES[role]
    with zipfile.ZipFile(io.BytesIO(raw)) as jar:
        meta = tomllib.loads(read_metadata(jar, METADATA))
        if meta.get("modLoader") != "javafml":
            raise ValueError("Unexpected mod loader")
        mods = meta.get("mods")
        if not isinstance(mods, list) or not mods:
            raise ValueError("Missing mod identity")
        identities = {}
        for mod in mods:
            mod_id, version = mod.get("modId"), mod.get("version")
            if (not isinstance(mod_id, str) or not re.fullmatch(r"[a-z][a-z0-9_]{1,63}", mod_id)
                    or mod_id in identities or not isinstance(version, str) or not version):
                raise ValueError("Invalid or duplicate native mod identity")
            identities[mod_id] = version
        dependencies = meta.get("dependencies", {})
        if not isinstance(dependencies, dict):
            raise ValueError("Invalid dependency metadata")
        mixins = []
        for entry in meta.get("mixins", []):
            name = entry.get("config")
            if not isinstance(name, str) or not name.endswith(".json"):
                raise ValueError("Invalid mixin configuration reference")
            config = json.loads(read_metadata(jar, name))
            mixins.append({"config": name, "package": config.get("package"),
                           "required": config.get("required"),
                           "mixins": config.get("mixins", []),
                           "client": config.get("client", []),
                           "server": config.get("server", [])})
        return {"role": role, "projectID": project_id, "fileID": file_id,
                "filename": filename, "sourcePage": f"https://www.curseforge.com/minecraft/mc-mods/{slug}/files/{file_id}",
                "artifactUrl": official_url(role), "observationSource": source,
                "size": len(raw), "sha256": hashlib.sha256(raw).hexdigest(),
                "sha512": hashlib.sha512(raw).hexdigest(), "modIds": identities,
                "loaderVersion": meta.get("loaderVersion"),
                "license": meta.get("license"), "dependencies": dependencies,
                "mixins": mixins, "nestedJarsDeclared": "META-INF/jarjar/metadata.json" in jar.namelist()}


def inspect_local(role: str, path: Path) -> dict:
    if (path.name != CANDIDATES[role][2] or path.is_symlink() or not path.is_file()
            or not 0 < path.stat().st_size <= MAX_JAR):
        raise ValueError("Unexpected local candidate filename, type or size")
    with path.open("rb") as stream:
        return inspect(role, stream.read(MAX_JAR + 1), "local-unverified")


def report(observations: list[dict]) -> dict:
    seen = {"minecraft", "neoforge", "huntersgates"}
    for artifact in observations:
        ids = set(artifact["modIds"])
        if seen & ids:
            raise ValueError("Duplicate or reserved mod identity: " + ", ".join(sorted(seen & ids)))
        seen.update(ids)
    return {"schema": 1, "scope": "isolated-slr-addon-metadata-only",
            "managedPackChanged": False, "nativeGameplayPassed": False,
            "approvedForRuntime": False, "artifacts": observations}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--local-dir", type=Path, help="Inspect local official-named JARs instead of fetching")
    parser.add_argument("--output", type=Path, required=True, help="JSON report; must not already exist")
    args = parser.parse_args()
    observations = [
        inspect_local(role, args.local_dir / record[2]) if args.local_dir is not None
        else inspect(role, fetch(role), "official-cdn-observed")
        for role, record in CANDIDATES.items()
    ]
    result = report(observations)
    # Never overwrite a pack lock, existing receipt or user file.
    with args.output.open("x", encoding="utf-8") as stream:
        json.dump(result, stream, indent=2, sort_keys=True)
        stream.write("\n")
    print(json.dumps(result, sort_keys=True))


if __name__ == "__main__":
    main()
