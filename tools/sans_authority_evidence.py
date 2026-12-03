"""Bind positive Authority frames to a separate, actually paid survival owner.

The prerequisite fixture openly uses synthetic prior mastery/room witnesses and
God observations. It proves real native claim/admission/render/cleanup paths
and directional caster poses with a fully resistant victim. It never claims a
natural progression playthrough or complete Motion Lab victim choreography.
"""
import math
import re
from uuid import UUID

ROOTS = ("sans_absolute_dominion", "sans_final_judgment", "sans_infinite_corridor", "sans_gaster_armageddon")
COMMANDS = ("command_left", "command_right", "command_up", "command_down")
PHASES = {ROOTS[0]: ("active",), ROOTS[1]: ("command_left", "bones", "command_right", "command_up", "command_down", "firing"),
          ROOTS[2]: ("apertures",), ROOTS[3]: ("warning", "firing")}
CAPTURES = {f"probe_{root}_earned_{phase}": (root, phase) for root, phases in PHASES.items() for phase in phases}
OPENING = {"owner_uuid", "source_uuid", "target_uuid", "bystander_uuid", "mana_before", "mana_after_opening", "maximum_mana",
           "opening_paid", "native_commits", "cooldown_ticks", "native_owner_qualified", "source_owned", "native_survival", "free_cast", "god_qualified",
           "target_scope", "damage_budget_scope", "bystander_role"}
SCOPES = {ROOTS[0]: ("none", "none", "no_damage_control"), ROOTS[1]: ("captured_victim", "captured_victim", "intersecting_unselected_hostile"),
          ROOTS[2]: ("none", "none", "no_damage_control"), ROOTS[3]: ("observed_hostiles", "per_victim", "off_ray_hostile")}


def _fail(message):
    raise ValueError("Earned Sans Authority " + message)


def _number(value, low=0, high=2**31):
    try:
        return type(value) in (int, float) and math.isfinite(value) and low <= value <= high
    except OverflowError:
        return False


def _uuid(value):
    try:
        if type(value) is not str or str(UUID(value)) != value or UUID(value).int == 0:
            _fail("requires canonical nonzero native identities.")
    except (ValueError, AttributeError, TypeError):
        _fail("requires canonical nonzero native identities.")
    return value


def _qualification(data, god):
    expected = {"setup": "synthetic_prior_mastery_and_room_witnesses", "progression_playthrough": False,
                "native_soul_warden_selected": True, "real_fragment_consumed": True, "authority_claimed": True,
                "god_observations": "synthetic_outcomes_on_ordinary_server_ticks", "god_observation_count": 19 if god else 0,
                "god_quest_claimed": god, "ascension_claimed": god}
    if type(data) is not dict or data.keys() != expected.keys() or any(type(data[k]) is not type(v) or data[k] != v for k, v in expected.items()):
        _fail("must disclose its actual native transactions and synthetic prerequisite scope.")


def _native_claims(data):
    numbers = {"limit_before", "limit_after_claim", "limit_after_cleanup", "count_before", "count_after_claim", "count_after_cleanup"}
    flags = {"caster_claim_created", "caster_claim_released", "other_soul_warden_claims_preserved", "observer_claims_preserved"}
    if type(data) is not dict or set(data) != numbers | flags | {"key"} or data["key"] != "vessel:huntersgates:soul_warden":
        _fail("requires the actual native Soul Warden capacity and owner accounting.")
    for key in numbers:
        if type(data[key]) is not int or not -(2**31) <= data[key] < 2**31 or key.startswith("count_") and data[key] < 0:
            _fail("native claim measurements must be actual bounded integers.")
    if any(data[key] is not True for key in flags):
        _fail("native claim cleanup changed another owner or omitted the caster's actual claim.")
    limit, before, after = data["limit_before"], data["count_before"], data["count_after_claim"]
    if data["limit_after_claim"] != limit or data["limit_after_cleanup"] != limit:
        _fail("must preserve the native provider's claim capacity.")
    if after != before + 1 or data["count_after_cleanup"] != before or limit > 0 and after > limit:
        _fail("must add and release exactly one native claim within existing capacity.")


def _off_ray_control(data, age):
    fields = {"geometry", "collision_margin", "observed_source_ticks", "firing_ticks", "beam_segments_checked", "hostile_observed", "intersections"}
    if type(data) is not dict or set(data) != fields or data["geometry"] != "server_published_native_rays_with_collision_margin":
        _fail("Armageddon requires actual off-ray hostile geometry, not victim exclusivity.")
    if not _number(data["collision_margin"]) or data["collision_margin"] != .125 or data["hostile_observed"] is not True:
        _fail("Armageddon's control must remain an observed hostile outside conservative native ray bounds.")
    for key in ("observed_source_ticks", "firing_ticks", "beam_segments_checked", "intersections"):
        if type(data[key]) is not int:
            _fail("off-ray observations must count actual native source ticks and segments.")
    if data["observed_source_ticks"] != age or not 0 < data["firing_ticks"] <= age or not data["firing_ticks"] <= data["beam_segments_checked"] <= 48 * 3 * age or data["intersections"] != 0:
        _fail("off-ray evidence omitted native source ticks, firing segments or a real intersection.")


def _final_target_control(data):
    fields = {"geometry", "placement", "eligible_hostile", "captured_target_unchanged", "shared_intersections"}
    if type(data) is not dict or set(data) != fields or data["geometry"] != "server_published_firing_bone_overlap" or data["placement"] != "after_native_target_capture":
        _fail("Final Judgment needs an intersecting hostile introduced after actual target capture.")
    if data["eligible_hostile"] is not True or data["captured_target_unchanged"] is not True or type(data["shared_intersections"]) is not int or not 1 <= data["shared_intersections"] <= 12 * 400:
        _fail("Final Judgment must observe both distinct hostile bodies inside actual firing geometry while preserving the captured victim.")


def _command_motion(data, phase, owner, previous_generation):
    fields = {"actor", "gesture", "renderer", "source", "generation", "elapsed_ticks", "arm_rotation", "other_parts_untouched",
              "hand_matrix", "root_matrix", "right_thigh_matrix", "owner_uuid", "arm", "selected_hand_joint",
              "draw_frame", "current_cast_frame", "fixture_scope", "motion"}
    if type(data) is not dict or set(data) != fields:
        _fail("directional commands require the complete actual caster draw and motion receipt.")
    side = "LEFT" if phase == "command_left" else "RIGHT"
    expected = "JUDGMENT_" + phase.removeprefix("command_").upper()
    if (data["actor"] != "paid_authority_owner" or data["owner_uuid"] != owner or data["gesture"] != expected
            or data["source"] != ROOTS[1] or data["renderer"] != "epicfight_native" or data["arm"] != side
            or data["selected_hand_joint"] != ("Hand_L" if side == "LEFT" else "Hand_R")
            or data["other_parts_untouched"] is not True
            or data["fixture_scope"] != "fully_resistant_target_caster_pose_only"):
        _fail("command draw substituted its paid caster, direction, native renderer, selected hand or fixture scope.")
    generation = data["generation"]
    if type(generation) is not int or not previous_generation < generation < 2**63:
        _fail("each directional command needs a fresh monotonically increasing native cue generation.")
    if type(data["draw_frame"]) is not int or data["draw_frame"] < 1 or type(data["current_cast_frame"]) is not int or data["draw_frame"] != data["current_cast_frame"]:
        _fail("command pose was not drawn in the current captured frame.")
    if not _number(data["elapsed_ticks"], 5.59, 9) or data["elapsed_ticks"] >= 9:
        _fail("command capture must observe the directional pose after its shared ready pose and before expiry.")
    rotation = data["arm_rotation"]
    if not isinstance(rotation, list) or len(rotation) != 3 or any(not _number(v, -1.6, 1.6) for v in rotation) or abs(rotation[0]) <= .1:
        _fail("command pose needs finite actual selected-arm rotation.")
    if (phase == "command_left" and rotation[1] <= .2 or phase == "command_right" and rotation[1] >= -.2
            or phase == "command_up" and rotation[0] >= -.7 or phase == "command_down" and rotation[0] <= -.3):
        _fail("command capture still shows a ready pose or the wrong directional arm pose.")
    for key in ("hand_matrix", "root_matrix", "right_thigh_matrix"):
        matrix = data[key]
        if not isinstance(matrix, list) or len(matrix) != 16 or any(not _number(v, -(2**20), 2**20) for v in matrix) or abs(matrix[15] - 1) > .001:
            _fail("command capture lacks the actual finite native hand/root/leg draw matrices.")
    motion = data["motion"]
    if type(motion) is not dict or set(motion) != {"generation", "frames", "maximum_hand_change", "maximum_root_change", "maximum_thigh_change"}:
        _fail("command capture lacks observed motion across native render frames.")
    if type(motion["generation"]) is not int or motion["generation"] != generation or type(motion["frames"]) is not int or not 2 <= motion["frames"] < 2**31:
        _fail("command motion belongs to a different cue or lacks multiple actual drawn frames.")
    if not _number(motion["maximum_hand_change"], 0, 2**20) or motion["maximum_hand_change"] <= .02:
        _fail("command hand did not move meaningfully across actual native frames.")
    for key in ("maximum_root_change", "maximum_thigh_change"):
        if not _number(motion[key], 0, .001) or motion[key] >= .001:
            _fail("directional caster feedback changed the standing native root or leg pose.")
    return generation


def verify_sans_authority(result):
    """Required full-client positive proof; returns its independently owned receipts."""
    data = result.get("sans_authority_positive")
    if type(data) is not dict or type(data.get("schema")) is not int or data["schema"] != 1 or data.get("failure") != "":
        _fail("positive receipt is absent, failed or malformed.")
    owner, observer = _uuid(data.get("owner_uuid")), _uuid(data.get("observer_uuid"))
    if owner == observer:
        _fail("positive owner must be separate from the unqualified client observer.")
    for flag in ("owner_removed", "client_sources_removed", "observer_native_state_preserved", "terrain_restored",
                 "client_owner_profile_seen", "owner_player_info_removed", "observer_player_info_preserved"):
        if data.get(flag) is not True:
            _fail("is missing actual cleanup or native observer preservation: " + flag)
    _qualification(data.get("qualification_fixture"), True)
    _native_claims(data.get("native_claim_accounting"))
    receipts = data.get("receipts")
    if type(receipts) is not dict or set(receipts) != set(ROOTS):
        _fail("must contain exactly four actual paid roots.")
    source_ids = set()
    for root, receipt in receipts.items():
        if type(receipt) is not dict or not OPENING.issubset(receipt):
            _fail("native admission receipt is incomplete: " + root)
        source = _uuid(receipt["source_uuid"])
        if source in source_ids or receipt["owner_uuid"] != owner:
            _fail("reused or substituted the actual paid source owner.")
        source_ids.add(source)
        target, bystander = _uuid(receipt["target_uuid"]), _uuid(receipt["bystander_uuid"])
        if len({source, owner, observer, target, bystander}) != 5:
            _fail("target or bystander identity is not independent.")
        for flag in ("native_owner_qualified", "source_owned", "native_survival", "cleanup_verified", "source_removed", "cooldown_retained"):
            if receipt.get(flag) is not True:
                _fail("lacks a real qualified, funded and retired source: " + root)
        if receipt["free_cast"] is not False or receipt["god_qualified"] is not (root == ROOTS[3]):
            _fail("used free admission or the wrong actual earned stage.")
        if tuple(receipt[key] for key in ("target_scope", "damage_budget_scope", "bystander_role")) != SCOPES[root]:
            _fail("must distinguish Final Judgment's captured victim from Armageddon's observed hostiles and per-victim budget.")
        if type(receipt["native_commits"]) is not int or receipt["native_commits"] != 1:
            _fail("must have exactly one original native opening commit.")
        maximum = receipt["maximum_mana"]
        for field in ("mana_before", "mana_after_opening", "maximum_mana", "opening_paid", "upkeep_paid", "mana_after_cleanup", "damage", "damage_budget", "bystander_damage"):
            if not _number(receipt.get(field)):
                _fail("contains an invalid finite measurement: " + field)
        percent = .10 if root == ROOTS[2] else .30
        price = math.ceil(maximum * percent)
        cooldown = 900 if root == ROOTS[2] else 1800 if root == ROOTS[0] else 2400
        if maximum <= 0 or receipt["mana_before"] != maximum or receipt["opening_paid"] != price or receipt["mana_after_opening"] != maximum - price:
            _fail("opening payment differs from its original native percentage.")
        if type(receipt["cooldown_ticks"]) is not int or receipt["cooldown_ticks"] != cooldown:
            _fail("changed the original native root cooldown.")
        age, bills = receipt.get("source_age_at_close"), receipt.get("upkeep_bills")
        if type(age) is not int or type(bills) is not int or not 1 <= age <= 400:
            _fail("requires the actually observed bounded lifetime and upkeep count.")
        expected_bills = age // 20 if root == ROOTS[2] else 12 if root == ROOTS[3] else 0
        if bills != expected_bills or root == ROOTS[0] and not 20 <= age < 220 or root == ROOTS[1] and age < 240 or root == ROOTS[3] and age < 261:
            _fail("ended before the observed active/finite source behavior.")
        upkeep = bills * math.ceil(maximum * (.02 if root == ROOTS[3] else .01))
        if receipt["upkeep_paid"] != upkeep or receipt["mana_after_cleanup"] != maximum - price - upkeep:
            _fail("cleanup changed a paid opening or upkeep bill.")
        if root == ROOTS[1]:
            _final_target_control(receipt.get("final_target_control"))
        elif "final_target_control" in receipt:
            _fail("substituted Final Judgment's captured-victim control for another root.")
        if root == ROOTS[3]:
            _off_ray_control(receipt.get("off_ray_control"), age)
            if receipt["bystander_damage"] != 0:
                _fail("damaged the hostile control shown outside Armageddon's firing rays.")
        elif receipt["bystander_damage"] != 0:
            _fail("damaged an unselected control outside its admitted damage scope.")
        elif "off_ray_control" in receipt:
            _fail("substituted Armageddon's ray control for another root's admitted scope.")
        damage = receipt["damage"]
        if root in (ROOTS[1], ROOTS[3]):
            if not 0 < damage <= receipt["damage_budget"] + .05:
                _fail("did not prove finite actual target damage.")
        elif damage != 0:
            _fail("a field or aperture invented automatic damage.")
    previous_frame = 0
    previous_command_generation = 0
    hashes = set()
    for name, (root, phase) in CAPTURES.items():
        frame = result.get("screenshots", {}).get(name, {})
        details = frame.get("family_phase", {})
        number, digest = frame.get("world_frame"), frame.get("sha256")
        if frame.get("source_ability") != root or frame.get("filename") != name + ".png" or frame.get("construct_kind") != -1:
            _fail("frame source differs from the native paid root: " + name)
        if type(number) is not int or number <= previous_frame or not isinstance(digest, str) or not re.fullmatch(r"[0-9a-f]{64}", digest) or digest in hashes:
            _fail("requires distinct ordered actual framebuffers.")
        previous_frame = number
        hashes.add(digest)
        if details.get("ability") != root or details.get("phase") != phase or details.get("owner_uuid") != owner or details.get("source_uuid") != receipts[root]["source_uuid"]:
            _fail("frame is not bound to its exact paid owner and source.")
        opening = details.get("native_paid_receipt")
        if type(opening) is not dict or set(opening) != OPENING or any(type(opening[k]) is not type(receipts[root][k]) or opening[k] != receipts[root][k] for k in OPENING):
            _fail("frame substituted or omitted its original native admission receipt.")
        _qualification(details.get("qualification_fixture"), root == ROOTS[3])
        geometry = details.get("geometry", {})
        if geometry.get("render_admitted") is not True:
            _fail("frame did not observe funded production geometry.")
        controller = "SansSpatialFieldController" if root == ROOTS[0] else "SansCorridorController" if root == ROOTS[2] else "SansGasterController"
        if geometry.get("entity_class") != "com.huntersandgates.families.sans." + controller:
            _fail("frame substituted a test renderer or another controller type.")
        draws = details.get("production_draws", [])
        if root == ROOTS[0]:
            if geometry.get("kind") != "dominion" or geometry.get("radius") != 10 or type(geometry.get("age")) is not int or not 20 <= geometry["age"] < 220 or "sans:absolute_dominion" not in draws:
                _fail("Dominion needs its active native spherical field.")
        elif root == ROOTS[2]:
            ends = geometry.get("endpoints")
            if geometry.get("kind") != "corridor" or not isinstance(ends, list) or len(ends) != 2 or ends[0] == ends[1] or "sans:bounded_corridor_apertures" not in draws:
                _fail("Corridor needs both distinct production apertures.")
            for endpoint in ends:
                for field in ("feet", "normal"):
                    if not isinstance(endpoint.get(field), list) or len(endpoint[field]) != 3 or any(not _number(v, -(2**25), 2**25) for v in endpoint[field]):
                        _fail("Corridor aperture coordinates are not finite native observations.")
                normal = endpoint["normal"]
                if abs(normal[1]) > .00001 or abs(sum(v * v for v in normal) - 1) > .00001:
                    _fail("Corridor aperture lacks its observed unit horizontal orientation.")
            separation = sum((a - b) ** 2 for a, b in zip(ends[0]["feet"], ends[1]["feet"]))
            if not 4 <= separation <= 64**2:
                _fail("Corridor aperture separation is outside its actual Authority bounds.")
        else:
            nodes = geometry.get("nodes")
            command = root == ROOTS[1] and phase in COMMANDS
            if command:
                previous_command_generation = _command_motion(details.get("caster_motion"), phase, owner, previous_command_generation)
                if geometry.get("kind") != "gaster" or geometry.get("owner_uuid") != owner or not isinstance(nodes, list) or len(nodes) > 12:
                    _fail("command frame lost its exact admitted Final Judgment controller.")
            elif geometry.get("kind") != "gaster" or geometry.get("owner_uuid") != owner or not isinstance(nodes, list) or not 1 <= len(nodes) <= 48 or f"sans:paid_gaster_nodes_{len(nodes)}" not in draws:
                _fail("sequence frame lacks actual source-owned production nodes.")
            for node in nodes:
                if any(type(node.get(k)) is not int or node[k] < 0 for k in ("kind", "age", "charge")) or node["kind"] not in (0, 2) or not _number(node.get("length"), 0, 2048) or not _number(node.get("width"), .01, 16):
                    _fail("sequence node is not a bounded native observation.")
            if phase == "bones" and not any(n["kind"] == 0 and n["age"] >= n["charge"] for n in nodes):
                _fail("Final Judgment has no actual firing bone geometry.")
            if phase == "warning" and not any(n["kind"] == 2 and n["age"] < n["charge"] for n in nodes):
                _fail("Armageddon has no drawn paid charge warning.")
            if phase == "firing" and not any(n["kind"] == 2 and n["age"] >= n["charge"] and n["length"] > 0 for n in nodes):
                _fail("sequence has no actual firing beam geometry.")
    return receipts
