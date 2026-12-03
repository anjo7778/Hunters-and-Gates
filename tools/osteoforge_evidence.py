"""Independent exact-form acceptance for the authenticated native Osteoforge renderer."""
from uuid import UUID

PREFIX = "probe_sans_osteoforge_"
FORMS = ("SPEAR", "STAFF", "ECLIPSE", "SPEAR")
ITEMS = {"SPEAR": "wom:agony", "STAFF": "wom:netherite_staff", "ECLIPSE": "wom:moonless"}
CAPTURES = tuple(name for generation, form in enumerate(FORMS, 1)
                 for name in ([PREFIX + "held_" + form.lower() + "_" + str(generation)] +
                              ([PREFIX + "morph_" + str(generation)] if generation < 4 else [])))

def verify_osteoforge(result):
    captures = result.get("screenshots", {})
    last_frame = -1
    source = owner = None
    hashes = set()
    for index, name in enumerate(CAPTURES):
        frame = captures.get(name, {})
        data = frame.get("family_phase", {})
        generation = index // 2 + 1
        form = FORMS[generation - 1]
        phase = "held" if index % 2 == 0 else "morph"
        try:
            actual_source = str(UUID(data["source"]))
            actual_owner = str(UUID(data["owner"]))
        except (KeyError, TypeError, ValueError, AttributeError):
            raise ValueError("Osteoforge frame missing actual native source identity")
        if actual_source == actual_owner or UUID(actual_source).int == 0 or UUID(actual_owner).int == 0:
            raise ValueError("Osteoforge frame has invalid identity")
        if source is None:
            source, owner = actual_source, actual_owner
        if (actual_source != source or actual_owner != owner or type(data.get("generation")) is not int
                or data["generation"] != generation or data.get("form") != form or data.get("phase") != phase
                or data.get("native_item") != ITEMS[form] or frame.get("source_ability") != "sans_osteoforge"
                or type(frame.get("world_frame")) is not int or frame["world_frame"] <= last_frame
                or not isinstance(frame.get("sha256"), str) or len(frame["sha256"]) != 64
                or frame["sha256"] in hashes):
            raise ValueError("Osteoforge frame identity, chronology or native form mismatch")
        if phase == "morph" and data.get("to") != FORMS[generation]:
            raise ValueError("Osteoforge morph does not lead to the next real form")
        last_frame = frame["world_frame"]
        hashes.add(frame["sha256"])
    required = {"sans:osteoforge_summon", "sans:osteoforge_held_spear", "sans:osteoforge_held_staff",
                "sans:osteoforge_held_eclipse", "sans:osteoforge_morph"}
    if not required <= set(result.get("family_render_audit", {}).get("sans_osteoforge", [])):
        raise ValueError("Osteoforge original held renderer evidence is incomplete")
