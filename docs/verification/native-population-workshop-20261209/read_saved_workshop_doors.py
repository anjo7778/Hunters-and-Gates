"""Read-only saved-palette diagnostic; never admits a native workshop."""
from pathlib import Path
import argparse
import gzip
import hashlib
import json
import sys
import tempfile
import zlib

sys.path.insert(0, str(Path(__file__).resolve().parents[3] / "tools"))
from verify_native_parking_commission import read_nbt, tag


def inspect(directory, trios_output=None):
    report_file = directory / "population-fresh.json"
    report = json.loads(report_file.read_text())
    world = directory / "world"
    cache, chunks_read, regions = {}, {}, {}

    def block(x, y, z):
        cx, cz = x // 16, z // 16
        if (cx, cz) not in cache:
            path = world / "region" / f"r.{cx // 32}.{cz // 32}.mca"
            with path.open("rb") as stream:
                stream.seek(((cx & 31) + (cz & 31) * 32) * 4)
                offset = int.from_bytes(stream.read(4)[:3], "big")
                if not offset:
                    raise ValueError(f"Missing saved original chunk {cx},{cz}")
                stream.seek(offset * 4096)
                size = int.from_bytes(stream.read(4), "big")
                kind = stream.read(1)[0]
                payload = stream.read(size - 1)
            if kind == 2:
                raw = zlib.decompress(payload)
            elif kind == 1:
                raw = gzip.decompress(payload)
            elif kind == 3:
                raw = payload
            else:
                raise ValueError(f"Unsupported original compression {kind}")
            with tempfile.NamedTemporaryFile(suffix=".nbt") as temporary:
                temporary.write(gzip.compress(raw))
                temporary.flush()
                nbt = read_nbt(Path(temporary.name))
            cache[cx, cz] = {
                section.value["Y"].value: tag(section.value, "block_states", 10)
                for section in tag(nbt, "sections", 9) if "block_states" in section.value
            }
            chunks_read[f"{cx},{cz}"] = hashlib.sha256(raw).hexdigest()
            relative = str(path.relative_to(world))
            if relative not in regions:
                with path.open("rb") as stream:
                    regions[relative] = hashlib.file_digest(stream, "sha256").hexdigest()
        section = cache[cx, cz].get(y // 16)
        if section is None:
            return {"Name": "minecraft:air"}
        palette, slot = tag(section, "palette", 9), 0
        if len(palette) > 1:
            bits = max(4, (len(palette) - 1).bit_length())
            per = 64 // bits
            index = ((y & 15) << 8) | ((z & 15) << 4) | (x & 15)
            data = tag(section, "data", 12)
            slot = (data[index // per] >> ((index % per) * bits)) & ((1 << bits) - 1)
        return {
            key: value.value if value.kind != 10 else {k: v.value for k, v in value.value.items()}
            for key, value in palette[slot].value.items()
        }

    bounds = report["metadata_bounds"]
    home_chunk = bounds["home_chunk"]
    home_door = next(row["position"] for row in report["observed_native_doors"] if row["kind"] == "HOUSE")
    x1, z1, x2, z2 = bounds["declared_rectangle"]
    def saved_doors(lot):
        cx, cz = lot["chunk"]
        doors = []
        for y in range(lot["street_level"] + 1, lot["street_level"] + 9):
            for z in range(cz * 16, cz * 16 + 16):
                for x in range(cx * 16, cx * 16 + 16):
                    state = block(x, y, z)
                    properties = state.get("Properties", {})
                    # Every native DoorBlock exposes these canonical state
                    # properties. Class identity/admission still belongs to
                    # the actual native observer, never this palette reader.
                    if (properties.get("half") == "lower" and properties.get("hinge") in {"left", "right"}
                            and properties.get("facing") in {"north", "east", "south", "west"}
                            and "open" in properties and "powered" in properties):
                        distance = sum((a - b) ** 2 for a, b in zip(home_door, (x, y, z)))
                        doors.append({"position": [x, y, z], "state": state,
                                      "home_distance_squared": distance, "within_96_blocks": distance <= 96 ** 2})
        return doors

    candidates = []
    for lot in report["native_metadata"]:
        cx, cz = lot["chunk"]
        minimum = sum(max(0, 16 * abs(a - b) - 15) ** 2 for a, b in zip(home_chunk, (cx, cz)))
        if (lot["type"] != "StoreBuildingLot" or lot["schematic"] or lot["road"]
                or not (x1 < cx < x2 and z1 < cz < z2) or minimum > 96 ** 2):
            continue
        candidates.append({"chunk": [cx, cz], "minimum_metadata_distance_squared": minimum,
                           "scanned_y": [lot["street_level"] + 1, lot["street_level"] + 8],
                           "scanned_cells": 2048, "saved_door_states": saved_doors(lot)})
    candidates.sort(key=lambda row: (sum((a - b) ** 2 for a, b in zip(home_chunk, row["chunk"])), *row["chunk"]))
    result = {
        "scope": "read_only_saved_palette_diagnostic; not_native_admission_or_gameplay_evidence",
        "source": report["source"], "original_result": report["status"], "original_failure": report["failure"],
        "report_sha256": hashlib.sha256(report_file.read_bytes()).hexdigest(),
        "home_chunk": home_chunk, "home_door": home_door, "declared_rectangle": bounds["declared_rectangle"],
        "declared_chunks": len(report["chunks"]), "door_distance_limit_squared": 96 ** 2,
        "eligible_original_store_count": len(candidates), "candidates": candidates,
        "candidate_with_door_within_radius": any(door["within_96_blocks"] for row in candidates for door in row["saved_door_states"]),
        "original_chunk_nbt_sha256": dict(chunks_read), "original_region_sha256": dict(regions),
    }
    if trios_output is not None:
        lots = []
        for lot in report["native_metadata"]:
            cx, cz = lot["chunk"]
            if (lot["schematic"] or lot["road"] or not (x1 <= cx <= x2 and z1 <= cz <= z2)
                    or lot["type"] not in {"HouseLot", "GovernmentBuildingLot", "StoreBuildingLot"}
                    or lot["type"] == "GovernmentBuildingLot" and lot["interior"] not in {"City hall", "Courthouse"}):
                continue
            lots.append({"chunk": lot["chunk"], "type": lot["type"], "interior": lot["interior"],
                         "doors": [{"position": d["position"], "state": d["state"]} for d in saved_doors(lot)]})
        distance = lambda a, b: sum((x - y) ** 2 for x, y in zip(a, b))
        trios = []
        for home in (lot for lot in lots if lot["type"] == "HouseLot"):
            for hd in home["doors"]:
                for store in (lot for lot in lots if lot["type"] == "StoreBuildingLot"):
                    for sd in store["doors"]:
                        shop_distance = distance(hd["position"], sd["position"])
                        if shop_distance > 96 ** 2:
                            continue
                        for civic in (lot for lot in lots if lot["type"] == "GovernmentBuildingLot"):
                            for cd in civic["doors"]:
                                civic_distance = distance(hd["position"], cd["position"])
                                if civic_distance <= 96 ** 2:
                                    trios.append({"home": home["chunk"], "home_door": hd["position"],
                                                  "store": store["chunk"], "store_door": sd["position"],
                                                  "civic": civic["chunk"], "civic_door": cd["position"],
                                                  "home_store_d2": shop_distance, "home_civic_d2": civic_distance})
        trio_report = {
            "scope": "read_only_saved_palette_and_distance_diagnostic; no_native_admission_or_endpoint_selection",
            "source": report["source"], "report_sha256": result["report_sha256"],
            "rectangle": bounds["declared_rectangle"], "observed_lots": lots, "distance_feasible_trios": trios,
            "original_chunk_nbt_sha256": dict(chunks_read), "original_region_sha256": dict(regions),
        }
        trios_output.write_text(json.dumps(trio_report, indent=2) + "\n")
    return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--directory", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--trios-output", type=Path)
    args = parser.parse_args()
    args.output.write_text(json.dumps(inspect(args.directory, args.trios_output), indent=2) + "\n")
