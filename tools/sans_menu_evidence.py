"""Strict rendered retirement contract for the removed player Colossus.

The reader requires actual rejected native input, an observed stale packet,
production UI absence, preserved legacy data through a real save/rejoin, and
separate production-rendered hostile Judgment boss coverage. PNG bytes and the
outer source commit are additionally checked by verify_client_smoke.
"""
import math
import re
from uuid import UUID

from family_evidence import RETIRED_ABILITIES, RETIRED_REASON

ID = "sans_gaster_colossus"
PREFIX = "probe_" + ID + "_retired_"
SCREEN_CLASS = "com.huntersandgates.families.sans.client.SansControlScreen"
NATIVE_SELECTION_CLASS = "net.solocraft.client.gui.system.VesselSelectionScreen"
PAGES = {PREFIX + "loadout": "LOADOUT", PREFIX + "refinements": "REFINEMENTS"}
ORIGINAL_CAPTURES = (PREFIX + "world", *PAGES, PREFIX + "hostile_boss")
PREPARATION_CAPTURES = (PREFIX + "native_selection", PREFIX + "trial_preparation", PREFIX + "native_selection_return")
CAPTURES = (*ORIGINAL_CAPTURES, *PREPARATION_CAPTURES)
SETUP = "explicit legacy learned identity, two-slot recovery record and stale native slot; not earned progression"
HOSTILE_SETUP = "explicit prior JOB_CHANGE checkpoint 5 for shared hostile rig coverage; not earned trial completion"
FLAGS = ("native_dispatch_recognized", "migration_changed", "migration_idempotent", "unrelated_slots_preserved",
         "server_command_absent", "client_command_absent", "stale_command_sent", "ordered_owner_menu_received",
         "learned_id_preserved", "save_prepared", "server_player_changed", "integrated_server_changed",
         "save_rejoin_verified", "fixture_restored")
ZEROS = ("committed_casts", "owned_bodies", "owned_anchors", "active_slots", "active_runtime", "active_operations",
         "source_effects", "wire_reply_count", "reopened_owned_bodies", "reopened_owned_anchors", "reopened_retired_slots")
PREPARATION_FLAGS = ("first_preparation_observed", "second_preparation_observed", "same_server_player",
                     "native_selection_pending", "ordinary_screen_free", "return_control_input",
                     "native_selection_returned", "hall_control_input")
PREPARATION_CHECKS = (
    "prepare actual native selection and disclosed hostile checkpoint",
    "choose unearned Soul Warden through actual native screen input",
    "native preparation choice preserves actual job points and certificate",
    "close actual preparation controls for ordinary play",
    "retain original native preparation player clock",
    "ordinary preparation survives a complete native selection reopen interval",
    "retain actual preparation interval and reopen owner controls",
    "return through actual Vessel selection control",
    "native selection return releases only the presentation deferral",
    "choose preparation again through actual native Soul Warden input",
    "second native preparation choice preserves the original pending owner",
    "enter the actual Hall through Job trial pointer input",
    "enter actual hostile Judgment session from disclosed checkpoint fixture",
)
CHECKS = (
    "prepare explicit old Colossus save and reject native compatibility cast",
    "send stale Colossus command and real registered menu packet",
    "actual retired packet arrival preserves native resources and save owners",
    "send ordered valid owner menu after retired input",
    "verify retirement hides only the removed player identity",
    "verify original refinement controls survived retirement",
    "retired cast and menu attempts preserve exact original native state",
    *PREPARATION_CHECKS,
    "leave actual hostile encounter without earning a certificate and restore setup",
    "preserve retired compatibility owners through actual saved world",
    "save and disconnect actual singleplayer session", "world fully disconnected", "reopen saved test world",
    "saved singleplayer rejoins", "verify retired compatibility owners after actual saved world rejoin",
)


def _fail(reason):
    raise ValueError("Colossus retirement " + reason)


def _integer(value, minimum=0, maximum=2**53-1):
    return type(value) is int and minimum <= value <= maximum


def _uuid(value):
    try:
        return isinstance(value, str) and str(UUID(value)) == value
    except (ValueError, AttributeError, TypeError):
        return False


def _hash(value):
    return isinstance(value, str) and re.fullmatch(r"[0-9a-f]{64}", value) is not None


def _ids(value, expected):
    return (isinstance(value, list) and all(isinstance(item, str) for item in value)
            and len(value) == len(expected) and set(value) == expected)


def verify_retired_ability_denials(catalog, result):
    """Return exactly the catalog's retired IDs after complete negative acceptance."""
    abilities = {ability["id"]: ability for ability in catalog["abilities"]}
    required = RETIRED_ABILITIES & abilities.keys()
    denied = result.get("family_retired_ability_denied", {})
    if not isinstance(denied, dict) or set(denied) != required:
        _fail("requires the exact declared retired identity set; omissions and blanket skips are invalid.")
    if not required:
        return set()
    if required != {ID} or abilities[ID].get("family") != "sans":
        _fail("does not recognize another retired family or identity.")
    row = denied[ID]
    if (not isinstance(row, dict) or row.get("reason") != RETIRED_REASON or row.get("setup") != SETUP
            or row.get("source_commit") != result.get("source_commit") or not isinstance(row.get("source_commit"), str)
            or not row["source_commit"]):
        _fail("lacks source-bound actual native compatibility rejection and disclosed setup.")
    if any(row.get(field) is not True for field in FLAGS) or row.get("cooldown_started") is not False:
        _fail("lacks actual refusal, removed controls, unchanged native ownership or real save/rejoin.")
    if any(type(row.get(field)) is not int or row[field] != 0 for field in ZEROS):
        _fail("cannot commit, pay, cool down, create a source/effect, reply with a menu or resume after reopen.")
    before, after = row.get("mana_before"), row.get("mana_after")
    if (any(type(value) not in (int, float) or not math.isfinite(value) or value <= 0 for value in (before, after))
            or before != after):
        _fail("must preserve positive funded native mana exactly.")
    owner, token = row.get("owner_uuid"), row.get("request_token")
    if not _uuid(owner) or not _uuid(token) or owner == token or row.get("saved_owner_uuid") != owner:
        _fail("lost the original native owner or the actual stale request identity.")
    if (type(row.get("request_count")) is not int or row["request_count"] != 1
            or not _integer(row.get("request_tick")) or not _integer(row.get("observed_tick"))
            or not 20 <= row["observed_tick"] - row["request_tick"] <= 1200
            or not _integer(row.get("no_screen_frames"), 3, 20000)):
        _fail("requires one actually decoded stale request, native settling ticks and rendered no-screen frames.")
    for old, new in (("legacy_roster_sha256", "reopened_roster_sha256"),
                     ("legacy_settings_sha256", "reopened_settings_sha256"),
                     ("progression_before_sha256", "progression_after_sha256"),
                     ("inventory_before_sha256", "inventory_after_sha256")):
        if not _hash(row.get(old)) or row.get(new) != row[old]:
            _fail("changed or lost a native/compatibility owner: " + old)
    active_roots = {key for key, ability in abilities.items() if ability.get("family") == "sans" and key not in RETIRED_ABILITIES}
    if not _ids(row.get("visible_root_ids"), active_roots):
        _fail("must preserve every other registered Sans root in the actual owner loadout.")
    for field in ("family_native_casts", "family_gameplay", "family_render_audit", "family_native_qualification_denied"):
        if ID in result.get(field, {}):
            _fail("cannot also claim positive casting/rendering or unrelated native qualification denial.")
    checks = result.get("checks")
    if not isinstance(checks, list) or not set(CHECKS).issubset(checks):
        _fail("lacks the actual packet, production-menu and saved-world lifecycle steps.")
    # The real disconnect/reopen must occur after the legacy owner is prepared.
    lifecycle = CHECKS[-6:]
    if [checks.index(step) for step in lifecycle] != sorted(checks.index(step) for step in lifecycle):
        _fail("save/rejoin steps are not in their real execution order.")
    if [checks.index(step) for step in PREPARATION_CHECKS] != sorted(checks.index(step) for step in PREPARATION_CHECKS):
        _fail("native selection, preparation, ordinary play, return and Hall input are not in their real order.")
    captures = result.get("screenshots", {})
    if not isinstance(captures, dict) or any(name not in captures for name in CAPTURES):
        _fail("requires ordinary no-summon world, retained controls, native preparation route and hostile rig frames.")
    if not _integer(result.get("world_frames"), 1) or not _integer(result.get("rendered_frames"), 1):
        _fail("requires actual bounded native world and UI frame counters.")
    hashes = []
    for name in CAPTURES:
        frame = captures[name]
        if not isinstance(frame, dict) or frame.get("source_ability") != ID or not _hash(frame.get("sha256")):
            _fail("frame is not tied to this source and its framebuffer: " + name)
        if name in ORIGINAL_CAPTURES:
            hashes.append(frame["sha256"])
    if len(set(hashes)) != len(ORIGINAL_CAPTURES):
        _fail("different world, control-page and hostile frames reused one framebuffer.")
    initial_native, preparation, returned_native = (captures[name]["sha256"] for name in PREPARATION_CAPTURES)
    if (len(set((*hashes, initial_native, preparation))) != len(ORIGINAL_CAPTURES) + 2
            or returned_native in (*hashes, preparation)):
        _fail("native selection or preparation reused an unrelated world/control framebuffer.")
    world = captures[PREFIX + "world"]
    phase = world.get("family_phase", {})
    if (type(world.get("construct_kind")) is not int or world["construct_kind"] != -1
            or not _integer(world.get("world_frame"), 1, result.get("world_frames", 0))
            or world.get("screen_class") or phase.get("role") != "retired_player_summon"
            or phase.get("owner_uuid") != owner or phase.get("request_token") != token
            or phase.get("native_request_observed") is not True
            or phase.get("request_tick") != row["request_tick"] or phase.get("observed_tick") != row["observed_tick"]
            or type(phase.get("no_screen_frames")) is not int or phase["no_screen_frames"] != row["no_screen_frames"]
            or type(phase.get("wire_reply_count")) is not int or phase["wire_reply_count"] != 0
            or type(phase.get("active_player_summons")) is not int or phase["active_player_summons"] != 0):
        _fail("ordinary world capture lacks the observed no-menu/no-summon state.")
    render_frames = []
    for name, page in PAGES.items():
        frame = captures[name]; view = frame.get("family_screen", {})
        if (type(frame.get("construct_kind")) is not int or frame["construct_kind"] != -2
                or frame.get("screen_class") != SCREEN_CLASS or frame.get("viewpoint") != "actual production family management screen"
                or not _integer(frame.get("render_frame"), 1, result.get("rendered_frames", 0))
                or view.get("production_page") != page or view.get("native_owner") != owner
                or view.get("ordered_owner_menu_received") is not True or view.get("retired_menu_opened") is not False
                or view.get("retired_ability") != ID or not _ids(view.get("registered_root_ids"), active_roots)):
            _fail("retained page lacks its actual ordered production owner packet or complete active roots.")
        labels = view.get("widget_labels")
        if (not isinstance(labels, list) or not 8 <= len(labels) <= 32
                or any(not isinstance(label, str) or not label or len(label) > 160 or "colossus" in label.lower() for label in labels)
                or not {"Loadout", "Blasters", "Automation", "Refinements", "Appearance", "Progression", "Refresh", "Close"}.issubset(labels)):
            _fail("actual retained controls expose a summon or omit a required page.")
        if page == "REFINEMENTS" and (not any(label.startswith("Armor:") for label in labels)
                or not {"Release refinements", "Orbit volley", "Bone volley", "Legion volley"}.issubset(labels)):
            _fail("removed legitimate personal refinement controls.")
        render_frames.append(frame["render_frame"])
    if render_frames[0] >= render_frames[1]:
        _fail("retained page captures are not distinct ordered rendered frames.")
    boss = row.get("hostile_boss", {}); frame = captures[PREFIX + "hostile_boss"]; phase = frame.get("family_phase", {})
    if (not isinstance(boss, dict) or boss.get("owner_uuid") != owner or not _uuid(boss.get("boss_uuid"))
            or boss["boss_uuid"] in (owner, token) or boss.get("source") != "sans_judgment_trial" or boss.get("setup") != HOSTILE_SETUP
            or boss.get("certificate_earned") is not False
            or any(boss.get(field) is not True for field in ("native_session_live", "boss_survived", "trial_abandoned", "fixture_restored"))
            or not _integer(boss.get("audit_frame"), 1)
            or type(frame.get("construct_kind")) is not int or frame["construct_kind"] != -1
            or not _integer(frame.get("world_frame"), world["world_frame"] + 1, result.get("world_frames", 0))
            or phase.get("role") != "hostile_judgment_boss" or phase.get("native_session_live") is not True
            or phase.get("owner_uuid") != owner or phase.get("boss_uuid") != boss["boss_uuid"]
            or phase.get("render_source") != "sans_judgment_trial" or phase.get("renderer_component") != "sans:colossus_body"
            or phase.get("dimension") != "huntersgates:judgment_hall" or type(phase.get("seeded_checkpoint")) is not int or phase["seeded_checkpoint"] != 5
            or phase.get("certificate_earned") is not False or phase.get("audit_frame") != boss["audit_frame"]
            or "sans:colossus_body" not in result.get("family_render_audit", {}).get("sans_judgment_trial", [])):
        _fail("requires the distinct live hostile Hall boss drawn by its shared production rig, without earning a certificate.")
    _verify_preparation_route(boss.get("preparation_path"), owner, captures, result, render_frames[-1], boss["audit_frame"])
    return set(required)


def _verify_preparation_route(route, owner, captures, result, prior_frame, boss_frame):
    if (not isinstance(route, dict) or route.get("owner_uuid") != owner
            or any(route.get(field) is not True for field in PREPARATION_FLAGS)
            or route.get("native_finished") is not False or route.get("certificate_earned") is not False
            or route.get("choice_input") != "native VesselSelectionScreen mouse input"
            or route.get("hall_entry_input") != "SansControlScreen Job trial mouse input"
            or type(route.get("native_choice_count")) is not int or route["native_choice_count"] != 2):
        _fail("requires original native choice input, usable preparation, explicit return and actual Job trial control input.")
    before, after = route.get("native_points_before"), route.get("native_points_after")
    if (any(type(value) not in (int, float) or not math.isfinite(value) or value <= 0 for value in (before, after))
            or before != after
            or any(type(route.get(key)) not in (int, float) or route[key] != 0 for key in ("native_job_before", "native_job_after"))
            or not _integer(route.get("native_claims_before")) or not _integer(route.get("native_claims_after"))
            or route["native_claims_before"] != route["native_claims_after"]):
        _fail("preparation must preserve actual positive native points, vacant job and original claim count.")
    for stem in ("progression", "trial"):
        before = route.get(stem + "_before_sha256")
        if not _hash(before) or route.get(stem + "_after_sha256") != before:
            _fail("preparation changed native progression or the disclosed prior checkpoint.")
    choices = route.get("native_choice_audit_frames")
    if (not isinstance(choices, list) or len(choices) != 2 or any(not _integer(frame, 1) for frame in choices)
            or not choices[0] < choices[1] < boss_frame
            or type(route.get("native_reopen_interval_ticks")) is not int or route["native_reopen_interval_ticks"] != 40
            or not _integer(route.get("ordinary_player_tick_start")) or not _integer(route.get("ordinary_player_tick_end"))
            or not 40 < route["ordinary_player_tick_end"] - route["ordinary_player_tick_start"] <= 20000
            or not _integer(route.get("ordinary_world_frames"), 3, 20000)
            or not _integer(route.get("ordinary_first_audit_frame"), choices[0] + 1)
            or not _integer(route.get("ordinary_last_audit_frame"), route["ordinary_first_audit_frame"] + route["ordinary_world_frames"] - 1)
            or route["ordinary_last_audit_frame"] >= choices[1]):
        _fail("preparation must retain every ordinary rendered frame through an unchanged native reopen interval between real choices.")
    for index, name in enumerate(PREPARATION_CAPTURES):
        frame = captures[name]; view = frame.get("family_screen", {})
        expected_class = SCREEN_CLASS if index == 1 else NATIVE_SELECTION_CLASS
        if (not isinstance(view, dict) or type(frame.get("construct_kind")) is not int or frame["construct_kind"] != -2
                or frame.get("screen_class") != expected_class or frame.get("viewpoint") != "actual production family management screen"
                or not _integer(frame.get("render_frame"), prior_frame + 1, result.get("rendered_frames", 0))
                or view.get("native_owner") != owner or view.get("certificate_earned") is not False
                or type(view.get("native_choice_count")) is not int or view["native_choice_count"] != (0 if index == 0 else 1)):
            _fail("preparation route lacks distinct ordered actual native/owner-screen frames.")
        prior_frame = frame["render_frame"]
        if index != 1:
            if (view.get("role") != ("initial_native_selection" if index == 0 else "returned_native_selection")
                    or view.get("choice_identity") != "huntersgates:soul_warden" or view.get("choice_type") != "monarch"
                    or view.get("choice_visible") is not True or view.get("choice_active") is not True):
                _fail("preparation must begin and return to the original visible native Soul Warden choice.")
        else:
            labels = view.get("widget_labels")
            if (view.get("role") != "native_selection_preparation" or view.get("production_page") != "PROGRESSION"
                    or not isinstance(labels, list) or not 10 <= len(labels) <= 32
                    or any(not isinstance(label, str) or not label or len(label) > 160 for label in labels)
                    or not {"Job trial", "Vessel selection", "Close", "Progression"}.issubset(labels)):
                _fail("actual preparation controls omit the trial, ordinary close or native selection return route.")
