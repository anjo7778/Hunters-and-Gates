# Local presentation for committed clashes

The original paid projectile collision remains the only producer. Both original
constructs first reserve their peer receipt and spend their real remaining impact.
Only then can they publish one optional presentation event. The payload contains
a derived event identity, dimension, collision position and bounded intensity.
It carries no private profile, rank, mana, item or progression data and has no
client-to-server request.

The original sound, residual projectile, native damage and knockback remain
owned by combat. The former unconditional clash flash becomes a local controlled
perimeter impact frame. The existing ordinary critical particles remain.

## Local accessibility controls

Both new effects default **off**. Every client independently chooses:

- `/huntervisuals shake <0–100>` for directional camera motion.
- `/huntervisuals impact <0–100>` for brief perimeter frames.
- `/huntervisuals feedback off` to stop both immediately.
- `/huntervisuals` to inspect the current values alongside existing detail quality.

Only explicit local changes write `config/huntersgates-combat-feedback.txt`.
Missing, malformed, oversized and future files remain untouched and default off.
A setting change stops pending effects even if the local preference cannot be
saved; the command explains that the choice then applies for this session.

Camera motion adds small offsets to the native camera-render event. It never
writes player look, position, velocity, attacks or timing. The maximum summed
offsets are 1.5 degrees yaw, 0.8 pitch and 1.2 roll; individual envelopes fade
within eight local client ticks and no more than 500 milliseconds. Direction is
relative to the observed collision and current camera bearing. The native Epic
Fight and camera-clearance owners remain in place.

Impact frames darken only a narrow perimeter, with opacity at most 32/255. They
last at most two rendered frames or 150 milliseconds, whichever ends first, and
can start at most once per twenty local client ticks and per one elapsed second.
Both intervals must pass, including during client tick catch-up. This does not freeze the
render loop, pause combat, introduce full-screen flashes, or change the calendar.

## Bounded lifetime and visibility

The server sends only within 32 blocks and actual unobstructed line of sight,
through a negotiated optional channel. Each level admits at most eight feedback
events per native tick, inspects at most 64 viewers per event, and performs at
most 32 line-of-sight rays for at most 32 recipients. A ray is considered only
after the native voxel traversal confirms every crossed block's chunk is loaded,
with a further cap of 64 visited positions. These cosmetic
limits do not reject or re-resolve the actual paid clash.

The receiver independently checks its current dimension, camera, distance and
line of sight. It retains at most four camera envelopes and 64 recent event IDs;
replaying the same event cannot extend an effect. New camera impulses have a
four-tick admission interval. Pause, menus, death, sleep, spectator mode, a
non-player camera, disconnect and world/session replacement cancel effects.
Preferences remain local across reconnects; no effect queue is serialized.

## Qualification

Focused numeric, persistence, accessibility and crowded-event tests accompany
the feature. The existing actual two-Hunter clash fixture also inspects both
native outbound transports, rejects presentation for all denied clash cases,
and requires no duplicate event from the residual damaging projectile.

The integrated source passed all twelve focused presentation unit cases, the
actual paid opposing-projectile/domain native case, and client-source
compilation. Both original native transports received the same single committed
clash event; the denied scenarios received none, and the residual projectile's
later native hit did not replay the event. The original payment, damage, domain,
interruption and custody assertions remained in place.

At published `8328387`, the actual integrated client reached source-bound
framebuffer completion for default-off, shake-only, impact-only and combined
cases, then failed the next round while awaiting original aggression from its
single connected attack. The final independent verifier did not run. The
[retained source-specific evidence](RUNTIME_VERIFICATION_8328387.md) records that
partial observation separately from acceptance.

The later fixture waits for native position acknowledgement, reach, line of
sight and full attack cooldown, then admits at most twelve ordinary connected
attack inputs separated by at least twenty native ticks. It retains each input
and native attack/damage observation and stops only when the original living
opponent has sustained positive native damage and established hostility. It
does not change combat modes, health, defenses, native timers or the one paid
cast pair required in each round. The cause of the earlier missed attack is
not established by this bounded input correction.

Published `a014329` passed all seven actual rendered cases, native lifecycle
interruptions, original preference save/rejoin and the independent source and
paired-framebuffer verification. The downloaded originals passed that verifier
again: seven native pairs, fourteen paid casts, fifty-six PNGs and ten positive
perimeter frames. The [rendered evidence and its limits](CLASH_RENDERED_ACCEPTANCE.md)
retain the earlier failed sources separately. Whole-client frame-time cost,
crowd performance, cinematic time effects and supernatural sky/weather changes
remain outside this qualified presentation slice.
