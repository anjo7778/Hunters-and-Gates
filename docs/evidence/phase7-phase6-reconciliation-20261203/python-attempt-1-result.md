# First combined Python attempt — captured result tail

This is the final captured result tail, not a complete process log. It records the two failures before the corrected complete passing repeat.

```text
......................................................F............................................................F............................................................................................................................................................................................................................................................
======================================================================
FAIL: test_real_definition_is_complete_and_does_not_bundle_mod_jars (test_pack.PackTests.test_real_definition_is_complete_and_does_not_bundle_mod_jars)
----------------------------------------------------------------------
Traceback (most recent call last):
  File "/tmp/phase7-combined-validation/tests/test_pack.py", line 66, in test_real_definition_is_complete_and_does_not_bundle_mod_jars
    self.assertEqual(result.returncode,0,'Git source inspection failed: '+result.stderr[:2000])
AssertionError: 128 != 0 : Git source inspection failed: fatal: this operation must be run in a work tree


======================================================================
FAIL: test_new_blade_components_have_exact_first_party_resource_records (test_phase6_art.Phase6ArtTests.test_new_blade_components_have_exact_first_party_resource_records)
----------------------------------------------------------------------
Traceback (most recent call last):
  File "/tmp/phase7-combined-validation/tests/test_phase6_art.py", line 47, in test_new_blade_components_have_exact_first_party_resource_records
    self.assert_language_record(ROOT, manifest, prefix+"lang/en_us.json")
  File "/tmp/phase7-combined-validation/tests/test_phase6_art.py", line 56, in assert_language_record
    self.assertEqual(record["source"],"Hunters & Gates original appearance localization")
AssertionError: 'Hunters & Gates original smartphone resources' != 'Hunters & Gates original appearance localization'
- Hunters & Gates original smartphone resources
+ Hunters & Gates original appearance localization


----------------------------------------------------------------------
Ran 861 tests in 111.735s

FAILED (failures=2)
Native dependency transfer interrupted; retry 2/3.
Native dependency transfer interrupted; retry 2/3.
Verified fixture.jar (9180c12463d8aa4bb5ae54837efe76a8cc29db40f8f2d91b52c3af26c0c45757)
Native dependency transfer interrupted; retry 2/3.
Native dependency transfer interrupted; retry 3/3.
Native dependency transfer interrupted; retry 2/3.
Native dependency transfer interrupted; retry 2/3.
Verified and generated native Wukong staff source 8fabccd3e2753907cbb102a8c0d6e84aa150f65c
Verified and generated native Wukong staff source 8fabccd3e2753907cbb102a8c0d6e84aa150f65c
Verified and generated native Wukong staff source 8fabccd3e2753907cbb102a8c0d6e84aa150f65c

```

