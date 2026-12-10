#!/usr/bin/env python3
"""Run and independently qualify one complete, fresh city/transport native profile.

No test filters, test-clock changes, reruns or subset stitching. The run command
waits for canonical Gradle preparation to exit before invoking its generated
launcher. The verifier requires real successful exits and the exact final XML
multiset, including duplicate names. A missing final report is incomplete.
"""
from __future__ import annotations

import argparse
from collections import Counter
import fnmatch
import hashlib
import json
import os
from pathlib import Path
import re
import shlex
import shutil
import signal
import struct
import subprocess
import time
import uuid
import xml.etree.ElementTree as ET

HOLDER = "Lnet/neoforged/neoforge/gametest/GameTestHolder;"
PREFIX = "Lnet/neoforged/neoforge/gametest/PrefixGameTestTemplate;"
TEST = "Lnet/minecraft/gametest/framework/GameTest;"
GENERATOR = "Lnet/minecraft/gametest/framework/GameTestGenerator;"
SOURCE_ROOTS = ("addon/src/gameTest/java", "addon/src/testSupport/java", "addon/src/nativeTestSupport/java")
PROFILES = {"present": "pack-cities-transport-society-legacy-city-provider-no-food-mods-no-currency-mod-preserve-baseline-no-tacz",
            "absent": "pack-cities-transport-no-society-legacy-city-provider-no-food-mods-no-currency-mod-preserve-baseline-no-tacz"}
DIRECTORIES = {"present": "gametest-world", "absent": "gametest-without-society"}
# The earlier standalone launcher introduced a 2-GiB heap cap that the ordinary
# Gradle native gate did not set. Its complete Society-present run exhausted
# that heap in native lighting and then hung until the unchanged host deadline.
# Provision the larger complete inventory explicitly; do not filter or split it.
# Fatal native OOM must terminate with a real nonzero exit rather than consume
# the remainder of the evidence window without a final report.
JAVA_OPTIONS = {
    "present": "-Xmx4096m -XX:ActiveProcessorCount=4 -XX:MaxDirectMemorySize=256m -XX:+ExitOnOutOfMemoryError",
    "absent": "-Xmx2048m -XX:ActiveProcessorCount=4 -XX:MaxDirectMemorySize=256m -XX:+ExitOnOutOfMemoryError",
}
TASKS = [":prepareGameTestEnvironment", ":prepareGameTestServerRun",
         ":verifyGameTestRuntimeIsolation", ":createGameTestServerLaunchScript"]
LAUNCH_FILES = ("runGameTestServer.sh", "gameTestServerRunClasspath.txt", "gameTestServerRunVmArgs.txt",
                "gameTestServerRunProgramArgs.txt", "gameTestServerLegacyClasspath.txt", "gameTestServerLog4j2.xml")
TOKEN = re.compile(r'\s+|//[^\n]*|/\*[\s\S]*?\*/|"""[\s\S]*?"""|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|[A-Za-z_$][\w$]*|\d[\w.]*|.', re.S)


def require(test, message):
    if not test:
        raise ValueError(message)


def sha(data):
    return hashlib.sha256(data).hexdigest()


def file_sha(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def write_json(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    temporary = path.with_suffix(path.suffix + ".tmp")
    temporary.write_text(json.dumps(value, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    temporary.replace(path)


def java_tokens(text):
    return [m.group() for m in TOKEN.finditer(text)
            if not m.group().isspace() and not m.group().startswith(("//", "/*"))]


def boolean_argument(args, default):
    if args[:2] == ["value", "="]:
        args = args[2:]
    require(args in ([], ["true"], ["false"]), "Nonliteral prefix annotation requires review")
    return default if not args else args == ["true"]


def source_holder(path, repo):
    raw = path.read_bytes(); tokens = java_tokens(raw.decode("utf-8"))
    annotations = []; depth = 0; i = 0
    while i < len(tokens):
        value = tokens[i]
        if value == "@":
            start = i; i += 1; name = tokens[i]; i += 1
            while i < len(tokens) and tokens[i] == ".":
                name += "." + tokens[i + 1]; i += 2
            args = []
            if i < len(tokens) and tokens[i] == "(":
                i += 1; balance = 1
                while balance:
                    value = tokens[i]; i += 1
                    if value == "(": balance += 1
                    elif value == ")": balance -= 1
                    if balance: args.append(value)
            annotations.append(dict(name=name.split(".")[-1], args=args, depth=depth, start=start, end=i))
            continue
        depth += int(value == "{") - int(value == "}")
        i += 1
    holders = [a for a in annotations if a["name"] == "GameTestHolder"]
    if not holders:
        require(not any(a["name"] in ("GameTest", "GameTestGenerator") for a in annotations),
                "Unregistered test annotation requires review: " + str(path))
        return None
    require(len(holders) == 1 and holders[0]["depth"] == 0, "Nested/multiple holder requires review: " + str(path))
    require(holders[0]["args"] in (['"huntersgates"'], ["value", "=", '"huntersgates"']), "Unexpected namespace")
    prefixes = [a for a in annotations if a["name"] == "PrefixGameTestTemplate"]
    class_prefix = [a for a in prefixes if a["depth"] == 0]
    require(len(class_prefix) <= 1, "Duplicate class prefix")
    prefix = boolean_argument(class_prefix[0]["args"], True) if class_prefix else True
    at = {a["start"]: a for a in annotations}

    def method_at(a):
        j = a["end"]
        while tokens[j] == "@": j = at[j]["end"]
        while tokens[j] != "(":
            require(tokens[j] not in ("{", "}", ";"), "Cannot locate annotated method: " + str(path))
            j += 1
        return j

    methods = []; generators = []
    for a in annotations:
        if a["name"] not in ("GameTest", "GameTestGenerator"): continue
        require(a["depth"] == 1, "Nested test method requires review: " + str(path))
        j = method_at(a); method = tokens[j - 1]
        if a["name"] == "GameTestGenerator": generators.append(method); continue
        require(tokens[j - 2] == "void", "Expected void test method")
        overrides = [p for p in prefixes if p["depth"] == 1 and method_at(p) == j]
        require(len(overrides) <= 1, "Duplicate method prefix")
        effective = boolean_argument(overrides[0]["args"], True) if overrides else prefix
        attrs = " ".join(a["args"])
        def attr(name, default):
            match = re.search(r"\b" + name + r"\s*=\s*([^,]+)", attrs)
            if not match: return default
            require(match[1].strip() in ("true", "false"), "Nonliteral test attribute requires review")
            return match[1].strip() == "true"
        methods.append(dict(method=method, test_name=(path.stem.lower() + "." if effective else "") + method.lower(),
                            required=attr("required", True), manual_only=attr("manualOnly", False)))
    package = re.search(r"\bpackage\s+([\w.]+)\s*;", raw.decode("utf-8"))[1]
    return dict(class_name=package + "." + path.stem, source=str(path.relative_to(repo)), source_sha256=sha(raw),
                prefix=prefix, methods=sorted(methods, key=lambda row: row["method"]), generators=sorted(generators))


class ClassFile:
    def __init__(self, raw):
        self.raw = raw; self.at = 0; self.cp = [None]

    def take(self, n):
        require(0 <= n <= len(self.raw) - self.at, "Truncated classfile")
        raw = self.raw[self.at:self.at+n]; self.at += n; return raw

    def number(self, code):
        return struct.unpack(">"+code, self.take(struct.calcsize(">"+code)))[0]

    def annotation(self):
        kind = self.cp[self.number("H")]; fields = {}
        for _ in range(self.number("H")):
            name = self.cp[self.number("H")]; require(name not in fields, "Duplicate annotation member")
            fields[name] = self.element()
        return kind, fields

    def element(self):
        tag = chr(self.number("B"))
        if tag in "BCDFIJSZs": return self.cp[self.number("H")]
        if tag == "e": return (self.cp[self.number("H")], self.cp[self.number("H")])
        if tag == "c": return self.cp[self.number("H")]
        if tag == "@": return self.annotation()
        if tag == "[": return [self.element() for _ in range(self.number("H"))]
        raise ValueError("Unsupported annotation element: " + tag)

    def attributes(self):
        annotations = {}
        for _ in range(self.number("H")):
            name = self.cp[self.number("H")]; length = self.number("I"); end = self.at + length
            if name in ("RuntimeVisibleAnnotations", "RuntimeInvisibleAnnotations"):
                for _ in range(self.number("H")):
                    kind, fields = self.annotation(); require(kind not in annotations, "Duplicate annotation type")
                    annotations[kind] = fields
                require(self.at == end, "Annotation length mismatch")
            else: self.take(length)
        return annotations

    def member(self):
        access = self.number("H"); name = self.cp[self.number("H")]; descriptor = self.cp[self.number("H")]
        return dict(access=access, name=name, descriptor=descriptor, annotations=self.attributes())

    def parse(self):
        require(self.number("I") == 0xCAFEBABE, "Not a classfile")
        minor = self.number("H"); major = self.number("H"); count = self.number("H")
        while len(self.cp) < count:
            kind = self.number("B")
            if kind == 1:
                value = self.take(self.number("H")).replace(b"\xc0\x80", b"\0").decode("utf-8", "surrogatepass")
            elif kind in (3, 4): value = self.number("i" if kind == 3 else "f")
            elif kind in (5, 6): value = self.number("q" if kind == 5 else "d")
            elif kind in (7, 8, 16, 19, 20): value = (kind, self.number("H"))
            elif kind in (9, 10, 11, 12, 17, 18): value = (kind, self.number("H"), self.number("H"))
            elif kind == 15: value = (kind, self.number("B"), self.number("H"))
            else: raise ValueError("Unknown constant pool tag: " + str(kind))
            self.cp.append(value)
            if kind in (5, 6): self.cp.append(None)
        self.number("H"); this_class = self.number("H"); self.number("H")
        class_name = self.cp[self.cp[this_class][1]].replace("/", ".")
        self.take(self.number("H") * 2)
        for _ in range(self.number("H")): self.member()
        methods = [self.member() for _ in range(self.number("H"))]
        annotations = self.attributes(); require(self.at == len(self.raw), "Trailing classfile bytes")
        return dict(class_name=class_name, major=major, minor=minor, methods=methods, annotations=annotations)



def compiled_inventory(classes, expected_holders):
    holders = {}
    for path in sorted(classes.rglob("*.class")):
        raw = path.read_bytes(); row = ClassFile(raw).parse(); annotations = row["annotations"]
        if HOLDER not in annotations: continue
        require(annotations[HOLDER].get("value", "minecraft") == "huntersgates", "Unexpected compiled namespace")
        prefix = bool(annotations.get(PREFIX, {}).get("value", True)); methods = []; generators = []
        for method in row["methods"]:
            anns = method["annotations"]
            if GENERATOR in anns: generators.append(method["name"])
            if TEST not in anns: continue
            override = bool(anns.get(PREFIX, {}).get("value", prefix))
            simple = row["class_name"].rsplit(".", 1)[-1].rsplit("$", 1)[-1]
            methods.append(dict(method=method["name"], test_name=(simple.lower()+"." if override else "")+method["name"].lower(),
                                required=bool(anns[TEST].get("required", True)),
                                manual_only=bool(anns[TEST].get("manualOnly", False))))
        holders[row["class_name"]] = dict(class_file=str(path.relative_to(classes)), class_sha256=sha(raw),
                                          prefix=prefix, methods=sorted(methods, key=lambda x:x["method"]), generators=sorted(generators))
    require(set(holders) == set(expected_holders), "Compiled holder mismatch: " + json.dumps(dict(
        missing=sorted(set(expected_holders)-set(holders)), unexpected=sorted(set(holders)-set(expected_holders)))))
    for name, expected in expected_holders.items():
        for key in ("prefix", "methods", "generators"):
            require(holders[name][key] == expected[key], "Source/compiled annotation mismatch: " + name + "/" + key)
    return dict(classes=str(classes.resolve()), source_compiled_annotations_match=True, holders=holders)


# Reviewed generator control-flow schemas. Names and family membership below are
# read from this checkout, not a frozen expected-count list. A changed/unknown
# generator fails closed until its discovery rule is reviewed. Whitespace and
# comments are irrelevant to these token hashes; native budgets are never edited.
# Accepted main serializes each monarch kit's genuine unique claims. This
# changes batch selection, while retaining every enabled player/NPC name.
# Its two new rollback generators each add one required native dungeon case.
GENERATOR_SCHEMAS = {
    ("NativeEncounterRollbackGameTests", "originalNativeRollback"): "b9f0520d585d7c56832142182df4da8a4232427f90fde8145adc4f077bc227c7",
    ("NativeHiddenEncounterRollbackGameTests", "originalHiddenRollback"): "d0d7e8d59e5d6b3d9c4dcd41acef8a0b536de63144138bfbaacf3fc206fb1d1b",
    ("FamilyKitGameTests", "kits"): "011c1b5c511c57eb2e2ab07874fc5846ed5e703c056c957419ed499e8423a0f6",
    ("NativeTransportShrineGameTests", "shrines"): "41dbcb2e80854a2062f30b8c9883eb8dd2129145199ae2da2fdf7ea567f252c7",
    ("NativeTransportLandmarkGameTests", "landmarks"): "5d47b1f3212e487a13be6d96ed56e9fc7a66b2503f8384b9daf7c657c675fc64",
    ("NativeSocietyGodAcquisitionGameTests", "actualGodAcquisition"): "d2bdd04ea9420b97d491269ccc518aec80254dadef5f6c34029692abc30da011",
    ("NativeSocietyNpcAegisAcquisitionGameTests", "actualNpcAcquisition"): "03689021761e50db93d50dcdc49a239091e8246a96b0ec3c36ab856fef2d985a",
}


def generator_body(path, method):
    tokens = java_tokens(path.read_text(encoding="utf-8"))
    i = next(i for i in range(len(tokens) - 1) if tokens[i:i+2] == [method, "("])
    while tokens[i] != "{": i += 1
    begin = i; depth = 1; i += 1
    while depth:
        depth += int(tokens[i] == "{") - int(tokens[i] == "}"); i += 1
    return " ".join(tokens[begin:i])


def generated_inventory(repo, holders, profile):
    found = {(row["class_name"].rsplit(".", 1)[-1], method): row for row in holders.values()
             for method in row["generators"]}
    expected = {key for key in GENERATOR_SCHEMAS if profile == "present" or not key[0].startswith("NativeSociety")}
    require(set(found) == expected, "Unknown or missing generator method: " + str(set(found) ^ expected))
    catalog_path = repo / "addon/src/main/resources/data/huntersgates/powers/catalog.json"
    catalog = json.loads(catalog_path.read_text(encoding="utf-8"))
    require(type(catalog.get("schema")) is int and catalog["schema"] == 1, "Unknown power catalog schema")
    require(isinstance(catalog.get("families"), list), "Missing family catalog")
    family_ids = []
    all_ids = []
    for family in catalog["families"]:
        require(isinstance(family, dict) and isinstance(family.get("id"), str)
                and re.fullmatch(r"[a-z0-9_]+", family["id"]) and type(family.get("enabled")) is bool,
                "Unknown family identity/enabled schema")
        all_ids.append(family["id"])
        if family["enabled"]: family_ids.append(family["id"])
    require(len(all_ids) == len(set(all_ids)) and family_ids, "Duplicate or empty enabled family catalog")
    names = []; rules = []
    for key, holder in sorted(found.items()):
        body = generator_body(repo / holder["source"], key[1]); digest = sha(body.encode())
        require(digest == GENERATOR_SCHEMAS[key], "Changed generator schema requires review: " + ".".join(key))
        generated = []
        if key[0] == "FamilyKitGameTests":
            prefixes = re.findall(r'"(huntersgates:family_(?:player|npc)_)"\s*\+\s*id', body)
            require(len(prefixes) == 2, "Unknown family generator name rule")
            generated = [prefix + family for prefix in prefixes for family in family_ids
                         if profile == "present" or "family_npc_" not in prefix]
            condition = "enabled catalog families; NPC cases require hunter_society"
        elif key[0].startswith("NativeTransport") or key[0] in ("NativeEncounterRollbackGameTests", "NativeHiddenEncounterRollbackGameTests"):
            generated = re.findall(r'new TestFunction \( "[^"]+" , "([^"]+)"', body)
            require(generated and len(generated) == body.count("new TestFunction"), "Unknown transport generator name rule")
            condition = "slrdungeons present in the hash-pinned full runtime"
        else:
            condition = "opt-in acquisition property unset; no automatic cases"
        names.extend(generated)
        rules.append(dict(holder=holder["class_name"], method=key[1], body_token_sha256=digest,
                          condition=condition, names=generated, required=True, manual_only=False))
    return dict(names=sorted(names), enabled_family_ids=sorted(family_ids), rules=rules,
                catalog_sha256=file_sha(catalog_path))


def profile_exclusions(repo, profile):
    # The two full profiles share cityRuntime/transportRuntime=true and the
    # original city provider. Read the active exclusion lists from build.gradle.
    build = (repo / "addon/build.gradle").read_text(encoding="utf-8")
    # Restrict parsing to the GameTest source set, not preparation tasks.
    sections = re.findall(r"(?m)^    gameTest \{([\s\S]*?)(?=^    cityArchitecture \{)", build)
    require(len(sections) == 1, "Unknown GameTest source-set schema")
    build = sections[0]
    require(profile in PROFILES, "Unknown full native profile")
    # These are the ordinary baseline's explicit economy source exclusions.
    # Read their exact literals from Gradle; focused food/Credits runs have
    # separate outputs and cannot substitute for this complete city gate.
    economy = re.findall(r"if \(focusedEconomyTests\)\s*\{[\s\S]*?\} else \{([^{}]*)\}", build)
    require(len(economy) == 1, "Unknown baseline economy exclusion schema")
    patterns = re.findall(r"'([^']+\.java)'", economy[0])
    require(patterns == ['**/Food*GameTests.java', '**/Credits*GameTests.java'],
            "Changed baseline economy exclusions require review")
    for condition, expected_pattern in [
            ("!phase4CurrencyTests", "**/CreditsPhase4GameTests.java"),
            ("!currencyRuntime || focusedEconomyTests || withoutSociety || !(currencyBackend in ['preserve', 'legacy'])", "**/LegacyCurrency*GameTests.java")]:
        match = re.findall(r"if \(" + re.escape(condition) + r"\)\s*java\.exclude\s+'([^']+)'", build)
        require(match == [expected_pattern], "Unknown baseline exclusion schema: " + condition)
        patterns.extend(match)
    if profile == "absent":
        match = re.findall(r"if \(withoutSociety \|\| intelligenceOnly\)\s*java\.exclude\s+'([^']+)'", build)
        require(match == ["**/NpcNativeMotionObservation.java"], "Unknown passive NPC exclusion schema")
        patterns.extend(match)
    conditions = ["!cityProviderPreviewEnabled"] + (["withoutSociety"] if profile == "absent" else [])
    for condition in conditions:
        blocks = re.findall(r"if \(" + re.escape(condition) + r"\)\s*\{([^{}]*)\}", build)
        require(len(blocks) == 1, "Unknown full-profile exclusion schema: " + condition)
        patterns.extend(re.findall(r"java\.exclude\s+'([^']+)'", blocks[0]))
    require((repo / "addon/src/main/java/com/huntersandgates/city/infrastructure/InfrastructureServer.java").is_file(),
            "Combined workshop-city source is missing")
    return sorted(patterns)


def inventory(repo, profile):
    patterns = profile_exclusions(repo, profile)
    sources = sorted({path for root in SOURCE_ROOTS for path in (repo / root).rglob("*.java")})
    selected = {}; excluded = []
    for path in sources:
        relative = path.relative_to(repo).as_posix()
        if any(fnmatch.fnmatch(relative, pattern) for pattern in patterns):
            excluded.append(relative); continue
        row = source_holder(path, repo)
        if row:
            require(row["class_name"] not in selected, "Duplicate source holder")
            selected[row["class_name"]] = row
    require(selected, "No source holders")
    classes = repo / "addon/build/classes/java" / ("gameTest-" + PROFILES[profile])
    require(classes.is_dir(), "Missing compiled full-profile output")
    compiled = compiled_inventory(classes, selected)
    compiled["classes"] = str(classes.relative_to(repo))
    generated = generated_inventory(repo, selected, profile)
    direct = [dict(holder=name, **method) for name, row in selected.items() for method in row["methods"]]
    names = sorted([m["test_name"] for m in direct if not m["manual_only"]] + generated["names"])
    counts = Counter(names)
    inputs = ("addon/build.gradle", "addon/gradle.properties", "pack.lock.json", "addon/dependencies.lock.json",
              "addon/src/main/java/com/huntersandgates/platform/PowerCatalog.java")
    return dict(runtime_profile=PROFILES[profile], source_holders=selected, compiled=compiled,
                source_exclusions=patterns, excluded_sources=excluded, generated=generated,
                input_sha256={p: file_sha(repo / p) for p in inputs}, holder_count=len(selected),
                direct_count=len(direct), manual_count=sum(m["manual_only"] for m in direct),
                automatic_direct_count=sum(not m["manual_only"] for m in direct),
                optional_direct_count=sum(not m["required"] for m in direct),
                generated_count=len(generated["names"]), expected_count=len(names), expected_names=names,
                duplicate_name_multiplicity={name: n for name, n in sorted(counts.items()) if n > 1})


def source_identity(repo, source):
    def git(*args):
        return subprocess.check_output(["git", *args], cwd=repo, text=True).strip()
    identity = dict(source=git("rev-parse", "HEAD"), tree=git("rev-parse", "HEAD^{tree}"),
                    tracked_clean=not git("status", "--porcelain", "--untracked-files=no"),
                    untracked_clean=not git("ls-files", "--others", "--exclude-standard"))
    require(re.fullmatch(r"[0-9a-f]{40}", source) and identity["source"] == source, "Wrong exact source checkout")
    require(identity["tracked_clean"], "Tracked source differs from its commit")
    require(identity["untracked_clean"], "Untracked source/input files are outside the exact commit")
    return identity


def preparation_command(repo, java, profile):
    flags = ["-PfullPackRuntime=true", "-PcityRuntime=true", "-PtransportRuntime=true", "-PgameTestFilter="]
    if profile == "absent": flags.append("-PwithoutSociety=true")
    return [str(java), "-Xmx64m", "-Xms64m", "-classpath", "gradle/wrapper/gradle-wrapper.jar",
            "org.gradle.wrapper.GradleWrapperMain", "--no-daemon", "--max-workers=2", "--no-parallel",
            "-Dorg.gradle.jvmargs=-Xmx1536m", *flags, *TASKS]


def baseline_runtime_pins(lock, extra, profile):
    """Select the declared baseline before interpreting registry-specific IDs."""
    require(profile in PROFILES, "Unknown native runtime profile")
    mods = lock["mods"] + lock.get("external_runtime", []) + extra["mods"]
    require(all(m.get("runtimeGroup") in (None, "cities", "transport", "food", "currency") for m in mods),
            "Unreviewed runtime dependency group")
    pins = {}
    for mod in mods:
        if mod.get("runtimeGroup") not in (None, "cities", "transport"):
            continue
        project = mod.get("projectID")
        require(type(project) is int and project > 0, "Missing baseline native project identity")
        if project in pins:
            fields = ("filename", "size", "sha256", "runtimeGroup")
            require(all(pins[project].get(k) == mod.get(k) for k in fields),
                    "Conflicting duplicate baseline runtime pin")
        pins[project] = mod
    if profile == "absent":
        pins.pop(1686831, None)
    return pins


def launch_inventory(repo, profile, source, java):
    directory = repo / "addon/build/moddev"
    files = {name: file_sha(directory / name) for name in LAUNCH_FILES}
    vm = shlex.split((directory / "gameTestServerRunVmArgs.txt").read_text(), comments=True)
    properties = {}
    for arg in vm:
        if not arg.startswith("-D"): continue
        key, separator, value = arg[2:].partition("=")
        require(separator and key not in properties, "Duplicate/malformed generated JVM property")
        properties[key] = value
    expected = {"neoforge.enableGameTest": "true", "neoforge.gameTestServer": "true",
                "neoforge.enabledGameTestNamespaces": "huntersgates", "huntersgates.gameTestFilter": "",
                "huntersgates.roadHandlingSource": source, "huntersgates.cityTerrainExplore": "false",
                "huntersgates.requireTacz": "false", "huntersgates.fullPackRuntime": "true",
                "huntersgates.foodRuntime": "false", "huntersgates.foodTestsOnly": "false",
                "huntersgates.currencyRuntime": "false", "huntersgates.currencyTestsOnly": "false",
                "huntersgates.phase4CurrencyTests": "false", "huntersgates.slrAddonRuntimeProof": "",
                "huntersgates.hunterLifeMcaPolicy": "off"}
    require(all(properties.get(k) == v for k, v in expected.items()), "Changed/filtered native launch properties")
    require(all(not key.startswith("huntersgates.") or key in expected for key in properties),
            "Unexpected native test/observer property")
    require(not any(arg.startswith(("-Xmx", "-Xms", "-XX:")) for arg in vm), "Unexpected generated heap/clock options")
    program = shlex.split((directory / "gameTestServerRunProgramArgs.txt").read_text(), comments=True)
    require(program == ["cpw.mods.bootstraplauncher.BootstrapLauncher", "--launchTarget", "forgeserverdev",
                        "--gameDir", ".", "--fml.fmlVersion", "4.0.45", "--fml.mcVersion", "1.21.1",
                        "--fml.neoForgeVersion", "21.1.259", "--fml.neoFormVersion", "20240808.144430"],
            "Unreviewed canonical program schema")
    # shlex without whitespace_split separates dots in paths; use its shell mode.
    lexer = shlex.shlex((directory / "runGameTestServer.sh").read_text(), posix=True, punctuation_chars="();")
    lexer.whitespace_split = True; script = list(lexer)
    game = repo / "addon/build" / DIRECTORIES[profile]
    prefix = ["(", "cd", str(game), ";", "exec"]
    require(script[:5] == prefix and len(script) == 12 and Path(script[5]).resolve() == java.resolve(),
            "Generated launcher changed its working directory or Java executable")
    require(script[6:8] == ["@" + str(directory / "gameTestServerRunClasspath.txt"), "@" + str(directory / "gameTestServerRunVmArgs.txt")]
            and script[9:] == ["net.neoforged.devlaunch.Main", "@" + str(directory / "gameTestServerRunProgramArgs.txt"), ")"],
            "Generated launcher does not use the canonical argument files")
    roots = ["huntersgates%%" + str(repo / "addon/build/classes/java/main"),
             "huntersgates%%" + str(repo / "addon/build/resources/main"),
             "huntersgates_test%%" + str(repo / "addon/build/classes/java" / ("gameTest-" + PROFILES[profile])),
             "huntersgates_test%%" + str(repo / "addon/build/resources" / ("gameTest-" + PROFILES[profile]))]
    require(script[8] == "-Dfml.modFolders=" + os.pathsep.join(roots), "Wrong compiled profile/mod folders")
    classpath = shlex.split((directory / "gameTestServerRunClasspath.txt").read_text(), comments=True)
    require(len(classpath) == 2 and classpath[0] == "-classpath", "Unknown classpath argument schema")
    paths = [Path(p) for p in classpath[1].split(os.pathsep)]
    lock = json.loads((repo / "pack.lock.json").read_text()); extra = json.loads((repo / "addon/dependencies.lock.json").read_text())
    require(lock.get("minecraft") == "1.21.1" and lock.get("neoforge") == "21.1.259" and extra.get("schema") == 1,
            "Unreviewed native dependency schema")
    selected = baseline_runtime_pins(lock, extra, profile)
    actual_mods = [p.name for p in paths if p.parent == repo / "addon/.runtime-libs"]
    require(Counter(actual_mods) == Counter(m["filename"] for m in selected.values()), "Wrong full native runtime dependencies")
    require(1679201 in selected and (1686831 in selected) == (profile == "present"), "Missing generator native dependency")
    natives = []
    for project, pin in sorted(selected.items()):
        path = repo / "addon/.runtime-libs" / pin["filename"]
        require(path.stat().st_size == pin["size"] and file_sha(path) == pin["sha256"], "Changed pinned runtime: " + path.name)
        natives.append({key: pin[key] for key in ("projectID", "filename", "size", "sha256")})
    return dict(files=files, vm_properties=properties, program_arguments=program,
                java=str(java.resolve()), java_tool_options=JAVA_OPTIONS[profile], runtime_mods=natives,
                game_directory=str(game.relative_to(repo)), mod_folders=roots)


def process(command, cwd, env, log, deadline, checkpoint):
    require(time.time() < deadline, "Outer job evidence deadline expired before process start")
    record = dict(command=command, cwd=str(cwd), started_ns=time.time_ns(), exit_code=None, timed_out=False,
                  java_tool_options=env.get("JAVA_TOOL_OPTIONS", ""))
    with log.open("wb") as stream:
        child = subprocess.Popen(command, cwd=cwd, env=env, stdout=stream, stderr=subprocess.STDOUT, start_new_session=True)
        record["pid"] = child.pid; checkpoint(record)
        try:
            while child.poll() is None:
                remaining = deadline - time.time()
                if remaining <= 0:
                    record["timed_out"] = True; os.killpg(child.pid, signal.SIGTERM)
                    try: child.wait(timeout=30)
                    except subprocess.TimeoutExpired: os.killpg(child.pid, signal.SIGKILL)
                    break
                try: child.wait(timeout=min(30, remaining))
                except subprocess.TimeoutExpired: print(f"Still running {log.name}; original native clocks unchanged.", flush=True)
        finally:
            if child.poll() is None:
                os.killpg(child.pid, signal.SIGKILL)
            record.update(exit_code=child.wait(), finished_ns=time.time_ns())
            checkpoint(record)
    print(f"{log.name}: original exit={record['exit_code']}, timed_out={record['timed_out']}", flush=True)
    return record


def run(args):
    repo = args.repo.resolve(); out = args.output.resolve(); java = args.java.resolve()
    require(not out.exists(), "Refusing a preexisting run receipt directory")
    out.mkdir(parents=True)
    identity = dict(schema=1, run=str(uuid.uuid4()), workflow_run=args.workflow_run, profile=args.profile,
                    runtime_profile=PROFILES[args.profile], source=args.source)
    receipt = dict(**identity, status="incomplete", source_before=None, source_after=None,
                   preparation=None, native=None, errors=[], outer_deadline_epoch=args.deadline)
    record_path = out / "run.json"
    write_json(out / "request.json", identity)
    receipt["request_sha256"] = file_sha(out / "request.json")
    def checkpoint(stage, row):
        receipt[stage] = row.copy(); write_json(record_path, receipt)
    write_json(record_path, receipt)
    try:
        receipt["source_before"] = source_identity(repo, args.source)
        require(java.is_file(), "Missing Java executable")
        require(all(not os.environ.get(name) for name in ("JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS", "JDK_JAVA_OPTIONS")),
                "Unexpected inherited JVM options")
        game = repo / "addon/build" / DIRECTORIES[args.profile]
        require(not game.exists(), "Refusing a preexisting GameTest directory/world/report")
        classes = repo / "addon/build/classes/java" / ("gameTest-" + PROFILES[args.profile])
        require(not classes.exists(), "Refusing cached compiled profile output in a fresh full gate")
        receipt["fresh_directory_verified"] = True
        env = os.environ.copy(); env["GITHUB_SHA"] = args.source
        prep = process(preparation_command(repo, java, args.profile), repo / "addon", env,
                       out / "preparation.log", args.deadline, lambda row: checkpoint("preparation", row))
        require(prep["exit_code"] == 0 and not prep["timed_out"], "Canonical preparation did not succeed")
        require(source_identity(repo, args.source) == receipt["source_before"], "Source changed during preparation")
        manifest = dict(**identity, tree=receipt["source_before"]["tree"], inventory=inventory(repo, args.profile),
                        launch=launch_inventory(repo, args.profile, args.source, java))
        write_json(out / "expected-inventory.json", manifest)
        receipt["inventory_sha256"] = file_sha(out / "expected-inventory.json")
        (out / "launch").mkdir()
        for name in LAUNCH_FILES: shutil.copyfile(repo / "addon/build/moddev" / name, out / "launch" / name)
        require(not (game / "world").exists() and not (game / "gametest-results.xml").exists(), "World/report existed before native launch")
        receipt["fresh_native_world_verified"] = True
        env["JAVA_TOOL_OPTIONS"] = JAVA_OPTIONS[args.profile]
        native = process(["bash", str(repo / "addon/build/moddev/runGameTestServer.sh")], repo, env,
                         out / "native.log", args.deadline, lambda row: checkpoint("native", row))
        # This is only process completion. The independent verifier decides pass.
        receipt["status"] = "finished_pending_verification"
        final = game / "gametest-results.xml"
        if final.is_file():
            receipt["xml_sha256"] = file_sha(final)
            receipt["xml_mtime_ns"] = final.stat().st_mtime_ns
            shutil.copyfile(final, out / "gametest-results.xml")
    except (Exception, KeyboardInterrupt) as error:
        receipt["errors"].append(str(error)); print(f"Full native run incomplete: {error}", flush=True)
    finally:
        try: receipt["source_after"] = source_identity(repo, args.source)
        except Exception as error: receipt["errors"].append(str(error))
        receipt["finished_ns"] = time.time_ns()
        write_json(record_path, receipt)
    return 0 if receipt["native"] and receipt["native"]["exit_code"] == 0 and not receipt["native"]["timed_out"] and not receipt["errors"] else 1


def xml_result(raw, expected_names):
    require(len(raw) <= 32 * 1024 * 1024 and b"<!DOCTYPE" not in raw and b"<!ENTITY" not in raw, "Unsafe/oversized final XML")
    root = ET.fromstring(raw)
    require(root.tag in ("testsuite", "testsuites"), "Unknown final XML root")
    cases = root.findall(".//testcase"); actual = Counter()
    failures = []; errors = []; skipped = []
    for case in cases:
        require(case.get("name"), "Unnamed native testcase")
        actual[case.get("name")] += 1
        for tag, target in (("failure", failures), ("error", errors), ("skipped", skipped)):
            if case.find(tag) is not None: target.append(case.get("name"))
    for suite in root.iter():
        if suite.tag not in ("testsuite", "testsuites"): continue
        children = suite.findall(".//testcase")
        for attr, tag in (("tests", None), ("failures", "failure"), ("errors", "error"), ("skipped", "skipped")):
            if attr not in suite.attrib: continue
            count = len(children) if tag is None else sum(case.find(tag) is not None for case in children)
            require(suite.get(attr).isdigit() and int(suite.get(attr)) == count, "XML aggregate disagrees with native cases")
    expected = Counter(expected_names)
    missing = expected - actual; extra = actual - expected
    return dict(xml_sha256=sha(raw), expected_count=sum(expected.values()), actual_count=sum(actual.values()),
                expected_unique_names=len(expected), actual_unique_names=len(actual),
                missing=dict(sorted(missing.items())), extra=dict(sorted(extra.items())),
                failures=failures, errors=errors, skipped=skipped,
                complete=actual == expected,
                passed=bool(expected) and actual == expected and not failures and not errors and not skipped)


def qualify(request, receipt, manifest, xml, source, profile, workflow_run):
    """Pure checks shared by the reader and explicit synthetic negative controls."""
    require(request.get("schema") == receipt.get("schema") == manifest.get("schema") == 1, "Unknown receipt schema")
    require(str(uuid.UUID(request["run"])) == request["run"], "Invalid native run identity")
    for record in (request, receipt, manifest):
        require(record.get("source") == source and record.get("profile") == profile
                and record.get("runtime_profile") == PROFILES[profile] and record.get("workflow_run") == workflow_run,
                "Wrong source/profile/workflow receipt")
        require(record.get("run") == request["run"], "Stale or foreign run receipt")
    before = receipt.get("source_before"); after = receipt.get("source_after")
    require(before == after and before and before.get("source") == source and before.get("tracked_clean") is True
            and before.get("untracked_clean") is True
            and re.fullmatch(r"[0-9a-f]{40}", before.get("tree", "")) and manifest.get("tree") == before["tree"],
            "Source/tree changed or is unqualified")
    require(receipt.get("fresh_directory_verified") is True and receipt.get("fresh_native_world_verified") is True,
            "Fresh native directory/world was not proven")
    require(receipt.get("status") == "finished_pending_verification" and not receipt.get("errors"), "Incomplete native host receipt")
    prep = receipt.get("preparation"); native = receipt.get("native")
    for stage in (prep, native):
        require(stage and type(stage.get("exit_code")) is int and type(stage.get("timed_out")) is bool,
                "Preparation/native process has no original exit")
        require(type(stage.get("pid")) is int and stage["pid"] > 0 and stage["started_ns"] < stage["finished_ns"], "Unproven process lifecycle")
    require(prep.get("java_tool_options") == ""
            and native.get("java_tool_options") == JAVA_OPTIONS[profile]
            and manifest.get("launch", {}).get("java_tool_options") == JAVA_OPTIONS[profile],
            "Unrecorded or changed profile-specific native resource policy")
    require(prep["finished_ns"] <= native["started_ns"] <= receipt["xml_mtime_ns"] <= native["finished_ns"] <= receipt["finished_ns"],
            "Preparation overlapped native launch, or final XML is stale/post-exit")
    result = xml_result(xml, manifest["inventory"]["expected_names"])
    require(result["xml_sha256"] == receipt.get("xml_sha256"), "Final XML differs from the original process report")
    result["process_exits"] = dict(preparation=prep["exit_code"], native=native["exit_code"])
    result["processes_succeeded"] = all(stage["exit_code"] == 0 and not stage["timed_out"] for stage in (prep, native))
    result["passed"] = result["passed"] and result["processes_succeeded"]
    return result


def verify(args):
    repo = args.repo.resolve(); out = args.output.resolve()
    result = dict(schema=1, source=args.source, profile=args.profile, workflow_run=args.workflow_run, status="incomplete")
    try:
        request = json.loads((out / "request.json").read_text()); receipt = json.loads((out / "run.json").read_text())
        manifest = json.loads((out / "expected-inventory.json").read_text())
        require(file_sha(out / "request.json") == receipt.get("request_sha256"), "Original request changed")
        require(file_sha(out / "expected-inventory.json") == receipt.get("inventory_sha256"), "Original inventory changed")
        require(source_identity(repo, args.source) == receipt.get("source_before"), "Reader checkout differs from run")
        require(inventory(repo, args.profile) == manifest["inventory"], "Source/compiled inventory changed since launch")
        launch = launch_inventory(repo, args.profile, args.source, Path(manifest["launch"]["java"]))
        require(launch == manifest["launch"], "Canonical launch/runtime changed since launch")
        for name in LAUNCH_FILES:
            require(file_sha(out / "launch" / name) == launch["files"][name], "Retained canonical arguments changed")
        java = Path(launch["java"])
        require(receipt["preparation"]["command"] == preparation_command(repo, java, args.profile)
                and receipt["native"]["command"] == ["bash", str(repo / "addon/build/moddev/runGameTestServer.sh")],
                "Recorded processes were not the canonical full-profile commands")
        game = repo / "addon/build" / DIRECTORIES[args.profile]
        final = game / "gametest-results.xml"
        require(final.is_file() and final.stat().st_mtime_ns == receipt.get("xml_mtime_ns"), "Missing or replaced original final report")
        raw = final.read_bytes()
        require(raw == (out / "gametest-results.xml").read_bytes(), "Copied XML differs from its original owner")
        result.update(qualify(request, receipt, manifest, raw, args.source, args.profile, args.workflow_run))
        result.update(status="passed" if result["passed"] else "failed",
                      tree=manifest["tree"], run=request["run"], runtime_profile=PROFILES[args.profile],
                      inventory_sha256=file_sha(out / "expected-inventory.json"), run_sha256=file_sha(out / "run.json"),
                      holder_count=manifest["inventory"]["holder_count"],
                      direct_count=manifest["inventory"]["direct_count"], generated_count=manifest["inventory"]["generated_count"])
    except (Exception, KeyboardInterrupt) as error:
        result["reason"] = str(error)
    write_json(out / "qualification.json", result)
    print(json.dumps(result, indent=2))
    return 0 if result["status"] == "passed" else 1


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=("run", "verify"))
    parser.add_argument("--repo", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--source", required=True)
    parser.add_argument("--profile", choices=tuple(PROFILES), required=True)
    parser.add_argument("--workflow-run", required=True, help="Original GitHub run ID, attempt and matrix profile")
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--java", type=Path)
    parser.add_argument("--deadline", type=float, help="Outer job epoch deadline; does not alter native test budgets")
    args = parser.parse_args()
    if args.action == "run":
        parser.error("run requires --java and --deadline") if args.java is None or args.deadline is None else None
        return run(args)
    return verify(args)


if __name__ == "__main__":
    raise SystemExit(main())
