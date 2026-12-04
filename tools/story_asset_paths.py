"""Fixed reviewed story delivery inventory, independent of manifests being validated.

Adding a recording requires review of this path inventory and its canonical
provenance record. Unknown files, models, executables and alternate notices are
not authorized merely by being placed in a story directory.
"""
PREFIX = "addon/src/main/resources/"
SOURCE = "Hunters & Gates original story audio"
NOTICE = "Story-Original.txt"
NOTICE_PATH = PREFIX + "assets/huntersgates/sounds/story/NOTICE.md"
SPEECH_RESOURCES = frozenset("""
    story/en_us/cartenon_gate_sighted/cartenon_gate_sighted_1
    story/en_us/cartenon_gate_sighted/cartenon_gate_sighted_2_bold
    story/en_us/cartenon_gate_sighted/cartenon_gate_sighted_2_cautious
    story/en_us/cartenon_gate_sighted/cartenon_gate_sighted_2_undecided
    story/en_us/cartenon_gate_sighted/cartenon_gate_sighted_3
    story/en_us/developing_intro/developing_intro_1
    story/en_us/developing_intro/developing_intro_2
    story/en_us/developing_intro/developing_intro_3
    story/en_us/ending_guardian/ending_guardian_1
    story/en_us/ending_guardian/ending_guardian_2
    story/en_us/ending_seeker/ending_seeker_1
    story/en_us/ending_seeker/ending_seeker_2
    story/en_us/ending_vanguard/ending_vanguard_1
    story/en_us/ending_vanguard/ending_vanguard_2
    story/en_us/established_intro/established_intro_1
    story/en_us/established_intro/established_intro_2
    story/en_us/established_intro/established_intro_3
    story/en_us/first_awakening_intro/first_awakening_intro_1
    story/en_us/first_awakening_intro/first_awakening_intro_2
    story/en_us/first_awakening_intro/first_awakening_intro_3
    story/en_us/hunter_preparation/hunter_preparation_1
    story/en_us/hunter_preparation/hunter_preparation_2
    story/en_us/hunter_preparation/hunter_preparation_3_bold
    story/en_us/hunter_preparation/hunter_preparation_3_cautious
    story/en_us/hunter_preparation/hunter_preparation_3_undecided
    story/en_us/initial_temple_entered/initial_temple_entered_1
    story/en_us/initial_temple_entered/initial_temple_entered_2
    story/en_us/journal_paused/journal_paused_1
    story/en_us/lead_deferred/lead_deferred_1
    story/en_us/lead_deferred/lead_deferred_2
    story/en_us/npc_ivo/npc_ivo_1
    story/en_us/npc_ivo/npc_ivo_2
    story/en_us/npc_mara/npc_mara_1
    story/en_us/npc_mara/npc_mara_2
    story/en_us/npc_sera/npc_sera_1
    story/en_us/npc_sera/npc_sera_2
    story/en_us/quest_abnormal_gates/quest_abnormal_gates_1
    story/en_us/quest_abnormal_gates/quest_abnormal_gates_2
    story/en_us/quest_architect/quest_architect_1
    story/en_us/quest_architect/quest_architect_2
    story/en_us/quest_beyond_divinity/quest_beyond_divinity_1
    story/en_us/quest_beyond_divinity/quest_beyond_divinity_2
    story/en_us/quest_dimensional_war/quest_dimensional_war_1
    story/en_us/quest_dimensional_war/quest_dimensional_war_2
    story/en_us/quest_first_gates/quest_first_gates_1
    story/en_us/quest_first_gates/quest_first_gates_2
    story/en_us/quest_forgotten_realms/quest_forgotten_realms_1
    story/en_us/quest_forgotten_realms/quest_forgotten_realms_2
    story/en_us/quest_national_catastrophes/quest_national_catastrophes_1
    story/en_us/quest_national_catastrophes/quest_national_catastrophes_2
    story/en_us/return_confirmed/return_confirmed_1
    story/en_us/return_confirmed/return_confirmed_2
    story/en_us/return_entered/return_entered_1
    story/en_us/return_entered/return_entered_2
    story/en_us/selection_declined/selection_declined_1
    story/en_us/selection_declined/selection_declined_2
    story/en_us/system_confirmed/system_confirmed_path
    story/en_us/system_confirmed/system_confirmed_presence
    story/en_us/system_confirmed/system_confirmed_return
    story/en_us/unrecorded_intro/unrecorded_intro_1
    story/en_us/unrecorded_intro/unrecorded_intro_2
    story/en_us/unrecorded_intro/unrecorded_intro_3
    story/en_us/veteran_intro/veteran_intro_1
    story/en_us/veteran_intro/veteran_intro_2
    story/en_us/veteran_intro/veteran_intro_3
""".split())
MUSIC_RESOURCES = frozenset("story/music/" + name for name in ("exploration", "danger", "resolution"))
AUDIO_RESOURCES = SPEECH_RESOURCES | MUSIC_RESOURCES
METADATA_PATHS = frozenset(PREFIX + "assets/huntersgates/sounds/story/" + name
        for name in ("NOTICE.md", "script.json", "manifest.json", "music/manifest.json"))
PATHS = frozenset(PREFIX + "assets/huntersgates/sounds/" + name + ".ogg" for name in AUDIO_RESOURCES) | METADATA_PATHS
PACKAGED_PATHS = frozenset(path.removeprefix(PREFIX) for path in PATHS)
RUNTIME_FILES = {
    "huntersgates/local_piper.py": "98311dfa8eaeefbbcf26387bfd9452c3e69edc272119330aeae924116d0f44a5",
}


def event_for(resource):
    if resource in MUSIC_RESOURCES:
        return "story.music." + resource.rsplit("/", 1)[1]
    if resource in SPEECH_RESOURCES:
        scene, line = resource.removeprefix("story/en_us/").split("/")
        return "story." + scene + "." + line
    raise ValueError("Unreviewed story audio resource")
