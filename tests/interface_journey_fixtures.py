"""Synthetic verifier inputs only: no game execution, captured images or native evidence.

The independent numbers below describe a coherent hypothetical transcript for
validator rejection tests. They must never be published as acceptance evidence.
"""
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_interface_journeys as journeys


def add_interface_journeys(result):
    """Add a deliberately synthetic valid transcript, retaining any test PNG metadata."""
    student = "a1000000-0000-4000-8000-000000000001"
    teacher = "a2000000-0000-4000-8000-000000000002"
    guild = "b1000000-0000-4000-8000-000000000001"
    member = "b2000000-0000-4000-8000-000000000002"
    hidden = "b3000000-0000-4000-8000-000000000003"
    academy = {
        "fixture": "SYNTHETIC UNIT-TEST TRANSCRIPT; NEVER MINECRAFT ACCEPTANCE EVIDENCE",
        "student_uuid": student, "teacher_uuid": teacher,
        "country": 2, "nationality": 0, "residence": 2,
        "historical_civic_before": 40, "historical_civic_after": 41,
        "historical_native_before": 20, "historical_native_after": 21,
        "teacher_noncombat": True, "review_cancelled_without_award": True,
        "position_restored": True, "citizenship_preserved": True, "save_rejoin_verified": True,
        "saved_revision": 6, "rejoined_revision": 6, "rejoined_certificate_count": 3,
        "saved_native_clears": 30, "rejoined_native_clears": 30,
        "saved_civic_clears": 50, "rejoined_civic_clears": 50,
        "courses": [], "certificates": [],
    }
    # Independent expected checkpoints: 1 historical clear, then 1, 3 and 5 new
    # clears. Native and civic totals intentionally differ before the journey.
    for number, name, required, civic_before, civic_after, native_before, native_after, day in (
            (1, "FOUNDATION", 1, 41, 42, 21, 22, 5),
            (2, "ADVANCED", 3, 42, 45, 22, 25, 6),
            (3, "ELITE", 5, 45, 50, 25, 30, 7)):
        academy["courses"].append({
            "course": name, "required": required, "baseline": civic_before,
            "started": day, "awarded": day,
            "enrollment_revision": number * 2 - 1, "enrolled_progress": 0,
            "enrollment_packet": True, "ready_for_exam": True,
            "civic_before": civic_before, "civic_after": civic_after,
            "native_before": native_before, "native_after": native_after,
            "recorded_clears": required, "verified_clears": civic_after,
            "native_after_exam": native_after, "civic_after_exam": civic_after,
            "certificate_count": number, "certificate_revision": number * 2,
            "wallet_before_exam": 10000, "wallet_after_exam": 10000,
            "rank_before_exam": "E", "rank_after_exam": "E",
            "learned_skills_unchanged": True, "exam_packet": True, "no_exam_rewards": True,
        })
        academy["certificates"].append({"course": name, "country": 2, "started": day,
            "awarded": day, "baseline": civic_before, "verified_clears": civic_after})
    result["player_academy"] = academy
    result["guild_administration"] = {
        "fixture": "SYNTHETIC UNIT-TEST TRANSCRIPT; NEVER MINECRAFT ACCEPTANCE EVIDENCE",
        "guild_uuid": guild, "member_uuid": member, "hidden_member_uuid": hidden,
        "owner_before": student, "owner_after": student,
        "grade_before": "MEMBER", "grade_after": "OFFICER", "rejoined_grade": "OFFICER",
        "treasury_before": 25000, "treasury_after": 25000,
        "salary_before": 23, "salary_after": 23,
        "wallet_before": 10000, "wallet_after": 10000,
        "roster_before": 2, "roster_after": 2,
        "rank_before": "E", "rank_after": "E",
        "saved_treasury": 24936, "rejoined_treasury": 24936,
        "review_read_only": True, "cancel_read_only": True, "grade_packet": True,
        "concealed_member_excluded": True, "player_membership_restored": True, "rejoin_membership_restored": True,
        "save_rejoin_verified": True,
        "owner_snapshot_received": True, "grade_snapshot_received": True, "rejoined_snapshot_received": True,
    }
    screenshots = result.setdefault("screenshots", {})
    usable_reader = {"construct_kind": -2, "ready": True, "non_pausing": True,
                     "gui_width": 480, "gui_height": 270}
    # Hardcoded expected frame states are independent of the verifier's maps.
    for number, required, next_required in ((1, 1, 3), (2, 3, 5), (3, 5, 0)):
        for stage, certificates, count, enrolled, progress, needed, can_exam in (
                ("enrolled", False, number - 1, True, 0, required, False),
                ("exam_ready", False, number - 1, True, required, required, True),
                ("earned", True, number, False, 0, next_required, False)):
            screenshots.setdefault(f"society_player_{stage}_{number}", {}).update({
                **usable_reader, "screen": "huntersgates_player_academy",
                "certificates": certificates, "certificate_count": count, "enrolled": enrolled,
                "progress": progress, "required": needed, "can_exam": can_exam, "snapshot_day": 8,
            })
    screenshots.setdefault("society_player_enrolled_compact", {}).update({
        **usable_reader, "screen": "huntersgates_player_academy", "certificates": False,
        "certificate_count": 0, "enrolled": True, "progress": 0, "required": 1,
        "can_exam": False, "snapshot_day": 8, "gui_width": 320, "gui_height": 180,
    })
    screenshots.setdefault("society_player_certificates_rejoined", {}).update({
        **usable_reader, "screen": "huntersgates_player_academy", "certificates": True,
        "certificate_count": 3, "enrolled": False, "progress": 0, "required": 0,
        "can_exam": False, "snapshot_day": 8,
    })
    for name, tab, grade, treasury in (
            ("society_guild_finances", "FINANCES", "MEMBER", 25000),
            ("society_guild_personnel", "PERSONNEL", "MEMBER", 25000),
            ("society_guild_personnel_compact", "PERSONNEL", "MEMBER", 25000),
            ("society_guild_logistics", "LOGISTICS", "MEMBER", 25000),
            ("society_guild_diplomacy", "DIPLOMACY", "MEMBER", 25000),
            ("society_guild_grade_receipt", "PERSONNEL", "OFFICER", 25000),
            ("society_guild_rejoined", "PERSONNEL", "OFFICER", 24936)):
        screenshots.setdefault(name, {}).update({
            **usable_reader, "screen": "huntersgates_guild_administration", "guild_id": guild,
            "tab": tab, "treasury": treasury, "native_roster": 2,
            "member_target": member, "member_grade": grade,
        })
    screenshots["society_guild_personnel_compact"].update({"gui_width": 320, "gui_height": 180})
    screenshots.setdefault("society_guild_grade_review", {}).update({
        "construct_kind": -2, "screen": "huntersgates_society_review", "action": "Assign officer",
    })
    add_ordered_checks(result)
    return result


def add_ordered_checks(result):
    """Use production step names, never production expectations for native data."""
    before_save = journeys.ACADEMY_CHECK_ORDER + journeys.GUILD_CHECK_ORDER
    common_lifecycle = journeys.REJOIN_CHECK_ORDER[:5]
    after_rejoin = journeys.REJOIN_CHECK_ORDER[5:]
    added = set(before_save + after_rejoin)
    existing = [label for label in result.setdefault("checks", []) if label not in added]
    # The full client fixture already orders gate-access save/rejoin observations.
    # Preserve those shared lifecycle steps and insert the new work before save.
    # The isolated metadata fixture starts with no checks, so supplies the same
    # five shared lifecycle observations before the new reconnect assertions.
    if not any(label in existing for label in common_lifecycle):
        existing += common_lifecycle
    save_index = existing.index(common_lifecycle[0])
    result["checks"] = existing[:save_index] + before_save + existing[save_index:] + after_rejoin


def synthetic_interface_result():
    """Return metadata only; this helper neither reads nor invents PNG files."""
    return add_interface_journeys({"checks": [], "screenshots": {}})
