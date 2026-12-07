"""Validate genuine native contacts frames; this does not qualify the full client."""
import hashlib
import struct
from uuid import UUID

from verify_slr_addon_trial import bounded

LOCK = "com.hunterbond.client.PhoneLockScreen"
CONTACTS = "com.hunterbond.client.CallScreen"
STAGES = ("first", "rejoined")
TRUE_FIELDS = (
    "native_has_device", "native_lock_observed", "native_unlock_input", "native_contacts_input",
    "help_list_matches_native_book", "book_contents_unchanged", "progression_unchanged",
    "handset_unchanged", "hg_phone_reopened",
)


def verify_contacts(result, evidence):
    proof = result.get("hunterlife_contacts_ui")
    if (not isinstance(proof, dict) or type(proof.get("schema")) is not int or proof["schema"] != 1
            or proof.get("scope") != "native-owned-handset-contacts-ui"
            or not isinstance(proof.get("stages"), dict) or set(proof["stages"]) != set(STAGES)):
        raise ValueError("Missing complete native HunterLife contacts UI lifecycle")
    screenshots = result.get("screenshots", {})
    diagnostics = result.get("capture_diagnostics", {})
    checks = result.get("checks")
    if (not isinstance(screenshots, dict) or not isinstance(diagnostics, dict)
            or not isinstance(checks, list) or not all(isinstance(s, str) for s in checks)):
        raise ValueError("Missing original contacts frames or execution checks")
    owner = None
    previous_frame = previous_check = -1
    retained = []
    for stage, hand in zip(STAGES, ("MAIN_HAND", "OFF_HAND")):
        data = proof["stages"][stage]
        if (not isinstance(data, dict) or data.get("hand") != hand
                or data.get("lock_screen") != LOCK or data.get("contacts_screen") != CONTACTS
                or any(data.get(key) is not True for key in TRUE_FIELDS)
                or data.get("native_handset_present") is not False):
            raise ValueError("Native contacts require the actual owned HG handset, input and unchanged state")
        try:
            current_owner = str(UUID(data["owner_uuid"]))
        except (KeyError, ValueError, TypeError, AttributeError) as error:
            raise ValueError("Missing canonical native phone owner UUID") from error
        if current_owner != data["owner_uuid"] or owner is not None and current_owner != owner:
            raise ValueError("Native phone owner changed across the actual saved-world rejoin")
        owner = current_owner
        book, contacts = data.get("native_book_contacts"), data.get("native_contacts_count")
        if type(book) is not int or not 0 <= book <= 256 or type(contacts) is not int or contacts != min(32, book):
            raise ValueError("Native contacts differ from the bounded existing contact book")
        expected_names = ("hunterlife_phone_lock_" + stage, "hunterlife_phone_contacts_" + stage)
        if not isinstance(data.get("captures"), dict) or set(data["captures"]) != set(expected_names):
            raise ValueError("Both original native phone page captures are required per stage")
        required_checks = (
            "snapshot real HunterLife phone owner " + stage,
            "open native HunterLife contacts from actual HG action " + stage,
            "observe original native HunterLife response and lock " + stage,
            expected_names[0] + " native screen captured",
            "unlock actual HunterLife phone through its native widget " + stage,
            "select actual HunterLife contacts navigation " + stage,
            expected_names[1] + " native screen captured",
            "native contacts leave owner book hands and progression unchanged " + stage,
            "close actual native HunterLife contacts " + stage,
            "normal registered handset use returns from HunterLife " + stage,
            "verify native contacts round trip " + stage,
        )
        for check in required_checks:
            if checks.count(check) != 1 or checks.index(check) <= previous_check:
                raise ValueError("Missing, duplicate or out-of-order actual native phone action")
            previous_check = checks.index(check)
        for name, page, screen in zip(expected_names, ("LOCK", "CONTACTS"), (LOCK, CONTACTS)):
            frame = screenshots.get(name)
            diagnostic = diagnostics.get(name)
            if (not isinstance(frame, dict) or frame.get("filename") != name + ".png"
                    or frame.get("screen") != "hunterlife_phone" or frame.get("screen_class") != screen
                    or frame.get("stage") != stage or frame.get("page") != page
                    or frame.get("non_pausing") is not True
                    or frame.get("help_list_matches_native_book") is not True
                    or type(frame.get("construct_kind")) is not int or frame["construct_kind"] != -2
                    or not isinstance(diagnostic, dict) or diagnostic.get("captured") is not True
                    or type(diagnostic.get("construct_kind")) is not int or diagnostic["construct_kind"] != -2
                    or type(frame.get("native_contacts_count")) is not int
                    or frame["native_contacts_count"] != contacts):
                raise ValueError("Capture is not the actual observed native contacts page")
            fields = ("render_frame", "world_frame", "native_screen_instance")
            binding = data["captures"][name]
            if (any(type(frame.get(key)) is not int or frame[key] < 0 for key in fields)
                    or frame["render_frame"] <= previous_frame or frame["world_frame"] == 0
                    or frame["native_screen_instance"] > 0xffffffff
                    or not isinstance(binding, dict) or set(binding) != set(fields)
                    or any(type(binding[key]) is not int for key in fields)
                    or binding != {key: frame[key] for key in fields}
                    or any(type(frame.get(key)) is not int or frame[key] < 1 for key in ("gui_width", "gui_height"))):
                raise ValueError("Native contacts evidence is not bound to its original rendered frame")
            previous_frame = frame["render_frame"]
            raw = bounded(evidence / (name + ".png"))
            if (not 1000 <= len(raw) <= 4_000_000 or raw[:8] != b"\x89PNG\r\n\x1a\n"
                    or hashlib.sha256(raw).hexdigest() != frame.get("sha256")):
                raise ValueError("Native contacts PNG differs from its retained original frame")
            width, height = struct.unpack(">II", raw[16:24])
            if ((width, height) != (frame.get("width"), frame.get("height")) or width < 640 or height < 360
                    or type(frame.get("sampled_colors")) is not int or frame["sampled_colors"] <= 32):
                raise ValueError("Native contacts frame fails the original donor framebuffer requirements")
            retained.append(name)
    return {"scope": proof["scope"], "owner_uuid": owner, "stages": list(STAGES),
            "captures": retained, "native_contacts_ui_passed": True,
            "earned_relationship_unlock_playthrough": False}
