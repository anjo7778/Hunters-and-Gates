"""Validate observed road planning and real city save/reopen evidence.

This proves a bounded graph and its production read-only commands. Native street
candidates remain hints: no terrain corridor, built road, vehicle route or
international crossing is established by the one-country rendered fixture.
"""
import hashlib
import heapq
import re

from city_terrain_evidence import digest, integer, mapping, require

ROLES = ("junction", "north", "east", "south", "west")
IDENTITY = re.compile(r"[a-z0-9/_-]{1,96}\Z")
# Reviewed pinned native profile settings: 8:8:.45f:4:0:2:0:2:4:3:.4f:2:5.
# Float bits are encoded by the native policy, independently of JSON formatting.
NATIVE_STREET_FINGERPRINT = hashlib.sha256((
    "lostcities_1_21_8_4_8_anchor_hints_v1\n1.21-8.4.8\nhuntersgates_modern_v1\n"
    "minecraft:overworld\nHIERARCHICAL_GRID_V1\n"
    "8:8:1055286886:4:0:2:0:2:4:3:1053609165:2:5\n").encode()).hexdigest()


def _exact(value, keys, name):
    result = mapping(value, name)
    require(set(result) == set(keys), name + " has missing or unexpected fields.")
    return result


def _identity(value, name):
    require(type(value) is str and IDENTITY.fullmatch(value) is not None, name + " is not a bounded identity.")
    return value


def _point(value, name):
    value = _exact(value, ("x", "z"), name)
    return tuple(integer(value.get(axis), -2_000_000, 2_000_000, name + "." + axis) for axis in ("x", "z"))


def _site(value, name):
    value = _exact(value, ("countryId", "cityId"), name)
    return (integer(value["countryId"], 0, 31, name + ".countryId"),
            integer(value["cityId"], 0, 8, name + ".cityId"))


def _bounded_list(value, minimum, maximum, name):
    require(type(value) is list and minimum <= len(value) <= maximum, name + " is not a bounded list.")
    return value


def graph_fingerprint(graph):
    """The published UTF-8 wire format, independently encoded from JSON records."""
    lines = ["huntersgates:road-plan:v1", str(graph["policy"]), str(graph["seed"]),
             graph["geometryFingerprint"], graph["terrainFingerprint"]]
    for row in graph["anchors"]:
        site, anchors = row["site"], row["anchors"]
        pieces = ["A", str(site["countryId"]), str(site["cityId"])]
        for role in ROLES:
            anchor = anchors[role]
            pieces.append(f"{anchor['point']['x']},{anchor['point']['z']},{int(anchor['nativeStreetCandidate'])}")
        lines.append("|".join(pieces))
    for node in graph["nodes"]:
        lines.append("|".join(map(str, ("N", node["id"], node["kind"], node["countryId"], node["cityId"],
            node["point"]["x"], node["point"]["z"], node["admission"], int(node["nativeStreetCandidate"])))))
    for edge in graph["edges"]:
        pieces = ["E", edge["id"], edge["kind"], edge["from"], edge["to"], str(int(edge["alternative"])), edge["state"]]
        pieces += [f"{point['x']},{point['z']}" for point in edge["waypoints"]]
        lines.append("|".join(pieces))
    return hashlib.sha256(("\n".join(lines) + "\n").encode()).hexdigest()


def shortest_route(graph, start, target):
    """Compute the actual shortest path, including the graph's stable tie order."""
    adjacent = {node["id"]: [] for node in graph["nodes"]}
    for edge in graph["edges"]:
        points = edge["waypoints"]
        distance = sum(abs(a["x"] - b["x"]) + abs(a["z"] - b["z"]) for a, b in zip(points, points[1:]))
        adjacent[edge["from"]].append((edge["id"], edge["to"], distance))
        adjacent[edge["to"]].append((edge["id"], edge["from"], distance))
    for edges in adjacent.values():
        edges.sort()
    costs, previous, settled, queue = {start: 0}, {}, set(), [(0, start)]
    while queue:
        cost, node = heapq.heappop(queue)
        if node in settled:
            continue
        settled.add(node)
        if node == target:
            break
        for edge, neighbor, distance in adjacent[node]:
            if neighbor in settled:
                continue
            candidate = cost + distance
            if candidate < costs.get(neighbor, 2**63 - 1):
                costs[neighbor] = candidate
                previous[neighbor] = node, edge
                heapq.heappush(queue, (candidate, neighbor))
    require(target in costs, "Road topology has no actual path between the recorded cities.")
    nodes, edges, current = [target], [], target
    while current != start:
        current, edge = previous[current]
        nodes.append(current)
        edges.append(edge)
    return {"nodeIds": list(reversed(nodes)), "edgeIds": list(reversed(edges)), "distanceBlocks": costs[target]}


def _graph(value, terrain):
    graph = _exact(value, ("policy", "seed", "geometryFingerprint", "terrainFingerprint", "anchors", "nodes", "edges", "fingerprint"),
                   "Road graph")
    require(integer(graph["policy"], 1, 1, "Road policy") == 1
            and integer(graph["seed"], -2**63, 2**63 - 1, "Road seed") == terrain["seed"], "Road graph policy or actual world seed changed.")
    require(graph["geometryFingerprint"] == terrain["geometry_fingerprint"]
            and graph["terrainFingerprint"] == terrain["fingerprint"], "Road graph is not bound to the actual frozen city survey.")
    sites = {(site["country_id"], site["city_id"]): site for site in terrain["sites"]}
    admissions = {(row["country_id"], row["city_id"]): row["outcome"] for row in terrain["decisions"]}
    countries = {row["country_id"]: row["bounds"] for row in terrain["countries"]}
    require(set(sites) == {(0, 0), (0, 1)} and set(countries) == {0}, "Road smoke must retain its one-country, two-city scope.")
    anchors = _bounded_list(graph["anchors"], 2, 2, "Road anchors")
    by_site = {}
    for row in anchors:
        row = _exact(row, ("site", "anchors"), "Road site anchor")
        key = _site(row["site"], "Road anchor site")
        require(key in sites and key not in by_site, "Road anchors have an unknown or duplicate city.")
        local = _exact(row["anchors"], ROLES, "Road local anchors")
        site = sites[key]
        min_x, min_z, max_x, max_z = site["chunk_bounds"]
        bounds = (min_x * 16, min_z * 16, max_x * 16 + 15, max_z * 16 + 15)
        for role in ROLES:
            anchor = _exact(local[role], ("point", "nativeStreetCandidate"), "Road " + role + " anchor")
            x, z = _point(anchor["point"], "Road anchor point")
            require(type(anchor["nativeStreetCandidate"]) is bool, "Road native candidate must be a boolean hint.")
            require(bounds[0] <= x <= bounds[2] and bounds[1] <= z <= bounds[3], "Road anchor escapes its saved city footprint.")
            if role == "north": require(z == bounds[1], "North road entrance leaves its city boundary.")
            if role == "east": require(x == bounds[2], "East road entrance leaves its city boundary.")
            if role == "south": require(z == bounds[3], "South road entrance leaves its city boundary.")
            if role == "west": require(x == bounds[0], "West road entrance leaves its city boundary.")
            # The native sampler selects chunk centers and cardinal edge centers.
            require((x % 16 == 8 if role not in ("east", "west") else True)
                    and (z % 16 == 8 if role not in ("north", "south") else True),
                    "Road anchor is not a native candidate/fallback chunk center.")
        by_site[key] = local
    require(list(by_site) == sorted(sites), "Road anchors are not in canonical country/city order.")
    nodes = {}
    for node in _bounded_list(graph["nodes"], 10, 8192, "Road nodes"):
        node = _exact(node, ("id", "kind", "countryId", "cityId", "point", "admission", "nativeStreetCandidate"), "Road node")
        identity = _identity(node["id"], "Road node identity")
        require(identity not in nodes, "Duplicate road node identity.")
        country = integer(node["countryId"], 0, 31, "Road node country")
        city = integer(node["cityId"], -1, 8, "Road node city")
        require(country in countries and type(node["nativeStreetCandidate"]) is bool, "Road node references an unknown country or candidate type.")
        point = _point(node["point"], "Road node point")
        bounds = countries[country]
        require(bounds[0] <= point[0] < bounds[2] and bounds[1] <= point[1] < bounds[3], "Road node escapes its country.")
        if node["kind"] in ("CITY_JUNCTION", "CITY_ENTRANCE"):
            key = country, city
            require(key in sites, "Road city node references an unknown site.")
            prefix = f"city/{country}/{city}/"
            require(identity.startswith(prefix), "Road city node identity is not bound to its site.")
            role = identity[len(prefix):]
            require(role in ROLES and (role == "junction") == (node["kind"] == "CITY_JUNCTION"), "Road city node has an incorrect role.")
            anchor = by_site[key][role]
            require(node["point"] == anchor["point"] and node["nativeStreetCandidate"] is anchor["nativeStreetCandidate"]
                    and node["admission"] == admissions[key], "Road node disagrees with its saved anchor or city admission.")
        else:
            require(node["kind"] == "ROAD_JUNCTION" and city == -1 and node["admission"] == "NOT_APPLICABLE"
                    and node["nativeStreetCandidate"] is False
                    and identity == f"junction/{country}/{point[0]}/{point[1]}",
                    "One-country smoke cannot invent a city, border or physical street junction.")
        nodes[identity] = node
    require(list(nodes) == sorted(nodes), "Road nodes are not canonically ordered.")
    required_nodes = {f"city/{country}/{city}/{role}" for country, city in sites for role in ROLES}
    require(required_nodes.issubset(nodes), "Road graph is missing a saved city junction or entrance.")
    edges, adjacent = {}, {identity: set() for identity in nodes}
    for edge in _bounded_list(graph["edges"], 9, 16384, "Road edges"):
        edge = _exact(edge, ("id", "kind", "from", "to", "waypoints", "alternative", "state"), "Road edge")
        identity = _identity(edge["id"], "Road edge identity")
        _identity(edge["from"], "Road edge source")
        _identity(edge["to"], "Road edge target")
        require(identity not in edges and edge["from"] in nodes and edge["to"] in nodes and edge["from"] != edge["to"],
                "Road edge has duplicate or missing endpoints.")
        require(edge["kind"] in ("LOCAL", "NATIONAL") and edge["alternative"] is False and edge["state"] == "UNSURVEYED",
                "Two-city topology cannot claim an alternate, international, built or operational corridor.")
        points = [_point(point, "Road corridor point") for point in _bounded_list(edge["waypoints"], 1, 64, "Road waypoints")]
        require(edge["waypoints"][0] == nodes[edge["from"]]["point"] and edge["waypoints"][-1] == nodes[edge["to"]]["point"],
                "Road corridor does not meet its actual endpoint coordinates.")
        for a, b in zip(points, points[1:]):
            require(a != b and (a[0] == b[0] or a[1] == b[1]), "Road corridor has a repeated or nonorthogonal segment.")
        bounds = countries[0]
        require(all(bounds[0] <= x < bounds[2] and bounds[1] <= z < bounds[3] for x, z in points), "Road corridor escapes its country.")
        adjacent[edge["from"]].add(edge["to"])
        adjacent[edge["to"]].add(edge["from"])
        edges[identity] = edge
    require(list(edges) == sorted(edges) and any(edge["kind"] == "NATIONAL" for edge in edges.values()),
            "Road edges are unordered or omit the capital/regional connection.")
    seen, pending = {"city/0/0/junction"}, ["city/0/0/junction"]
    while pending:
        for neighbor in adjacent[pending.pop()]:
            if neighbor not in seen:
                seen.add(neighbor)
                pending.append(neighbor)
    require(seen == set(nodes), "Road graph leaves a city entrance or junction disconnected.")
    require(digest(graph["fingerprint"], "Road graph fingerprint") == graph_fingerprint(graph), "Road graph fingerprint does not encode its actual records.")
    return graph


def validate_road_topology(value, terrain):
    road = _exact(value, ("schema", "scope", "physical_connectivity", "vehicle_driveability", "initial", "initial_route",
        "initial_publication", "from", "to", "reopened", "reopened_route", "reopen_publication", "new_runtime_objects",
        "checkpoint_unchanged", "load_events", "operational_route_available", "command_permission_level", "command_count",
        "commands", "command_results", "read_only_commands", "status_feedback_received", "route_feedback_received",
        "pending_construction_feedback_received", "received_feedback", "save_rejoin_verified"), "Road topology evidence")
    integer(road["schema"], 1, 1, "Road evidence schema")
    require(road["scope"] == "planned_graph_only" and road["physical_connectivity"] == "not_tested"
            and road["vehicle_driveability"] == "not_tested" and road["operational_route_available"] is False,
            "Road graph evidence must not claim built roads or vehicle connectivity.")
    for name in ("initial", "reopened"):
        checkpoint = _exact(road[name], ("schema", "origin", "native_street_fingerprint", "graph"), "Road " + name + " checkpoint")
        integer(checkpoint["schema"], 1, 1, "Road checkpoint schema")
        require(checkpoint["origin"] == "NEW_CITY_WORLD"
                and checkpoint["native_street_fingerprint"] == NATIVE_STREET_FINGERPRINT,
                "Road checkpoint origin or pinned native street settings changed.")
    graph = _graph(road["initial"]["graph"], terrain)
    require(road["reopened"] == road["initial"], "Actual save/reopen changed the road checkpoint or graph.")
    integer(road["load_events"], 2, 2, "Road observed world loads")
    require(all(road[flag] is True for flag in ("new_runtime_objects", "checkpoint_unchanged", "save_rejoin_verified")),
            "Road evidence lacks actual new objects and unchanged save/reopen data.")
    for name, created, samples in (("initial_publication", True, 90), ("reopen_publication", False, 0)):
        publication = _exact(road[name], ("before_spawn", "new_city_world", "created_during_load", "anchor_samples"), "Road publication")
        require(publication["before_spawn"] is True and publication["new_city_world"] is True
                and publication["created_during_load"] is created, "Road graph was not automatically published/restored before spawn.")
        integer(publication["anchor_samples"], samples, samples, "Road native hint query accounting")
    require(_site(road["from"], "Road route origin") == (0, 0) and _site(road["to"], "Road route destination") == (0, 1),
            "Road command must inspect the actual fixed capital-to-regional route.")
    route = _exact(road["initial_route"], ("nodeIds", "edgeIds", "distanceBlocks"), "Road route")
    integer(route["distanceBlocks"], 1, 2**63 - 1, "Road route distance")
    require(route == shortest_route(graph, "city/0/0/junction", "city/0/1/junction")
            and road["reopened_route"] == route, "Road route is not the exact graph path preserved after reopening.")
    integer(road["command_permission_level"], 0, 0, "Road command permission")
    integer(road["command_count"], 2, 2, "Road command count")
    require(road["commands"] == ["hunterroads status", "hunterroads route 0 0 0 1"]
            and type(road["command_results"]) is list and len(road["command_results"]) == 2
            and all(type(v) is int and v == 1 for v in road["command_results"])
            and all(road[flag] is True for flag in ("read_only_commands", "status_feedback_received", "route_feedback_received", "pending_construction_feedback_received")),
            "Road evidence lacks successful read-only production commands and actual received feedback.")
    feedback = _bounded_list(road["received_feedback"], 4, 4, "Road received feedback")
    expected = {
        f"Road plan {graph['fingerprint'][:12]}: 2 city sites; 2 approved for buildings.",
        "Connections are planned. Road construction and vehicle travel are pending.",
        f"Planned route 0:0 -> 0:1: {route['distanceBlocks']} blocks, {len(route['edgeIds'])} sections.",
        "Terrain surveys, road construction and vehicle travel are pending.",
    }
    require(all(type(line) is str for line in feedback) and set(feedback) == expected,
            "Road feedback does not describe the actual saved graph, route and pending construction.")
    return {"fingerprint": graph["fingerprint"], "route": route, "nodes": len(graph["nodes"]), "edges": len(graph["edges"])}
