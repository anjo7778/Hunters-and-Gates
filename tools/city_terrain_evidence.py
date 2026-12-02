"""Independent validation of persisted city terrain decisions and sampled geometry.

This module has no imports from either rendered evidence verifier. It accepts the
snake_case audit report and camelCase Gson baseline report without trusting their
status flags, saved hashes, or native sampler counters.
"""
import hashlib
import math
import re

OFFSETS = ((0, 0), (0, -1), (-1, 0), (1, 0), (0, 1), (-1, -1), (1, -1), (-1, 1), (1, 1))
CITY_OFFSETS = ((0, 0), (-1, -1), (1, 1), (1, -1), (-1, 1), (0, -1), (0, 1), (-1, 0), (1, 0))
SHA = re.compile(r"[0-9a-f]{64}\Z")


def require(condition, message):
    if not condition:
        raise ValueError(message)


def integer(value, low, high, name):
    require(type(value) is int and low <= value <= high, name + " must be a bounded integer.")
    return value


def mapping(value, name):
    require(type(value) is dict, name + " must be an object.")
    return value


def digest(value, name):
    require(type(value) is str and SHA.fullmatch(value) is not None and value != "0" * 64,
            name + " must be a nonempty SHA-256 digest.")
    return value


def _alias(value, snake, camel=None):
    camel = camel or snake
    require(not (camel != snake and camel in value and snake in value), "Ambiguous terrain field: " + snake)
    return value.get(snake, value.get(camel))


class _JavaRandom:
    def __init__(self, seed):
        self.seed = (seed ^ 0x5DEECE66D) & ((1 << 48) - 1)

    def _next(self, bits):
        self.seed = (self.seed * 0x5DEECE66D + 11) & ((1 << 48) - 1)
        return self.seed >> (48 - bits)

    def next_int(self, bound):
        if bound & (bound - 1) == 0:
            return bound * self._next(31) >> 31
        while True:
            bits = self._next(31)
            value = bits % bound
            if bits - value + bound - 1 < 1 << 31:
                return value


def original_countries(seed, config):
    """Independent reproduction of CountryModel's geometry-only JavaRandom inputs."""
    random = _JavaRandom(seed ^ 0x4847434F554E5452)
    for remaining in range(32, 1, -1):
        random.next_int(remaining)  # Collections.shuffle names consumes these draws.
    count, size, regional = (config[key] for key in ("country_count", "country_size", "regional_cities"))
    columns = math.ceil(math.sqrt(count))
    rows = (count + columns - 1) // columns
    west, north = -(columns * size // 2), -(rows * size // 2)
    countries = []
    for country_id in range(count):
        x, z = west + country_id % columns * size, north + country_id // columns * size
        cities = []
        for city_id in range(regional + 1):
            dx, dz = CITY_OFFSETS[city_id]
            jitter = max(1, size // 64)
            cx = x + size // 2 + dx * (size // 3) + random.next_int(2 * jitter + 1) - jitter
            cz = z + size // 2 + dz * (size // 3) + random.next_int(2 * jitter + 1) - jitter
            cities.append({"city_id": city_id, "center_x": cx, "center_z": cz,
                           "radius": 96 if city_id == 0 else 64, "capital": city_id == 0})
        random.next_int(3)  # Government selection precedes the next country's draws.
        countries.append({"country_id": country_id, "bounds": [x, z, x + size, z + size], "cities": cities})
    return countries


def _points(x, z, radius):
    return {(x + dx * radius, z + dz * radius) for dx in (-1, 0, 1) for dz in (-1, 0, 1)}


def _suitable(samples):
    floors = [sample["ocean_floor_height"] for sample in samples]
    surface = [height - 1 for height in floors]
    levels = [0 if height < 75 else min(8, 1 + (height - 75) // 8) for height in floors]
    grades = [71 + 6 * level for level in levels]
    return (not any(sample["surface_height"] > sample["ocean_floor_height"] for sample in samples)
            and max(surface) - min(surface) <= 12
            and max(max(0, height - grade) for height, grade in zip(surface, grades)) <= 8
            and max(max(0, grade - height) for height, grade in zip(surface, grades)) <= 8
            and max(levels) - min(levels) <= 1)


def terrain_fingerprint(seed, decisions):
    lines = ["huntersgates:city-terrain:1", "sampled_native_grade_v1", str(seed), str(len(decisions))]
    fields = ("country_id", "city_id", "origin_x", "origin_z", "selected_x", "selected_z", "radius",
              "candidate_index", "sampled_coordinates", "outcome", "reason")
    for decision in decisions:
        lines.append(":".join(str(decision[field]) for field in fields) + ":" + str(len(decision["samples"])))
        for sample in decision["samples"]:
            lines.append(":".join(str(sample[field]) for field in ("x", "z", "ocean_floor_height", "surface_height")))
    return hashlib.sha256(("\n".join(lines) + "\n").encode()).hexdigest()


def geometry_fingerprint(seed, countries):
    lines = ["huntersgates:city-sites:v1", str(seed), str(len(countries))]
    for country in countries:
        lines.append(":".join(map(str, [country["country_id"], *country["bounds"], len(country["cities"])])))
        for city in country["cities"]:
            lines.append(":".join(map(str, [city["city_id"], city["center_x"], city["center_z"],
                                           city["radius"], int(city["capital"])])))
    return hashlib.sha256(("\n".join(lines) + "\n").encode()).hexdigest()


def validate_terrain(terrain, expected_seed=None, expected_config=None):
    """Validate snake_case audit or camelCase Gson survey data without Minecraft imports."""
    terrain = mapping(terrain, "Terrain survey")
    seed = integer(terrain.get("seed"), -(1 << 63), (1 << 63) - 1, "Terrain seed")
    if expected_seed is not None:
        require(type(expected_seed) is int and seed == expected_seed, "Terrain survey seed changed.")
    config = mapping(expected_config, "Expected country configuration")
    config = {snake: _alias(config, snake, camel) for snake, camel in (
        ("country_count", "countryCount"), ("country_size", "countrySize"), ("regional_cities", "regionalCities"))}
    integer(config["country_count"], 1, 32, "country_count")
    integer(config["country_size"], 1024, 65536, "country_size")
    integer(config["regional_cities"], 0, 8, "regional_cities")
    if "policy_version" in terrain:
        require(type(terrain["policy_version"]) is int and terrain["policy_version"] == 1, "Unsupported terrain policy version.")
    originals = original_countries(seed, config)
    raw_countries = terrain.get("countries")
    require(type(raw_countries) is list and len(raw_countries) == len(originals), "Terrain country count changed.")
    countries = []
    for original, raw in zip(originals, raw_countries):
        raw = mapping(raw, "Saved terrain country")
        require(type(raw.get("id")) is int and raw["id"] == original["country_id"], "Saved country identity/order changed.")
        bounds = mapping(raw.get("bounds"), "Saved national bounds")
        actual_bounds = [_alias(bounds, snake, camel) for snake, camel in (
            ("min_x", "minX"), ("min_z", "minZ"), ("max_x", "maxX"), ("max_z", "maxZ"))]
        require(all(type(v) is int for v in actual_bounds) and actual_bounds == original["bounds"], "Saved national bounds changed.")
        raw_cities = raw.get("cities")
        require(type(raw_cities) is list and len(raw_cities) == len(original["cities"]), "Saved logical city count changed.")
        cities = []
        for expected, city in zip(original["cities"], raw_cities):
            city = mapping(city, "Saved city")
            require(type(city.get("id")) is int and city["id"] == expected["city_id"]
                    and city.get("capital") is expected["capital"]
                    and type(city.get("radius")) is int and city["radius"] == expected["radius"], "Saved city identity or radius changed.")
            cities.append({"city_id": city["id"], "center_x": integer(city.get("x"), -2_000_000, 2_000_000, "Saved city X"),
                           "center_z": integer(city.get("z"), -2_000_000, 2_000_000, "Saved city Z"),
                           "radius": city["radius"], "capital": city["capital"]})
        countries.append({"country_id": raw["id"], "bounds": actual_bounds, "cities": cities})
    values = terrain.get("decisions")
    expected_ids = [(country["country_id"], city["city_id"]) for country in originals for city in country["cities"]]
    require(type(values) is list and len(values) == len(expected_ids), "Terrain decisions do not cover all logical sites.")
    decisions, all_queried = [], set()
    current = [[dict(city) for city in country["cities"]] for country in originals]
    unsupported = None
    for raw, (country_id, city_id) in zip(values, expected_ids):
        raw = mapping(raw, "Terrain decision")
        aliases = (("country_id", "countryId"), ("city_id", "cityId"), ("origin_x", "originX"), ("origin_z", "originZ"),
                   ("selected_x", "selectedX"), ("selected_z", "selectedZ"), ("radius", "radius"),
                   ("candidate_index", "candidateIndex"), ("sampled_coordinates", "sampledCoordinates"))
        decision = {snake: _alias(raw, snake, camel) for snake, camel in aliases}
        for field in ("country_id", "city_id", "origin_x", "origin_z", "selected_x", "selected_z", "radius", "candidate_index", "sampled_coordinates"):
            integer(decision[field], -2_000_000, 2_000_000, "Terrain decision " + field)
        original = originals[country_id]["cities"][city_id]
        saved = countries[country_id]["cities"][city_id]
        require((decision["country_id"], decision["city_id"]) == (country_id, city_id), "Terrain decision identity/order changed.")
        require((decision["origin_x"], decision["origin_z"], decision["radius"])
                == (original["center_x"], original["center_z"], original["radius"]), "Terrain origin is not the original seeded country site.")
        require((decision["selected_x"], decision["selected_z"], decision["radius"])
                == (saved["center_x"], saved["center_z"], saved["radius"]), "Terrain decision differs from saved city geometry.")
        decision["outcome"], decision["reason"] = raw.get("outcome"), raw.get("reason")
        outcome, reason, index = decision["outcome"], decision["reason"], decision["candidate_index"]
        require(outcome in {"READY", "RELOCATED", "UNSUITABLE", "UNSUPPORTED"}, "Unknown terrain outcome.")
        if unsupported is None:
            unsupported = outcome == "UNSUPPORTED"
        require(unsupported == (outcome == "UNSUPPORTED"), "Mixed supported and unsupported terrain decisions.")
        samples = raw.get("samples")
        require(type(samples) is list and len(samples) == (0 if unsupported else 9), "Terrain decision lacks its exact nine retained samples.")
        normalized = []
        for raw_sample in samples:
            raw_sample = mapping(raw_sample, "Terrain sample")
            x, z = (integer(raw_sample.get(field), -2_000_000, 2_000_000, "Terrain sample " + field) for field in ("x", "z"))
            floor = integer(_alias(raw_sample, "ocean_floor_height", "oceanFloorHeight"), -4096, 4096, "Ocean-floor height")
            surface = integer(_alias(raw_sample, "surface_height", "surfaceHeight"), floor, 4096, "Surface height")
            normalized.append({"x": x, "z": z, "ocean_floor_height": floor, "surface_height": surface})
        require(normalized == sorted(normalized, key=lambda item: (item["z"], item["x"])), "Terrain samples are not canonical.")
        decision["samples"] = normalized
        if unsupported:
            require(index == -1 and decision["sampled_coordinates"] == 0 and reason == "UNSUPPORTED_GENERATOR"
                    and (saved["center_x"], saved["center_z"]) == (original["center_x"], original["center_z"]), "Invalid unsupported terrain decision.")
            decisions.append(decision)
            continue
        require({(sample["x"], sample["z"]) for sample in normalized}
                == _points(saved["center_x"], saved["center_z"], saved["radius"]), "Terrain sample lattice does not cover the exact selected footprint.")
        if outcome in {"READY", "RELOCATED"}:
            require(0 <= index < 9 and (outcome == "READY") == (index == 0)
                    and reason == "SUITABLE" and _suitable(normalized), "Admitted terrain does not satisfy the fixed native-grade policy.")
            dx, dz = OFFSETS[index]
            require((saved["center_x"], saved["center_z"]) == (original["center_x"] + dx * original["radius"],
                                                             original["center_z"] + dz * original["radius"]), "Terrain relocation is not its recorded bounded candidate.")
            last = index
        else:
            require(index == -1 and reason == "NO_SUITABLE_CANDIDATE" and not _suitable(normalized)
                    and (saved["center_x"], saved["center_z"]) == (original["center_x"], original["center_z"]), "Invalid unsuitable terrain decision.")
            last = 8
        queried, selected_valid = set(), False
        for candidate in range(last + 1):
            dx, dz = OFFSETS[candidate]
            x, z = original["center_x"] + dx * original["radius"], original["center_z"] + dz * original["radius"]
            radius = original["radius"]
            min_x, min_z, max_x, max_z = originals[country_id]["bounds"]
            valid = min_x <= x - radius and x + radius < max_x and min_z <= z - radius and z + radius < max_z
            valid = valid and not any(other["city_id"] != city_id
                                     and abs(other["center_x"] - x) <= other["radius"] + radius
                                     and abs(other["center_z"] - z) <= other["radius"] + radius
                                     for other in current[country_id])
            if valid:
                queried.update(_points(x, z, radius))
                selected_valid |= candidate == last
        require(9 <= len(queried) <= 25 and decision["sampled_coordinates"] == len(queried), "Terrain candidate query accounting changed.")
        if outcome in {"READY", "RELOCATED"}:
            require(selected_valid, "Selected terrain candidate overlaps another site or escapes its country.")
            current[country_id][city_id] = dict(saved)
        all_queried.update(queried)
        decisions.append(decision)
    require(all(current[i] == countries[i]["cities"] for i in range(len(countries))), "Restored terrain topology differs from saved countries.")
    total = sum(decision["sampled_coordinates"] for decision in decisions)
    require(integer(_alias(terrain, "sampled_coordinates", "sampledCoordinates"), 0, 7200, "Terrain sampled coordinates") == total,
            "Terrain total sample accounting changed.")
    fingerprint = terrain_fingerprint(seed, decisions)
    require(digest(terrain.get("fingerprint"), "Terrain fingerprint") == fingerprint, "Terrain fingerprint does not match canonical decisions and actual samples.")
    raw_diagnostics = mapping(terrain.get("sampler_diagnostics"), "Native terrain sampler diagnostics")
    diagnostics = {snake: _alias(raw_diagnostics, snake, camel) for snake, camel in (
        ("sample_requests", "sampleRequests"), ("sampled_coordinates", "sampledCoordinates"),
        ("base_height_calls", "baseHeightCalls"), ("elapsed_nanos", "elapsedNanos"))}
    for field in diagnostics:
        integer(diagnostics[field], 0, 1_440_000_000_000, "Native sampler " + field)
    require(diagnostics["sample_requests"] == total and diagnostics["sampled_coordinates"] == len(all_queried)
            and diagnostics["base_height_calls"] == len(all_queried) * 2, "Native sampler diagnostics disagree with the actual candidate coordinate budget.")
    sites = []
    for country in countries:
        for city in country["cities"]:
            x, z, radius = (city[field] for field in ("center_x", "center_z", "radius"))
            sites.append({"country_id": country["country_id"], **city,
                          "chunk_bounds": [-(-(x - radius) // 16), -(-(z - radius) // 16),
                                           (x + radius - 15) // 16, (z + radius - 15) // 16]})
    return {"seed": seed, "fingerprint": fingerprint, "geometry_fingerprint": geometry_fingerprint(seed, countries),
            "countries": countries, "sites": sites, "decisions": decisions, "sampled_coordinates": total,
            "sampler_diagnostics": diagnostics, "query_coordinates": all_queried}


