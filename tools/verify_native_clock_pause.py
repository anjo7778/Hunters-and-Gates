"""Validate an optional real server-stall observation within the coastal native ride."""
from __future__ import annotations

import math
from verify_city_smoke import finite_vector, integer, mapping, require
from verify_modern_journeys import number


def validate(value, leg, ticket):
    value = mapping(value, "Native clock pause proof")
    require(value.get("kind") == "controlled_integrated_server_pause_v1"
            and value.get("ticket") == ticket and value.get("native_vehicle") == leg.get("native_vehicle"),
            "The clock pause must retain the original paid ticket and native vehicle.")
    requested = integer(value.get("requested_wall_millis"), 24_000, 24_000, "Requested native pause")
    elapsed = integer(value.get("observed_wall_millis"), requested, 240_000, "Actual native pause")
    tick = integer(value.get("server_tick_before"), leg["start_tick"], leg["arrival_tick"] - 1, "Pause server tick")
    require(value.get("server_tick_after") == tick, "The blocked server tick advanced.")
    native = integer(value.get("native_millis_before"), 0, 2**63 - 51, "Pause native time")
    require(value.get("native_millis_after") == native, "The blocked native clock advanced.")
    head = finite_vector(value.get("native_head_before"), 3, "Original native head")
    require(finite_vector(value.get("native_head_after"), 3, "Paused native head") == head,
            "The original native vessel moved while its server was blocked.")
    passenger = finite_vector(value.get("server_position_before"), 3, "Original server passenger")
    require(finite_vector(value.get("server_position_after"), 3, "Paused server passenger") == passenger,
            "The blocked server passenger position changed.")
    allowance = number(value.get("allowed_distance"), 48, 48, "Original coastal native position allowance")
    max_head = number(value.get("maximum_client_head_separation"), 0, allowance, "Maximum native vessel separation")
    max_passenger = number(value.get("maximum_client_passenger_separation"), 0, allowance, "Maximum native passenger separation")
    frames = integer(value.get("world_frames"), 30, 1_000_000, "Rendered pause frames")
    observations = value.get("observations")
    require(type(observations) is list and 2 <= len(observations) <= 241, "Bounded actual pause observations are required.")
    previous = None
    for index, sample in enumerate(observations):
        sample = mapping(sample, "Actual paused native frame")
        wall = integer(sample.get("wall_elapsed_millis"), 0, elapsed, "Pause observation time")
        frame = integer(sample.get("world_frames"), 0, frames, "Pause observation frame")
        clock = integer(sample.get("client_native_millis"), 0, native, "Received native clock")
        rendered = integer(sample.get("rendered_native_millis"), 0, native + 50, "Rendered native clock")
        require(sample.get("native_vehicle") == leg["native_vehicle"], "Pause observation replaced the original native vessel.")
        if previous is not None:
            require(wall > previous[0] and frame > previous[1] and clock >= previous[2] and rendered >= previous[3],
                    "Actual native frame/time observations must progress in order.")
        previous = wall, frame, clock, rendered
        client_head = finite_vector(sample.get("client_native_head"), 3, "Rendered native vessel head")
        client = finite_vector(sample.get("client_position"), 3, "Rendered native passenger")
        require(math.dist(client_head, head) <= max_head + 1e-7 and math.dist(client, head) <= max_passenger + 1e-7,
                "Pause samples exceed their original position bound or reported maximum.")
    first, last = observations[0], observations[-1]
    require(first["wall_elapsed_millis"] <= 2_000 and last["wall_elapsed_millis"] >= requested - 2_000
            and last["world_frames"] - first["world_frames"] >= 30,
            "Ongoing actual rendering must cover the controlled server stall.")
