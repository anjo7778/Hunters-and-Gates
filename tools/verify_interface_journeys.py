"""Cross-check rendered academy/guild workflows against measured native state.

The caller verifies current-source attribution and every PNG's bytes. These
checks additionally reject empty-only readers, invented rewards, stale receipts
and a save/rejoin claim that does not retain the actual native identities.
"""
from uuid import UUID


COURSES = (("FOUNDATION", 1), ("ADVANCED", 3), ("ELITE", 5))
ACADEMY_FRAMES = {f"society_player_{stage}_{index}": (stage, index)
                  for index in range(1, 4) for stage in ("enrolled", "exam_ready", "earned")}
ACADEMY_FRAMES["society_player_certificates_rejoined"] = ("earned", 3)
ACADEMY_FRAMES["society_player_enrolled_compact"] = ("enrolled", 1)
GUILD_FRAMES = {f"society_guild_{tab.lower()}": tab
                for tab in ("FINANCES", "PERSONNEL", "LOGISTICS", "DIPLOMACY")}
GUILD_FRAMES.update({"society_guild_grade_receipt": "PERSONNEL", "society_guild_rejoined": "PERSONNEL"})
GUILD_FRAMES["society_guild_personnel_compact"] = "PERSONNEL"
INTERFACE_FRAMES = set(ACADEMY_FRAMES) | set(GUILD_FRAMES) | {"society_guild_grade_review"}
ACADEMY_CHECK_ORDER = ["prepare actual local personal academy examiner"]
for index in range(1, 4):
    ACADEMY_CHECK_ORDER += [f"review actual personal academy enrollment {index}",
                          f"confirm personal academy enrollment {index}",
                          f"personal academy enrollment uses current native checkpoint {index}",
                          f"society_player_enrolled_{index} native screen captured",
                          f"record actual new native clears for academy course {index}",
                          f"society_player_exam_ready_{index} native screen captured"]
    if index == 1:
        ACADEMY_CHECK_ORDER += ["review first earned academy examination without submitting",
                               "cancel first earned academy examination review", "cancelled academy review awards nothing"]
    ACADEMY_CHECK_ORDER += [f"review earned personal academy examination {index}",
                          f"confirm earned personal academy examination {index}",
                          f"personal academy exam records one certificate without native rewards {index}",
                          f"society_player_earned_{index} native screen captured"]
ACADEMY_CHECK_ORDER += ["restore academy travel without rewriting citizenship"]
GUILD_CHECK_ORDER = ["prepare actual native guild administration fixture",
                     "society_guild_finances native screen captured", "society_guild_logistics native screen captured",
                     "society_guild_diplomacy native screen captured", "society_guild_personnel native screen captured",
                     "review exact native guild officer assignment", "guild grade review conserves native state",
                     "society_guild_grade_review native screen captured", "dismiss native guild officer assignment",
                     "cancelled guild grade review conserves native state", "reopen exact native guild officer assignment",
                     "confirm native guild officer assignment", "guild officer packet changes only administrative grade",
                     "society_guild_grade_receipt native screen captured",
                     "restore original player membership after guild administration"]
REJOIN_CHECK_ORDER = ["save native progress before reconnect", "save and disconnect actual singleplayer session",
                      "world fully disconnected", "reopen saved test world", "saved singleplayer rejoins",
                      "native guild administration survives actual reconnect",
                      "earned personal academy certificates survive actual reconnect",
                      "verify three earned academy certificates after rejoin",
                      "society_player_certificates_rejoined native screen captured",
                      "reopen persisted native guild owner account", "society_guild_rejoined native screen captured",
                      "restore original membership after rejoined guild read"]


def require(condition, message):
    if not condition:
        raise ValueError("Interface journey: " + message)


def integer(value, minimum=0):
    return type(value) is int and value >= minimum


def identity(value):
    try:
        parsed = UUID(value) if type(value) is str else None
    except (ValueError, TypeError, AttributeError):
        return False
    return parsed is not None and parsed.int != 0 and str(parsed) == value


def flags(record, names, context):
    require(all(record.get(name) is True for name in names), context + " lacks completed native observations")


def same_amount(record, before, after, context):
    require(integer(record.get(before)) and type(record.get(after)) is int
            and record[before] == record[after], context + " changed " + before)


def reader(frame, screen, context):
    require(type(frame) is dict and frame.get("screen") == screen and frame.get("construct_kind") == -2
            and frame.get("ready") is True and frame.get("non_pausing") is True
            and all(integer(frame.get(key), 1) for key in ("gui_width", "gui_height")),
            context + " is missing its actual usable non-pausing screen")
    if context.endswith("_compact"):
        require((frame["gui_width"], frame["gui_height"]) == (320, 180), context + " did not exercise the compact viewport")


def verify_academy(record, screenshots):
    require(type(record) is dict, "academy native observations are missing")
    flags(record, ("teacher_noncombat", "review_cancelled_without_award", "position_restored",
                   "citizenship_preserved", "save_rejoin_verified"), "academy")
    require(identity(record.get("student_uuid")) and identity(record.get("teacher_uuid"))
            and record["student_uuid"] != record["teacher_uuid"], "academy needs distinct actual student and instructor")
    require(all(integer(record.get(key)) for key in ("country", "nationality", "residence"))
            and record["country"] == record["residence"], "academy changed the existing licensed residence")
    for counter in ("civic", "native"):
        before, after = (record.get(f"historical_{counter}_{side}") for side in ("before", "after"))
        require(integer(before) and type(after) is int and after == before + 1,
                "academy historical clear must pass through the real native recorder")
    courses, certificates = record.get("courses"), record.get("certificates")
    require(type(courses) is list and len(courses) == 3 and type(certificates) is list and len(certificates) == 3,
            "academy must complete all three sequential examinations")
    prior_civic, prior_native = record["historical_civic_after"], record["historical_native_after"]
    for index, ((name, required), course, certificate) in enumerate(zip(COURSES, courses, certificates), 1):
        context = f"academy course {index}"
        require(type(course) is dict and type(certificate) is dict, context + " is malformed")
        flags(course, ("enrollment_packet", "ready_for_exam", "exam_packet", "no_exam_rewards",
                       "learned_skills_unchanged"), context)
        require(course.get("course") == name and type(course.get("required")) is int and course["required"] == required
                and type(course.get("enrolled_progress")) is int and course["enrolled_progress"] == 0
                and type(course.get("enrollment_revision")) is int and course["enrollment_revision"] == index * 2 - 1
                and type(course.get("certificate_revision")) is int and course["certificate_revision"] == index * 2
                and type(course.get("certificate_count")) is int and course["certificate_count"] == index,
                context + " credited history or skipped/repeated a certificate")
        require(all(integer(course.get(key)) for key in ("baseline", "civic_before", "civic_after", "native_before",
                    "native_after", "recorded_clears", "verified_clears", "native_after_exam", "civic_after_exam"))
                and course["baseline"] == course["civic_before"] == prior_civic
                and course["native_before"] == prior_native
                and course["recorded_clears"] == required
                and course["civic_after"] == prior_civic + required
                and course["native_after"] == prior_native + required
                and course["verified_clears"] == course["civic_after_exam"] == course["civic_after"]
                and course["native_after_exam"] == course["native_after"],
                context + " lacks the new native clear increments or changed counters during examination")
        same_amount(course, "wallet_before_exam", "wallet_after_exam", context)
        require(type(course.get("rank_before_exam")) is str and course["rank_before_exam"]
                and course.get("rank_after_exam") == course["rank_before_exam"], context + " changed native Hunter rank")
        require(integer(course.get("started")) and integer(course.get("awarded"))
                and course["awarded"] >= course["started"], context + " has invalid examination dates")
        expected_certificate = {"course": name, "country": record["country"], "started": course["started"],
                                "awarded": course["awarded"], "baseline": prior_civic,
                                "verified_clears": course["civic_after"]}
        require(certificate == expected_certificate, context + " certificate differs from its native examination")
        prior_civic, prior_native = course["civic_after"], course["native_after"]
    require(record.get("saved_revision") == record.get("rejoined_revision") == 6
            and type(record.get("rejoined_certificate_count")) is int and record["rejoined_certificate_count"] == 3,
            "academy did not retain the three earned certificates through world closure")
    for counter, last in (("civic", prior_civic), ("native", prior_native)):
        saved, rejoined = (record.get(f"{stage}_{counter}_clears") for stage in ("saved", "rejoined"))
        require(integer(saved) and saved >= last and type(rejoined) is int and rejoined == saved,
                "academy native evidence did not survive actual save/rejoin")
    for capture, (stage, index) in ACADEMY_FRAMES.items():
        frame = screenshots.get(capture, {})
        reader(frame, "huntersgates_player_academy", capture)
        earned, ready = stage == "earned", stage == "exam_ready"
        required = COURSES[index][1] if earned and index < 3 else 0 if earned else COURSES[index - 1][1]
        expected = {"certificates": earned, "certificate_count": index if earned else index - 1,
                    "enrolled": not earned, "can_exam": ready, "required": required,
                    "progress": COURSES[index - 1][1] if ready else 0}
        require(all(type(frame.get(key)) is type(value) and frame[key] == value for key, value in expected.items())
                and integer(frame.get("snapshot_day"))
                and frame["snapshot_day"] >= courses[index - 1]["started"],
                capture + " contradicts the actual personal course receipt")


def verify_guild(record, screenshots):
    require(type(record) is dict, "guild native observations are missing")
    flags(record, ("review_read_only", "cancel_read_only", "grade_packet", "concealed_member_excluded",
                   "owner_snapshot_received", "grade_snapshot_received", "rejoined_snapshot_received",
                   "player_membership_restored", "rejoin_membership_restored", "save_rejoin_verified"), "guild administration")
    ids = [record.get(key) for key in ("guild_uuid", "member_uuid", "hidden_member_uuid")]
    require(all(identity(value) for value in ids) and len(set(ids)) == 3, "guild needs distinct actual native identities")
    require(record.get("grade_before") == "MEMBER" and record.get("grade_after") == record.get("rejoined_grade") == "OFFICER",
            "guild did not retain the reviewed administrative grade")
    for amount in ("treasury", "salary", "wallet", "roster"):
        same_amount(record, amount + "_before", amount + "_after", "guild grade appointment")
    same_amount(record, "saved_treasury", "rejoined_treasury", "guild save/rejoin")
    require(record["roster_before"] >= 2 and identity(record.get("owner_before"))
            and record.get("owner_after") == record["owner_before"]
            and type(record.get("rank_before")) is str and record["rank_before"]
            and record.get("rank_after") == record["rank_before"],
            "guild grade appointment changed ownership, native roster or Hunter rank")
    for capture, tab in GUILD_FRAMES.items():
        frame = screenshots.get(capture, {})
        reader(frame, "huntersgates_guild_administration", capture)
        rejoined = capture == "society_guild_rejoined"
        applied = capture in ("society_guild_grade_receipt", "society_guild_rejoined")
        require(frame.get("guild_id") == record["guild_uuid"] and frame.get("tab") == tab
                and type(frame.get("treasury")) is int
                and frame["treasury"] == record["rejoined_treasury" if rejoined else "treasury_after" if applied else "treasury_before"]
                and type(frame.get("native_roster")) is int and frame["native_roster"] == record["roster_before"]
                and frame.get("member_target") == record["member_uuid"]
                and frame.get("member_grade") == ("OFFICER" if applied else "MEMBER"),
                capture + " does not match the native guild identity, finances, roster and grade")
    review = screenshots.get("society_guild_grade_review", {})
    require(review.get("screen") == "huntersgates_society_review" and review.get("construct_kind") == -2
            and review.get("action") == "Assign officer", "guild grade review was not captured before submission")


def verify_interface_journeys(result, screenshots, checks):
    require(type(checks) is list and all(type(check) is str for check in checks), "completed ordered checks are missing")
    ordered = ACADEMY_CHECK_ORDER + GUILD_CHECK_ORDER + REJOIN_CHECK_ORDER
    require(all(checks.count(check) == 1 for check in ordered), "a required interaction or save/rejoin step is absent or repeated")
    positions = [checks.index(check) for check in ordered]
    require(positions == sorted(positions), "UI confirmation, native receipt and actual save/rejoin occurred out of order")
    verify_academy(result.get("player_academy"), screenshots)
    verify_guild(result.get("guild_administration"), screenshots)
