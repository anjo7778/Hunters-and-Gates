"""Synthetic parser inputs only; never a native game or rendered acceptance receipt."""
from copy import deepcopy
from osteoforge_evidence import capture_plan, FORMS, ITEMS, INNATES, PASSIVES
from osteoforge_evidence import WUKONG_VERSION, CHARGED_ANIMATION, CHARGE_REQUEST, TRANSFORM_ORDER


def receipt(provider="JINGUBANG"):
    result = {"screenshots": {}, "family_render_audit": {"sans_osteoforge": [
        "sans:osteoforge_summon", "sans:osteoforge_held_spear", "sans:osteoforge_held_staff",
        "sans:osteoforge_held_eclipse", "sans:osteoforge_eclipse_handle", "sans:osteoforge_morph"]}}
    owner, source = "11111111-1111-1111-1111-111111111111", "22222222-2222-2222-2222-222222222222"
    for i, (name, generation, form, phase) in enumerate(capture_plan(provider)):
        wukong = provider == "JINGUBANG" and form == "STAFF"
        item = "wukong:jingubang" if wukong else ITEMS[form]
        stance = "SMASH" if phase == "held" else "GREATSAGE"
        prefix = "wukong:biped/" + ("greatsage/basic/" if stance == "GREATSAGE" else "")
        native = {"item": item, "innate": "wukong:" + stance.lower() + "_heavy_attack" if wukong else INNATES[form],
                  "passive": "wukong:staff_spin" if wukong else PASSIVES[form], "stance": stance if wukong else "WOM",
                  "style": "wukong:" + stance.lower() + "_style" if wukong else "", "dodge": "wukong:dodge" if wukong else "",
                  "combos": ([prefix + "auto_" + str(n) for n in range(1, 6)] + [prefix + "auto_1_dash", "wukong:biped/jump_attack/jump_light_pre"])
                  if wukong else ["wom:synthetic_protocol_combo"]}
        charged = phase == "charged"
        before = [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, .25, .5, 1, 1]
        after = [1, 0, 0, 0, 0, 2, 0, 0, 0, 0, 1, 0, .375, 1, .5, 1] if charged else before.copy()
        transform = {"scale_enabled": charged, "translation_enabled": charged, "scale": [1, 2 if charged else 1, 1],
                     "translation": [.125, .25, -.5] if charged else [0, 0, 0], "before": before, "after": after,
                     "expected": after.copy(), "original_visual_matches": True, "order": TRANSFORM_ORDER}
        size = (2.427 if wukong else 1) * (.75 if phase == "morph" else 1)
        mesh_matrix = after.copy()
        for column in range(3):
            for row in range(4):
                mesh_matrix[column * 4 + row] *= size
        basis = [size, size * (2 if charged else 1), size]
        low, high = -.8, .65
        span = basis[1] * (high - low)
        mesh = {"matrix": mesh_matrix, "basis": basis, "actor_scale": 1,
                "authored_y": [low, high], "longitudinal_span": span,
                "model_view": [0, 1, 0, 0, -1, 0, 0, 0, 0, 0, 1, 0, .2, -.1, 0, 1],
                "projection": [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1],
                "viewport": [1280, 720], "axis_pixels": [],
                "passes": {"observed": 2, "visible": 1, "hidden": 1, "meaningful": int(span >= 2), "selected": 1}}
        for y in (low, high):
            # Independent quarter-turn camera plus translation, before the identity projection.
            mesh["axis_pixels"].extend(((1.2 - mesh_matrix[5] * y - mesh_matrix[13]) * 640,
                                        (1.1 - mesh_matrix[4] * y - mesh_matrix[12]) * 360))
        draw = {"owner": owner, "source": source, "generation": generation, "context": "THIRD_PERSON_RIGHT_HAND", "frame": 200 + i,
                "renderer": "authenticated_bone_mesh", "component": "osteoforge_morph" if phase == "morph" else "osteoforge_held_" + form.lower(),
                "native_animation": CHARGED_ANIMATION if charged else "epicfight:biped/living/idle", "transform": transform, "mesh": mesh}
        data = {"owner": owner, "source": source, "generation": generation, "form": form, "phase": phase,
                "native_item": item, "staff_provider": provider, "provider_version": WUKONG_VERSION if provider == "JINGUBANG" else "",
                "server_native": dict(deepcopy(native), snapshot_tick=50+i, snapshot_valid=True), "client_native": deepcopy(native), "held_draw": draw}
        if phase == "morph":
            data["to"] = FORMS[generation]
        if phase in {"charged", "after_charge"}:
            data["native_charge"] = {"focus_before": .001, "focus_charged": 4.001, "focus_after": .001,
                                     "server_animation": CHARGED_ANIMATION, "request": CHARGE_REQUEST}
        result["screenshots"][name] = {"family_phase": data, "source_ability": "sans_osteoforge", "world_frame": 100+i, "sha256": f"{i:064x}"}
    return result


def scale_native_parent(draw, factors):
    """Coherently scale this synthetic idle parent's observed and final poses."""
    assert not draw["transform"]["scale_enabled"] and not draw["transform"]["translation_enabled"]
    for key in ("before", "after", "expected"):
        for column, factor in enumerate(factors):
            for row in range(4):
                draw["transform"][key][column * 4 + row] *= factor
    mesh = draw["mesh"]
    for column, factor in enumerate(factors):
        for row in range(4):
            mesh["matrix"][column * 4 + row] *= factor
    mesh["basis"] = [value * factor for value, factor in zip(mesh["basis"], factors)]
    mesh["longitudinal_span"] *= factors[1]
    mesh["passes"]["meaningful"] = int(mesh["longitudinal_span"] >= 2 * mesh["actor_scale"])
    mesh["axis_pixels"] = []
    for y in mesh["authored_y"]:
        # Independent quarter-turn camera plus translation from receipt().
        mesh["axis_pixels"].extend(((1.2-mesh["matrix"][5]*y-mesh["matrix"][13])*640,
                                     (1.1-mesh["matrix"][4]*y-mesh["matrix"][12])*360))
