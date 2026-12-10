"""Original household/commute rejection controls, not native gameplay evidence."""
from copy import deepcopy
import hashlib
from pathlib import Path
import sys
import unittest
import uuid
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_native_regional_food as proof
from test_native_regional_food import reports


class OriginalNativeFoodHouseholdTests(unittest.TestCase):
    def test_complete_original_household_receipt_control(self):
        fresh, _, _ = reports()
        self.assertEqual(fresh["receiver"], proof.verify_employee_qualification(fresh)["person"])

    def test_placeholder_missing_home_unobserved_walk_unpaid_work_and_relocated_body_are_rejected(self):
        original, _, _ = reports()
        changes = {
            "declared_property": lambda r: r.update(home="regional-acceptance/declared-house/1"),
            "old_declared_scope": lambda r: r["observations"].update(employee_scope="declared_original_citylife_household_and_employment; native_population_generation_not_qualified"),
            "no_walk": lambda r: r["observations"]["original_employee_qualification"].update(travelled=0),
            "relocation": lambda r: r["observations"]["original_employee_qualification"].update(maximum_step=8),
            "no_wage": lambda r: r["observations"]["original_employee_qualification"].update(observed_wage=0),
            "unfunded_arrival": lambda r: r["observations"]["original_employee_qualification"]["samples"][-1].update(funded_current_cycle=False),
            "reversed_samples": lambda r: r["observations"]["original_employee_qualification"]["samples"].reverse(),
            "lost_frames": lambda r: r["observations"]["original_employee_qualification"].update(native_frames=20),
            "foreign_home_chunk": lambda r: r["observations"]["native_home_attempts"][0].update(chunk=[999, 999]),
            "duplicate_home": lambda r: r["observations"]["native_home_attempts"].append(deepcopy(r["observations"]["native_home_attempts"][0])),
            "unqualified_home": lambda r: r["observations"]["native_home_attempts"][0].update(native_observed=False),
            "extra_beds": lambda r: r["observations"].update(declared_native_home_furniture=[{}]*6),
        }
        for name, change in changes.items():
            with self.subTest(name=name):
                altered = deepcopy(original);change(altered)
                with self.assertRaises(ValueError):proof.verify_employee_qualification(altered)

    def test_actual_original_founding_membership_and_successful_wage_owner_are_required(self):
        fresh, _, _ = reports()
        identity = lambda key: str(uuid.UUID(bytes=hashlib.md5(("huntersgates:citylife:"+key).encode()).digest(), version=3))
        household = identity("household:"+fresh["home"]+":0")
        members = [identity("civilian:"+fresh["home"]+":0:"+str(i)) for i in range(2)]
        fresh["receiver"] = members[0]
        fresh["observations"]["original_employee_qualification"].update(person=members[0], household=household)
        native = {"id": fresh["home"], "country": 0, "city": 0, "entrance": (0, 64, 0), "fixtures": []}
        city = {"households": [{"id": household, "home": fresh["home"], "members": members}],
            "civilians": [dict(id=member, household=household, home=fresh["home"], country=0, city=0,
                workplace=fresh["store"], job="CLERK", lastWageCycle=1, lastPaidCycle=1) for member in members],
            "properties": [{"id": fresh[k]} for k in ("origin", "destination_parking", "home", "store")],
            "businesses": [{"facility": fresh["store"], "employees": members, "totalWages": 16}]}
        proof.verify_employee_owners(city, native, fresh, fresh)
        changes = {
            "foreign_property": lambda c: c["properties"].append({"id": "regional-acceptance/declared-house/1"}),
            "duplicate_family": lambda c: c["households"].append(deepcopy(c["households"][0])),
            "missing_member": lambda c: c["civilians"].pop(),
            "replaced_member": lambda c: c["civilians"][0].update(id=str(uuid.UUID(int=123))),
            "foreign_home": lambda c: c["civilians"][0].update(home="regional-acceptance/declared-house/1"),
            "foreign_country": lambda c: c["civilians"][0].update(country=1),
            "missing_employment": lambda c: c["businesses"][0].update(employees=[]),
            "unpaid_attempt": lambda c: c["civilians"][0].pop("lastWageCycle"),
            "older_receipt": lambda c: c["civilians"][0].update(lastWageCycle=0),
            "unowned_wages": lambda c: c["businesses"][0].update(totalWages=0),
        }
        for name, change in changes.items():
            with self.subTest(name=name):
                altered = deepcopy(city);change(altered)
                with self.assertRaises(ValueError):proof.verify_employee_owners(altered, native, fresh, fresh)


if __name__ == "__main__":unittest.main()
