import json
from pathlib import Path
import shutil
import sys
import tempfile
import unittest
import zipfile

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/"tools"))
import verify_asset_library as assets
from convert_spirit_mesh import convert


class AssetTests(unittest.TestCase):
    def test_real_library_permissions_hashes_and_notices(self):
        self.assertGreaterEqual(assets.verify(),23)

    def test_destruction_geometry_requires_exact_provenance_and_source_bytes(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            for folder in ("asset-library", "addon/src/main/resources", "visuals/resourcepack"):
                shutil.copytree(ROOT / folder, root / folder)
            self.assertGreaterEqual(assets.verify(root), 36)
            relative = "models/block/disaster_rubble.json"
            source = root / "visuals/resourcepack/assets/huntersgates" / relative
            original = source.read_bytes()
            source.write_text("{}")
            with self.assertRaisesRegex(ValueError, "First-party asset integrity"):
                assets.verify(root)
            source.write_bytes(original)
            # Adding an unrelated model remains a failure, even with valid JSON.
            unrecorded = root / assets.PREFIX / "assets/huntersgates/models/block/unreviewed.json"
            unrecorded.write_bytes(original)
            with self.assertRaisesRegex(ValueError, "Unrecorded asset"):
                assets.verify(root)

    def test_original_art_cannot_authorize_an_unrelated_donor_asset(self):
        with tempfile.TemporaryDirectory() as temp:
            root=Path(temp)
            shutil.copytree(ROOT/"asset-library",root/"asset-library")
            shutil.copytree(ROOT/"addon/src/main/resources",root/"addon/src/main/resources")
            shutil.copytree(ROOT / "visuals/resourcepack", root / "visuals/resourcepack")
            manifest=root/"asset-library/manifest.json"
            data=json.loads(manifest.read_text())
            data["assets"][0]["source"]=assets.ORIGINAL_SOURCE
            data["assets"][0]["license"]="PROJECT-ORIGINAL"
            manifest.write_text(json.dumps(data))
            with self.assertRaisesRegex(ValueError,"Unverified"):assets.verify(root)

    def test_medical_siren_is_original_tracked_vorbis_with_subtitle(self):
        relative = "addon/src/main/resources/assets/huntersgates/sounds/medical/ambulance_siren.ogg"
        data = (ROOT / relative).read_bytes()
        self.assertTrue(data.startswith(b"OggS"))
        self.assertIn(b"\x01vorbis", data[:128])
        manifest = json.loads((ROOT / "asset-library/manifest.json").read_text())
        records = [entry for entry in manifest["assets"] if entry["path"] == relative]
        self.assertEqual(len(records), 1)
        self.assertEqual(records[0]["license"], "PROJECT-ORIGINAL")
        base = ROOT / "addon/src/main/resources/assets/huntersgates"
        sound = json.loads((base / "sounds.json").read_text())["ambulance_siren"]
        self.assertEqual(sound["sounds"], ["huntersgates:medical/ambulance_siren"])
        self.assertIn(sound["subtitle"], json.loads((base / "lang/en_us.json").read_text()))

    def test_original_device_models_have_distinct_geometry_and_valid_palette_faces(self):
        base = ROOT / "addon/src/main/resources/assets/huntersgates"
        palette = (base / "textures/item/device_palette.png").read_bytes()
        self.assertEqual(palette[:8], b"\x89PNG\r\n\x1a\n")
        self.assertEqual(int.from_bytes(palette[16:20], "big"), 32)
        self.assertEqual(int.from_bytes(palette[20:24], "big"), 32)
        names = ("smartphone", "smartwatch", "hunter_license", "passport", "bank_card",
                 "vehicle_key", "hunter_scanner", "gate_detector")
        geometries = set()
        for name in names:
            model = json.loads((base / "models/item" / (name + ".json")).read_text())
            self.assertEqual(model["textures"]["palette"], "huntersgates:item/device_palette")
            self.assertGreaterEqual(len(model["elements"]), 10)
            self.assertIn("firstperson_lefthand", model["display"])
            self.assertIn("thirdperson_lefthand", model["display"])
            geometries.add(json.dumps(model["elements"], sort_keys=True))
            for part in model["elements"]:
                self.assertTrue(all(0 <= lo < hi <= 16 for lo, hi in zip(part["from"], part["to"])))
                self.assertEqual(set(part["faces"]), {"north","south","east","west","up","down"})
                for face in part["faces"].values():
                    self.assertEqual(face["texture"], "#palette")
                    self.assertTrue(all(0 <= v <= 16 for v in face["uv"]))
        self.assertEqual(len(geometries), len(names))

    def test_combined_localization_requires_both_original_notices(self):
        import hashlib
        relative = "addon/src/main/resources/assets/huntersgates/lang/en_us.json"
        language = json.loads((ROOT / relative).read_text(encoding="utf-8"))
        self.assertEqual(language["key.huntersgates.appearance"], "Open Appearance")
        self.assertEqual(language["item.huntersgates.hunter_license"], "Hunter License")
        self.assertIn("subtitles.huntersgates.gate_warning", language)
        manifest = json.loads((ROOT / "asset-library/manifest.json").read_text(encoding="utf-8"))
        entries = [item for item in manifest["assets"] if item["path"] == relative]
        self.assertEqual(len(entries), 1)
        self.assertEqual(entries[0]["sha256"], hashlib.sha256((ROOT / relative).read_bytes()).hexdigest())
        for name in ("Appearance-Original.txt", "Immersion-Original.txt"):
            with self.subTest(notice=name), tempfile.TemporaryDirectory() as temp:
                root = Path(temp)
                shutil.copytree(ROOT / "asset-library", root / "asset-library")
                shutil.copytree(ROOT / "addon/src/main/resources", root / "addon/src/main/resources")
                shutil.copytree(ROOT / "visuals/resourcepack", root / "visuals/resourcepack")
                packed = root / "addon/src/main/resources/META-INF/licenses" / name
                original = packed.read_bytes()
                packed.unlink()
                with self.assertRaisesRegex(ValueError, "License notice"):
                    assets.verify(root)
                packed.write_bytes(original + b"tampered")
                with self.assertRaisesRegex(ValueError, "License notice"):
                    assets.verify(root)
                packed.write_bytes(original)
                self.assertGreaterEqual(assets.verify(root), 23)

    def test_weapon_meshes_are_reproducible(self):
        for i,name in enumerate(("sword_golden","claymore","sword_2")):
            source=ROOT/"asset-library/sources/quaternius"
            actual=convert((source/(name+".obj")).read_text(),(source/(name+".mtl")).read_text())
            expected=ROOT/f"addon/src/main/resources/assets/huntersgates/meshes/spirit_blade_{i}.json"
            self.assertEqual(actual,expected.read_text())

    def test_modern_original_notice_cannot_authorize_a_donor_file(self):
        with tempfile.TemporaryDirectory() as temp:
            root=Path(temp)
            shutil.copytree(ROOT/"asset-library",root/"asset-library")
            shutil.copytree(ROOT/"addon/src/main/resources",root/"addon/src/main/resources")
            shutil.copytree(ROOT / "visuals/resourcepack", root / "visuals/resourcepack")
            manifest=root/"asset-library/manifest.json"
            data=json.loads(manifest.read_text())
            data["assets"][0]["source"]=assets.MODERN_SOURCE
            data["assets"][0]["license"]="PROJECT-ORIGINAL"
            manifest.write_text(json.dumps(data))
            with self.assertRaisesRegex(ValueError,"Unverified"):assets.verify(root)

    def test_permission_and_integrity_fail_closed(self):
        with tempfile.TemporaryDirectory() as temp:
            root=Path(temp)
            shutil.copytree(ROOT/"asset-library",root/"asset-library")
            shutil.copytree(ROOT/"addon/src/main/resources",root/"addon/src/main/resources")
            shutil.copytree(ROOT / "visuals/resourcepack", root / "visuals/resourcepack")
            manifest=root/"asset-library/manifest.json"
            original=manifest.read_text();data=json.loads(original)
            data["assets"][0]["license_verified"]=False;manifest.write_text(json.dumps(data))
            with self.assertRaisesRegex(ValueError,"Unverified"):assets.verify(root)
            manifest.write_text(original)
            target=root/json.loads(original)["assets"][0]["path"];target.write_text("tampered")
            with self.assertRaisesRegex(ValueError,"integrity"):assets.verify(root)

    def test_phase6_manifest_cannot_authorize_unreviewed_item_model(self):
        with tempfile.TemporaryDirectory() as temp:
            root=Path(temp)
            shutil.copytree(ROOT/"asset-library",root/"asset-library")
            shutil.copytree(ROOT/"addon/src/main/resources",root/"addon/src/main/resources")
            shutil.copytree(ROOT / "visuals/resourcepack", root / "visuals/resourcepack")
            manifest=root/"asset-library/phase6-art.json"
            data=json.loads(manifest.read_text())
            existing=next(row for row in data["generated_definitions"]
                          if row["path"].endswith("/models/item/nightglass_charm.json"))
            target=dict(existing,path=existing["path"].replace("nightglass_charm.json",
                                                               "nightglass_charm_unreviewed.json"))
            shutil.copyfile(root/existing["path"],root/target["path"])
            data["generated_definitions"].append(target)
            manifest.write_text(json.dumps(data))
            with self.assertRaisesRegex(ValueError,"Unsafe or duplicate Phase 6 definition"):
                assets.verify(root)

    def test_original_asset_provenance_and_hash_are_required(self):
        with tempfile.TemporaryDirectory() as temp:
            root=Path(temp)
            shutil.copytree(ROOT/"asset-library",root/"asset-library")
            shutil.copytree(ROOT/"addon/src/main/resources",root/"addon/src/main/resources")
            shutil.copytree(ROOT/"visuals/resourcepack",root/"visuals/resourcepack")
            self.assertGreaterEqual(assets.verify(root),32)
            manifest=root/"asset-library/manifest.json"
            original=json.loads(manifest.read_text())
            record=original["first_party_assets"][0]
            (root/record["source_path"]).write_text("tampered source")
            with self.assertRaisesRegex(ValueError,"First-party asset integrity"):
                assets.verify(root)
            shutil.copyfile(ROOT/record["source_path"],root/record["source_path"])
            record["source_path"]="asset-library/manifest.json"
            manifest.write_text(json.dumps(original))
            with self.assertRaisesRegex(ValueError,"first-party asset path"):
                assets.verify(root)


    def test_osteoforge_translation_is_text_only_and_exactly_scoped(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            key_catalog = root / assets.PHASE6_LANGUAGE_KEYS
            key_catalog.parent.mkdir(parents=True)
            shutil.copyfile(ROOT / assets.PHASE6_LANGUAGE_KEYS, key_catalog)
            shutil.copyfile(ROOT / assets.FOOD_LANGUAGE_KEYS, root / assets.FOOD_LANGUAGE_KEYS)
            shutil.copyfile(ROOT / assets.SANS_RANGED_LANGUAGE_KEYS, root / assets.SANS_RANGED_LANGUAGE_KEYS)
            shutil.copyfile(ROOT / assets.AUTHORITY_LANGUAGE_KEYS, root / assets.AUTHORITY_LANGUAGE_KEYS)
            shutil.copyfile(ROOT / assets.SANS_PRESENTATION_LANGUAGE_KEYS, root / assets.SANS_PRESENTATION_LANGUAGE_KEYS)
            source = ROOT / assets.OSTEOFORGE_LANG
            target = root / assets.OSTEOFORGE_LANG
            target.parent.mkdir(parents=True)
            original = source.read_bytes()
            target.write_bytes(original)
            self.assertEqual(assets.verify_osteoforge_language(root), original)
            for payload in (b'{}', b'[]', b'{"invalid":"key"}',
                            b'{"duplicate":"a","duplicate":"b"}',
                            b'\xff', b'x' * 2049):
                target.write_bytes(payload)
                with self.assertRaises(ValueError):
                    assets.verify_osteoforge_language(root)
            keys = json.loads(original)
            for value in (123, ["text"], " ", "x" * 129, "line\nbreak"):
                wrong = dict(keys)
                wrong[next(iter(wrong))] = value
                target.write_text(json.dumps(wrong), encoding="utf-8")
                with self.assertRaises(ValueError):
                    assets.verify_osteoforge_language(root)


    def test_osteoforge_localization_does_not_exempt_other_lang_files(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            shutil.copytree(ROOT / "asset-library", root / "asset-library")
            shutil.copytree(ROOT / "addon/src/main/resources", root / "addon/src/main/resources")
            shutil.copytree(ROOT / "visuals/resourcepack", root / "visuals/resourcepack")
            self.assertGreaterEqual(assets.verify(root), 32)
            target = root / assets.OSTEOFORGE_LANG
            other = target.with_name("unreviewed.json")
            other.write_bytes(target.read_bytes())
            with self.assertRaisesRegex(ValueError, "Unrecorded asset"):
                assets.verify(root)
            other.unlink()
            # Even valid localization must match the packaged bytes.
            jar = root / "test.jar"
            resource = root / assets.PREFIX
            with zipfile.ZipFile(jar, "w") as archive:
                for file in resource.rglob("*"):
                    if file.is_file():
                        archive.writestr(file.relative_to(resource).as_posix(), file.read_bytes())
            self.assertGreaterEqual(assets.verify(root, jar), 32)
            changed = json.loads(target.read_text(encoding="utf-8"))
            changed[next(iter(changed))] = "Different translation"
            target.write_text(json.dumps(changed), encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "Asset integrity mismatch|Packaged asset/notice differs"):
                assets.verify(root, jar)


    def test_combined_localization_preserves_closed_key_sets_and_native_input_bounds(self):
        original = (ROOT / assets.OSTEOFORGE_LANG).read_bytes()
        values = json.loads(original)
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            target = root / assets.OSTEOFORGE_LANG
            target.parent.mkdir(parents=True)
            standalone = {key: values[key] for key in sorted(assets.OSTEOFORGE_KEYS)}
            native_bytes = (json.dumps(standalone, indent=2) + "\n").encode()
            self.assertLessEqual(len(native_bytes), 2048)
            target.write_bytes(native_bytes)
            self.assertEqual(assets.verify_osteoforge_language(root), native_bytes)
            target.write_bytes(native_bytes + b" " * (2049 - len(native_bytes)))
            with self.assertRaisesRegex(ValueError, "Oversized"):
                assets.verify_osteoforge_language(root)
            extra = dict(standalone, **{"item.huntersgates.argentite_sword": "Argentite Sword"})
            target.write_text(json.dumps(extra))
            with self.assertRaises(ValueError):
                assets.verify_osteoforge_language(root)
            catalog = root / assets.PHASE6_LANGUAGE_KEYS
            catalog.parent.mkdir(parents=True)
            shutil.copyfile(ROOT / assets.PHASE6_LANGUAGE_KEYS, catalog)
            shutil.copyfile(ROOT / assets.FOOD_LANGUAGE_KEYS, root / assets.FOOD_LANGUAGE_KEYS)
            shutil.copyfile(ROOT / assets.SANS_RANGED_LANGUAGE_KEYS, root / assets.SANS_RANGED_LANGUAGE_KEYS)
            shutil.copyfile(ROOT / assets.AUTHORITY_LANGUAGE_KEYS, root / assets.AUTHORITY_LANGUAGE_KEYS)
            shutil.copyfile(ROOT / assets.SANS_PRESENTATION_LANGUAGE_KEYS, root / assets.SANS_PRESENTATION_LANGUAGE_KEYS)
            target.write_bytes(original)
            self.assertEqual(assets.verify_osteoforge_language(root), original)
            phase6_key = next(key for key in json.loads(catalog.read_text())["keys"]
                              if key not in assets.OSTEOFORGE_KEYS)
            bounded = dict(values)
            bounded[phase6_key] = "x" * 256
            bounded_bytes = json.dumps(bounded).encode()
            target.write_bytes(bounded_bytes)
            self.assertEqual(assets.verify_osteoforge_language(root), bounded_bytes)
            bounded[phase6_key] += "x"
            target.write_text(json.dumps(bounded))
            with self.assertRaises(ValueError):
                assets.verify_osteoforge_language(root)
            target.write_bytes(original + b" " * (65537 - len(original)))
            with self.assertRaisesRegex(ValueError, "Oversized"):
                assets.verify_osteoforge_language(root)
            wrong = dict(values, **{"item.huntersgates.unreviewed": "Unreviewed"})
            target.write_text(json.dumps(wrong))
            with self.assertRaises(ValueError):
                assets.verify_osteoforge_language(root)
            declared = json.loads(catalog.read_text())
            declared["keys"].append("item.huntersgates.unreviewed")
            catalog.write_text(json.dumps(declared))
            with self.assertRaisesRegex(ValueError, "key catalog integrity"):
                assets.verify_osteoforge_language(root)


    def test_food_localization_extension_keeps_exact_keys_and_original_bounds(self):
        values = json.loads((ROOT / assets.OSTEOFORGE_LANG).read_bytes())
        food = json.loads((ROOT / assets.FOOD_LANGUAGE_KEYS).read_bytes())
        phase6 = json.loads((ROOT / assets.PHASE6_LANGUAGE_KEYS).read_bytes())
        food_keys = set(food["keys"])
        ranged = json.loads((ROOT / assets.SANS_RANGED_LANGUAGE_KEYS).read_bytes())
        ranged_keys = set(ranged["keys"])
        self.assertEqual(len(ranged_keys), 49)
        self.assertTrue(ranged_keys.isdisjoint(assets.OSTEOFORGE_KEYS | food_keys | set(phase6["keys"])))
        authority_keys = set(json.loads((ROOT / assets.AUTHORITY_LANGUAGE_KEYS).read_bytes())["keys"])
        self.assertEqual(authority_keys, {"item.huntersgates.authority_fragment"})
        self.assertTrue(authority_keys.isdisjoint(assets.OSTEOFORGE_KEYS | food_keys | set(phase6["keys"]) | ranged_keys))
        original_keys = assets.OSTEOFORGE_KEYS | food_keys | set(phase6["keys"]) | ranged_keys | authority_keys
        self.assertEqual(len(original_keys), 696)
        presentation_keys = set(json.loads((ROOT / assets.SANS_PRESENTATION_LANGUAGE_KEYS).read_bytes())["keys"])
        idle = "gui.huntersgates.sans.presentation.auto_hide"
        self.assertEqual(values[idle], "Hide when idle")
        self.assertIn(idle, presentation_keys)
        split_status = {"hud.huntersgates.sans.value.partial_required",
                        "hud.huntersgates.sans.hall_status", "hud.huntersgates.sans.gate_status"}
        self.assertTrue(split_status <= presentation_keys)
        self.assertEqual(len(presentation_keys - {idle} - split_status), 102)
        self.assertEqual(len(presentation_keys), 106)
        self.assertTrue(presentation_keys.isdisjoint(original_keys))
        self.assertEqual(set(values), original_keys | presentation_keys)
        self.assertEqual(len(set(values) - {idle} - split_status), 798)
        self.assertEqual(len(values), 802)
        self.assertTrue(food_keys.isdisjoint(assets.OSTEOFORGE_KEYS))
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            target = root / assets.OSTEOFORGE_LANG
            target.parent.mkdir(parents=True)
            limited = {key: values[key] for key in assets.OSTEOFORGE_KEYS | food_keys}
            original = json.dumps(limited).encode()
            target.write_bytes(original)
            with self.assertRaises(ValueError):
                assets.verify_osteoforge_language(root)
            catalog = root / assets.FOOD_LANGUAGE_KEYS
            catalog.parent.mkdir(parents=True)
            catalog.write_bytes((ROOT / assets.FOOD_LANGUAGE_KEYS).read_bytes())
            self.assertEqual(assets.verify_osteoforge_language(root), original)
            target.write_bytes(original + b" " * (4097 - len(original)))
            with self.assertRaisesRegex(ValueError, "Oversized"):
                assets.verify_osteoforge_language(root)
            key = sorted(food_keys)[0]
            valid = dict(limited, **{key: "x" * 128})
            target.write_text(json.dumps(valid))
            assets.verify_osteoforge_language(root)
            for invalid in (dict(valid, **{key: "x" * 129}),
                            {k: v for k, v in limited.items() if k != key},
                            dict(limited, **{"item.huntersgates.unreviewed_food": "Unreviewed"})):
                target.write_text(json.dumps(invalid))
                with self.assertRaises(ValueError):
                    assets.verify_osteoforge_language(root)
            target.write_bytes(original)
            forged = dict(food, keys=food["keys"] + ["item.huntersgates.unreviewed_food"])
            catalog.write_text(json.dumps(forged))
            with self.assertRaisesRegex(ValueError, "Food localization key catalog integrity"):
                assets.verify_osteoforge_language(root)
            catalog.unlink()
            marker = root / assets.PREFIX / "assets/huntersgates/models/item/hunter_breakfast.json"
            marker.parent.mkdir(parents=True)
            marker.write_bytes((ROOT / assets.PREFIX / "assets/huntersgates/models/item/hunter_breakfast.json").read_bytes())
            target.write_text(json.dumps({key: values[key] for key in assets.OSTEOFORGE_KEYS}))
            with self.assertRaisesRegex(ValueError, "Missing, linked or oversized art"):
                assets.verify_osteoforge_language(root)
