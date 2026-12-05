"""Pure arithmetic on one retained hosted observation; no native world execution.

Only the exact room BlockPos membership and squared eye reach predicates are
computed. Native collision, ray, interaction, movement and combat are unknown.
"""
import hashlib
import json
import math
from pathlib import Path

HERE = Path(__file__).resolve().parent
raw = (HERE / "original-hosted-altar-observation.json").read_bytes()
facts = json.loads(raw)
ax, ay, az = facts["altar_position"]
heights = (0, .75, 1.5)
offsets = ((0,0),(1.2,0),(-1.2,0),(0,1.2),(0,-1.2),
           (1.2,1.2),(-1.2,1.2),(1.2,-1.2),(-1.2,-1.2))
original = [(ax+x, ay+h, az+z) for h in heights for x,z in offsets]
grid = [(ax+x*.5, ay+h, az+z*.5)
        for h in heights for x in range(-5,6) for z in range(-5,6)]
expanded = list(dict.fromkeys(original + grid))

def room(position):
    return all(lo <= math.floor(c) <= hi
               for c,lo,hi in zip(position,facts["lair_min"],facts["lair_max"]))

def squared_eye_distance(position):
    eyes = (position[0],position[1]+facts["player_eye_height"],position[2])
    return sum((a-b)**2 for a,b in zip(eyes,facts["altar_eye"]))

def classify(positions):
    outside_room = sum(not room(p) for p in positions)
    outside_reach = sum(room(p) and squared_eye_distance(p)>9 for p in positions)
    remaining = [{"position":list(p),"block_position":[math.floor(c) for c in p],
                  "squared_eye_distance":squared_eye_distance(p)}
                 for p in positions if room(p) and squared_eye_distance(p)<=9]
    assert outside_room+outside_reach+len(remaining)==len(positions)
    return {"positions":len(positions),"outside_original_room":outside_room,
            "inside_room_but_outside_original_eye_reach":outside_reach,
            "remaining_for_unknown_native_collision_and_ray_checks":len(remaining),
            "remaining_positions":remaining}

proof = {
    "scope":"OFFLINE_ARITHMETIC_ONLY_NO_NATIVE_OR_SYNTHETIC_WORLD_RESULT",
    "original_run_id":47449008007,"original_job_id":145445688124,
    "original_artifact_id":15903673934,
    "original_source_commit":"ecbc90cefa6baa0fdbfc2aa23b7c930f318fea8f",
    "original_artifact_sha256":"147f4e3c6d36bac4540f20b6738d00e0af2226f3e14ed016ae690f95ff8640cc",
    "original_observation_file":"original-hosted-altar-observation.json",
    "original_observation_sha256":hashlib.sha256(raw).hexdigest(),
    "original_log_sha256":"5cec32b7a4d7826a4d5ae633251ff4f9aa4786ddcc9f51251302003237e719eb",
    "original_log_rows":[540,651],
    "reviewed_patch_sha256":"5321f518f810441277428c543a9c946a3f830adc8df3aed7d230fdc4972bbe2c",
    "observed_altar_position":facts["altar_position"],
    "observed_altar_eye":facts["altar_eye"],
    "observed_player_eye_height":facts["player_eye_height"],
    "observed_lair_min":facts["lair_min"],"observed_lair_max":facts["lair_max"],
    "grid_positions":len(grid),"shared_original_grid_positions":len(set(original)&set(grid)),
    "original_27":classify(original),"expanded_387":classify(expanded),
    "native_collision":"unknown; no original native world or chunk data retained",
    "native_ray":"unknown; no original native world or chunk data retained",
    "native_interaction_and_success":"unknown; requires actual new native validation",
    "original_hosted_failure":"unchanged; this calculation does not turn it into a passing run"
}
assert len(original)==27 and len(grid)==363 and len(expanded)==387
print(json.dumps(proof,indent=2))
