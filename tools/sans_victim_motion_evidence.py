"""Validate actual paid, gravity-enabled Final Judgment victim observations.

This proof is separate from the fully resistant Authority caster gallery.  Its
native goals and voluntary speed are deliberately removed fixture inputs; the
production controller, normal gravity, collision, damage, and cleanup own the
victim after admission.  It does not require six full-strength throws or claim
that the short opening fall would otherwise deal vanilla fall damage.
"""
import math
import re
from uuid import UUID


ABILITY = "sans_final_judgment"
PHASES = {
    "clear": ("grounded", "lift", "landed", "left", "impact", "cleanup"),
    "ceiling": ("grounded", "lift", "landed", "cleanup"),
}
CAPTURES = {f"probe_{ABILITY}_mobile_{case}_{phase}": (case, phase)
            for case, phases in PHASES.items() for phase in phases}
SAMPLE_FIELDS = {"age", "tick", "position", "health", "no_gravity", "no_ai", "controlled",
                 "body_clear", "motion_state", "motion_ticks"}
CASE_FIELDS = {"owner_uuid", "target_uuid", "source_uuid", "observer_uuid", "target_entity_id",
               "source_entity_id", "dimension", "start", "target_height", "ceiling_bottom",
               "qualification_fixture", "body_fixture", "native_claim", "payment", "samples",
               "fall", "impact", "cleanup"}
MOTION_STATES = {"NONE", "ACTIVE", "COMPLETE", "BLOCKED", "REVOKED", "DISPLACED"}
WORLD_LIMIT = 30_000_128


def _fail(message):
    raise ValueError("Sans Judgment victim motion " + message)


def _require(condition, message):
    if not condition:
        _fail(message)


def _mapping(value, fields, message):
    _require(type(value) is dict and set(value) == fields, message)
    return value


def _number(value, low=0, high=2**31):
    try:
        return type(value) in (int, float) and math.isfinite(value) and low <= value <= high
    except OverflowError:
        return False


def _integer(value, low=0, high=2**63 - 1):
    return type(value) is int and low <= value <= high


def _uuid(value):
    try:
        _require(type(value) is str and str(UUID(value)) == value and UUID(value).int != 0,
                 "requires canonical nonzero native identities.")
    except (ValueError, AttributeError, TypeError):
        _fail("requires canonical nonzero native identities.")
    return value


def _vector(value, size=3, limit=WORLD_LIMIT):
    _require(type(value) is list and len(value) == size
             and all(_number(component, -limit, limit) for component in value),
             "requires finite bounded native vectors and matrices.")
    return value


def _near(a, b, tolerance=.001):
    return all(abs(x - y) <= tolerance for x, y in zip(a, b))


def _matrix(value, affine):
    matrix = _vector(value, 16, WORLD_LIMIT)
    _require(max(abs(value) for value in matrix) > .01, "requires a nonzero rendered matrix.")
    if affine:
        _require(abs(matrix[15] - 1) <= .001 and all(abs(matrix[index]) <= .001 for index in (3, 7, 11)),
                 "requires an actual affine body pose matrix.")
        # A collapsed body cannot count as a visible skinned-mesh draw.
        determinant = (matrix[0] * (matrix[5] * matrix[10] - matrix[9] * matrix[6])
                       - matrix[4] * (matrix[1] * matrix[10] - matrix[9] * matrix[2])
                       + matrix[8] * (matrix[1] * matrix[6] - matrix[5] * matrix[2]))
        _require(abs(determinant) > 1e-8, "requires a noncollapsed rendered body matrix.")
    return matrix


def _fixture(case):
    qualification = {"setup": "synthetic_prior_mastery_and_room_witnesses",
                     "native_authority": True, "real_fragment_consumed": True}
    body = {"entity_type": "minecraft:husk", "no_gravity": False, "no_ai": False,
            "knockback_resistance": 0, "voluntary_motion": "native_goals_removed_and_speed_zero"}
    _mapping(case["qualification_fixture"], set(qualification), "omits the disclosed native qualification fixture.")
    _mapping(case["body_fixture"], set(body), "omits the actual gravity-enabled victim fixture.")
    _require(all(case["qualification_fixture"][key] == value
                 and type(case["qualification_fixture"][key]) is type(value) for key, value in qualification.items()),
             "must disclose synthetic prerequisites and the real native Authority transaction.")
    _require(all(case["body_fixture"][key] == value
                 and (key == "knockback_resistance" and _number(case["body_fixture"][key], 0, 0)
                      or key != "knockback_resistance" and type(case["body_fixture"][key]) is type(value))
                 for key, value in body.items()),
             "must use the disclosed real Husk with native gravity, AI, and zero resistance.")


def _claim(data):
    numbers = {"limit_before", "limit_after_claim", "limit_after_cleanup", "count_before",
               "count_after_claim", "count_after_cleanup"}
    flags = {"other_claims_preserved", "observer_claims_preserved"}
    _mapping(data, numbers | flags, "requires exact native claim and capacity measurements.")
    _require(all(_integer(data[key], 0 if key.startswith("count_") else -(2**31), 2**31 - 1)
                 for key in numbers) and all(data[key] is True for key in flags),
             "changed another native claim or contains invalid claim measurements.")
    limit = data["limit_before"]
    _require(data["limit_after_claim"] == limit == data["limit_after_cleanup"]
             and data["count_after_claim"] == data["count_before"] + 1
             and data["count_after_cleanup"] == data["count_before"]
             and (limit <= 0 or data["count_after_claim"] <= limit),
             "must acquire and release exactly one claim within unchanged native capacity.")


def _payment(data):
    fields = {"commits", "maximum_mana", "mana_before", "mana_after_opening", "paid",
              "cooldown_opening", "mana_after_cleanup", "cooldown_retained"}
    _mapping(data, fields, "requires the original native payment and cooldown receipt.")
    _require(data["commits"] == 1 and type(data["commits"]) is int
             and data["cooldown_opening"] == 2400 and type(data["cooldown_opening"]) is int
             and data["cooldown_retained"] is True,
             "requires one paid native commit and the original retained cooldown.")
    _require(all(_number(data[key]) for key in fields - {"commits", "cooldown_opening", "cooldown_retained"})
             and data["maximum_mana"] > 0, "contains invalid finite native mana measurements.")
    price = math.ceil(data["maximum_mana"] * .30)
    _require(price > 0 and data["paid"] == price and price <= data["mana_before"] <= data["maximum_mana"]
             and abs(data["mana_before"] - data["mana_after_opening"] - price) <= .001
             and abs(data["mana_after_cleanup"] - data["mana_after_opening"]) <= .001,
             "used free admission, another debit, a refund, or a substituted native price.")


def _cleanup(data, name):
    flags = {"native_control_released", "no_ai_restored", "no_gravity_restored", "fall_allowance_retired",
             "source_removed", "client_source_removed", "owner_removed", "target_removed", "client_actors_removed",
             "owner_profile_removed", "observer_state_preserved", "terrain_restored", "view_restored"}
    _mapping(data, flags | {"retirement", "retired_age", "observed_ticks"},
             "requires complete native, client, terrain, and view cleanup.")
    _require(all(data[key] is True for key in flags) and _integer(data["observed_ticks"], 8, 400),
             "must observe at least eight ordinary retired ticks and restore all owned state.")
    expected = "natural" if name == "clear" else "after_ceiling_landing"
    age = data["retired_age"]
    _require(data["retirement"] == expected and _integer(age)
             and (age == 241 if name == "clear" else 30 <= age <= 36),
             "must finish the full clear cast or retire the ceiling case after its real landing.")
    return age


def _samples(case, name, terminal):
    samples, start = case["samples"], case["start"]
    _require(type(samples) is list and len(samples) == terminal + 1 and len(samples) <= 256,
             "must retain every ordinary source age from zero through retirement.")
    first_tick = None
    for age, sample in enumerate(samples):
        _mapping(sample, SAMPLE_FIELDS, "contains an incomplete native source-tick sample.")
        _require(_integer(sample["age"]) and sample["age"] == age and _integer(sample["tick"]),
                 "samples must be unique, ordered ordinary source ages.")
        first_tick = sample["tick"] if first_tick is None else first_tick
        _require(sample["tick"] == first_tick + age, "samples skipped or duplicated ordinary native ticks.")
        _vector(sample["position"])
        _require(_number(sample["health"], .001, 1024) and sample["no_gravity"] is False
                 and sample["body_clear"] is True and type(sample["no_ai"]) is bool
                 and type(sample["controlled"]) is bool,
                 "requires a living, collision-clear target with gravity enabled throughout the native sequence.")
        _require(type(sample["motion_state"]) is str and sample["motion_state"] in MOTION_STATES
                 and _integer(sample["motion_ticks"], 0, 5)
                 and (sample["motion_ticks"] == 0 if sample["motion_state"] == "NONE" else sample["motion_ticks"] > 0),
                 "contains invalid finite native movement-custody measurements.")
        if age <= 7:
            _require(_near(sample["position"], start) and sample["health"] == 1000
                     and sample["controlled"] is False and sample["no_ai"] is False,
                     "must observe the original grounded, uncontrolled victim before the scheduled lift.")
    rise = 2.4 if name == "clear" else case["ceiling_bottom"] - start[1] - case["target_height"] - .02
    _require(_number(rise, .25, 2.4), "contains an invalid actual surface-limited opening rise.")
    for age in range(8, 13):
        sample = samples[age]
        expected = [start[0], start[1] + rise * (age - 7) / 5, start[2]]
        _require(_near(sample["position"], expected) and sample["controlled"] is True and sample["no_ai"] is True
                 and sample["motion_ticks"] == 5 and sample["health"] == 1000
                 and sample["motion_state"] == ("COMPLETE" if age == 12 else "ACTIVE"),
                 "must show five actual native lift steps with the original source's admitted control.")
    if name == "clear":
        _require(_near(samples[44]["position"], start), "horizontal travel began before the native first-launch boundary.")
        for age in range(45, 48):
            sample = samples[age]
            expected = [start[0] - 1.6 * (age - 44), start[1], start[2]]
            _require(_near(sample["position"], expected) and sample["controlled"] is True
                     and sample["no_ai"] is True and sample["motion_ticks"] == 3
                     and sample["motion_state"] == ("COMPLETE" if age == 47 else "ACTIVE"),
                     "must preserve the actual three-tick, resistance-scaled first left throw.")
    else:
        _require(all(sample["position"][1] + case["target_height"] <= case["ceiling_bottom"] - .019
                     and abs(sample["position"][0] - start[0]) <= .001
                     and abs(sample["position"][2] - start[2]) <= .001
                     and sample["health"] == 1000 for sample in samples),
                 "must respect the actual ceiling with the whole victim body and no invented impact.")
    return rise


def _fall(case, rise):
    data = _mapping(case["fall"], {"raw_distance", "adjusted_distance", "multiplier_before", "multiplier_after",
                    "canceled_before", "canceled_after", "event_tick", "landing_tick", "landing_age",
                    "landing_position", "health_before", "health_after", "credit_retired"},
                    "requires the genuine fall event and actual supported landing receipt.")
    _require(_number(data["raw_distance"], .0001, 36) and abs(data["raw_distance"] - rise) <= .5
             and _number(data["adjusted_distance"], 0, .001)
             and data["adjusted_distance"] <= data["raw_distance"]
             and data["raw_distance"] - data["adjusted_distance"] <= rise + .001,
             "must reduce only the actually added rise at a genuine nonzero native fall.")
    _require(_number(data["multiplier_before"], .0001, 1024)
             and data["multiplier_after"] == data["multiplier_before"]
             and _number(data["multiplier_after"], .0001, 1024)
             and data["canceled_before"] is False and data["canceled_after"] is False
             and data["credit_retired"] is True,
             "must preserve the native fall multiplier and cancellation state and retire its allowance.")
    age = data["landing_age"]
    _require(_integer(age, 13, 36) and age < len(case["samples"])
             and _integer(data["event_tick"]) and _integer(data["landing_tick"])
             and data["landing_tick"] == case["samples"][age]["tick"]
             and 0 <= data["landing_tick"] - data["event_tick"] <= 1,
             "fall and landing must occur on the observed ordinary native ticks before the first warning.")
    landing = case["samples"][age]
    _require(_near(_vector(data["landing_position"]), case["start"])
             and _near(landing["position"], case["start"])
             and landing["controlled"] is False and landing["no_ai"] is False
             and data["health_before"] == data["health_after"] == landing["health"] == 1000
             and _number(data["health_before"], 1000, 1000) and _number(data["health_after"], 1000, 1000),
             "must show a real returned, released victim without an injected fall reset or extra damage.")


def _impact(case, name):
    if name == "ceiling":
        _require(type(case["impact"]) is dict and not case["impact"], "the ceiling-only case cannot invent a damage impact.")
        return
    data = _mapping(case["impact"], {"age", "owner_uuid", "target_uuid", "source_uuid", "damage", "bone_touches",
                                   "health_before", "health_after"},
                    "requires an actual attributed first-bone impact receipt.")
    _require(_integer(data["age"], 49, 49) and data["bone_touches"] is True
             and all(data[key] == case[key] for key in ("owner_uuid", "target_uuid", "source_uuid")),
             "impact must belong to the original native owner, source, target, geometry and age.")
    _require(_number(data["damage"], .0001, 1024) and _number(data["health_before"], .001, 1024)
             and _number(data["health_after"], .001, 1024)
             and abs(data["health_before"] - data["health_after"] - data["damage"]) <= .001
             and abs(data["health_before"] - case["samples"][48]["health"]) <= .001
             and abs(data["health_after"] - case["samples"][49]["health"]) <= .001,
             "must bind positive native damage to the actual before/after victim health.")


def _frame(capture, case, name, phase, rise):
    _require(type(capture) is dict and capture.get("filename") == f"probe_{ABILITY}_mobile_{name}_{phase}.png"
             and capture.get("source_ability") == ABILITY and _integer(capture.get("world_frame"), 1)
             and _integer(capture.get("width"), 640, 16384) and _integer(capture.get("height"), 360, 16384)
             and _integer(capture.get("sampled_colors"), 33, 2**24)
             and type(capture.get("sha256")) is str and re.fullmatch(r"[0-9a-f]{64}", capture["sha256"]),
             "requires a correctly named actual, nonblank framebuffer capture.")
    data = _mapping(capture.get("family_phase"), {"fixture", "case", "phase", "owner_uuid", "target_uuid", "source_uuid",
                    "server_sample", "body", "camera", "current_frame", "source_present"},
                    "requires the exact paid source, native sample, body draw and camera for every saved frame.")
    _require(data["fixture"] == "native_mobile_victim" and data["case"] == name and data["phase"] == phase
             and all(data[key] == case[key] for key in ("owner_uuid", "target_uuid", "source_uuid"))
             and _integer(data["current_frame"], 1) and data["source_present"] is (phase != "cleanup"),
             "frame substituted its native victim/source or source-lifetime phase.")
    sample = _mapping(data["server_sample"], SAMPLE_FIELDS, "frame lacks its actual source-tick sample.")
    age = sample["age"]
    _require(_integer(age, 0, len(case["samples"]) - 1) and sample == case["samples"][age],
             "frame sample must exactly match its retained native source history.")
    body = _mapping(data["body"], {"entity_id", "target_uuid", "renderer", "frame", "partial", "world_position",
                    "entity_position", "pose_matrix", "draw_count", "distinct_positions", "hurt_time"},
                    "requires the actual skinned victim draw after mesh submission.")
    _require(body["target_uuid"] == case["target_uuid"] and body["entity_id"] == case["target_entity_id"]
             and _integer(body["entity_id"], 1, 2**31 - 1) and body["renderer"] == "epicfight_skinned_mesh"
             and _integer(body["frame"], 1) and body["frame"] == data["current_frame"]
             and _number(body["partial"], 0, 1) and _integer(body["draw_count"], 1, 2**31 - 1)
             and _integer(body["distinct_positions"], 1, body["draw_count"])
             and _integer(body["hurt_time"], 0, 20),
             "body must be the exact current-frame tracked native victim, never a stale draw or proxy.")
    world = _vector(body["world_position"])
    entity = _vector(body["entity_position"])
    _matrix(body["pose_matrix"], True)
    camera = _mapping(data["camera"], {"frame", "position", "look", "projection", "fixed", "target_visible"},
                      "requires actual fixed-camera and visible-victim measurements.")
    _require(_integer(camera["frame"], 1) and camera["frame"] == data["current_frame"]
             and camera["fixed"] is True and camera["target_visible"] is True,
             "camera and visible body must belong to the current captured frame.")
    _vector(camera["position"])
    look = _vector(camera["look"], limit=1)
    _require(abs(sum(value * value for value in look) - 1) <= .001, "requires the actual normalized camera look vector.")
    _matrix(camera["projection"], False)
    start = case["start"]
    if phase == "grounded":
        _require(age <= 7 and _near(world, start, .06) and _near(entity, start, .06),
                 "grounded capture must precede the native opening lift.")
    elif phase == "lift":
        _require(8 <= age <= 20 and rise * .5 < world[1] - start[1] <= rise + .06
                 and abs(world[0] - start[0]) <= .025 and abs(world[2] - start[2]) <= .025
                 and rise * .25 < entity[1] - start[1] <= rise + .08
                 and abs(entity[0] - start[0]) <= .025 and abs(entity[2] - start[2]) <= .025
                 and body["draw_count"] >= 2 and body["distinct_positions"] >= 2,
                 "lift capture needs actual multi-frame victim rise, not camera motion or a posed stationary body.")
        if name == "ceiling":
            _require(world[1] + case["target_height"] <= case["ceiling_bottom"] + .001,
                     "rendered ceiling lift penetrates the native ceiling.")
    elif phase == "landed":
        _require(case["fall"]["landing_age"] <= age <= 36 and _near(world, start, .06) and _near(entity, start, .1),
                 "landed capture must show the actual returned body after its native landing.")
    elif phase == "left":
        _require(45 <= age <= 52 and 1 < start[0] - world[0] <= 4.9
                 and abs(world[1] - start[1]) <= .08 and abs(world[2] - start[2]) <= .025
                 and .5 < start[0] - entity[0] <= 4.95
                 and body["distinct_positions"] >= 3,
                 "left capture must show the real resisted displacement on the frozen plane.")
    elif phase == "impact":
        _require(49 <= age <= 60 and body["hurt_time"] > 0, "impact capture requires the actual native hurt reaction after damage.")
    else:
        _require(age == case["cleanup"]["retired_age"], "cleanup capture must retain the terminal source snapshot.")
    return data


def verify_sans_victim_motion(result):
    """Return both validated cases; never grants full-client or natural-progression acceptance."""
    _require(type(result) is dict, "result must be a structured receipt.")
    data = _mapping(result.get("sans_judgment_victim_motion"), {"schema", "failure", "completed", "cases"},
                    "receipt is absent or incomplete.")
    _require(type(data["schema"]) is int and data["schema"] == 1 and data["failure"] == ""
             and data["completed"] is True, "receipt is failed or unfinished.")
    cases = _mapping(data["cases"], set(PHASES), "requires the independent clear and ceiling native cases.")
    screenshots = result.get("screenshots")
    _require(type(screenshots) is dict, "requires actual saved frame metadata.")
    targets, sources, owners, entity_ids, observer = set(), set(), set(), set(), None
    hashes, previous_world_frame, previous_draw_frame = set(), 0, 0
    for name, phases in PHASES.items():
        case = _mapping(cases[name], CASE_FIELDS, "contains an incomplete native victim case.")
        ids = [_uuid(case[key]) for key in ("owner_uuid", "target_uuid", "source_uuid", "observer_uuid")]
        _require(len(set(ids)) == 4 and case["target_uuid"] not in targets | sources | owners
                 and case["source_uuid"] not in targets | sources | owners and case["owner_uuid"] not in targets | sources | owners,
                 "requires independent actual owner, fresh victim, paid source and observer identities.")
        targets.add(case["target_uuid"]); sources.add(case["source_uuid"]); owners.add(case["owner_uuid"])
        _require(_integer(case["target_entity_id"], 1, 2**31 - 1) and _integer(case["source_entity_id"], 1, 2**31 - 1)
                 and case["target_entity_id"] != case["source_entity_id"]
                 and case["target_entity_id"] not in entity_ids and case["source_entity_id"] not in entity_ids,
                 "requires distinct fresh native target and source entity IDs.")
        entity_ids.update((case["target_entity_id"], case["source_entity_id"]))
        observer = case["observer_uuid"] if observer is None else observer
        _require(case["observer_uuid"] == observer, "must preserve the actual client observer between cases.")
        _require(type(case["dimension"]) is str and re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_/.-]+", case["dimension"]),
                 "requires an actual native dimension identity.")
        _vector(case["start"])
        _require(_number(case["target_height"], .5, 2.7), "requires the actual finite victim height.")
        if name == "ceiling":
            _require(_number(case["ceiling_bottom"], -WORLD_LIMIT, WORLD_LIMIT)
                     and abs(case["ceiling_bottom"] - case["start"][1] - 3) <= .001,
                     "must measure the actual ceiling three blocks above the initial feet.")
        else:
            _require(_number(case["ceiling_bottom"], 0, 0), "the clear case cannot substitute a ceiling fixture.")
        _fixture(case); _claim(case["native_claim"]); _payment(case["payment"])
        terminal = _cleanup(case["cleanup"], name)
        rise = _samples(case, name, terminal)
        _fall(case, rise); _impact(case, name)
        observed, camera, draws, positions = {}, None, 0, 0
        for phase in phases:
            key = f"probe_{ABILITY}_mobile_{name}_{phase}"
            frame = _frame(screenshots.get(key), case, name, phase, rise)
            capture = screenshots[key]
            _require(capture["world_frame"] > previous_world_frame and frame["current_frame"] > previous_draw_frame
                     and capture["sha256"] not in hashes, "captures must be distinct and chronologically ordered native frames.")
            previous_world_frame, previous_draw_frame = capture["world_frame"], frame["current_frame"]
            hashes.add(capture["sha256"])
            current_camera = frame["camera"]
            if camera is not None:
                _require(all(_near(camera[key], current_camera[key], .0001) for key in ("position", "look", "projection")),
                         "camera movement or a changed projection cannot stand in for victim motion.")
            camera = current_camera
            _require(frame["body"]["draw_count"] > draws and frame["body"]["distinct_positions"] >= positions,
                     "body observations must advance across the actual native draw stream.")
            draws, positions = frame["body"]["draw_count"], frame["body"]["distinct_positions"]
            observed[phase] = frame["body"]
        for before, after in (("grounded", "lift"), ("lift", "landed")) + ((("grounded", "left"),) if name == "clear" else ()):
            _require(max(abs(a - b) for a, b in zip(observed[before]["pose_matrix"], observed[after]["pose_matrix"])) > .01,
                     "the actual skinned body matrices must change with the independently observed world movement.")
    return cases
