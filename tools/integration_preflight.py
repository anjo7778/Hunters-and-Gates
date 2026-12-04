"""Fast, non-publishing integration checks and ordered Git merge rehearsal.

A clean result means source preflight only, never native or release acceptance.
Rehearsal writes unreferenced Git objects, not branches, index or worktree.
Requires Python 3.11+ and Git with merge-tree --write-tree.
"""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tomllib

PIN_FIELDS = ("filename", "url", "sha256", "size", "side", "fileID",
              "runtimeGroup", "sourceArtifact", "compatibilityPatch")
RES = "addon/src/main/resources/"
RESOURCE_ROOTS = (RES, "addon/src/gameTest/resources/", "addon/src/clientTest/resources/")
SHA = re.compile(r"[0-9a-f]{40}")


def strict_json(read, path):
    """Reject duplicate decoded keys at every nesting level, including escaped aliases."""
    def unique(pairs):
        result = {}
        for key, value in pairs:
            if key in result:
                raise ValueError(f"duplicate JSON key: {path}: {key}")
            result[key] = value
        return result
    return json.loads(read(path), object_pairs_hook=unique)


def source_errors(read):
    """read(path) returns text; fail closed for missing/invalid inputs."""
    errors = []
    try:
        pack = strict_json(read, "pack.lock.json")
        addon = strict_json(read, "addon/dependencies.lock.json")
        if pack["minecraft"] != addon["minecraft"]:
            errors.append("Minecraft version disagreement between locks")
        # The Gradle runtime and installed launcher must agree with the pack,
        # not merely with the shared mod JAR identities. Inspect these same
        # files through read() so merge rehearsal also catches version drift.
        manifest = strict_json(read, "manifest.json")["minecraft"]
        if manifest["version"] != pack["minecraft"]:
            errors.append("Minecraft version disagreement between manifest and pack")
        if manifest["modLoaders"] != [{"id": "neoforge-" + pack["neoforge"], "primary": True}]:
            errors.append("NeoForge loader disagreement between manifest and pack")
        properties = read("addon/gradle.properties")
        for key, expected in (("minecraft_version", pack["minecraft"]),
                              ("neo_version", pack["neoforge"])):
            # Reject duplicate assignments, including alternate Java property
            # separators, rather than accepting one canonical line beside them.
            definitions = re.findall(r"^[ \t]*" + key + r"(?=[ \t:=]|\r?$)[^\r\n]*", properties, re.MULTILINE)
            if len(definitions) != 1 or not re.fullmatch(
                    r"[ \t]*" + key + r"[ \t]*=[ \t]*" + re.escape(expected) + r"[ \t]*",
                    definitions[0]):
                errors.append(f"Gradle {key} missing, ambiguous or disagrees with pack")
        installed = {}
        filenames = {}
        for label, entries in (
            ("pack", pack["mods"] + pack.get("external_runtime", [])),
            ("addon", addon["mods"]),
        ):
            projects = set()
            for pin in entries:
                project = pin["projectID"]
                filename = pin["filename"]
                if project in projects:
                    errors.append(f"{label}: duplicate project {project}")
                projects.add(project)
                if project in installed:
                    for field in PIN_FIELDS:
                        if installed[project].get(field) != pin.get(field):
                            errors.append(f"project {project}: lock disagreement in {field}")
                else:
                    installed[project] = pin
                key = filename.casefold()
                if key in filenames and filenames[key] != project:
                    errors.append(f"filename collision: {filename}")
                filenames[key] = project
                if not re.fullmatch(r"[0-9a-f]{64}", pin["sha256"]) or type(pin["size"]) is not int or pin["size"] <= 0:
                    errors.append(f"project {project}: invalid artifact identity")
        configs = set()
        classes = set()
        deps = set()
        for root in RESOURCE_ROOTS:
            metadata = tomllib.loads(read(root + "META-INF/neoforge.mods.toml"))
            entries = metadata.get("mixins", [])
            if not entries:
                errors.append(f"no declared mixin configurations: {root}")
            for entry in entries:
                name = entry["config"]
                if not re.fullmatch(r"[A-Za-z0-9_.-]+\.json", name):
                    errors.append(f"invalid mixin config path: {name}")
                    continue
                if name in configs:
                    errors.append(f"duplicate mixin config: {name}")
                    continue
                configs.add(name)
                cfg = strict_json(read, root + name)
                for side in ("mixins", "client", "server"):
                    for cls in cfg.get(side, []):
                        fqcn = cfg["package"] + "." + cls
                        if fqcn in classes:
                            errors.append(f"duplicate mixin class: {fqcn}")
                        classes.add(fqcn)
            for owner, entries in metadata.get("dependencies", {}).items():
                for dep in entries:
                    key = (owner, dep["modId"])
                    if key in deps:
                        errors.append(f"duplicate NeoForge dependency: {owner}/{key[1]}")
                    deps.add(key)
    except (OSError, ValueError, TypeError, KeyError, AttributeError) as exc:
        errors.append(f"invalid or missing integration input: {exc}")
    return sorted(set(errors))


def git(repo, *args, data=None, env=None):
    return subprocess.run(["git", "--no-replace-objects", "-C", str(repo), *args],
                          input=data, text=True, encoding="utf-8", errors="replace",
                          stdout=subprocess.PIPE, stderr=subprocess.PIPE, env=env)


def checked(repo, *args, **kwargs):
    result = git(repo, *args, **kwargs)
    if result.returncode:
        raise ValueError("git " + args[0] + ": " + result.stderr.strip())
    return result.stdout.strip()


def exact_commit(repo, sha):
    if not SHA.fullmatch(sha) or checked(repo, "cat-file", "-t", sha) != "commit":
        raise ValueError("expected full, locally available commit SHA: " + sha)
    return sha


def tree_errors(repo, sha):
    return source_errors(lambda path: checked(repo, "show", sha + ":" + path))


def rehearse(repo, base, sources):
    base = exact_commit(repo, base)
    sources = [exact_commit(repo, s) for s in sources]
    if not sources or len(set(sources)) != len(sources) or base in sources:
        raise ValueError("provide distinct source commits, excluding base")
    report = {"schema": 1, "scope": "source-preflight-only", "base": base,
              "sources": sources, "steps": [], "status": "blocked"}
    current = base
    errors = tree_errors(repo, base)
    if errors:
        report["errors"] = errors
        return report
    identity = dict(os.environ, GIT_AUTHOR_NAME="Integration rehearsal",
                    GIT_AUTHOR_EMAIL="integration@example.invalid",
                    GIT_COMMITTER_NAME="Integration rehearsal",
                    GIT_COMMITTER_EMAIL="integration@example.invalid",
                    GIT_AUTHOR_DATE="2000-01-01T00:00:00Z",
                    GIT_COMMITTER_DATE="2000-01-01T00:00:00Z")
    for source in sources:
        step = {"source": source, "against": current}
        report["steps"].append(step)
        ancestor = git(repo, "merge-base", "--is-ancestor", source, current)
        if ancestor.returncode == 0:
            step.update(status="already_included", tree=checked(repo, "rev-parse", current + "^{tree}"))
            continue
        if ancestor.returncode != 1:
            step.update(status="git_error", detail=ancestor.stderr)
            return report
        result = git(repo, "merge-tree", "--write-tree", current, source)
        if result.returncode:
            step.update(status="conflict" if result.returncode == 1 else "git_error",
                        detail=(result.stdout + result.stderr).strip())
            return report
        merged_tree = result.stdout.splitlines()[0].strip()
        if not SHA.fullmatch(merged_tree):
            step.update(status="git_error", detail="unexpected merge-tree result")
            return report
        step["tree"] = merged_tree
        errors = tree_errors(repo, merged_tree)
        if errors:
            step.update(status="contract_failure", errors=errors)
            return report
        current = checked(repo, "-c", "commit.gpgsign=false", "commit-tree",
                          merged_tree, "-p", current, "-p", source,
                          data="Local integration rehearsal\n", env=identity)
        step.update(status="clean", synthetic_commit=current)
    report.update(status="clean", candidate_tree=checked(repo, "rev-parse", current + "^{tree}"),
                  candidate_commit=current)
    return report


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repo", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--base", help="full SHA of frozen base commit")
    parser.add_argument("--source", action="append", default=[], help="ordered full source SHA; repeatable")
    args = parser.parse_args()
    try:
        if args.base is not None:
            report = rehearse(args.repo, args.base, args.source)
        elif args.source:
            parser.error("--source requires --base")
        else:
            errors = source_errors(lambda path: (args.repo / path).read_text(encoding="utf-8"))
            report = {"schema": 1, "scope": "source-preflight-only",
                      "status": "blocked" if errors else "clean", "errors": errors}
    except (OSError, ValueError, IndexError) as exc:
        report = {"schema": 1, "scope": "source-preflight-only",
                  "status": "blocked", "errors": [str(exc)]}
    print(json.dumps(report, indent=2))
    return 0 if report["status"] == "clean" else 1


if __name__ == "__main__":
    sys.exit(main())
