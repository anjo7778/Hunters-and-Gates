"""Strict acceptance contract for the actual Sans Colossus management screen.

PNG contents and source-commit identity are checked by verify_client_smoke. This
module binds those frames to their observed widgets, received roster snapshots,
native payment receipts, and completed packet-interaction assertions.
"""
import math
import re
from uuid import UUID


PREFIX = "probe_sans_gaster_colossus_menu_"
SCREEN_CLASS = "com.huntersandgates.families.sans.client.ColossusMenuScreen"
PAGES = {
    PREFIX + "roster": "ROSTER",
    PREFIX + "orders": "ORDERS",
    PREFIX + "attacks": "ATTACKS",
    PREFIX + "recovery": "RECOVERY",
    PREFIX + "dormant": "ROSTER",
    PREFIX + "reopened": "RECOVERY",
}
FLAGS = (
    "command_open", "locked_packet_rejected", "dormant_packet_selected",
    "paid_second_source", "selected_hold_packet", "selected_dismiss_packet",
    "no_redirect", "revert_local", "apply_packet", "saved_reopen",
    "stale_settings_rejected", "stale_source_rejected",
    "foreign_token_rejected", "replay_rejected",
)
RESTORED_CHECK = "Colossus menu fixture restored"
TABS = ("Roster", "Orders", "Attacks", "Recovery")
ORDERS = ("Follow", "Guard", "Attack aimed", "Hold", "Ride", "Land", "Dismiss Colossus")
ATTACKS = ("Claw", "Bite", "Tail sweep", "Ground slam", "Gaster beam (4% mana)")
SETTINGS = re.compile(r"1:([01]):([01]):(0|[1-9][0-9]?):(LOW|NORMAL|HIGH):(AUTOMATIC|MANUAL|DISABLED)")
INITIAL_SETTINGS = "1:0:1:25:NORMAL:DISABLED"
APPLIED_SETTINGS = "1:0:0:25:NORMAL:DISABLED"
SAVED_SETTINGS = "1:0:0:26:NORMAL:DISABLED"
# case: (action, accepted, selected slot, active sources, denial prefix)
RESPONSES = {
    "apply": ("SAVE", True, 0, 1, ""),
    "stale_settings": ("SAVE", False, 0, 1, "Settings changed elsewhere."),
    "stale_source": ("HOLD", False, 1, 1, "Selected Colossus changed."),
    "select_first": ("SELECT_1", True, 0, 1, ""),
    "select_dormant": ("SELECT_2", True, 1, 1, ""),
    "locked_slot": ("SELECT_3", False, 1, 1, "That Colossus slot has not been unlocked."),
    "second_ready": ("REFRESH", True, 1, 2, ""),
    "selected_hold": ("HOLD", True, 1, 2, ""),
    "foreign_barrier": ("REFRESH", True, 1, 2, ""),
    "replay": ("FOLLOW", False, 1, 2, "Request refused: REPLAY"),
    "selected_dismiss": ("DISMISS", True, 1, 1, ""),
    "no_redirect": ("HOLD", False, 1, 1, "Displayed Colossus source changed."),
}


def _fail(reason):
    raise ValueError("Colossus menu " + reason)


def _integer(value, minimum, maximum):
    return type(value) is int and minimum <= value <= maximum


def _number(value):
    try:
        return type(value) in (int, float) and math.isfinite(value)
    except OverflowError:
        return False


def _settings(value):
    if not isinstance(value, str) or len(value) > 80:
        _fail("settings must be bounded canonical recovery preferences.")
    parsed = SETTINGS.fullmatch(value)
    if parsed is None or int(parsed[3]) > 90:
        _fail("settings must be bounded canonical recovery preferences.")
    return parsed.groups()


def _widgets(view, page, slots, selected):
    width, height = view.get("gui_width"), view.get("gui_height")
    if not _integer(width, 268, 16384) or not _integer(height, 178, 16384):
        _fail("frame lacks the usable production GUI dimensions.")
    widgets = view.get("widgets")
    if not isinstance(widgets, list) or not 10 <= len(widgets) <= 24:
        _fail("frame lacks bounded actual widget observations.")
    visible = {}
    rectangles = []
    for widget in widgets:
        if not isinstance(widget, dict):
            _fail("widget observation is malformed.")
        label = widget.get("label")
        if (not isinstance(label, str) or not label or len(label) > 160
                or type(widget.get("active")) is not bool or type(widget.get("visible")) is not bool):
            _fail("widget label or availability is malformed.")
        geometry = [widget.get(key) for key in ("x", "y", "width", "height")]
        if any(not _number(value) for value in geometry):
            _fail("widget geometry is not finite.")
        x, y, w, h = geometry
        if widget["visible"]:
            if x < 0 or y < 0 or w <= 0 or h <= 0 or x + w > width or y + h > height:
                _fail("visible widget lies outside the screen.")
            if label in visible:
                _fail("visible widget labels are ambiguous.")
            visible[label] = widget
            for ox, oy, ow, oh in rectangles:
                if max(x, ox) < min(x + w, ox + ow) and max(y, oy) < min(y + h, oy + oh):
                    _fail("visible widget controls overlap.")
            rectangles.append((x, y, w, h))

    expected = {tab: tab.upper() != page for tab in TABS}
    expected.update({"Refresh": True, "Revert": False, "Close": True})
    if page == "ROSTER":
        for slot in slots:
            index = slot["slot"]
            label = ("Selected " if index == selected else "Colossus ") + str(index + 1) + ": " + slot["phase"]
            if slot["health_bps"] >= 0:
                label += " / " + str(math.floor(slot["health_bps"] / 100 + .5)) + "% HP"
            expected[label] = index < view["capacity"] and index != selected
    elif page == "ORDERS":
        expected.update({label: True for label in ORDERS})
    elif page == "ATTACKS":
        expected.update({label: index < 4 for index, label in enumerate(ATTACKS)})
    else:
        repair, rebuild, reserve, priority, beam = _settings(view["draft"])
        expected.update({
            "Auto repair: " + ("ON" if repair == "1" else "OFF"): True,
            "Auto rebuild: " + ("ON" if rebuild == "1" else "OFF"): True,
            "Repair: " + priority: True, "Beam: " + beam: True,
            "Mana reserve: " + reserve + "%": True, "Apply": False,
        })
    if set(visible) != set(expected) or any(visible[label]["active"] is not active for label, active in expected.items()):
        _fail("page controls do not match the observed selection, settings, or ready state.")


def _roster(view, selected):
    if (type(view.get("capacity")) is not int or view["capacity"] != 2
            or type(view.get("selected")) is not int or view["selected"] != selected
            or type(view.get("active")) is not int or view["active"] != 1):
        _fail("frame does not show the two earned slots and exact selected source.")
    slots = view.get("slots")
    if not isinstance(slots, list) or len(slots) != 3:
        _fail("frame must contain three stable slot observations.")
    for index, slot in enumerate(slots):
        if (not isinstance(slot, dict) or type(slot.get("slot")) is not int or slot["slot"] != index
                or not _integer(slot.get("health_bps"), -1, 10000)
                or not isinstance(slot.get("phase"), str) or not 1 <= len(slot["phase"]) <= 64
                or type(slot.get("active")) is not bool or type(slot.get("orders")) is not bool
                or slot["active"] is not (index == 0) or slot["orders"] is not (index == 0)):
            _fail("slot status, health, order readiness, or ordering is invalid.")
        if index == 2:
            if slot["health_bps"] != -1 or slot["phase"] != "Locked":
                _fail("uncertified third slot is not locked and hidden.")
        elif slot["health_bps"] < 0 or slot["orders"] and slot["health_bps"] == 0:
            _fail("earned slot health was not observed.")
    return slots


def _identities(value, description):
    if not isinstance(value, list) or len(value) != 2:
        _fail("acceptance lacks two " + description + ".")
    parsed = []
    for entry in value:
        try:
            if not isinstance(entry, str):
                raise ValueError("UUID must be a string")
            identity = UUID(entry)
            if identity.int == 0 or str(identity) != entry:
                raise ValueError("UUID must be canonical and nonzero")
            parsed.append(identity)
        except (ValueError, TypeError, AttributeError) as error:
            raise ValueError("Colossus menu acceptance contains an invalid " + description + ".") from error
    if len(set(parsed)) != 2:
        _fail("acceptance reuses a " + description + ".")
    return set(parsed)


def _responses(acceptance):
    opened = acceptance.get("command_opens")
    if not _integer(opened, 3, 32) or type(acceptance.get("foreign_reply_count")) is not int or acceptance["foreign_reply_count"] != 0:
        _fail("must observe real command reopen replies and no reply for a foreign token.")
    rows = acceptance.get("responses")
    if not isinstance(rows, list) or not len(RESPONSES) <= len(rows) <= 32:
        _fail("acceptance lacks bounded real request/response observations.")
    seen = set()
    successful = set()
    last_sequence = {}
    for row in rows:
        if not isinstance(row, dict):
            _fail("request/response observation is malformed.")
        case = row.get("case")
        if not isinstance(case, str) or case in seen or case not in set(RESPONSES) | {"fresh_settings", "fresh_source"}:
            _fail("request/response cases must be unique known observations.")
        seen.add(case)
        sequence, session = row.get("request_sequence"), row.get("request_session")
        if (not _integer(sequence, 1, 2**31 - 1) or not _integer(session, 1, opened)
                or type(row.get("response_sequence")) is not int or row["response_sequence"] != sequence
                or type(row.get("response_session")) is not int or row["response_session"] != session
                or type(row.get("success")) is not bool
                or not isinstance(row.get("message"), str) or not 1 <= len(row["message"]) <= 160
                or not _integer(row.get("selected"), 0, 1) or not _integer(row.get("active"), 1, 2)):
            _fail("request and actual response identities or bounded fields do not match.")
        _settings(row.get("encoded"))
        if case in RESPONSES:
            action, success, selected, active, denial = RESPONSES[case]
            if (row.get("action") != action or row["success"] is not success
                    or row["selected"] != selected or row["active"] != active
                    or denial and not row["message"].startswith(denial)):
                _fail("real response does not prove its required action and server outcome: " + case)
            expected_settings = APPLIED_SETTINGS if case == "apply" else SAVED_SETTINGS
            if row["encoded"] != expected_settings:
                _fail("response did not preserve the expected authoritative settings: " + case)
        elif row.get("action") != "REFRESH" or row["success"] is not True:
            _fail("fresh-state barrier must be an accepted actual refresh.")
        identity = (session, sequence)
        if case == "replay":
            if identity not in successful:
                _fail("replay denial does not match a previously accepted request in that session.")
        else:
            if sequence <= last_sequence.get(session, 0):
                _fail("non-replay responses must follow increasing requests within each menu session.")
            last_sequence[session] = sequence
        if row["success"]:
            successful.add(identity)
    if not set(RESPONSES).issubset(seen):
        _fail("acceptance is missing a required packet action or refusal.")
    if [row["case"] for row in rows if row["case"] in RESPONSES] != list(RESPONSES):
        _fail("packet outcomes are not observed in the required scenario order.")


def _received_states(acceptance, views):
    states = acceptance.get("received_states")
    if not isinstance(states, list) or not 3 <= len(states) <= 256:
        _fail("acceptance lacks bounded passive observations of real decoded state packets.")
    opened = acceptance["command_opens"]
    open_sessions = []
    for state in states:
        if (not isinstance(state, dict) or not _integer(state.get("session"), 1, opened)
                or not _integer(state.get("sequence"), 0, 2**31 - 1)
                or type(state.get("open")) is not bool or type(state.get("success")) is not bool
                or not _integer(state.get("selected"), 0, 1) or not _integer(state.get("active"), 1, 2)
                or not isinstance(state.get("message"), str) or not 1 <= len(state["message"]) <= 160):
            _fail("decoded state packet observation has invalid bounded fields.")
        _settings(state.get("encoded"))
        if state["sequence"] == 0:
            if not state["open"] or not state["success"]:
                _fail("command-open observation is not an accepted new session.")
            open_sessions.append(state["session"])
        elif state["open"]:
            _fail("ordinary response cannot substitute for a command-open session.")
    if open_sessions != list(range(1, opened + 1)):
        _fail("command-open replies must identify every distinct session once and in order.")
    for name, view in views.items():
        if not any(state["session"] == view["packet_session"] and state["sequence"] == view["packet_sequence"]
                   and state["success"] and state["selected"] == view["selected"]
                   and state["active"] == view["active"] and state["encoded"] == view["baseline"] for state in states):
            _fail("captured screen is not bound to its actual received server snapshot: " + name)
    if (any(views[PREFIX + suffix]["packet_session"] != 1 for suffix in ("roster", "orders", "attacks", "recovery", "dormant"))
            or views[PREFIX + "reopened"]["packet_session"] != opened):
        _fail("final reopen must use a different command-owned session from the initial screen.")
    for response in acceptance["responses"]:
        if not any(state["session"] == response["response_session"] and state["sequence"] == response["response_sequence"]
                   and not state["open"] and all(state[key] == response[key] for key in ("success", "selected", "active", "encoded", "message"))
                   for state in states):
            _fail("action response is not bound to an actually decoded server packet: " + response["case"])


def verify_colossus_menu(result):
    screenshots = result.get("screenshots")
    if not isinstance(screenshots, dict) or not set(PAGES).issubset(screenshots):
        _fail("acceptance is missing required screen frames.")
    rendered = result.get("rendered_frames")
    if not _integer(rendered, 1, 2**31 - 1):
        _fail("acceptance lacks its actual total rendered frame count.")
    previous_frame = 0
    hashes = set()
    views = {}
    for name, page in PAGES.items():
        frame = screenshots[name]
        if (not isinstance(frame, dict) or frame.get("screen_class") != SCREEN_CLASS
                or type(frame.get("construct_kind")) is not int or frame["construct_kind"] != -2
                or frame.get("source_ability") != "sans_gaster_colossus"
                or frame.get("viewpoint") != "actual production family management screen"):
            _fail("frame did not capture the actual production screen.")
        digest = frame.get("sha256")
        if not isinstance(digest, str) or re.fullmatch(r"[0-9a-f]{64}", digest) is None or digest in hashes:
            _fail("changed pages, selections, and saved settings require distinct framebuffer captures.")
        hashes.add(digest)
        number = frame.get("render_frame")
        if not _integer(number, 1, rendered) or number <= previous_frame:
            _fail("captures are not distinct ordered rendered frames.")
        previous_frame = number
        view = frame.get("family_screen")
        if not isinstance(view, dict) or view.get("page") != page:
            _fail("frame did not capture its required tab.")
        if not _integer(view.get("packet_sequence"), 0, 2**31 - 1):
            _fail("frame lacks an actual bounded server packet sequence.")
        if not _integer(view.get("packet_session"), 1, 32):
            _fail("frame lacks its actual server menu session identity.")
        preferences = _settings(view.get("baseline"))
        _settings(view.get("draft"))
        if view["draft"] != view["baseline"]:
            _fail("capture has unacknowledged or unreverted settings.")
        if preferences[-1] != "DISABLED":
            _fail("fixture must retain its disabled optional beam policy.")
        selected = 1 if name.endswith(("_dormant", "_reopened")) else 0
        slots = _roster(view, selected)
        _widgets(view, page, slots, selected)
        views[name] = view
    final = views[PREFIX + "reopened"]
    acceptance = final.get("acceptance")
    if not isinstance(acceptance, dict) or any(acceptance.get(flag) is not True for flag in FLAGS):
        _fail("acceptance lacks real menu, payment, settings, or denied-request checks.")
    _responses(acceptance)
    _received_states(acceptance, views)
    sources = _identities(acceptance.get("source_uuids"), "paid source identities")
    receipts = _identities(acceptance.get("receipt_ids"), "native payment receipts")
    if sources & receipts:
        _fail("source identities cannot substitute for native payment receipts.")
    maximum = acceptance.get("native_max_mana")
    paid = acceptance.get("paid_amounts")
    if (not _number(maximum) or maximum <= 0 or not isinstance(paid, list) or len(paid) != 2
            or any(not _integer(amount, 1, 2**31 - 1) or amount != math.ceil(maximum * .18) for amount in paid)):
        _fail("each independent source must have an exact native 18% payment receipt.")
    saved, initial = acceptance.get("saved_settings"), acceptance.get("initial_settings")
    _settings(saved)
    _settings(initial)
    if (saved != SAVED_SETTINGS or initial != INITIAL_SETTINGS or saved != final["baseline"]
            or any(views[PREFIX + suffix]["baseline"] != initial
                   for suffix in ("roster", "orders", "attacks", "recovery"))):
        _fail("saved/reopened settings do not match the actual initial and final screens.")
    if not isinstance(result.get("checks"), list) or RESTORED_CHECK not in result["checks"]:
        _fail("acceptance did not restore its disposable fixture.")
