# Monster attack lifecycle pilot

A pure server-side MonsterAttackCycle now models the windup, one impact, recovery and cooldown. It binds one target per attack, rejects concurrent starts, issues an impact at most once, suppresses delayed hits when a tick is skipped, and cancels on invalid target or explicit interruption. It must remain transient and be canceled on unload/removal; the actual native entity adapter owns range/LOS/hostility checks, damage attribution and synchronization. The state machine itself neither attacks nor spawns anything.

MonsterPilotProfiles defines three first candidates using source-staged attack durations (8/18/24 ticks). The proposed impact offsets (3/8/12 ticks) are not observed hit frames; final animation review can adjust the partition while preserving the clip length.

| Pilot | Threat class | Source attack clip | Windup | Impact | Recovery | Cooldown |
| --- | --- | --- | ---: | ---: | ---: | ---: |
| Green Slime | E | Bite_Front | 3 | 1 | 4 | 12 |
| Orc Warrior | C | Weapon | 8 | 1 | 9 | 16 |
| Young Dragon | A | Headbutt | 12 | 1 | 11 | 24 |

Unit tests exercise all three profiles, duplicate tick evaluation, interruption, invalid targets, skipped impact and bounded times. These are reusable combat rules, not an implemented animated Minecraft entity. Custom entity registration, renderer, AI, native gate instance association, combat integration, resource drops and client evidence are still required.
