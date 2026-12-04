"""Correlate rendered Eye of Judgment frames with native layers and server state.

The outer client verifier checks source identity and actual PNG files. This
contract checks the observed production layer, decoded state, native paid casts,
continuous frame windows, and the actual save/rejoin sequence. Synthetic unit
fixtures exercise this parser and are never evidence that Minecraft rendered.
"""
import math
import re
from uuid import UUID


PREFIX = "probe_sans_twin_blasters_eye_"
SOURCE = "sans_twin_blasters"
VIEWPOINT = "test-only THIRD_PERSON_FRONT viewport; actual production world render"
RESTORED_CHECK = "Sans eye client fixture restored"
SAVED_CHECK = "Sans eye settings survive actual save and rejoin"
INT_MAX = 2**31 - 1
LONG_MAX = 2**63 - 1
MIN_STEADY = .749999
# mode, side, combat, pulses, steady, visible, native cast, minimum samples
CASES = {
    "progressive_learning": ("progressive", "left", True, True, False, False, False, 2),
    "progressive_transcendent": ("progressive", "left", True, True, True, True, False, 2),
    "cast_only_idle": ("cast_only", "left", True, True, False, False, False, 2),
    "cast_only_active": ("cast_only", "left", True, True, False, True, True, 1),
    "cast_only_expired": ("cast_only", "left", True, True, False, False, False, 2),
    "combat_only_on": ("combat_only", "left", True, True, True, True, False, 2),
    "combat_only_off": ("combat_only", "left", False, False, False, False, False, 2),
    "always_on_before": ("always_on", "left", True, True, True, True, False, 2),
    "always_on_start": ("always_on", "left", True, True, True, True, True, 1),
    "always_on_end": ("always_on", "left", True, True, True, True, True, 1),
    "always_on_after": ("always_on", "left", True, True, True, True, False, 2),
    "always_on_right": ("always_on", "right", True, True, True, True, False, 2),
    "off_active": ("off", "right", True, False, False, False, True, 1),
    "saved_before": ("always_on", "right", True, True, True, True, False, 2),
    "saved_rejoined": ("always_on", "right", True, True, True, True, False, 2),
}
CAPTURES = tuple(PREFIX + case for case in CASES)
PHASE_FIELDS = {"probe", "case", "settings", "combat", "mastery", "commands", "wire",
                "draw", "window", "native_cast", "save", "captured_frame"}
WIRE_FIELDS = {"sequence", "world_epoch", "entity_id", "owner", "pulses", "steady", "argb", "side", "received_tick"}
DRAW_FIELDS = {"frame", "world_tick", "renderer", "player", "layer_calls", "quads", "steady", "kind",
               "source_id", "side", "opacity", "core_argb", "center", "head_matrix", "cast", "camera"}
WINDOW_FIELDS = {"first_frame", "last_frame", "samples", "layer_frames", "draw_frames", "cast_frames", "minimum_opacity"}
CAST_FIELDS = {"id", "age", "lifetime", "source"}
RECEIPT_FIELDS = {"receipt_id", "actor", "source", "payment", "paid_amount", "borrowed",
                  "mana_before", "mana_after", "native_max_mana"}
SAVE_FIELDS = {"saved_settings", "rejoined_settings", "disconnected", "world_changed",
               "server_player_changed", "old_epoch", "new_epoch"}
RECEIPT_GROUPS = (("cast_only_active", "cast_only_expired"),
                  ("always_on_start", "always_on_end", "always_on_after"), ("off_active",))
PAID_CASES = {case for group in RECEIPT_GROUPS for case in group}
CONTINUOUS = ("always_on_before", "always_on_start", "always_on_end", "always_on_after")
NATIVE_CASES = set(tuple(CASES)[:7])
EPIC_CASES = set(tuple(CASES)[7:13])


def _fail(reason):
    raise ValueError("Sans eye " + reason)


def _integer(value, minimum=0, maximum=LONG_MAX):
    return type(value) is int and minimum <= value <= maximum


def _number(value):
    try:
        return type(value) in (int, float) and math.isfinite(value)
    except OverflowError:
        return False


def _mapping(value, fields, description):
    if not isinstance(value, dict) or set(value) != fields:
        _fail(description + " has missing or unexpected fields.")
    return value


def _identity(value, description):
    try:
        if not isinstance(value, str):
            raise ValueError("UUID must be a string")
        parsed = UUID(value)
        if parsed.int == 0 or str(parsed) != value:
            raise ValueError("UUID must be canonical and nonzero")
    except (ValueError, TypeError, AttributeError) as error:
        raise ValueError("Sans eye " + description + " is not a canonical nonzero UUID.") from error
    return value


def _argb(value, visible):
    if not _integer(value, -(2**31), INT_MAX):
        _fail("color is not a signed native Java integer.")
    if visible and (value >> 24 & 255) == 0:
        _fail("visible layer or wire color has zero alpha.")


def _matrix(value):
    if not isinstance(value, list) or len(value) != 16 or any(not _number(entry) for entry in value):
        _fail("visible layer lacks its finite actual head transform.")
    rows = [[float(entry) for entry in value[index:index + 4]] for index in range(0, 16, 4)]
    determinant = 1.0
    for column in range(4):
        pivot = max(range(column, 4), key=lambda row: abs(rows[row][column]))
        if abs(rows[pivot][column]) <= 1e-10:
            _fail("head transform is degenerate.")
        if pivot != column:
            rows[column], rows[pivot] = rows[pivot], rows[column]
            determinant = -determinant
        diagonal = rows[column][column]
        determinant *= diagonal
        for row in range(column + 1, 4):
            scale = rows[row][column] / diagonal
            for index in range(column, 4):
                rows[row][index] -= scale * rows[column][index]
    if not math.isfinite(determinant) or abs(determinant) <= 1e-10:
        _fail("head transform is degenerate or unbounded.")


def _wire(phase, case):
    mode, side, combat, pulses, steady, _, _, _ = CASES[case]
    wire = _mapping(phase.get("wire"), WIRE_FIELDS, "decoded wire observation")
    if (not _integer(wire.get("sequence"), 1) or not _integer(wire.get("entity_id"), 1, INT_MAX)
            or not _integer(wire.get("received_tick"))
            or not _integer(wire.get("world_epoch"), 1, INT_MAX)
            or wire.get("pulses") is not pulses or wire.get("steady") is not steady
            or wire.get("side") != side):
        _fail("decoded wire state disagrees with the required mode, side, epoch, or bounded identity: " + case)
    _identity(wire.get("owner"), "wire owner")
    _argb(wire.get("argb"), True)
    if phase.get("settings") != "1:" + mode + ":" + side or phase.get("combat") is not combat:
        _fail("server preferences or combat state disagree with the required case: " + case)
    if phase.get("mastery") != ("BEGINNER" if case == "progressive_learning" else "TRANSCENDENT"):
        _fail("case lacks its actual required mastery observation: " + case)
    commands = [] if case == "saved_rejoined" else ["hunterappearance eye mode " + mode, "hunterappearance eye side " + side]
    if phase.get("commands") != commands:
        _fail("settings are not tied to their exact owner commands, or were reapplied after rejoin: " + case)
    return wire


def _draw(phase, case, wire):
    _, side, _, _, steady, visible, casting, _ = CASES[case]
    draw = _mapping(phase.get("draw"), DRAW_FIELDS, "native layer observation")
    if (not _integer(draw.get("frame"), 1) or not _integer(draw.get("world_tick"))
            or draw.get("renderer") not in ("native_humanoid", "epicfight_native")
            or case in NATIVE_CASES and draw["renderer"] != "native_humanoid"
            or case in EPIC_CASES and draw["renderer"] != "epicfight_native"
            or draw.get("camera") != "third_person_front"
            or not _integer(draw.get("layer_calls"), 1, INT_MAX)
            or not _integer(draw.get("quads"), 0, INT_MAX)
            or not _integer(draw.get("source_id"), 0, INT_MAX)
            or not _number(draw.get("opacity")) or not 0 <= draw["opacity"] <= 1
            or draw.get("player") != wire["owner"]
            or wire["received_tick"] > draw["world_tick"]):
        _fail("layer frame lacks the actual owner, camera, decoded-state timing, or bounded draw observations: " + case)
    _identity(draw.get("player"), "drawn player")
    cast = draw.get("cast")
    if casting:
        _mapping(cast, CAST_FIELDS, "native cast entity observation")
        if (not _integer(cast.get("id"), 1, INT_MAX) or not _integer(cast.get("age"), 0, 35)
                or type(cast.get("lifetime")) is not int or cast["lifetime"] != 36 or cast.get("source") != SOURCE):
            _fail("cast observation lacks the exact live native source and lifetime: " + case)
        if case == "always_on_start" and cast["age"] > 3:
            _fail("continuous glow was not observed at native cast start.")
        if case == "always_on_end" and cast["age"] < 32:
            _fail("continuous glow was not observed at native cast expiry.")
        if case == "cast_only_active" and not 2 <= cast["age"] < 32:
            _fail("cast-only pulse was not observed during its visible native interval.")
    elif cast != {}:
        _fail("idle or expired case retained a native cast: " + case)
    if visible:
        if (draw["quads"] < 1 or draw.get("steady") is not steady or draw.get("side") != side
                or draw.get("kind") != ("BLASTER" if casting else "BONE")
                or draw["source_id"] != (cast["id"] if casting else wire["entity_id"])
                or draw["opacity"] <= 0 or steady and draw["opacity"] < MIN_STEADY):
            _fail("visible native layer disagrees with its source, mode, side, or continuous baseline: " + case)
        _argb(draw.get("core_argb"), True)
        if (draw["core_argb"] & 0xFFFFFF) != (wire["argb"] & 0xFFFFFF):
            _fail("submitted eye color does not match the decoded owner palette.")
        if (draw["core_argb"] >> 24 & 255) > (wire["argb"] >> 24 & 255):
            _fail("submitted alpha exceeds the decoded owner intensity.")
        center = draw.get("center")
        expected = (.125 if side == "left" else -.125, -.21875, -.2535)
        if (not isinstance(center, list) or len(center) != 3 or any(not _number(value) for value in center)
                or any(abs(value - target) > 1e-6 for value, target in zip(center, expected))):
            _fail("submitted core is not at the actual selected head-local eye position.")
        _matrix(draw.get("head_matrix"))
    elif (draw["quads"] != 0 or draw.get("steady") is not False or draw.get("kind") != "NONE"
          or draw["source_id"] != 0 or draw.get("side") != "none" or draw["opacity"] != 0
          or type(draw.get("core_argb")) is not int or draw["core_argb"] != 0
          or draw.get("center") != [] or draw.get("head_matrix") != []):
        _fail("off, idle, or expired eye still submitted visible state: " + case)
    return draw


def _window(phase, case, draw):
    _, _, _, _, steady, visible, casting, minimum_samples = CASES[case]
    window = _mapping(phase.get("window"), WINDOW_FIELDS, "render window")
    if (not _integer(window.get("first_frame"), 1) or not _integer(window.get("last_frame"), 1)
            or not _integer(window.get("samples"), minimum_samples)
            or window["last_frame"] != draw["frame"] or window["first_frame"] > window["last_frame"]
            or window["samples"] > window["last_frame"] - window["first_frame"] + 1
            or not _integer(window.get("layer_frames")) or window["layer_frames"] != window["samples"]
            or not _integer(window.get("draw_frames"))
            or window["draw_frames"] != (window["samples"] if visible else 0)
            or not _integer(window.get("cast_frames"), 0, window["samples"])
            or casting and window["cast_frames"] < 1
            or not _number(window.get("minimum_opacity")) or not 0 <= window["minimum_opacity"] <= 1
            or window["minimum_opacity"] > draw["opacity"] + 1e-8):
        _fail("render window does not cover the captured actual layer observations: " + case)
    if (visible and window["minimum_opacity"] <= 0
            or visible and steady and window["minimum_opacity"] < MIN_STEADY
            or not visible and window["minimum_opacity"] != 0):
        _fail("render window contains a missing or faded eye for its expected mode: " + case)
    if not casting and case != "always_on_after" and window["cast_frames"] != 0:
        _fail("stable idle case retained cast frames: " + case)
    return window


def _receipt(phase, case, owner):
    receipt = phase.get("native_cast")
    if case not in PAID_CASES:
        if receipt != {}:
            _fail("case unexpectedly reused a native payment receipt: " + case)
        return
    _mapping(receipt, RECEIPT_FIELDS, "native payment receipt")
    identity = _identity(receipt.get("receipt_id"), "native receipt identity")
    if (receipt.get("actor") != owner or identity == owner or receipt.get("source") != SOURCE
            or receipt.get("payment") != "PLAYER_MANA" or receipt.get("borrowed") is not False
            or not _integer(receipt.get("paid_amount"), 1, INT_MAX)
            or any(not _number(receipt.get(key)) for key in ("mana_before", "mana_after", "native_max_mana"))
            or receipt["mana_before"] <= 0 or receipt["mana_after"] < 0 or receipt["native_max_mana"] <= 0
            or receipt["mana_after"] > receipt["native_max_mana"]
            or receipt["mana_before"] - receipt["mana_after"] != receipt["paid_amount"]):
        _fail("native cast lacks one actual nonborrowed owner payment and matching mana trace: " + case)


def verify_sans_eye(result):
    if not isinstance(result, dict) or not isinstance(result.get("screenshots"), dict):
        _fail("acceptance lacks screenshot observations.")
    screenshots = result["screenshots"]
    if not set(CAPTURES).issubset(screenshots):
        _fail("acceptance is missing a required mode, cast-boundary, side, or rejoin frame.")
    total = result.get("world_frames")
    if not _integer(total, 1):
        _fail("acceptance lacks its actual total world-frame count.")
    previous_world = previous_draw = 0
    previous_wire = None
    owner = None
    entity_ids = {}
    phases = {}
    for case in CASES:
        capture = screenshots[PREFIX + case]
        if (not isinstance(capture, dict) or capture.get("source_ability") != SOURCE
                or type(capture.get("construct_kind")) is not int or capture["construct_kind"] != -1
                or capture.get("viewpoint") != VIEWPOINT or capture.get("close_caster_view") is not False
                or not _integer(capture.get("world_frame"), previous_world + 1, total)):
            _fail("capture lacks its actual production caster view and ordered world frame: " + case)
        previous_world = capture["world_frame"]
        digest = capture.get("sha256")
        if not isinstance(digest, str) or re.fullmatch(r"[0-9a-f]{64}", digest) is None:
            _fail("capture lacks a valid actual framebuffer hash.")
        phase = _mapping(capture.get("family_phase"), PHASE_FIELDS, "captured phase")
        if (phase.get("probe") != "sans_eye" or phase.get("case") != case
                or not _integer(phase.get("captured_frame"), previous_draw + 1)):
            _fail("phase is not the required ordered native Eye observation: " + case)
        previous_draw = phase["captured_frame"]
        wire = _wire(phase, case)
        if owner is None:
            owner = wire["owner"]
        if wire["owner"] != owner:
            _fail("captures do not belong to one unchanged native player identity.")
        epoch = wire["world_epoch"]
        if epoch in entity_ids and entity_ids[epoch] != wire["entity_id"]:
            _fail("native player entity changed within one observed world epoch.")
        entity_ids[epoch] = wire["entity_id"]
        if previous_wire is not None:
            if epoch < previous_wire["world_epoch"]:
                _fail("observed world epochs moved backwards.")
            if wire["sequence"] < previous_wire["sequence"]:
                _fail("decoded packet observations moved backwards.")
            if wire["sequence"] == previous_wire["sequence"] and wire != previous_wire:
                _fail("one decoded packet sequence has conflicting state.")
            if epoch == previous_wire["world_epoch"] and wire["received_tick"] < previous_wire["received_tick"]:
                _fail("decoded state receipt tick moved backwards within the same world.")
        previous_wire = wire
        draw = _draw(phase, case, wire)
        if draw["frame"] != phase["captured_frame"]:
            _fail("layer observation is stale or from another frame than its capture.")
        _window(phase, case, draw)
        _receipt(phase, case, owner)
        if case != "saved_rejoined" and phase.get("save") != {}:
            _fail("save evidence appeared before the actual rejoin.")
        phases[case] = phase
    if len({phases[case]["wire"]["world_epoch"] for case in CONTINUOUS}) != 1:
        _fail("continuous glow window crossed an actual session replacement.")
    first = phases[CONTINUOUS[0]]["window"]["first_frame"]
    previous = None
    for case in CONTINUOUS:
        window = phases[case]["window"]
        if window["first_frame"] != first or previous is not None and (
                window["samples"] <= previous["samples"] or window["cast_frames"] < previous["cast_frames"]
                or window["minimum_opacity"] > previous["minimum_opacity"] + 1e-8):
            _fail("continuous glow window was reset or omitted earlier frame observations.")
        previous = window
    if phases["always_on_after"]["window"]["cast_frames"] < 2:
        _fail("continuous window did not include real cast start and expiry frames.")
    if phases["always_on_start"]["draw"]["cast"]["id"] != phases["always_on_end"]["draw"]["cast"]["id"]:
        _fail("continuous boundary captures do not follow the same native cast entity.")
    receipt_ids = set()
    source_ids = set()
    for group in RECEIPT_GROUPS:
        first_receipt = phases[group[0]]["native_cast"]
        if any(phases[case]["native_cast"] != first_receipt for case in group[1:]):
            _fail("one native cast was replaced by conflicting payment observations.")
        receipt_id = first_receipt["receipt_id"]
        source_id = phases[group[0]]["draw"]["cast"]["id"]
        if receipt_id in receipt_ids or source_id in source_ids:
            _fail("independent cast scenarios reused a native receipt or entity identity.")
        receipt_ids.add(receipt_id)
        source_ids.add(source_id)
    saved = _mapping(phases["saved_rejoined"].get("save"), SAVE_FIELDS, "actual save/rejoin observation")
    before_wire = phases["saved_before"]["wire"]
    rejoined_wire = phases["saved_rejoined"]["wire"]
    expected = "1:always_on:right"
    if (saved.get("saved_settings") != expected or saved.get("rejoined_settings") != expected
            or phases["saved_before"]["settings"] != expected or phases["saved_rejoined"]["settings"] != expected
            or any(saved.get(flag) is not True for flag in ("disconnected", "world_changed", "server_player_changed"))
            or not _integer(saved.get("old_epoch"), 1, INT_MAX - 1)
            or not _integer(saved.get("new_epoch"), 2, INT_MAX)
            or saved["new_epoch"] != saved["old_epoch"] + 1
            or before_wire["world_epoch"] != saved["old_epoch"]
            or rejoined_wire["world_epoch"] != saved["new_epoch"]
            or rejoined_wire["sequence"] <= before_wire["sequence"]):
        _fail("settings were not retained through the actual disconnect, world, and server-player replacement.")
    checks = result.get("checks")
    if not isinstance(checks, list) or RESTORED_CHECK not in checks or SAVED_CHECK not in checks:
        _fail("acceptance lacks actual save/rejoin and disposable-fixture restoration checks.")
