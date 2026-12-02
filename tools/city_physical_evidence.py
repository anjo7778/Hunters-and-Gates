"""Validate actual city support evidence against independently reconstructed domains.

The native final/rejoin scans prove the block predicates. This verifier checks
their complete coordinate coverage, captured planes and independently derivable
accounting. Clearance, water and grade observations impose no universal flatness
threshold. It neither imports a rendered verifier nor loads a Minecraft world.
"""
import hashlib
import re

from city_terrain_evidence import digest, integer, mapping, require

NO_FLOOR = -(1 << 31)
POLICY = "canonical_native_city_v1"
BLOCK = re.compile(r"[a-z0-9_.-]+:[a-z0-9_./-]+\Z")
ANCHOR_SOURCE = "dry full sturdy positions captured in actual CARVERS chunks before every FEATURES operation"
SURFACE_METRIC = "highest dry full sturdy block excluding leaves/logs; water above it; full native columns before FEATURES and after all selected writers, not sampled generator heights"
SCOPE = "every column of complete selected protected footprints and their one-chunk writer rim; original floor/anchor planes survive in plain metadata; no extra chunk/FULL requests or tickets"
EDGE_ACCEPTANCE = "reported actual grade/water/clearance metrics; parks, stairs and native structures do not share a universal flatness threshold"


def _fields(value, names, label):
    value = mapping(value, label)
    require(set(value) == set(names.split()), label + " has missing or unexpected fields.")
    return value


def _count(value, name, expected=None, maximum=1_000_000_000):
    result = integer(value.get(name), 0, maximum, "Physical " + name)
    if expected is not None:
        require(result == expected, "Physical " + name + " disagrees with its complete evidence.")
    return result


def _coordinate(key):
    return f"{key[0]},{key[1]}"


def _domain_coverage(facts, selected_site_ids):
    """Rebuild transitive distance-eleven components, including unselected peers."""
    facts = mapping(facts, "Validated terrain facts")
    geometry = digest(facts.get("geometry_fingerprint"), "Physical geometry fingerprint")
    survey = digest(facts.get("fingerprint"), "Physical survey fingerprint")
    raw_sites, decisions = facts.get("sites"), facts.get("decisions")
    require(type(raw_sites) is list and 1 <= len(raw_sites) <= 288
            and type(decisions) is list and len(decisions) == len(raw_sites),
            "Physical coverage requires bounded, complete validated terrain sites.")
    admitted = set()
    decision_ids = set()
    for decision in decisions:
        decision = mapping(decision, "Physical terrain decision")
        identity = (integer(decision.get("country_id"), 0, 31, "Country ID"),
                    integer(decision.get("city_id"), 0, 8, "City ID"))
        require(identity not in decision_ids, "Physical terrain decisions repeat a site.")
        decision_ids.add(identity)
        require(decision.get("outcome") in {"READY", "RELOCATED", "UNSUITABLE", "UNSUPPORTED"},
                "Physical terrain outcome is unknown.")
        if decision["outcome"] in {"READY", "RELOCATED"}:
            admitted.add(identity)
    sites, identities = [], set()
    for site in raw_sites:
        site = mapping(site, "Physical terrain site")
        identity = (integer(site.get("country_id"), 0, 31, "Country ID"),
                    integer(site.get("city_id"), 0, 8, "City ID"))
        require(identity not in identities, "Physical terrain sites repeat an identity.")
        identities.add(identity)
        bounds = site.get("chunk_bounds")
        require(type(bounds) is list and len(bounds) == 4, "Physical site needs four chunk bounds.")
        a, b, c, d = [integer(v, -2_000_000, 2_000_000, "Physical site bound") for v in bounds]
        require(1 <= c - a + 1 <= 2048 and 1 <= d - b + 1 <= 2048
                and (c - a + 1) * (d - b + 1) <= 2048, "Physical site exceeds its protected chunk bound.")
        if identity in admitted:
            sites.append((identity, (a, b, c, d)))
    require(identities == decision_ids, "Physical sites and terrain decisions differ.")
    if selected_site_ids is None:
        selected = admitted
    else:
        require(type(selected_site_ids) in (list, tuple) and 1 <= len(selected_site_ids) <= 8,
                "Physical regional selection is empty or unbounded.")
        selected = {(0, integer(value, 1, 8, "Selected regional ID")) for value in selected_site_ids}
        require(len(selected) == len(selected_site_ids) and selected <= admitted,
                "Physical selection repeats or includes an unadmitted regional site.")
    require(bool(selected), "Physical output requires an admitted protected footprint.")
    parents = list(range(len(sites)))

    def root(index):
        while parents[index] != index:
            parents[index] = parents[parents[index]]
            index = parents[index]
        return index

    for i, (_, a) in enumerate(sites):
        for j in range(i + 1, len(sites)):
            b = sites[j][1]
            if a[0] <= b[2] + 11 and b[0] <= a[2] + 11 and a[1] <= b[3] + 11 and b[1] <= a[3] + 11:
                parents[root(j)] = root(i)
    groups = {}
    for i, site in enumerate(sites):
        groups.setdefault(root(i), []).append(site)
    protected, domain_ids = set(), []
    for group in groups.values():
        if not any(identity in selected for identity, _ in group):
            continue
        core = set()
        for _, (a, b, c, d) in group:
            core.update((x, z) for z in range(b, d + 1) for x in range(a, c + 1))
            require(len(core) <= 2048, "Merged physical domain exceeds its protected chunk bound.")
        canonical = POLICY + "\n" + geometry + "\n" + survey + "\n"
        canonical += "".join(f"{x},{z}\n" for x, z in sorted(core, key=lambda p: (p[1], p[0])))
        domain_ids.append(hashlib.sha256(canonical.encode()).hexdigest())
        protected.update(core)
        require(len(protected) <= 2048, "Selected physical footprint exceeds its protected chunk bound.")
    observed = {(x + dx, z + dz) for x, z in protected for dz in (-1, 0, 1) for dx in (-1, 0, 1)}
    require(len(observed) <= 4096, "Selected physical footprint exceeds its exterior rim bound.")
    return protected, observed, sorted(domain_ids)


def _plane(value, minimum, maximum, label):
    require(type(value) is list and len(value) == 256, label + " must contain all 256 Z/X columns.")
    require(all(type(v) is int and (v == NO_FLOOR or minimum <= v < maximum) for v in value),
            label + " contains an invalid height or sentinel.")
    return value


def _terrain(value, minimum, maximum):
    value = _fields(value, "original_surface_y_by_zx final_surface_y_by_zx original_wet_columns final_wet_columns "
                    "cut_columns raised_columns maximum_cut maximum_raise missing_solid_surface_columns", "Physical terrain columns")
    before = _plane(value["original_surface_y_by_zx"], minimum, maximum, "Original surface plane")
    after = _plane(value["final_surface_y_by_zx"], minimum, maximum, "Final surface plane")
    differences = [b - a for a, b in zip(before, after) if a != NO_FLOOR and b != NO_FLOOR]
    _count(value, "cut_columns", sum(v < 0 for v in differences))
    _count(value, "raised_columns", sum(v > 0 for v in differences))
    _count(value, "maximum_cut", max((max(0, -v) for v in differences), default=0))
    _count(value, "maximum_raise", max((max(0, v) for v in differences), default=0))
    _count(value, "missing_solid_surface_columns", 256 - len(differences))
    _count(value, "original_wet_columns", maximum=sum(v < maximum - 1 for v in before))
    _count(value, "final_wet_columns", maximum=sum(v < maximum - 1 for v in after))
    return value


def _foundation(value, row, minimum, maximum):
    value = _fields(value, "kind ground_y native_floor_y_by_zx original_anchor_y_by_zx anchor_blocks_at_native_completion_by_zx "
                    "supported_columns new_foundation_blocks replaced_fluid_blocks minimum_original_anchor_y maximum_anchor_gap_depth "
                    "final_support_blocks_checked failed_support_columns actual_floor_min_y actual_floor_max_y two_block_clear_columns "
                    "three_block_clear_columns wet_clearance_columns maximum_adjacent_floor_step adjacent_floor_steps_over_one", "Native foundation proof")
    floors = _plane(value["native_floor_y_by_zx"], minimum, maximum, "Native floor plane")
    anchors = _plane(value["original_anchor_y_by_zx"], minimum, maximum, "Original anchor plane")
    blocks = value["anchor_blocks_at_native_completion_by_zx"]
    require(type(blocks) is list and len(blocks) == 256, "Anchor identities must cover all 256 columns.")
    supported = []
    for floor, anchor, block in zip(floors, anchors, blocks):
        if floor == NO_FLOOR:
            require(anchor == NO_FLOOR and block is None, "Unsupported columns must share the absent floor/anchor/identity mask.")
        else:
            require(minimum <= anchor < floor < maximum, "A native floor must have a bounded original anchor below it.")
            require(type(block) is str and len(block) <= 256 and BLOCK.fullmatch(block) is not None
                    and block not in {"minecraft:air", "minecraft:cave_air", "minecraft:void_air", "minecraft:water", "minecraft:lava"},
                    "A supported native column lacks a valid dry anchor registry identity.")
            supported.append((floor, anchor))
    count = len(supported)
    _count(value, "supported_columns", count)
    _count(value, "failed_support_columns", 0)
    _count(value, "final_support_blocks_checked", sum(floor - anchor for floor, anchor in supported))
    filled = _count(value, "new_foundation_blocks", maximum=sum(floor - anchor - 1 for floor, anchor in supported))
    _count(value, "replaced_fluid_blocks", maximum=filled)
    for field, expected in (("minimum_original_anchor_y", min((a for _, a in supported), default=NO_FLOOR)),
                            ("actual_floor_min_y", min((f for f, _ in supported), default=NO_FLOOR)),
                            ("actual_floor_max_y", max((f for f, _ in supported), default=NO_FLOOR))):
        require(type(value[field]) is int and value[field] == expected, "Foundation " + field + " differs from its actual planes.")
    _count(value, "maximum_anchor_gap_depth", max((f - a - 1 for f, a in supported), default=0))
    clear_two = _count(value, "two_block_clear_columns", maximum=count)
    clear_three = _count(value, "three_block_clear_columns", maximum=clear_two)
    wet = _count(value, "wet_clearance_columns", maximum=count)
    require(clear_three + wet <= count, "A clear three-block column cannot also have wet clearance.")
    steps = [abs(floors[index] - floors[other]) for index in range(256) if floors[index] != NO_FLOOR
             for other in (index + 1 if index % 16 < 15 else -1, index + 16 if index < 240 else -1)
             if other >= 0 and floors[other] != NO_FLOOR]
    _count(value, "maximum_adjacent_floor_step", max(steps, default=0))
    _count(value, "adjacent_floor_steps_over_one", sum(step > 1 for step in steps))
    if row["native_city"]:
        require(not row["direct_structure_avoidance"] and count > 0
                and value["kind"] == ("building" if row["native_building"] else "street"),
                "Native city ownership differs from the completed foundation kind.")
        integer(value["ground_y"], minimum, maximum - 1, "Native city ground")
        if value["kind"] == "building":
            require(len({floor for floor, _ in supported}) == 1 and supported[0][0] <= value["ground_y"],
                    "A building foundation must retain its original single bottom plane below the city ground.")
    else:
        require(value["kind"] == "not_constructed" and count == 0
                and type(value["ground_y"]) is int and value["ground_y"] == NO_FLOOR,
                "An excluded native chunk cannot acquire city foundation support.")
    return value


def _edges(value, protected, rows):
    value = _fields(value, "city_boundary_columns maximum_city_floor_to_exterior_surface_step "
                    "exterior_fluid_at_or_above_city_floor_columns street_chunk_join_pairs maximum_street_chunk_join_step "
                    "street_chunk_join_steps_over_one acceptance", "Physical edge metrics")
    require(value["acceptance"] == EDGE_ACCEPTANCE, "Physical edges must remain observational grade/water metrics.")
    boundary_steps, street_steps, exterior_columns = [], [], {}
    for x, z in protected:
        own = rows[(x, z)]["foundation"]
        for side, (dx, dz) in enumerate(((-1, 0), (1, 0), (0, -1), (0, 1))):
            neighbor = (x + dx, z + dz)
            for offset in range(16):
                local_x = 0 if side == 0 else 15 if side == 1 else offset
                local_z = 0 if side == 2 else 15 if side == 3 else offset
                floor = own["native_floor_y_by_zx"][local_z * 16 + local_x]
                if floor == NO_FLOOR:
                    continue
                index = ((local_z + dz) % 16) * 16 + (local_x + dx) % 16
                other = rows[neighbor]
                if neighbor not in protected:
                    surface = other["terrain"]["final_surface_y_by_zx"][index]
                    if surface != NO_FLOOR:
                        boundary_steps.append(abs(floor - surface))
                        weights = exterior_columns.setdefault(neighbor, {})
                        weights[index] = weights.get(index, 0) + 1
                elif side in (1, 3) and own["kind"] == "street" and other["foundation"]["kind"] == "street":
                    other_floor = other["foundation"]["native_floor_y_by_zx"][index]
                    if other_floor != NO_FLOOR:
                        street_steps.append(abs(floor - other_floor))
    _count(value, "city_boundary_columns", len(boundary_steps))
    _count(value, "maximum_city_floor_to_exterior_surface_step", max(boundary_steps, default=0))
    _count(value, "street_chunk_join_pairs", len(street_steps))
    _count(value, "maximum_street_chunk_join_step", max(street_steps, default=0))
    _count(value, "street_chunk_join_steps_over_one", sum(step > 1 for step in street_steps))
    # The helper reports wet counts, not fluid-height planes. Bound the edge count
    # by the maximum possible contribution of those wet columns; do not invent
    # exact fluid locations or interpret a grade metric as a flatness threshold.
    wet_limit = sum(sum(sorted(weights.values(), reverse=True)[:rows[key]["terrain"]["final_wet_columns"]])
                    for key, weights in exterior_columns.items())
    _count(value, "exterior_fluid_at_or_above_city_floor_columns", maximum=wet_limit)


def validate_physical_output(value, facts, selected_site_ids=None, reopened_keys=None):
    """Return validated protected rows and totals; callers cross-check FULL counts.

    None selects all admitted sites. A regional ID list selects country zero and
    includes every core in each intersecting merged domain. Reopened keys must be
    the exact externally validated city sample coordinates; None expects no rejoin.
    """
    value = _fields(value, "schema status minimum_build_y maximum_build_y_exclusive selected_domain_ids protected_chunks "
                    "observed_city_and_rim_chunks captured_original_chunks captured_native_selections completed_native_foundations "
                    "observed_existing_full_results additional_chunk_requests additional_tickets duplicates error_count errors stopped reopened_chunks "
                    "all_selected_writer_batches_complete original_anchor_source support_columns_checked support_blocks_checked failed_support_columns "
                    "failure_examples building_chunks street_chunks native_excluded_chunks original_surface_wet_columns final_surface_wet_columns "
                    "edge_metrics chunks surface_metric scope", "Physical city output")
    require(type(value["schema"]) is int and value["schema"] == 1 and value["status"] == "passed",
            "Physical city output must be a completed schema-1 pass.")
    require(value["all_selected_writer_batches_complete"] is True and value["stopped"] is True,
            "Physical capture must complete all selected writers and release its world references.")
    require(value["original_anchor_source"] == ANCHOR_SOURCE and value["surface_metric"] == SURFACE_METRIC
            and value["scope"] == SCOPE, "Physical proof source or complete-column scope changed.")
    minimum = integer(value["minimum_build_y"], -64, -64, "Normal-world minimum build Y")
    maximum = integer(value["maximum_build_y_exclusive"], 320, 320, "Normal-world maximum build Y")
    protected, observed, domains = _domain_coverage(facts, selected_site_ids)
    require(type(value["selected_domain_ids"]) is list and value["selected_domain_ids"] == domains,
            "Physical capture differs from independently reconstructed complete merged domains.")
    for name, expected in (("protected_chunks", len(protected)), ("observed_city_and_rim_chunks", len(observed)),
                           ("captured_original_chunks", len(observed)), ("captured_native_selections", len(protected)),
                           ("completed_native_foundations", len(protected))):
        _count(value, name, expected)
    for name in ("additional_chunk_requests", "additional_tickets", "duplicates", "error_count", "failed_support_columns"):
        _count(value, name, 0)
    require(value["errors"] == [] and type(value["errors"]) is list
            and value["failure_examples"] == [] and type(value["failure_examples"]) is list,
            "Physical output retains errors or failed support examples.")
    observed_fulls = _count(value, "observed_existing_full_results", maximum=len(protected))
    require(observed_fulls > 0, "Physical proof must reuse an existing fixture FULL result.")
    chunks = mapping(value["chunks"], "Physical complete chunk coverage")
    require(len(chunks) == len(observed) and set(chunks) == {_coordinate(key) for key in observed},
            "Physical chunk rows must cover exactly the selected protected cores and one-chunk rim.")
    rows, core = {}, {}
    for key in observed:
        names = "chunk_x chunk_z protected_city_chunk terrain"
        if key in protected:
            names += " native_city native_building direct_structure_avoidance foundation"
        row = _fields(chunks[_coordinate(key)], names, "Physical chunk row")
        require(type(row["chunk_x"]) is int and type(row["chunk_z"]) is int
                and (row["chunk_x"], row["chunk_z"]) == key
                and row["protected_city_chunk"] is (key in protected), "Physical chunk coordinate or ownership changed.")
        _terrain(row["terrain"], minimum, maximum)
        if key in protected:
            require(all(type(row[name]) is bool for name in ("native_city", "native_building", "direct_structure_avoidance")),
                    "Physical native ownership flags must be booleans.")
            _foundation(row["foundation"], row, minimum, maximum)
            core[_coordinate(key)] = row
        rows[key] = row
    foundations = [row["foundation"] for row in core.values()]
    columns = sum(row["supported_columns"] for row in foundations)
    blocks = sum(row["final_support_blocks_checked"] for row in foundations)
    _count(value, "support_columns_checked", columns)
    _count(value, "support_blocks_checked", blocks)
    for field, kind in (("building_chunks", "building"), ("street_chunks", "street"), ("native_excluded_chunks", "not_constructed")):
        _count(value, field, sum(row["kind"] == kind for row in foundations))
    for field in ("original_surface_wet_columns", "final_surface_wet_columns"):
        local = "original_wet_columns" if field.startswith("original") else "final_wet_columns"
        _count(value, field, sum(row["terrain"][local] for row in rows.values()))
    _edges(value["edge_metrics"], protected, rows)
    if reopened_keys is None:
        expected_reopened = set()
    else:
        require(type(reopened_keys) in (set, frozenset, list, tuple) and len(reopened_keys) <= len(protected),
                "Reopened physical coordinates are invalid or unbounded.")
        require(all(type(key) is str for key in reopened_keys), "Reopened physical coordinates must be canonical strings.")
        expected_reopened = set(reopened_keys)
        require(len(expected_reopened) == len(reopened_keys) and expected_reopened <= set(core),
                "Reopened physical coordinates repeat or escape the selected protected cores.")
    reopened = mapping(value["reopened_chunks"], "Reopened physical proofs")
    require(set(reopened) == expected_reopened and observed_fulls >= len(expected_reopened),
            "Reopened support proofs differ from the exact existing city FULL samples.")
    for key, raw in reopened.items():
        row = _fields(raw, "in_scope support_columns_checked support_blocks_checked failed_support_columns failure_examples passed", "Reopened support proof")
        require(row["in_scope"] is True and row["passed"] is True and type(row["failure_examples"]) is list
                and row["failure_examples"] == [], "A reopened city support proof failed or escaped its captured scope.")
        initial = core[key]["foundation"]
        require(core[key]["native_city"] and initial["supported_columns"] > 0,
                "A reopened city sample must retain its positive original native construction support proof.")
        _count(row, "support_columns_checked", initial["supported_columns"])
        _count(row, "support_blocks_checked", initial["final_support_blocks_checked"])
        _count(row, "failed_support_columns", 0)
    return {"protected_keys": frozenset(core), "observed_keys": frozenset(chunks), "domain_ids": tuple(domains),
            "protected_chunks": core, "support_columns_checked": columns, "support_blocks_checked": blocks,
            "observed_existing_full_results": observed_fulls}
