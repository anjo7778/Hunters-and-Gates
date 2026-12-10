"""Verify one pinned optional currency JAR and emit disposable templates inside its fixture directory.

Nothing is copied to a pack, running game, existing world, release or Test Studio.
The caller must explicitly stage the emitted templates for an isolated currencyRuntime test.
"""
from __future__ import annotations

import argparse
import hashlib
import io
import json
from pathlib import Path
import re
import tempfile
import tomllib
import urllib.parse
import urllib.request
import zipfile


MOD_ID = "lightmanscurrency"
VERSION = "1.21-2.3.0.6"
PROJECT = "wvMc8AJt"
RELEASE = "XMHRtEIk"
SOURCE_COMMIT = "4d9579a572d2238004f6be621b68845e730c3c11"
FILENAME = "lightmanscurrency-1.21-2.3.0.6.jar"
MAX_JAR = 32 * 1024 * 1024
EXPECTED_CLASSES = (
    "api/money/bank/IBankAccount", "api/money/bank/reference/builtin/PlayerBankReference",
    "api/money/value/builtin/CoinValue", "api/money/value/MoneyStorage", "api/money/coins/CoinAPI",
)
COMMON = """# Isolated test profile: no automatic currency issuance.
[crafting.coin_mint]
canCraftCoinMint=false
canMint=false
canMelt=false
[loot.entities]
enabled=false
allowSpawnedDrops=false
allowFakePlayerDrops=false
[loot.chests]
enabled=false
[events]
chocolate=false
startingRewards=false
lootReplacements=false
[villagers]
piglinsBarterCoins=false
addCustomWanderingTrades=false
addBanker=false
addCashier=false
[villagers.modification]
changeVanillaTrades=false
changeModdedTrades=false
changeWanderingTrades=false
[compat]
impactorModule=false
"""
SERVER = """# Isolated test profile: salaries must be funded, interest creates no money.
[bank_accounts]
interest=0.0
forceInterest=false
"""
BACKEND = """# Disposable currency test world only. Never copy over an existing world's selection.
[worldCurrency]
backend = "lightmanscurrency"
"""


class CurrencyFixtureError(ValueError):
    pass


def checked_url(url: str) -> str:
    if not isinstance(url, str):
        raise CurrencyFixtureError("Currency artifact URL must be text.")
    parsed = urllib.parse.urlsplit(url)
    expected = f"/data/{PROJECT}/versions/{RELEASE}/{FILENAME}"
    if (parsed.scheme != "https" or parsed.netloc != "cdn.modrinth.com"
            or parsed.query or parsed.fragment or parsed.path != expected):
        raise CurrencyFixtureError("Currency fixture only accepts the exact pinned HTTPS Modrinth artifact URL.")
    return url


def validate_lock(lock: dict) -> dict:
    if (type(lock.get("schema")) is not int or lock["schema"] != 1 or lock.get("purpose") != "isolated-currency-development-only"
            or lock.get("integrationAllowed") is not False or lock.get("minecraft") != "1.21.1"
            or lock.get("neoforge") != "21.1.259" or type(lock.get("java")) is not int or lock["java"] != 21
            or lock.get("sourceCommit") != SOURCE_COMMIT):
        raise CurrencyFixtureError("Expected an isolated Minecraft 1.21.1 / NeoForge 21.1.259 currency fixture.")
    mods = lock.get("mods")
    if not isinstance(mods, list) or len(mods) != 1 or not isinstance(mods[0], dict):
        raise CurrencyFixtureError("Currency fixture contains exactly the pinned Lightman's Currency artifact.")
    mod = mods[0]
    expected = {"modId": MOD_ID, "modVersion": VERSION, "projectId": PROJECT, "versionId": RELEASE,
                "filename": FILENAME, "loader": "neoforge", "minecraft": "1.21.1", "side": "both"}
    if any(mod.get(key) != value for key, value in expected.items()):
        raise CurrencyFixtureError("Currency artifact platform or exact identity changed.")
    for name, length in (("sha256", 64), ("sha512", 128)):
        if not isinstance(mod.get(name), str) or not re.fullmatch(f"[a-f0-9]{{{length}}}", mod[name]):
            raise CurrencyFixtureError("Invalid currency artifact hash: " + name)
    if type(mod.get("size")) is not int or not 0 < mod["size"] <= MAX_JAR:
        raise CurrencyFixtureError("Invalid currency artifact byte size.")
    checked_url(mod.get("url"))
    currency = lock.get("currency", {})
    if (currency.get("chain") != "main" or currency.get("baseCoin") != MOD_ID + ":coin_copper"
            or type(currency.get("creditsPerBaseUnit")) is not int or currency["creditsPerBaseUnit"] != 1 or currency.get("backend") != MOD_ID
            or currency.get("storage") != "personal-bank-only"
            or currency.get("globalBalanceCap") != 1_000_000_000_000_000
            or currency.get("nativeExactMaximum") != 214_748_364_799_999):
        raise CurrencyFixtureError("The fixed Credits unit or sole bank authority changed.")
    return mod


def version_in_range(version: str, requirement: str) -> bool:
    def parts(value: str) -> tuple[int, ...]:
        if not re.fullmatch(r"\d+(?:\.\d+)*", value):
            raise CurrencyFixtureError("Unsupported dependency version: " + value)
        result = tuple(map(int, value.split(".")))
        return result + (0,) * max(0, 6 - len(result))
    if not re.fullmatch(r"[\[(][^,]*,[^,]*[\])]", requirement):
        raise CurrencyFixtureError("Unsupported native dependency range: " + requirement)
    lower, upper = (value.strip() for value in requirement[1:-1].split(","))
    current = parts(version)
    return not ((lower and (current < parts(lower) or current == parts(lower) and requirement[0] == "("))
                or (upper and (current > parts(upper) or current == parts(upper) and requirement[-1] == ")")))


def verify_artifact(mod: dict, data: bytes, *, neoforge: str = "21.1.259") -> dict:
    if (len(data) != mod["size"] or hashlib.sha256(data).hexdigest() != mod["sha256"]
            or hashlib.sha512(data).hexdigest() != mod["sha512"]):
        raise CurrencyFixtureError("Currency artifact byte verification failed.")
    try:
        with zipfile.ZipFile(io.BytesIO(data)) as jar:
            names = jar.namelist()
            if len(names) != len(set(names)) or any(name.startswith("META-INF/jarjar/") for name in names):
                raise CurrencyFixtureError("Unexpected duplicate archive entries or bundled dependency.")
            metadata = tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode("utf-8"))
            entries = metadata.get("mods", [])
            if (metadata.get("modLoader") != "javafml" or len(entries) != 1
                    or entries[0].get("modId") != MOD_ID or entries[0].get("version") != VERSION):
                raise CurrencyFixtureError("Native currency artifact identity/version mismatch.")
            dependencies = metadata.get("dependencies", {}).get(MOD_ID, [])
            required = {d["modId"]: d.get("versionRange", "") for d in dependencies
                        if d.get("mandatory") is True or d.get("type") == "required"}
            if set(required) != {"minecraft", "neoforge"}:
                raise CurrencyFixtureError("Unexpected required native currency dependency.")
            if not version_in_range("1.21.1", required["minecraft"]) or not version_in_range(neoforge, required["neoforge"]):
                raise CurrencyFixtureError("Native Minecraft/NeoForge dependency floor is not satisfied.")
            for name in EXPECTED_CLASSES:
                if "io/github/lightman314/lightmanscurrency/" + name + ".class" not in names:
                    raise CurrencyFixtureError("Missing required native currency API class: " + name)
            return {"modId": MOD_ID, "version": VERSION, "sha256": mod["sha256"],
                    "artifactLicense": metadata.get("license"), "dependencies": dependencies,
                    "nativeGameplayPassed": False}
    except (KeyError, ValueError, zipfile.BadZipFile, UnicodeDecodeError) as failure:
        if isinstance(failure, CurrencyFixtureError):
            raise
        raise CurrencyFixtureError("Invalid native currency artifact metadata.") from failure


def coin_config() -> dict:
    metals = ("copper", "iron", "gold", "emerald", "diamond", "netherite")
    core = [{"Coin": MOD_ID + ":coin_" + metal,
             **({"baseUnit": True} if index == 0 else {"exchangeRate": 10})}
            for index, metal in enumerate(metals)]
    sides = [[{"Coin": MOD_ID + ":coinpile_" + metal, "exchangeRate": 9,
               "ParentCoin": MOD_ID + ":coin_" + metal},
              {"Coin": MOD_ID + ":coinblock_" + metal, "exchangeRate": 4}] for metal in metals]
    return {"Chains": [{"chain": "main", "name": {"text": "World Credits"},
                        "displayType": "lightmanscurrency:number", "displayFormat": {"text": "{value} Credits"},
                        "displayFormatWordy": {"text": "{value} Credits"}, "InputType": "TEXT",
                        "CoreChain": core, "SideChains": sides,
                        "ATMData": {"ExchangeButtons": [
                            {"x": 5, "y": 34, "width": 82, "command": "exchangeAllUp", "icons": [
                                {"type": "lightmanscurrency:item", "x": 0, "y": 0, "item": MOD_ID + ":coin_netherite"}]},
                            {"x": 89, "y": 34, "width": 82, "command": "exchangeAllDown", "icons": [
                                {"type": "lightmanscurrency:item", "x": 0, "y": 0, "item": MOD_ID + ":coin_copper"}]}]}}]}


def templates() -> dict[str, str]:
    return {"config/lightmanscurrency-common.txt": COMMON,
            "config/lightmanscurrency-server.txt": SERVER,
            "config/lightmanscurrency/MasterCoinList.json": json.dumps(coin_config(), indent=2) + "\n",
            "defaultconfigs/huntersgates-currency-server.toml": BACKEND}


class PinnedRedirects(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        checked_url(newurl)
        return super().redirect_request(req, fp, code, msg, headers, newurl)


def safe_output(destination: Path, relative: str) -> Path:
    target = destination / relative
    for part in (target, *target.parents):
        if part == destination:
            break
        if part.is_symlink():
            raise CurrencyFixtureError("Currency fixture output must not follow symlinks.")
    if destination not in target.resolve().parents:
        raise CurrencyFixtureError("Currency fixture output escaped the isolated directory.")
    target.parent.mkdir(parents=True, exist_ok=True)
    return target


def prepare(root: Path, *, offline: bool = False) -> dict:
    root = Path(root).resolve()
    lock = json.loads((root / "addon/currency-test.lock.json").read_text(encoding="utf-8"))
    mod = validate_lock(lock)
    destination = root / "addon/.currency-test-libs"
    if destination.is_symlink():
        raise CurrencyFixtureError("The currency fixture directory must not be a symlink.")
    destination.mkdir(parents=True, exist_ok=True)
    if destination.resolve() != destination:
        raise CurrencyFixtureError("The currency fixture path escaped the addon directory.")
    extra = {path.name for path in destination.glob("*.jar")} - {FILENAME}
    if extra:
        raise CurrencyFixtureError("Unexpected currency fixture JARs: " + ", ".join(sorted(extra)))
    path = safe_output(destination, FILENAME)
    data = path.read_bytes() if path.is_file() else None
    try:
        if data is None:
            raise CurrencyFixtureError("Missing currency fixture artifact.")
        report = verify_artifact(mod, data)
    except CurrencyFixtureError:
        if offline:
            raise
        opener = urllib.request.build_opener(PinnedRedirects())
        request = urllib.request.Request(checked_url(mod["url"]), headers={"User-Agent": "HuntersAndGates-currency-fixture/1.0"})
        with opener.open(request, timeout=60) as response:
            data = response.read(mod["size"] + 1)
        report = verify_artifact(mod, data)
        staging = None
        try:
            with tempfile.NamedTemporaryFile(dir=destination, delete=False, prefix="currency-", suffix=".part") as out:
                staging = Path(out.name); out.write(data)
            staging.replace(path)
        finally:
            if staging is not None and staging.exists():
                staging.unlink()
    outputs = templates()
    # Validate every template target before writing any of them.
    paths = {name: safe_output(destination, name) for name in outputs}
    report_path = safe_output(destination, "metadata-report.json")
    for name, content in outputs.items():
        paths[name].write_text(content, encoding="utf-8")
    report.update(schema=1, scope="isolated-currency-development-only", integrationAllowed=False,
                  sourceCommit=lock["sourceCommit"], templatePaths=sorted(outputs),
                  templateHashes={name: hashlib.sha256(text.encode()).hexdigest() for name, text in outputs.items()})
    report_path.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    return report


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--offline", action="store_true", help="Verify the existing fixture without network access.")
    options = parser.parse_args()
    report = prepare(Path(__file__).resolve().parents[1], offline=options.offline)
    print("Verified isolated " + report["modId"] + " " + report["version"] + "; native gameplay remains a separate gate.")
    print("Config templates remain inside addon/.currency-test-libs; no runtime or active pack was changed.")
