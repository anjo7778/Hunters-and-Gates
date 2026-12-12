"""Validate source- and volley-matched remote Sans framebuffer receipts.

The outer verifier checks the actual PNGs and their hashes. This contract ties
their renderer observations to two separate native paid volleys. Synthetic
parser fixtures are not evidence that Minecraft ran or rendered.
"""
import math
import re
from uuid import UUID


SOURCE = "sans_gaster_constellation"
PREFIX = "probe_" + SOURCE + "_remote_"
STAGES = ((110, 1, (0, 1, 2)), (180, 2, (3, 4, 5)))
CAPTURES = tuple(PREFIX + str(distance) + "_" + phase
                 for distance, _, _ in STAGES for phase in ("warning", "firing"))
IDENTITY_FIELDS = {"distance", "serial", "source_uuid", "target_uuid", "source_age",
                   "server_birth_tick", "slots", "native_cost", "paid"}
NODE_FIELDS = {"slot", "born", "age", "charge", "length", "first_ray_quads",
               "warning_segments", "head_drawn"}
MAX_PHASE_FIELDS = 16
FIXTURE_FIELDS = {"native_job_fixture", "qualification_fixture"}
LONG_MAX = 2**63 - 1


def _fail(reason):
    raise ValueError("Sans remote " + reason)


def _integer(value, minimum=0, maximum=LONG_MAX):
    return type(value) is int and minimum <= value <= maximum


def _number(value, minimum=0, maximum=LONG_MAX):
    try:
        return type(value) in (int, float) and math.isfinite(value) and minimum <= value <= maximum
    except OverflowError:
        return False


def _mapping(value, label):
    if not isinstance(value, dict):
        _fail(label + " is absent or malformed.")
    return value


def _uuid(value):
    try:
        return isinstance(value, str) and str(UUID(value)) == value and UUID(value).int != 0
    except (ValueError, AttributeError):
        return False


def _identity(value, distance, serial, slots):
    identity = _mapping(value, "paid volley identity")
    if (set(identity) != IDENTITY_FIELDS or type(identity.get("distance")) is not int
            or identity["distance"] != distance or type(identity.get("serial")) is not int
            or identity["serial"] != serial or identity.get("slots") != list(slots)
            or any(type(slot) is not int for slot in identity["slots"])
            or not _uuid(identity.get("source_uuid")) or not _uuid(identity.get("target_uuid"))
            or not _integer(identity.get("source_age"), 1, 120000)
            or not _integer(identity.get("server_birth_tick"), 1)
            or not _number(identity.get("native_cost"), 1, 2**31 - 1)
            or identity.get("paid") is not True):
        _fail("phase lacks its exact paid volley identity and three native slots.")
    return identity


def _payment(phase, identity):
    admission = _mapping(phase.get("native_volley_admission"), "native admission")
    source = _mapping(admission.get("source"), "native source admission")
    target = _mapping(admission.get("target"), "native target admission")
    owner = _mapping(admission.get("native_owner"), "native owner admission")
    if (source.get("age") != identity["source_age"] or type(source.get("age")) is not int
            or any(source.get(key) is not True for key in ("live", "owned", "funded", "lease_valid", "fixture_cadence_ready"))
            or not _integer(source.get("last_fixture_volley_age"), -100, 120000)
            or source["age"] < source["last_fixture_volley_age"] + 45):
        _fail("volley identity is not tied to a live funded source and its actual cadence.")
    if (target.get("uuid") != identity["target_uuid"] or target.get("aimed_uuid") != identity["target_uuid"]
            or target.get("removed") is not False
            or any(target.get(key) is not True for key in ("alive", "entity_loaded", "chunk_loaded", "entity_ticking",
                                                          "native_valid", "loaded_line_clear", "observed", "aimed_exact_target"))
            or not _integer(target.get("tick_count"), 1)):
        _fail("volley lacks its actual observed, ticking native target.")
    maximum = owner.get("maximum")
    if (any(owner.get(key) is not True for key in ("alive", "action_safe"))
            or owner.get("removed") is not False or owner.get("free") is not False
            or owner.get("automatic_offense") is not False
            or not _number(maximum, 1, 2**31 - 1)
            or not _number(owner.get("mana"), identity["native_cost"], maximum)
            or type(owner.get("manual_volley_cost")) is not int
            or owner["manual_volley_cost"] != identity["native_cost"]):
        _fail("volley lacks its affordable, paid native owner quote.")
    expected = math.ceil(math.ceil(maximum * .02) * 2.75)
    if (identity["native_cost"] != expected or not _number(phase.get("native_paid_volley"), 1)
            or phase["native_paid_volley"] != expected
            or not _number(phase.get("native_paid_deployment"), 1)
            or phase["native_paid_deployment"] != math.ceil(maximum * .1)):
        _fail("volley or deployment payment differs from the actual native quote.")
    return admission


def _draw(phase, identity, firing, tracked):
    view = _mapping(phase.get("native_view"), "native view settings")
    if (any(type(view.get(key)) is not int or view[key] != 8
            for key in ("render_chunks", "server_requested_chunks", "server_limit_chunks"))
            or not _integer(view.get("entity_native_range_blocks"), 128, 1024)
            or type(view.get("effective_tracking_blocks")) is not int
            or view["effective_tracking_blocks"] != 128):
        _fail("phase does not exercise the actual eight-chunk tracking boundary.")
    draw = _mapping(phase.get("remote_draw"), "submitted client draw")
    if (not _integer(draw.get("frame"), 1) or not _integer(draw.get("packet_tick"), 1)
            or draw.get("native_source_present") is not tracked
            or draw.get("native_source_distance_culled") is not tracked
            or not _integer(draw.get("remote_heads"), 3, 64)):
        _fail("phase lacks its live renderer frame and actual tracking state.")
    nodes = draw.get("nodes")
    if not isinstance(nodes, list) or not 3 <= len(nodes) <= 64:
        _fail("draw lacks bounded per-node observations.")
    by_slot = {}
    for node in nodes:
        if (not isinstance(node, dict) or set(node) != NODE_FIELDS
                or not _integer(node.get("slot"), 0, 63) or node["slot"] in by_slot
                or not _integer(node.get("born")) or not _integer(node.get("age"), 0, 120000)
                or not _integer(node.get("charge"), 1, 120000) or not _number(node.get("length"), 0, 1024)
                or not _integer(node.get("first_ray_quads"), 0, 65536)
                or not _integer(node.get("warning_segments"), 0, 65536)
                or type(node.get("head_drawn")) is not bool
                or draw["packet_tick"] - node["age"] != node["born"]):
            _fail("draw has an invalid, duplicated or inconsistent node generation.")
        by_slot[node["slot"]] = node
    selected = []
    for slot in identity["slots"]:
        node = by_slot.get(slot)
        if (node is None or node["born"] != identity["server_birth_tick"]
                or node["head_drawn"] is not True):
            _fail("frame does not draw every node from this exact paid volley.")
        if firing:
            if node["age"] < node["charge"] or node["length"] <= 0 or node["first_ray_quads"] <= 0:
                _fail("paid volley has not matured into actual submitted firing geometry.")
        elif (not 0 < node["age"] < node["charge"] or node["warning_segments"] <= 0
              or node["length"] != 0 or node["first_ray_quads"] != 0):
            _fail("paid volley lacks its own charging heads and submitted warning segments.")
        selected.append(node)
    if firing and not any(node["length"] > 256 for node in selected):
        _fail("long submitted beam belongs to no node in this paid volley.")
    return draw, selected


def verify_sans_remote_cues(result):
    """Require both tracked-but-culled and untracked paid warning/firing pairs."""
    screenshots = _mapping(result.get("screenshots"), "framebuffer captures")
    total_frames = result.get("world_frames")
    if not _integer(total_frames, 1):
        _fail("capture sequence lacks its bounded world frame count.")
    previous_frame = previous_draw = 0
    previous_identity = None
    for distance, serial, slots in STAGES:
        warning_identity = warning_admission = warning_nodes = None
        warning_tick = None
        for firing in (False, True):
            phase_name = "firing" if firing else "warning"
            name = PREFIX + str(distance) + "_" + phase_name
            capture = _mapping(screenshots.get(name), name)
            frame = capture.get("world_frame")
            if (capture.get("filename") != name + ".png" or capture.get("source_ability") != SOURCE
                    or not isinstance(capture.get("sha256"), str)
                    or re.fullmatch(r"[0-9a-f]{64}", capture["sha256"]) is None
                    or type(capture.get("construct_kind")) is not int or capture["construct_kind"] != -1
                    or not _integer(frame, previous_frame + 1, total_frames)):
                _fail("warning and firing captures are missing, source-mismatched or out of order.")
            phase = _mapping(capture.get("family_phase"), "family phase")
            if len(phase) > MAX_PHASE_FIELDS:
                _fail("phase exceeds the renderer's bounded short-phase metadata.")
            fixture = _mapping(phase.get("fixture"), "fixture metadata")
            if set(fixture) != FIXTURE_FIELDS:
                _fail("phase does not preserve both declared fixture records.")
            for key in FIXTURE_FIELDS:
                _mapping(fixture[key], key)
            if (not isinstance(phase.get("production_draws"), list)
                    or any(not isinstance(value, str) for value in phase["production_draws"])):
                _fail("phase lacks its declared production draw observations.")
            expected_phase = ("remote_paid_firing_" if firing else "remote_charge_warning_") + str(distance)
            if (phase.get("phase") != expected_phase or phase.get("source") != SOURCE
                    or phase.get("native_source_expected_present") is not (distance == 110)
                    or any(phase.get(key) is not True for key in ("real_client_observer", "second_survival_server_player",
                                                                "allied_observer_hostile_husk_target", "source_owner_stationary"))):
                _fail("capture does not identify the actual remote observer scenario.")
            identity = _identity(phase.get("native_volley_identity"), distance, serial, slots)
            if phase.get("source_uuid") != identity["source_uuid"]:
                _fail("capture source differs from the paid volley owner source.")
            admission = _payment(phase, identity)
            draw, nodes = _draw(phase, identity, firing, distance == 110)
            if draw["frame"] <= previous_draw:
                _fail("client renderer frames do not follow warning/firing order.")
            if firing:
                if identity != warning_identity or admission != warning_admission:
                    _fail("warning and firing frames refer to different native payments or volleys.")
                if (draw["packet_tick"] <= warning_tick
                        or any(node["charge"] != before["charge"] or node["age"] <= before["age"]
                               for node, before in zip(nodes, warning_nodes))):
                    _fail("firing is not the later matured packet for the warned node generation.")
            else:
                warning_identity, warning_admission = identity, admission
                warning_tick, warning_nodes = draw["packet_tick"], nodes
                if previous_identity is not None and (
                        identity["source_uuid"] != previous_identity["source_uuid"]
                        or identity["target_uuid"] != previous_identity["target_uuid"]
                        or identity["server_birth_tick"] <= previous_identity["server_birth_tick"]
                        or identity["source_age"] < previous_identity["source_age"] + 45
                        or admission["source"]["last_fixture_volley_age"] != previous_identity["source_age"]):
                    _fail("second distance did not commit a new volley from the original source and target.")
            previous_frame, previous_draw = frame, draw["frame"]
        previous_identity = warning_identity
