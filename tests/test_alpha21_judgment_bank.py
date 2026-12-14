"""In-memory decoder controls, never saved as a world."""
from copy import deepcopy
from pathlib import Path
import sys
import unittest
import uuid

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_native_parking_commission import NbtTag as T
from verify_alpha21_judgment_bank import check


def fixture():
    def uid(i):
        return str(uuid.UUID(int=i))

    def u(i):
        return T(11, (0, 0, 0, i))

    def record(**kwargs):
        return T(10, dict(schema=T(3, 1), owner=u(1), **kwargs))

    def receipt(i):
        return T(10, dict(attempt=u(i), receipt=u(i+1)))

    def trial(i):
        return record(attempt=u(i), state=T(8, "FAILED_RETURNED" if i in (6, 8) else "RETURNED"),
                      returned=T(10, dict(actor=u(1), **receipt(i).value)))

    def room(index, count, seed):
        roster, defeated = [], []
        for k in range(count):
            body = u(seed + k)
            roster.append(T(10, dict(body=body)))
            fatal = T(10, dict(target=body, damage=T(6, 1.), mana=T(3, 69), event=u(seed + k + 100),
                               ability=T(8, "gaster_blaster"), at=T(4, 42)))
            defeated.append(T(10, dict(body=body, fatal=fatal, death_event=u(seed + k + 200),
                                       died_at=T(4, 42), confirmed_at=T(4, 43))))
        return T(10, dict(room=T(3, index), roster=T(9, roster), defeated=T(9, defeated)))

    def ascension(i):
        v = trial(i)
        v.value.update(completion_identity=u(4), completion_receipt=u(5),
                       kind=T(8, "DIVINE" if i == 12 else "BEYOND_SOVEREIGN"),
                       rooms=T(9, [room(0, 1, 50)] if i == 12 else [room(0, 8, 20), room(1, 3, 30), room(2, 1, 40)] if i == 10 else []))
        if i == 12:
            v.value.update(beyond_attempt=u(10), beyond_return=u(11))
        return v

    result = dict(owner=uid(1), earned_first_job_campaign=False, actual_native_development="DIVINE",
                  matching_independent_native_checkpoints=True, observed_native_mana=100, observed_player_receipts=16,
                  original_paid_defeats=13, original_rooms=4, last_judgment_attempt=uid(2), completion=uid(4),
                  abandoned_attempt=uid(6), unpaid_fatal_failed_attempt=uid(8), beyond_attempt=uid(10),
                  divine_attempt=uid(12))
    payment = dict(owner=uid(1), attempt=uid(12), elapsed=205, level_before=157, level=168, reward=29952,
                   xp_before=1094.75, xp=2446.75, points_before=411, points=444)
    native = {"last_judgment_return": record(**receipt(2).value),
              "judgment_completion": record(parent=u(2), parent_return=u(3), portfolio=u(4), receipt=u(5)),
              "judgment_ascension_returns": record(beyond=receipt(10), divine=receipt(12)),
              "monarch_stage_xp_v1": T(10, {"judgment/"+k: record(xp=T(3, xp), **receipt(i).value)
                  for k, i, xp in (("PARTIAL", 2, 4928), ("COMPLETE", 4, 13312), ("DIVINE", 12, 29952))})}
    stats = T(10, dict(Level=T(6, 168.), Xp=T(6, 2446.75), SkillPoints=T(6, 444.), HunterRank=T(6, 3.)))
    player = {"UUID": u(1), "neoforge:attachments": T(10, {"sololeveling:player_variables": stats}),
              "NeoForgeData": T(10, {"PlayerPersisted": T(10, {"huntersgates:"+k:v for k,v in native.items()})})}
    ledger = dict(last_judgments=T(9, [trial(2)]), judgment_ascensions=T(9, [ascension(i) for i in (6, 8, 10, 12)]),
                  judgment_completions=T(9, [record(parent_attempt=u(2), parent_return=u(3), identity=u(4),
                                                     completion=T(10, dict(receipt=u(5))))]))
    return result, payment, player, ledger


class JudgmentBank(unittest.TestCase):
    def test_stopped_only(self):
        state = fixture()
        original = deepcopy(state)
        answer = check(*state)
        self.assertEqual(original, state)
        self.assertEqual((168, 444, 0), (answer["level"], answer["points"], answer["beyond_reward"]))
        self.assertFalse(answer["campaign_qualified"] or answer["native_reopen_verified"])

    def test_wrong_conversion_or_owner(self):
        for k, v in dict(elapsed=204, reward=59904, level=169, level_before=155, xp_before=0, xp=0,
                         points=447, points_before=408, owner="other", attempt="other").items():
            state = fixture()
            state[1][k] = v
            with self.subTest(key=k), self.assertRaises(ValueError):
                check(*state)

    def test_room_proof(self):
        for mode in ("room", "order", "repeat", "unpaid", "death", "target"):
            state = fixture()
            rooms = state[3]["judgment_ascensions"].value[2].value["rooms"].value
            defeats = rooms[0].value["defeated"].value
            hit = defeats[0].value["fatal"].value
            if mode == "room":
                rooms.pop()
            if mode == "order":
                rooms.reverse()
            if mode == "repeat":
                defeats[1] = defeats[0]
            if mode == "unpaid":
                hit["mana"] = T(3, 0)
            if mode == "death":
                hit["event"] = defeats[0].value["death_event"]
            if mode == "target":
                hit["target"] = defeats[1].value["body"]
            with self.subTest(mode=mode), self.assertRaises(ValueError):
                check(*state)

    def test_parent_loss_and_replay(self):
        for mode in ("duplicate", "extra", "unpaid", "foreign", "broken", "wrong_xp", "stale_bank"):
            state = fixture()
            player = state[2]
            chain = state[3]["judgment_ascensions"].value
            stages = player["NeoForgeData"].value["PlayerPersisted"].value["huntersgates:monarch_stage_xp_v1"].value
            if mode == "duplicate":
                chain[0] = chain[1]
            if mode == "extra":
                stages["judgment/BEYOND"] = stages["judgment/DIVINE"]
            if mode == "unpaid":
                chain[1].value["state"] = T(8, "RETURNED")
            if mode == "foreign":
                chain[2].value["returned"].value["actor"] = chain[1].value["attempt"]
            if mode == "broken":
                chain[3].value["beyond_return"] = chain[1].value["returned"].value["receipt"]
            if mode == "wrong_xp":
                stages["judgment/COMPLETE"].value["xp"] = T(3, 0)
            if mode == "stale_bank":
                player["neoforge:attachments"].value["sololeveling:player_variables"].value["Level"] = T(6, 157.)
            with self.subTest(mode=mode), self.assertRaises(ValueError):
                check(*state)
