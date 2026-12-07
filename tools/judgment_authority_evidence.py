"""Require original paid-source receipts for the positive Authority client gallery.

These frames explicitly use synthetic historical qualification. They do not
prove natural fragment discovery or a completed Hall journey. The outer client
verifier validates exact source, successful shutdown and the actual PNG hashes.
"""
import math
import re
from uuid import UUID

from family_evidence import verify_monarch_qualification_fixtures


MENU = "probe_sans_authority_complete_controls"
STAGES = (
    ("sans_final_judgment", "bone_charge"),
    ("sans_final_judgment", "finite_blaster_firing"),
    ("sans_absolute_dominion", "charging_boundary"),
    ("sans_absolute_dominion", "active_boundary"),
    ("sans_authority", "four_presentation_nodes"),
    ("gaster_blaster", "complete_judgment_charge"),
    ("gaster_blaster", "complete_judgment_firing"),
    ("sans_infinite_corridor", "one_physical_pair"),
)
CAPTURES = (MENU,) + tuple("probe_" + source + "_" + phase for source, phase in STAGES)
PERCENT = {"sans_final_judgment": 30, "sans_absolute_dominion": 30,
           "sans_authority": 18, "sans_infinite_corridor": 10}
JUDGMENT_CHARGE = 29
JUDGMENT_DURATION = 7
RENDERERS = {"sans_absolute_dominion": "sans:absolute_dominion",
             "sans_authority": "sans:formation_nodes_4",
             "gaster_blaster": "sans:legacy_construct_2",
             "sans_infinite_corridor": "sans:bounded_corridor_apertures"}


def _fail(message):
    raise ValueError("Judgment Authority " + message)


def _int(value, low, high):
    return type(value) is int and low <= value <= high


def _number(value, low, high):
    try:
        return type(value) in (int, float) and math.isfinite(value) and low <= value <= high
    except OverflowError:
        return False


def _uuid(value):
    try:
        return isinstance(value, str) and str(UUID(value)) == value and UUID(value).int != 0
    except (ValueError, AttributeError):
        return False


def _mapping(value, name):
    if type(value) is not dict:
        _fail(name + " is missing or malformed.")
    return value


def _qualification(value):
    proof = _mapping(value, "qualification fixture")
    expected = {"setup": "synthetic_complete_authority_history", "progression_playthrough": False,
                "original_typed_ledger_constraints": True, "native_physical_fragment_acquisition_observed": False,
                "native_trial_gameplay_observed": False, "all_fact_timestamps_nonfuture": True,
                "initial_resource_fixture": "one_finite_native_mana_maximum"}
    if any(type(proof.get(k)) is not type(v) or proof[k] != v for k, v in expected.items()):
        _fail("frames must disclose their synthetic prerequisite boundary and actual clock.")
    if (not _uuid(proof.get("fragment_uuid")) or not _uuid(proof.get("complete_attempt_uuid"))
            or proof["fragment_uuid"] == proof["complete_attempt_uuid"]):
        _fail("fixture lacks distinct original fragment and Complete-attempt identities.")
    root = "monarch_judgment_domain"
    try:
        verify_monarch_qualification_fixtures({"abilities": [{"id": root}]},
                                              {root: proof.get("native_selection")})
    except ValueError as error:
        _fail("fixture lacks its actual native selection: " + str(error))
    return proof


def verify_judgment_authority(result):
    """All nine frames, five independent payments, phase bounds and the earned UI."""
    frames = _mapping(result.get("screenshots"), "captures")
    total = result.get("world_frames")
    if not _int(total, 1, 2**63 - 1):
        _fail("gallery lacks its actual world frame count.")
    previous = 0
    qualification = None
    owner = None
    sources, events = {}, set()
    for index, name in enumerate(CAPTURES):
        frame = _mapping(frames.get(name), name)
        source, phase = ("sans_authority", None) if index == 0 else STAGES[index - 1]
        if (frame.get("filename") != name + ".png" or frame.get("source_ability") != source
                or not isinstance(frame.get("sha256"), str)
                or re.fullmatch(r"[0-9a-f]{64}", frame["sha256"]) is None
                or not _int(frame.get("world_frame"), previous + 1, total)):
            _fail("capture is missing, source-mismatched or out of native frame order: " + name)
        previous = frame["world_frame"]
        # The real client host writes management-screen evidence separately
        # from short combat-phase evidence. Require the correct native capture
        # kind rather than accepting an alternate or synthetic fallback.
        if index == 0:
            if (frame.get("screen_class") != "com.huntersandgates.families.sans.client.SansControlScreen"
                    or frame.get("viewpoint") != "actual production family management screen"
                    or "family_phase" in frame):
                _fail("controls lack the original production management screen capture.")
            details = _mapping(frame.get("family_screen"), "control screen")
        else:
            if "family_screen" in frame:
                _fail("combat phase cannot be replaced by management screen evidence.")
            details = _mapping(frame.get("family_phase"), "frame phase")
        actual = _qualification(details.get("qualification_fixture"))
        if qualification is not None and qualification != actual:
            _fail("frames do not retain the same qualified native owner history.")
        qualification = actual
        if index == 0:
            if (details.get("production_page") != "BLASTERS" or details.get("actual_owner_packet") is not True
                    or details.get("judgment_widget_enabled") is not True or not _uuid(details.get("native_owner"))):
                _fail("controls lack the actual owner packet and enabled production Judgment widget.")
            owner = details["native_owner"]
            continue
        if details.get("ability") != source or details.get("phase") != phase or details.get("native_owner") != owner:
            _fail("frame phase differs from its actual paid source.")
        maximum, before, after, paid = (details.get(k) for k in
                ("native_mana_maximum", "native_mana_before", "native_mana_after", "native_entry_paid"))
        if (not _number(maximum, 1, 2**31 - 1) or not _number(before, 0, maximum)
                or not _number(after, 0, before) or not _number(paid, 1, maximum)
                or before - after != paid or details.get("native_cooldown_started") is not True
                or not _uuid(details.get("native_source_uuid")) or not _uuid(details.get("native_cast_event"))):
            _fail("source lacks its real finite native debit, cast event and retained cooldown.")
        if source in PERCENT and paid != math.ceil(maximum * PERCENT[source] / 100):
            _fail("entry differs from the original native percentage quote.")
        draws = details.get("production_draws")
        if (not isinstance(draws, list) or not 1 <= len(draws) <= 64
                or any(not isinstance(v, str) or not v.startswith("sans:") for v in draws)):
            _fail("source lacks bounded production renderer observations.")
        identity = tuple(details[k] for k in ("native_source_uuid", "native_cast_event", "native_entry_paid",
                                             "native_mana_maximum", "native_mana_before", "native_mana_after"))
        if source in sources:
            if identity != sources[source]:
                _fail("warning and firing came from different sources or payments.")
        else:
            if identity[1] in events or any(identity[0] == item[0] for item in sources.values()):
                _fail("independent controllers reuse another source or native payment.")
            sources[source] = identity
            events.add(identity[1])
        if source == "sans_final_judgment":
            count = details.get("rendered_nodes")
            if (not _int(count, 1, 12) or type(details.get("original_node_reservation")) is not int
                    or details["original_node_reservation"] != 12
                    or not _int(details.get("firing_nodes"), 0, count)
                    or not _int(details.get("bone_charging_nodes"), 0, count)
                    or phase == "bone_charge" and details["bone_charging_nodes"] == 0
                    or phase == "finite_blaster_firing" and details["firing_nodes"] == 0):
                _fail("Final frames exceed their original reservation or lack their observed phase.")
            expected_renderer = "sans:paid_gaster_nodes_" + str(count)
        elif source == "sans_absolute_dominion":
            if not _int(details.get("source_age_ticks"), 1 if phase == "charging_boundary" else 20,
                        19 if phase == "charging_boundary" else 219):
                _fail("Dominion is outside its original charge or active lifetime.")
            expected_renderer = RENDERERS[source]
        elif source == "sans_authority":
            if (type(details.get("rendered_nodes")) is not int or details["rendered_nodes"] != 4
                    or type(details.get("firing_nodes")) is not int or details["firing_nodes"] != 0):
                _fail("selected stance is not its four presentation-only nodes.")
            expected_renderer = RENDERERS[source]
        elif source == "gaster_blaster":
            if (details.get("profile") != "JUDGMENT" or type(details.get("charge_ticks")) is not int
                    or details["charge_ticks"] != JUDGMENT_CHARGE
                    or not _int(details.get("source_age_ticks"),
                                0 if phase == "complete_judgment_charge" else JUDGMENT_CHARGE,
                                JUDGMENT_CHARGE - 1 if phase == "complete_judgment_charge"
                                else JUDGMENT_CHARGE + JUDGMENT_DURATION - 1)
                    or not _number(details.get("beam_length"), 0, 384)
                    or phase == "complete_judgment_charge" and details["beam_length"] != 0
                    or phase == "complete_judgment_firing" and details["beam_length"] <= 0):
                _fail("Judgment blaster lacks its actual charge or bounded firing geometry.")
            expected_renderer = RENDERERS[source]
        else:
            if (type(details.get("physical_endpoints")) is not int or details["physical_endpoints"] != 2
                    or not _int(details.get("remaining_ticks"), 1, 400)):
                _fail("Corridor exceeds the one earned pair or original finite lifetime.")
            expected_renderer = RENDERERS[source]
        if expected_renderer not in draws:
            _fail("source lacks its actual production renderer component: " + expected_renderer)
    return {"captures": len(CAPTURES), "paid_sources": len(sources), "progression_playthrough": False}
