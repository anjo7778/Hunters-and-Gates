"""Require current rendered story, owned audio/camera and actual save/rejoin evidence.

This gate covers synthetic real screen input and native SoundManager lifecycle.
It does not claim human voice audition, campaign balance, or an earned awakening;
the fixture's explicit native class setup and separate earned temple GameTest are
retained in every accepted report. PNG pixels are decoded and measured here.
"""
from pathlib import Path
import argparse
from datetime import datetime, timezone
import hashlib
import json
import math
import os
import re

from verify_client_smoke import collect as collect_client_diagnostics
from verify_city_smoke import png_measurements

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "addon/build/story-test-world"
EVIDENCE = CLIENT / "story-evidence"
SHA256 = re.compile(r"[0-9a-f]{64}\Z")
SCREENSHOTS = {
    "journal_lead": ("StoryScreen", "LEAD", "minecraft:overworld"),
    "journal_resized": ("StoryScreen", "LEAD", "minecraft:overworld"),
    "journal_audio": ("StoryScreen", "DIALOGUE", "minecraft:overworld"),
    "scene_camera": ("StorySceneScreen", None, "minecraft:overworld"),
    "native_handoff": ("world", None, "minecraft:overworld"),
    "missing_clip_subtitle": ("world", None, "minecraft:overworld"),
    "campaign_ready": ("StoryScreen", "CAMPAIGN", "minecraft:overworld"),
    "campaign_world": ("world", None, "huntersgates:story_realm"),
    "journal_rejoined": ("StoryScreen", "LEAD", "minecraft:overworld"),
    "campaign_rejoined": ("StoryScreen", "CAMPAIGN", "minecraft:overworld"),
    "campaign_resumed": ("world", None, "huntersgates:story_realm"),
}
JOURNAL_ACTIONS = ("Start journal", "Later", "Revisit lead", "Follow lead", "Cautious", "Pause journal", "Resume")

# Exact authored input sequence from the rendered fixture. Native creation warnings
# are separate from these controls, and optional tutorial input has its own receipt.
STORY_INPUT_ACTIONS = (
    ("StoryScreen", "Start journal"),
    ("StoryScreen", "Later"),
    ("StoryScreen", "Revisit lead"),
    ("StoryScreen", "Follow lead"),
    ("StoryScreen", "Cautious"),
    ("StoryScreen", "Pause journal"),
    ("StoryScreen", "Resume"),
    ("StoryScreen", "Dialogue"),
    ("StoryScreen", "Audio: on"),
    ("StoryScreen", "Replay line"),
    ("StoryScreen", "Audio: off"),
    ("StoryScreen", "Replay line"),
    ("StoryScreen", "Next line"),
    ("StoryScreen", "Earlier line"),
    ("StoryScreen", "Watch scene"),
    ("StorySceneScreen", "Auto: on"),
    ("StoryScreen", "Watch scene"),
    ("StoryScreen", "Campaign"),
    ("StoryScreen", "Begin campaign"),
    ("StoryScreen", "Enter expedition"),
    ("StoryScreen", "Campaign"),
    ("StoryScreen", "Leave expedition"),
    ("StoryScreen", "Campaign"),
    ("StoryScreen", "Resume expedition"),
    ("StoryScreen", "Campaign"),
    ("StoryScreen", "Leave expedition"),
)

WELCOME_STEP = "settle native welcome prompts through actual Later controls"
REQUIRED_CHECKS = (
    "create actual story fixture world",
    "actual story world joined",
    "prepare test-only native awakening without System access",
    WELCOME_STEP,
    "resized journal controls fit actual framebuffer",
    "verify resized controls do not overlap",
    "actual authored sound starts in SoundManager",
    "authored recording naturally finishes in SoundManager",
    "original story score starts in SoundManager",
    "Escape restores the prior camera and journal",
    "real native cinematic takes camera after story yields to null",
    "native cinematic renders with its own camera",
    "native cinematic naturally releases its camera",
    "native completion restores original presentation",
    "playback and camera do not grant journal progress",
    "actual custom PCM sound starts in SoundManager",
    "actual custom PCM sound naturally finishes",
    "Enter expedition server owns a real physical attempt",
    "first Leave retains unfinished physical attempt",
    "checkpoint actual journal and withdrawn campaign",
    "save and close actual story world",
    "story server fully closed",
    "reopen exact saved story world",
    "saved story world joined",
    "rejoin preserves exact journal and campaign records",
    "rejoin does not replay earlier voice",
    "Resume expedition server owns a real physical attempt",
    "resumed Leave retains unfinished physical attempt",
    "final story fixture retains native ownership and no fabricated completion",
    "all rendered story evidence complete",
    "final story server fully closed",
)


def require(condition, message):
    if not condition:
        raise ValueError(message)


def integer(value, low, high, context):
    require(type(value) is int and low <= value <= high, context + " must be a bounded integer.")
    return value


def mapping(value, context):
    require(type(value) is dict, context + " must be an object.")
    return value


def digest(value, context):
    require(type(value) is str and SHA256.fullmatch(value) is not None and value != "0" * 64,
            context + " requires a SHA-256 digest.")
    return value


def read_file(path, maximum):
    require(not path.is_symlink() and path.is_file(), "Missing regular evidence: " + path.name)
    require(1 <= path.stat().st_size <= maximum, "Evidence exceeds its bound: " + path.name)
    with path.open("rb") as stream:
        data = stream.read(maximum + 1)
    require(1 <= len(data) <= maximum, "Evidence changed outside its bound: " + path.name)
    return data


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, "Duplicate evidence field: " + key)
        result[key] = value
    return result


def invalid_constant(value):
    raise ValueError("Non-finite evidence constant: " + value)


def true_fields(value, fields, context):
    for field in fields:
        require(value.get(field) is True, context + " did not prove " + field)



def verify_clicks(value):
    """Require the real creation input and every authored control on its exact screen."""
    require(type(value) is list and len(value) <= 150, "Missing bounded real mouse-handler input.")
    actions = []
    for entry in value:
        click = mapping(entry, "Actual native screen input")
        require(set(click) == {"label", "screen", "screen_width", "screen_height", "bounds"},
                "Native input has missing or unexpected fields.")
        require(type(click["label"]) is str and 0 < len(click["label"]) <= 128
                and type(click["screen"]) is str and 0 < len(click["screen"]) <= 64,
                "Native input lacks a bounded control and screen identity.")
        width = integer(click["screen_width"], 200, 2048, "Clicked screen width")
        height = integer(click["screen_height"], 120, 1080, "Clicked screen height")
        bounds = click["bounds"]
        require(type(bounds) is list and len(bounds) == 4 and all(type(v) is int for v in bounds),
                "Click lacks native bounds.")
        x, y, w, h = bounds
        require(0 <= x < x + w <= width and 0 <= y < y + h <= height,
                "A click targeted an invisible widget.")
        actions.append((click["screen"], click["label"]))
    require(actions and actions[0] == ("CreateWorldScreen", "Create New World"),
            "Missing actual native Create World input before the story controls.")
    first_story = 1
    # The producer may acknowledge native experimental/deprecated creation warnings
    # before login. They cannot replace or inflate the required story-control sequence.
    while first_story < len(actions) and actions[first_story] == ("ConfirmScreen", "Yes"):
        first_story += 1
    require(tuple(actions[first_story:]) == STORY_INPUT_ACTIONS,
            "Story input must contain each authored screen/control in its exact order, without missing or extra actions.")


def verify_welcome(value, camera, checks):
    """Require actual pending-state settlement before the observed native handoff.

    A provider can already be dismissed or ineligible. Only a pending eligible
    welcome requires a real Later action; no persisted tutorial state is reset.
    """
    value = mapping(value, "Welcome settlement")
    started = integer(value.get("started_tick"), 1, 1_000_000, "Welcome observation tick")
    settled = integer(value.get("settled_tick"), started, 1_000_000, "Welcome settlement tick")
    integer(camera.get("handoff_tick"), settled + 1, 1_000_000, "Native handoff tick")
    require(camera.get("optional_welcomes_settled_before_handoff") is True,
            "Native handoff did not recheck optional welcome eligibility.")
    ordered = (WELCOME_STEP, "open initial journal through actual client command",
               "real native cinematic takes camera after story yields to null")
    require(all(name in checks for name in ordered)
            and [checks.index(name) for name in ordered] == sorted(checks.index(name) for name in ordered),
            "Native welcomes were not settled before opening the journal and handing off its camera.")
    providers = ("hunter_society", "sls")
    states = {}
    for phase in ("before", "after"):
        state = value.get(phase)
        require(type(state) is list and len(state) == 2
                and all(type(entry) is dict for entry in state)
                and [entry.get("provider") for entry in state] == list(providers),
                "Welcome settlement must observe both pinned providers: " + phase)
        states[phase] = {entry["provider"]: entry for entry in state}
        for entry in state:
            require(all(type(entry.get(field)) is bool for field in ("loaded", "eligible", "should_prompt")),
                    "Welcome eligibility must use actual boolean state.")
            require(entry["loaded"] or not (entry["eligible"] or entry["should_prompt"]),
                    "An absent provider reported an eligible welcome.")
            if entry["provider"] == "hunter_society":
                require(entry["eligible"] == entry["loaded"], "Society welcome eligibility was bypassed.")
            if phase == "after":
                require(not (entry["eligible"] and entry["should_prompt"]),
                        "An eligible native welcome remains pending after settlement.")
    actions = value.get("later_actions")
    require(type(actions) is list and len(actions) <= 2, "Welcome actions must be bounded to their two native session prompts.")
    acted = {}
    for action in actions:
        mapping(action, "Native Later action")
        provider = action.get("provider")
        require(provider in providers and provider not in acted, "Unknown or repeated native welcome action.")
        acted[provider] = integer(action.get("tick"), 1, settled, "Actual Later click tick")
        expected_screen = ("com.nexshey.huntersociety.client.HunterSocietyTutorialWelcomeScreen" if provider == "hunter_society"
                           else "com.nexs.sls.client.SLSTutorialWelcomeScreen")
        require(action.get("control") == "Later" and action.get("screen") == expected_screen,
                "Welcome settlement did not use the actual Later control.")
        width = integer(action.get("screen_width"), 200, 2048, "Welcome screen width")
        height = integer(action.get("screen_height"), 120, 1080, "Welcome screen height")
        for axis, bound in (("x", width), ("y", height)):
            coordinate = action.get(axis)
            require(type(coordinate) in (int, float) and math.isfinite(coordinate) and 0 <= coordinate < bound,
                    "Native Later action was outside its actual screen.")
        require(type(action.get("step")) is str and 0 < len(action["step"]) <= 180,
                "Native Later action lacks its observed fixture step.")
    for provider in providers:
        before, after = states["before"][provider], states["after"][provider]
        require(before["loaded"] == after["loaded"], "A welcome provider changed during setup.")
        if before["eligible"] and before["should_prompt"]:
            require(provider in acted and acted[provider] >= started,
                    "A pending native welcome disappeared without its real Later action.")


def verify(evidence=EVIDENCE, expected=None):
    evidence = Path(evidence)
    expected = expected if expected is not None else os.environ.get("GITHUB_SHA", "local")
    result = mapping(json.loads(read_file(evidence / "result.json", 1_000_000),
                                object_pairs_hook=unique_object, parse_constant=invalid_constant), "Story report")
    require(type(result.get("schema")) is int and result["schema"] == 1 and result.get("status") == "passed"
            and result.get("source_commit") == expected and "error" not in result and "current_step" not in result,
            "Rendered story did not pass for the exact current source commit.")
    integer(result.get("elapsed_ms"), 1, 900_000, "Fixture elapsed time")
    require(result.get("watchdog_limit_ms") == 900_000, "The isolated fifteen-minute fixture deadline changed.")
    try:
        stamp = datetime.fromisoformat(result.get("recorded_at", "").replace("Z", "+00:00"))
        require(stamp.tzinfo is not None and -300 <= (datetime.now(timezone.utc) - stamp).total_seconds() <= 86_400,
                "Rendered evidence is stale or has an invalid clock.")
    except (ValueError, TypeError, AttributeError) as error:
        raise ValueError("Missing current evidence timestamp.") from error
    require(result.get("human_visual_acceptance") == "not_claimed" and result.get("human_audio_audition") == "not_claimed"
            and result.get("earned_temple_journey") == "separate_native_gametest", "Rendered acceptance must preserve its stated limits.")
    require(result.get("input") == "actual native-screen mouse handlers and client commands; authenticated integrated-server packet roundtrips",
            "Story evidence changed its actual input contract.")
    fixture = mapping(result.get("fixture"), "Native setup fixture")
    true_fields(fixture, ("awakened", "survival"), "Native setup fixture")
    for field in ("system", "operator_permission", "native_story_mode_before_login", "native_emergency_quests_before_login"):
        require(fixture.get(field) is False, "Unexpected fixture authority or native event setup: " + field)
    require(fixture.get("setup") == "test-only public native class assignment and 9x9 safe platform; no native temple or quest progress assigned",
            "The explicit awakened-class fixture must remain identified.")
    world = mapping(result.get("world"), "World")
    require(world.get("seed") == 4781901 and world.get("preset") == "minecraft:flat", "Wrong disposable world fixture.")
    folder = world.get("folder")
    require(type(folder) is str and 0 < len(folder) <= 128 and folder not in (".", "..")
            and not any(c in folder for c in "/\\\x00") and all(ord(c) >= 32 for c in folder), "Invalid actual saved-world folder.")
    frames = integer(result.get("world_frames"), 30, 1_000_000, "Rendered world frames")

    checks = result.get("checks")
    require(type(checks) is list and len(checks) <= 350 and all(type(item) is str and len(item) <= 180 for item in checks),
            "Missing bounded completed checks.")
    for name in REQUIRED_CHECKS:
        require(name in checks, "Missing actual lifecycle check: " + name)
    for label in (*JOURNAL_ACTIONS, "Begin campaign"):
        require(label + " authenticated reply applied" in checks, "Missing authenticated UI reply: " + label)
    layout = mapping(result.get("layout"), "Layout")
    require((layout.get("gui_scale"), layout.get("initial_width"), layout.get("initial_height")) == (2, 480, 270)
            and (layout.get("resized_width"), layout.get("resized_height")) == (400, 250), "Actual GUI scale/resize evidence changed.")
    true_fields(layout, ("all_visible_controls_within_bounds", "no_control_overlap"), "Layout")

    replies = result.get("authenticated_replies")
    require(type(replies) is list and len(replies) == 8, "Expected all eight authenticated reversible journal/campaign actions.")
    require([entry.get("label") for entry in replies] == [*JOURNAL_ACTIONS, "Begin campaign"], "Authenticated action order changed.")
    seen_requests = set()
    for entry in replies:
        request = integer(entry.get("request_id"), 1, 2**63 - 1, "Request identity")
        require(request not in seen_requests, "A reply was reused for another action.")
        seen_requests.add(request)
        before = integer(entry.get("before_revision"), 0, 2**63 - 1, "Previous server revision")
        integer(entry.get("after_revision"), before + 1, 2**63 - 1, "Updated server revision")
        require(entry.get("channel") == ("campaign" if entry.get("label") == "Begin campaign" else "journal"), "Wrong reply authority.")
    verify_clicks(result.get("clicks"))

    audio = mapping(result.get("audio"), "Audio")
    true_fields(audio, ("mute_keeps_full_text", "enable_does_not_autoplay", "recorded_finished", "completion_was_not_cancelled",
                        "line_navigation_reversible", "rejoin_does_not_autoplay", "original_score_started", "original_score_yielded"), "Audio")
    start = mapping(audio.get("recorded_start"), "Actual recorded sound")
    require(start.get("resolution") == "RECORDED_AUDIO" and start.get("soundActive") is True
            and start.get("observedPlaying") is True and type(start.get("soundId")) is str
            and start["soundId"].startswith("huntersgates:story."), "No real authored recording was active in SoundManager.")
    duration = integer(start.get("recordingDurationMillis"), 200, 90_000, "Authored recording duration")
    integer(audio.get("elapsed_playback_ms"), max(200, duration - 1500), 180_000, "Actual authored audio lifetime")
    missing = mapping(audio.get("missing_clip"), "Missing-clip fallback")
    require(missing.get("status") == "NO_RECORDING" and missing.get("audio_active") is False
            and missing.get("rendered_without_menu") is True and missing.get("full_subtitle") ==
            "The recording is unavailable. This entire line remains readable while your expedition waits for your decision.",
            "The missing clip did not retain the complete readable fallback.")
    pcm = mapping(audio.get("pcm_transport"), "Native PCM transport")
    true_fields(pcm, ("actual_sound_started", "naturally_finished"), "Native PCM transport")
    require(pcm.get("fixture") == "runtime-generated one-second 440 Hz transport tone; not synthesized speech"
            and pcm.get("sample_rate") == 16_000 and pcm.get("duration_ms") == 1000 and pcm.get("model_download_required") is False,
            "The native PCM hook must identify its runtime transport fixture.")
    integer(pcm.get("elapsed_ms"), 700, 9999, "Actual custom PCM lifetime")

    camera = mapping(result.get("camera"), "Camera")
    verify_welcome(result.get("welcome"), camera, checks)
    true_fields(camera, ("rendered_story_camera", "escape_restored_camera", "escape_restored_hud", "escape_stopped_owned_voice",
                         "null_screen_before_native_capture", "native_current_absent_at_story_close",
                         "original_camera_restored_before_native_capture", "native_camera_taken", "native_finished",
                         "native_restored_original_camera"), "Camera")
    require(camera.get("native_previous_camera") == "FIRST_PERSON" and camera.get("native_kind") == "GATE"
            and camera.get("native_serial") == 71403 and camera.get("native_duration_ticks") == 120
            and camera.get("native_ticks_at_finish") == 120,
            "Camera handoff did not exercise the real native Play owner.")
    integer(camera.get("native_frames"), 3, frames, "Actual native camera frames")

    campaign = mapping(result.get("campaign"), "Campaign")
    true_fields(campaign, ("entered", "first_left", "resumed_left", "resume_same_attempt", "resume_same_enemy_ids",
                           "resume_same_slot", "no_fabricated_completion", "native_system_unchanged", "native_temple_unchanged"), "Campaign")
    require(campaign.get("dimension") == "huntersgates:story_realm" and campaign.get("physical_floor") == "minecraft:lime_concrete",
            "The campaign did not enter its actual generated encounter.")
    integer(campaign.get("enemy_count"), 1, 12, "Actual live campaign enemies")
    position = campaign.get("safe_return_position")
    require(type(position) is list and len(position) == 3 and all(type(value) in (int, float) and math.isfinite(value) for value in position)
            and sum((actual - expected) ** 2 for actual, expected in zip(position, (.5, 81, .5))) < .1,
            "Leave did not restore the actual saved safe position.")
    saved = mapping(result.get("persistence"), "Persistence")
    true_fields(saved, ("exact_journal_preserved", "exact_campaign_preserved", "same_player", "actual_world_reopened"), "Persistence")
    for name in ("journal", "campaign"):
        before = digest(saved.get("before_" + name + "_sha256"), "Saved " + name)
        require(before == digest(saved.get("after_" + name + "_sha256"), "Reopened " + name), "Saved and reopened records differ.")
    require(saved.get("attempt") == campaign.get("attempt") and saved.get("saved_phase") == "WITHDRAWN", "Resume used another attempt.")
    integer(saved.get("slot"), 0, 4095, "Saved campaign room")

    shots = mapping(result.get("screenshots"), "Framebuffers")
    require(set(shots) == set(SCREENSHOTS), "The exact required framebuffer set is incomplete.")
    hashes = set()
    for name, (screen, tab, dimension) in SCREENSHOTS.items():
        require(name + " framebuffer saved" in checks, "Framebuffer was not completed in the actual fixture: " + name)
        shot = mapping(shots[name], "Framebuffer " + name)
        require(shot.get("filename") == name + ".png", "Framebuffer path changed: " + name)
        data = read_file(evidence / (name + ".png"), 20_000_000)
        actual = hashlib.sha256(data).hexdigest()
        require(actual == digest(shot.get("sha256"), name) and actual not in hashes, "Framebuffer is stale, duplicated or changed: " + name)
        hashes.add(actual)
        width, height, colors = png_measurements(data, dashboard=screen == "StoryScreen")
        require((shot.get("width"), shot.get("height"), shot.get("sampled_colors")) == (width, height, colors),
                "Framebuffer metadata does not match decoded pixels: " + name)
        expected_size = (800, 500) if name == "journal_resized" else (960, 540)
        require((width, height) == expected_size and shot.get("gui_scale") == 2, "Actual capture dimensions changed: " + name)
        require(shot.get("screen") == screen and shot.get("dimension") == dimension, "Wrong actual world/screen captured: " + name)
        integer(shot.get("world_frame"), 1, frames, "World frame for " + name)
        if tab is not None:
            require(shot.get("tab") == tab, "Wrong journal tab captured: " + name)
            integer(shot.get("rendered_text_lines"), 1, 1000, "Actual journal text for " + name)
        if name == "scene_camera":
            require(shot.get("camera_observed") is True and shot.get("camera_type") == "THIRD_PERSON_BACK", "Story scene camera did not render.")
        if name == "campaign_rejoined":
            require(shot.get("campaign_phase") == "WITHDRAWN", "Rejoined Campaign screen lost the unfinished expedition.")
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--evidence", type=Path, default=EVIDENCE)
    parser.add_argument("--expected-source")
    parser.add_argument("--collect-only", action="store_true")
    args = parser.parse_args()
    if args.collect_only:
        collect_client_diagnostics(args.evidence.parent, args.evidence)
        return
    result = verify(args.evidence, args.expected_source)
    print("Rendered story passed for " + result["source_commit"] + ": " + str(len(result["checks"]))
          + " checks; " + str(len(result["screenshots"])) + " decoded framebuffers; authored audio and native camera lifecycle verified.")


if __name__ == "__main__":
    main()
