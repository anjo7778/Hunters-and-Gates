"""Verify native-charge cadence observations without inferring damage or custody success.

The original 20-tick fixture throttle is deliberately absent. Every admitted attempt
must instead carry actual full native charge and a strictly later native game tick.
The existing acquisition, target, equipment, damage and custody checks remain separate.
"""
from __future__ import annotations

import math

POLICY = "native_full_charge_once_per_server_tick"
CUSTODY_TICKS = 4000


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValueError(message)


def integer(value: object) -> bool:
    return type(value) is int


def finite(value: object) -> bool:
    return type(value) in (int, float) and math.isfinite(value)


def verify_cadence(data: dict) -> dict:
    require(type(data) is dict, "Missing entrant cadence object")
    require(data.get("attack_cadence_policy") == POLICY
            and "minimum_attack_cadence" not in data,
            "Entrant cadence must use actual native full charge, not the former fixture throttle")
    require(type(data.get("fixture_minimum_attack_interval_ticks")) is int
            and data["fixture_minimum_attack_interval_ticks"] == 1,
            "Entrant attempts require a strictly later native game tick")
    require(type(data.get("custody_tick_bound")) is int
            and data["custody_tick_bound"] == CUSTODY_TICKS, "Original custody bound changed")
    attempts = data.get("attempts")
    require(integer(attempts) and 0 <= attempts <= CUSTODY_TICKS, "Invalid bounded entrant attempt count")
    require(integer(data.get("fully_charged_attempts"))
            and data["fully_charged_attempts"] == attempts,
            "Every admitted attempt, including omitted rows, must be fully charged")
    for name in ("invalid_native_charge_attempts", "non_increasing_native_tick_attempts",
                 "admitted_tick_mismatches", "previous_interval_mismatches"):
        require(integer(data.get(name)) and data[name] == 0, "Invalid original cadence observation: " + name)

    first, last = data.get("first_attack_game_time"), data.get("last_attack_game_time")
    interval = data.get("minimum_observed_attack_interval")
    low, high = data.get("minimum_admitted_native_charge"), data.get("maximum_admitted_native_charge")
    require(integer(first) and integer(last) and integer(interval), "Invalid native game-tick observations")
    rows = data.get("rows")
    require(type(rows) is list and len(rows) <= min(attempts, 16), "Invalid bounded cadence rows")
    require(integer(data.get("rows_omitted_by_cap"))
            and data["rows_omitted_by_cap"] == attempts - len(rows), "Unaccounted omitted attempt rows")
    require(integer(data.get("file_rows_dropped")) and data["file_rows_dropped"] >= 0,
            "Invalid bounded-file row count")
    if attempts == 0:
        require(first == last == interval == -1 and low is None and high is None and not rows,
                "Zero-attempt observation must not invent a charged attack")
    else:
        require(rows and first >= 0 and last >= first and finite(low) and finite(high)
                and 1 <= low <= high, "Missing actual fully charged attempt range")
        if attempts == 1:
            require(first == last and interval == -1, "Single attempt has an invented previous tick")
        else:
            require(interval >= 1 and last - first >= (attempts - 1) * interval,
                    "Native attempt ticks repeat, regress or exceed their observed span")

    previous = None
    for row in rows:
        require(type(row) is dict, "Invalid cadence row")
        attempt, tick = row.get("attempt"), row.get("game_time")
        admitted, charge = row.get("admitted_game_time"), row.get("admitted_native_attack_strength")
        since = row.get("ticks_since_previous_attempt")
        elapsed = row.get("custody_elapsed_ticks")
        before = row.get("player_before")
        require(integer(attempt) and 1 <= attempt <= attempts
                and integer(tick) and first <= tick <= last and integer(admitted) and admitted == tick,
                "Attempt is not bound to its actual native game tick")
        require(finite(charge) and low <= charge <= high and charge >= 1
                and type(before) is dict and finite(before.get("attack_strength"))
                and before["attack_strength"] >= 1, "Retained attempt was not actually fully charged")
        require(integer(elapsed) and 0 <= elapsed < CUSTODY_TICKS, "Attempt escaped the original custody phase")
        require(integer(since) and ((attempt == 1 and since == -1 and tick == first)
                                   or (attempt > 1 and since >= 1)),
                "Attempt has an invalid actual previous native tick")
        if attempt > 1:
            require(since >= interval and since <= tick - first, "Per-attempt interval contradicts native aggregate")
        if previous is not None:
            require(attempt > previous["attempt"] and tick - previous["game_time"] >= attempt - previous["attempt"],
                    "Retained attempts repeat or regress in native time")
            if attempt == previous["attempt"] + 1:
                require(since == tick - previous["game_time"], "Consecutive native interval differs")
        previous = row
    if rows:
        require(rows[-1]["attempt"] == attempts and rows[-1]["game_time"] == last,
                "Final actual attempt was lost or replaced")
    return {"status": "complete", "attack_cadence_policy": POLICY,
            "attempts": attempts, "fully_charged_attempts": data["fully_charged_attempts"],
            "minimum_observed_attack_interval": interval,
            "custody_tick_bound": CUSTODY_TICKS,
            "native_damage_success_inferred": False, "custody_success_inferred": False}
