"""Exact paid-source identity, native skill custody and actual bone-render geometry."""
import math
import re
from uuid import UUID

PREFIX = "probe_sans_osteoforge_"
FORMS = ("SPEAR", "STAFF", "ECLIPSE", "SPEAR")
ITEMS = {"SPEAR": "wom:agony", "STAFF": "wom:netherite_staff", "ECLIPSE": "wom:moonless"}
WUKONG_VERSION = "1.0.0-neoforge-staff-port.1"
CHARGED_ANIMATION = "wukong:biped/greatsage/xuli4"
CHARGE_REQUEST = "native stance KeyMapping and original heavy KeyMapping hold/release with native skill request"
TRANSFORM_ORDER = "native scale then translation before display transform"
INNATES = {"SPEAR": "wom:agony_plunge", "STAFF": "wom:charybdis", "ECLIPSE": "wom:lunar_eclipse"}
PASSIVES = {"SPEAR": "", "STAFF": "", "ECLIPSE": "wom:lunar_echo_passive"}


def capture_plan(provider):
    result = []
    for generation, form in enumerate(FORMS, 1):
        result.append((PREFIX + "held_" + form.lower() + "_" + str(generation), generation, form, "held"))
        if generation == 2 and provider == "JINGUBANG":
            result.extend((PREFIX + name, generation, form, phase) for name, phase in
                          (("staff_charged", "charged"), ("staff_after_charge", "after_charge")))
        if generation < 4:
            result.append((PREFIX + "morph_" + str(generation), generation, form, "morph"))
    return tuple(result)


# Full default-pack acceptance includes its bundled original staff provider.
# Both extra PNGs therefore pass the shared real-byte screenshot verification.
CAPTURES = tuple(row[0] for row in capture_plan("JINGUBANG"))


def _require(value, message):
    if not value:
        raise ValueError("Osteoforge " + message)


def _finite(value):
    return type(value) in (int, float) and math.isfinite(value)


def _vector(value, size):
    return type(value) is list and len(value) == size and all(_finite(n) for n in value)


def _close(actual, expected):
    return abs(actual - expected) <= 0.00005 * max(1, abs(actual), abs(expected))


def native_combos(stance):
    prefix = "wukong:biped/" + ("greatsage/basic/" if stance == "GREATSAGE" else "")
    values = [prefix + "auto_" + str(i) for i in range(1, 6)]
    if stance == "PILLAR":
        values.append(prefix + "auto_1")
    return values + [prefix + "auto_1_dash", "wukong:biped/jump_attack/jump_light_pre"]


def _native(data, item, form, provider):
    server, client = data.get("server_native"), data.get("client_native")
    _require(type(server) is dict and type(client) is dict, "missing real server/client native skills")
    keys = {"item", "innate", "passive", "stance", "style", "dodge", "combos"}
    _require(set(client) == keys and all(client[key] == server.get(key) for key in keys)
             and server.get("item") == item and server.get("snapshot_valid") is True
             and type(server.get("snapshot_tick")) is int and server["snapshot_tick"] >= 0,
             "server snapshot and synchronized client native skills disagree")
    if form == "STAFF" and provider == "JINGUBANG":
        stance = server.get("stance")
        _require(stance in {"SMASH", "PILLAR", "THRUST", "GREATSAGE"}
                 and server.get("innate") == "wukong:" + stance.lower() + "_heavy_attack"
                 and server.get("style") == "wukong:" + stance.lower() + "_style"
                 and server.get("passive") == "wukong:staff_spin" and server.get("dodge") == "wukong:dodge"
                 and server.get("combos") == native_combos(stance), "original JinGuBang stance/innate/combo mismatch")
    else:
        combos = server.get("combos")
        _require(server.get("innate") == INNATES[form] and server.get("passive") == PASSIVES[form]
                 and server.get("stance") == "WOM" and server.get("style") == "" and server.get("dodge") == ""
                 and type(combos) is list and 1 <= len(combos) <= 64
                 and all(type(value) is str and re.fullmatch(r"(?:wom|epicfight):[a-z0-9_/.-]+", value) for value in combos),
                 "exact original WoM native form/innate/passive mismatch")


def _mesh(data, draw, form, phase):
    mesh = draw.get("mesh", {})
    _require(type(mesh) is dict and _vector(mesh.get("matrix"), 16)
             and _vector(mesh.get("basis"), 3) and _vector(mesh.get("model_view"), 16) and _vector(mesh.get("projection"), 16)
             and _finite(mesh.get("actor_scale")) and mesh["actor_scale"] > 0
             and _finite(mesh.get("longitudinal_span")) and _vector(mesh.get("authored_y"), 2),
             "missing observed final mesh pose and physical span")
    matrix, scale = mesh["matrix"], mesh["actor_scale"]
    basis = [math.hypot(*(matrix[column * 4 + row] for row in range(3))) for column in range(3)]
    low, high = -.8, .65
    span = basis[1] * (high - low)
    _require(all(_finite(value) and value > 0 for value in basis) and _finite(span)
             and all(_close(actual, expected) for actual, expected in zip(mesh["basis"], basis))
             and all(_close(actual, expected) for actual, expected in zip(mesh["authored_y"], (low, high)))
             and _close(mesh["longitudinal_span"], span),
             "final mesh basis or span disagrees with its actual matrix")
    passes = mesh.get("passes", {})
    _require(type(passes) is dict and set(passes) == {"observed", "visible", "hidden", "meaningful", "selected"}
             and all(type(value) is int and 0 <= value <= 256 for value in passes.values())
             and passes["observed"] == passes["visible"] + passes["hidden"]
             and 1 <= passes["selected"] <= passes["observed"]
             and passes["meaningful"] <= passes["visible"], "invalid actual frame draw-pass accounting")
    if data.get("staff_provider") == "JINGUBANG" and form == "STAFF" and phase in {"held", "charged", "after_charge"}:
        _require(span >= 2 * scale and passes["meaningful"] >= 1,
                 "staff capture retained a hidden or visibly undersized mesh")
    viewport, pixels = mesh.get("viewport"), mesh.get("axis_pixels")
    _require(type(viewport) is list and len(viewport) == 2
             and all(type(value) is int and 1 <= value <= 16384 for value in viewport)
             and type(pixels) is list and len(pixels) in {0, 4} and all(_finite(value) for value in pixels),
             "invalid final mesh framebuffer projection")
    model_view, projection, expected_pixels = mesh["model_view"], mesh["projection"], []
    for y in (low, high):
        point = [matrix[4 + row] * y + matrix[12 + row] for row in range(4)]
        point = [sum(model_view[column * 4 + row] * point[column] for column in range(4)) for row in range(4)]
        clip = [sum(projection[column * 4 + row] * point[column] for column in range(4)) for row in range(4)]
        if clip[3] <= 0:
            expected_pixels = []
            break
        expected_pixels.extend(((clip[0] / clip[3] + 1) * viewport[0] / 2,
                                (1 - clip[1] / clip[3]) * viewport[1] / 2))
    _require(len(pixels) == len(expected_pixels)
             and all(_close(actual, expected) for actual, expected in zip(pixels, expected_pixels)),
             "projected staff axis does not follow its observed mesh and camera matrices")


def _draw(data, form, phase, previous):
    draw = data.get("held_draw", {})
    component = "osteoforge_morph" if phase == "morph" else "osteoforge_held_" + form.lower()
    _require(type(draw) is dict and draw.get("owner") == data["owner"] and draw.get("source") == data["source"]
             and type(draw.get("generation")) is int and draw["generation"] == data["generation"]
             and type(draw.get("frame")) is int and draw["frame"] > previous
             and draw.get("context") in {"THIRD_PERSON_LEFT_HAND", "THIRD_PERSON_RIGHT_HAND"}
             and draw.get("renderer") == "authenticated_bone_mesh" and draw.get("component") == component,
             "missing actual authenticated held bone draw in capture frame")
    transform = draw.get("transform", {})
    _require(type(transform) is dict and transform.get("original_visual_matches") is True
             and transform.get("order") == TRANSFORM_ORDER
             and type(transform.get("scale_enabled")) is bool and type(transform.get("translation_enabled")) is bool
             and _vector(transform.get("scale"), 3) and _vector(transform.get("translation"), 3)
             and all(_vector(transform.get(key), 16) for key in ("before", "after", "expected")),
             "missing original native transform or observed pose matrices")
    scale, translation = transform["scale"], transform["translation"]
    _require(all(0 < value <= 64 for value in scale) and all(abs(value) <= 64 for value in translation),
             "unbounded native staff transform")
    if not transform["scale_enabled"]:
        _require(scale == [1, 1, 1], "disabled native scale has nonidentity values")
    if not transform["translation_enabled"]:
        _require(translation == [0, 0, 0], "disabled native translation has nonzero values")
    before, after = transform["before"], transform["after"]
    # JOML matrices are column-major. Reconstruct the original provider order
    # independently, so a no-op observer or a dropped scale cannot pass.
    expected = before.copy()
    for column in range(3):
        for row in range(4):
            expected[column * 4 + row] *= scale[column]
    for row in range(4):
        expected[12 + row] += sum(expected[column * 4 + row] * translation[column] for column in range(3))
    _require(all(_close(a, b) for a, b in zip(after, expected))
             and all(_close(a, b) for a, b in zip(transform["expected"], expected)),
             "actual bone pose dropped or reordered the native staff transform")
    determinant = (before[0] * (before[5] * before[10] - before[9] * before[6])
                   - before[4] * (before[1] * before[10] - before[9] * before[2])
                   + before[8] * (before[1] * before[6] - before[5] * before[2]))
    _require(abs(determinant) > 1e-12, "degenerate observed native hand pose")
    _mesh(data, draw, form, phase)
    if phase == "held":
        # Replay the native parent pose before charge/display/model transforms.
        # The pinned player's .9375 scale is ordinarily visible, while its
        # composite equip_item grows Tool_R from .001 even at base idle.
        parent_basis = [math.hypot(*(before[column * 4 + row] for row in range(3))) for column in range(3)]
        _require(all(value >= .8 * draw["mesh"]["actor_scale"] for value in parent_basis),
                 "held capture retained a small native parent pose")
    if phase == "charged":
        _require(draw.get("native_animation") == CHARGED_ANIMATION and transform["scale_enabled"]
                 and transform["translation_enabled"] and scale[1] > 1.2
                 and any(not _close(a, b) for a, b in zip(before, after)),
                 "paid native charged animation did not enlarge the actual bone mesh")
    elif phase == "after_charge":
        _require(not transform["scale_enabled"] and not transform["translation_enabled"]
                 and draw.get("native_animation") != CHARGED_ANIMATION,
                 "paid staff retained expired native charged geometry")
    return draw["frame"]


def verify_osteoforge(result):
    captures = result.get("screenshots", {})
    initial = captures.get(PREFIX + "held_spear_1", {}).get("family_phase", {})
    provider, version = initial.get("staff_provider"), initial.get("provider_version")
    _require((provider == "JINGUBANG" and version == WUKONG_VERSION) or (provider == "WOM" and version == ""),
             "unknown or unreviewed paid staff provider")
    last_frame = last_draw = -1
    source = owner = None
    hashes = set()
    charge = None
    for name, generation, form, phase in capture_plan(provider):
        frame = captures.get(name, {})
        data = frame.get("family_phase", {})
        try:
            actual_source = str(UUID(data["source"]))
            actual_owner = str(UUID(data["owner"]))
        except (KeyError, TypeError, ValueError, AttributeError) as error:
            raise ValueError("Osteoforge frame missing actual native source identity") from error
        _require(actual_source != actual_owner and UUID(actual_source).int != 0 and UUID(actual_owner).int != 0,
                 "frame has invalid identity")
        if source is None:
            source, owner = actual_source, actual_owner
        item = "wukong:jingubang" if form == "STAFF" and provider == "JINGUBANG" else ITEMS[form]
        _require(actual_source == source and actual_owner == owner and type(data.get("generation")) is int
                 and data["generation"] == generation and data.get("form") == form and data.get("phase") == phase
                 and data.get("staff_provider") == provider and data.get("provider_version") == version
                 and data.get("native_item") == item and frame.get("source_ability") == "sans_osteoforge"
                 and type(frame.get("world_frame")) is int and frame["world_frame"] > last_frame
                 and type(frame.get("sha256")) is str and re.fullmatch(r"[0-9a-f]{64}", frame["sha256"])
                 and frame["sha256"] not in hashes, "frame identity, chronology or immutable native provider mismatch")
        if phase == "morph":
            _require(data.get("to") == FORMS[generation], "morph does not lead to the next real form")
        _native(data, item, form, provider)
        last_draw = _draw(data, form, phase, last_draw)
        if phase in {"charged", "after_charge"}:
            observed = data.get("native_charge", {})
            _require(data["server_native"].get("stance") == "GREATSAGE"
                     and type(observed) is dict and observed.get("server_animation") == CHARGED_ANIMATION
                     and observed.get("request") == CHARGE_REQUEST
                     and all(_finite(observed.get(key)) for key in ("focus_before", "focus_charged", "focus_after"))
                     and 0 <= observed["focus_before"] < observed["focus_charged"] <= 5
                     and observed["focus_charged"] >= 4 and 0 <= observed["focus_after"] < observed["focus_charged"],
                     "paid charged action lacks actual native Focus gain, animation or spend")
            if charge is not None:
                _require(all(observed[key] == charge[key] for key in ("focus_before", "focus_charged", "server_animation", "request")),
                         "paid charged and recovered frames describe different native actions")
            charge = observed
        last_frame = frame["world_frame"]
        hashes.add(frame["sha256"])
    required = {"sans:osteoforge_summon", "sans:osteoforge_held_spear", "sans:osteoforge_held_staff",
                "sans:osteoforge_held_eclipse", "sans:osteoforge_eclipse_handle", "sans:osteoforge_morph"}
    _require(required <= set(result.get("family_render_audit", {}).get("sans_osteoforge", [])),
             "actual held renderer evidence is incomplete")
