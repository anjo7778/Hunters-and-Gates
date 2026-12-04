"""Validate bounded observations from the real modern-client cost probe.

This checks coverage/accounting, not a machine-independent performance target.
Synthetic metadata in unit tests is never substituted for executed evidence.
"""
from __future__ import annotations

import math
import re

from verify_city_smoke import integer, mapping, require

LONG_MAX = 2**63 - 1
MAX_SAMPLES = 10_000_000
WINDOWS = ("setup", "journeys", "reopen")
SUM_FIELDS = ("transport_work_lists", "transport_nonempty_work_lists", "transport_returned_work_items",
              "transport_budget_violations", "resource_samples", "resource_observation_nanos")
MAX_FIELDS = ("transport_max_work_items", "transport_max_requested_budget", "loaded_chunk_holders_high_water",
              "visible_entities_high_water", "levels_high_water", "sampled_jvm_heap_used_high_water_bytes",
              "sampled_jvm_heap_committed_high_water_bytes")


def upper(bin_index):
    return LONG_MAX if bin_index == 63 else (1 << bin_index) - 1


def histogram(value, label):
    value = mapping(value, label)
    count = integer(value.get("count"), 0, MAX_SAMPLES, label + " count")
    total = integer(value.get("sum_nanos"), 0, LONG_MAX - 1, label + " elapsed sum")
    low = integer(value.get("min_nanos"), 0, LONG_MAX - 1, label + " minimum")
    high = integer(value.get("max_nanos"), low, LONG_MAX - 1, label + " maximum")
    bins = value.get("buckets")
    require(type(bins) is list and len(bins) == 64, label + " must retain its fixed 64-bin histogram.")
    for number in bins:
        integer(number, 0, count, label + " bucket")
    require(sum(bins) == count, label + " bucket counts do not reconcile to samples.")
    mean = value.get("mean_nanos")
    require(type(mean) in (int, float) and math.isfinite(mean) and mean >= 0,
            label + " mean is not finite/nonnegative.")
    require(math.isclose(mean, total / count if count else 0, rel_tol=1e-12, abs_tol=1e-6),
            label + " mean does not reconcile to its actual sum and count.")
    if not count:
        require(total == low == high == 0, label + " has timings without observed calls.")
    else:
        require(low * count <= total <= high * count, label + " sum is outside its extrema.")
        populated = [index for index, number in enumerate(bins) if number]
        require(populated[0] == low.bit_length() and populated[-1] == high.bit_length(),
                label + " histogram does not contain its actual extrema.")
        lower_sum = sum(number * (0 if index == 0 else 1 << (index - 1)) for index, number in enumerate(bins))
        upper_sum = sum(number * upper(index) for index, number in enumerate(bins))
        require(lower_sum <= total <= upper_sum, label + " elapsed sum is impossible for its buckets.")
    for percentile in (50, 95, 99):
        expected = 0
        if count:
            rank, seen = max(1, (count * percentile + 99) // 100), 0
            for index, number in enumerate(bins):
                seen += number
                if seen >= rank:
                    expected = upper(index)
                    break
        require(integer(value.get(f"p{percentile}_upper_nanos"), 0, LONG_MAX,
                        label + " percentile upper bound") == expected,
                label + " percentile does not follow its observed histogram.")
    return value


def metrics(value, label, heap_limit):
    value = mapping(value, label)
    ticks = histogram(value.get("server_ticks"), label + " native ticks")
    passes = histogram(value.get("transport_passes"), label + " actual transport calls")
    first = integer(value.get("first_game_tick"), -1, LONG_MAX - 1, label + " first game tick")
    last = integer(value.get("last_game_tick"), -1, LONG_MAX - 1, label + " last game tick")
    if ticks["count"]:
        require(first >= 0 and last >= first and ticks["count"] <= last - first + 1,
                label + " tick range cannot contain its observed samples.")
    else:
        require(first == last == -1 and passes["count"] == 0, label + " has work outside an observed native tick.")
    work = integer(value.get("transport_work_lists"), 0, passes["count"], label + " returned work lists")
    nonempty = integer(value.get("transport_nonempty_work_lists"), 0, work, label + " nonempty work lists")
    maximum = integer(value.get("transport_max_work_items"), 0, 32, label + " maximum real work-list size")
    budget = integer(value.get("transport_max_requested_budget"), 0, 2**31 - 1, label + " requested work budget")
    items = integer(value.get("transport_returned_work_items"), nonempty, work * maximum, label + " returned work IDs")
    require(maximum <= min(32, budget) and (maximum > 0) == (nonempty > 0) and (items > 0) == (nonempty > 0),
            label + " work counts do not match actual bounded nonempty lists.")
    require(integer(value.get("transport_budget_violations"), 0, MAX_SAMPLES, label + " work violations") == 0,
            label + " changed/exceeded the real native work budget.")
    samples = integer(value.get("resource_samples"), 0, ticks["count"], label + " resource observations")
    chunks = integer(value.get("loaded_chunk_holders_high_water"), 0, 2**31 - 1, label + " sampled chunk holders")
    entities = integer(value.get("visible_entities_high_water"), 0, 2**31 - 1, label + " sampled visible entities")
    levels = integer(value.get("levels_high_water"), 0, 65536, label + " sampled loaded levels")
    overhead = integer(value.get("resource_observation_nanos"), 0, LONG_MAX - 1, label + " observation overhead")
    heap_used = integer(value.get("sampled_jvm_heap_used_high_water_bytes"), 0, heap_limit, label + " sampled JVM heap used")
    heap_committed = integer(value.get("sampled_jvm_heap_committed_high_water_bytes"), heap_used, heap_limit, label + " sampled JVM heap committed")
    if samples:
        require(chunks > 0 and levels > 0 and overhead > 0 and heap_used > 0,
                label + " resource samples lack actual loaded-world and heap observations.")
    else:
        require(chunks == entities == levels == overhead == heap_used == heap_committed == 0,
                label + " claims resource counts without observing them.")
    return value


def validate(value):
    value = mapping(value, "Modern runtime cost")
    require(type(value.get("schema")) is int and value["schema"] == 1
            and value.get("clock") == "System.nanoTime" and value.get("observer") == "native_head_return_v1",
            "Modern cost evidence does not use the actual native timing observer.")
    for key in ("dropped_sessions", "unbalanced_contexts", "active_ticks", "active_transport_passes", "observer_errors"):
        require(type(value.get(key)) is int and value[key] == 0,
                "Modern cost observer has unfinished, dropped or failed observations: " + key)
    require(value.get("limits") == {"max_sessions": 4, "windows": 3, "histogram_buckets": 64, "resource_interval_ticks": 20},
            "The bounded modern observation policy changed.")
    environment = mapping(value.get("environment"), "Measured JVM environment")
    integer(environment.get("available_processors"), 1, 4096, "JVM-visible processor count")
    heap_limit = integer(environment.get("heap_max_bytes"), 1, 2**60, "Actual JVM heap limit")
    for key in ("java_version", "vm_name", "os_name", "os_arch"):
        require(type(environment.get(key)) is str and 0 < len(environment[key]) <= 256,
                "Measured runtime environment is missing: " + key)
    options = environment.get("jvm_limits")
    require(type(options) is list and len(options) <= 16 and all(type(option) is str
            and re.fullmatch(r"(?:-Xm[xs][0-9]+[kKmMgGtT]?|-XX:ActiveProcessorCount=-?[0-9]+)", option)
            for option in options), "Only actual bounded heap/processor JVM options belong in the cost evidence.")
    total = metrics(value.get("totals"), "Complete modern fixture", heap_limit)
    windows = mapping(value.get("windows"), "Observed gameplay windows")
    require(set(windows) == set(WINDOWS), "Setup, real journeys and actual reopen require separate cost windows.")
    measured = [metrics(windows[name], name, heap_limit) for name in WINDOWS]
    for window in measured:
        require(window["server_ticks"]["count"] > 0 and window["server_ticks"]["sum_nanos"] > 0
                and window["resource_samples"] > 0, "A required modern gameplay window has no real native observations.")
    require(total["transport_passes"]["count"] > 0 and total["transport_passes"]["sum_nanos"] > 0
            and total["transport_work_lists"] > 0 and total["transport_nonempty_work_lists"] > 0
            and total["transport_returned_work_items"] > 0 and total["visible_entities_high_water"] > 0,
            "Successful full-modern evidence requires real timed service calls, returned work and visible entities.")
    for key in SUM_FIELDS:
        require(total[key] == sum(window[key] for window in measured), "Modern window totals disagree: " + key)
    for key in MAX_FIELDS:
        require(total[key] == max(window[key] for window in measured), "Modern sampled maxima disagree: " + key)
    require(total["first_game_tick"] == min(window["first_game_tick"] for window in measured)
            and total["last_game_tick"] == max(window["last_game_tick"] for window in measured),
            "Modern windows do not span the recorded native tick range.")
    for key in ("server_ticks", "transport_passes"):
        parts = [window[key] for window in measured]
        for field in ("count", "sum_nanos"):
            require(total[key][field] == sum(part[field] for part in parts), "Modern histogram window totals disagree: " + key)
        require(total[key]["buckets"] == [sum(part["buckets"][index] for part in parts) for index in range(64)],
                "Modern aggregate histogram differs from the real window observations.")
        require(total[key]["max_nanos"] == max(part["max_nanos"] for part in parts)
                and total[key]["min_nanos"] == min(part["min_nanos"] for part in parts if part["count"]),
                "Modern aggregate histogram extrema disagree.")
    sessions = value.get("sessions")
    require(type(sessions) is list and 2 <= len(sessions) <= 4, "Actual initial and reopened server sessions were not measured.")
    count = 0
    for index, session in enumerate(sessions, 1):
        session = mapping(session, "Observed server session")
        require(session.get("index") == index and type(session.get("index")) is int, "Server sessions are duplicated or out of order.")
        first = integer(session.get("first_game_tick"), 0, LONG_MAX - 1, "Session first tick")
        last = integer(session.get("last_game_tick"), first, LONG_MAX - 1, "Session last tick")
        count += integer(session.get("tick_samples"), 1, min(MAX_SAMPLES, last - first + 1), "Session observed ticks")
    require(count == total["server_ticks"]["count"], "Server session counts do not reconcile to actual native ticks.")
    return {"server_ticks": count, "transport_passes": total["transport_passes"]["count"],
            "returned_work_items": total["transport_returned_work_items"], "resource_samples": total["resource_samples"],
            "sampled_chunk_holders_max": total["loaded_chunk_holders_high_water"],
            "sampled_visible_entities_max": total["visible_entities_high_water"],
            "sampled_jvm_heap_used_max_bytes": total["sampled_jvm_heap_used_high_water_bytes"],
            "sampled_jvm_heap_committed_max_bytes": total["sampled_jvm_heap_committed_high_water_bytes"],
            "server_tick_mean_nanos": total["server_ticks"]["mean_nanos"],
            "server_tick_max_nanos": total["server_ticks"]["max_nanos"]}
