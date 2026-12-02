# Sans Colossus combat core — component checkpoint

This PR adds a dependency-free Java 21 combat scheduler, not a registered Minecraft summon or a completed Colossus. It is scoped to the Sans lead branch. The existing shared wolf/stag summon bodies and family extension controllers have finite lifetimes; the latter also have a four-block registration bound. Do not reuse those finite lifetimes for a sustained dragon or weaken the bounds of unrelated families.

## Rules and integration contract

- Native paid initial admission and world budget must precede admitPaid. The scheduler does not authorize casting, create bodies, or own a resource ledger.
- The server must call advance once per world tick with currently valid, paid owner leases and the earned concurrent limit. Remove returned bodies immediately. Follow the existing owner/session cleanup on unload, death, logout, dimension change or revocation.
- Per summon, 1% maximum native mana every 20 ticks, even on Hold. Zero or failed upkeep dismisses; newest first on insufficient combined upkeep. No fixed lifetime while paid and retained. Missing a full payment interval cannot be caught up for free.
- Claw, bite, tail and physical slam have zero extra mana cost. Only the beam pays 4% native maximum at fire, after one-second telegraph, with the next upkeep reserve retained. Independent cooldowns, shared recovery within a body, and staggered beam starts across bodies. Commands cannot reset committed recovery or replay a strike ticket.
- Follow, Guard, Attack, Hold, Ride and Land command intent is represented; actual navigation, collisions, target geometry, safe dismount, native damage and animation must be implemented by the entity owner. Ride requires explicit attack input. Dismissal is an owner operation, not a free cast.
- The future adapter must debit actual HunterMana through the native server-thread authority; no private mana pool. The integer cost path rounds up and fails closed if an amount is unrepresentable. Uncapped-stat native numeric support remains a separate integration check. Recovery survives replacement within the same owner session; persistent health and native resummon cooldown still need the entity/ownership integration.
- Do not register a usable new ability until exact native paid admission, level 50 + Advanced mastery, sustained attackable body, commands/AI, real hitboxes, dragon model/beam alignment, and cleanup are verified. This PR changes no stable ability IDs, assets, generated catalog or release pins.

## Verification

The two Java files were compiled directly with Java 21 and the standalone checks executed: 3,665 passing assertions, including 3,600 simulated tick checks over three minutes of funded idle upkeep, plus physical versus beam payment, limits, cancellation, stale tickets, stagger, failed payment and invalid numeric inputs. The same checks are wired into JUnit. These are component checks using a mock native balance, not Minecraft gameplay or native payment acceptance. Full Gradle build, native server/client integration and Test Studio release remain pending.

## Second implementation checkpoint

- The prepared `ColossusNativeRuntime` adapter calls the repository's existing native `HunterMana.current/maximum/spend` API. It accepts only a live, exact, funded Sans controller belonging to the same player, world and cast session; it rejects free-cast mode, unrelated sources and invalid ownership. It is not registered or invoked yet. The existing finite anchor must be replaced with a reviewed sustained admission/lifecycle before use.
- `ColossusBeamGeometry` computes a bounded world-space ray from a supplied animated mouth position, clips it to the supplied unobstructed distance and checks actual target bounds against the same centerline. Unloaded/unknown geometry must supply zero. The entity and renderer must supply the real mouth transform and server block trace; this helper does not perform them.
- The native runtime requires a single owner-session instance, server-thread tick ordering, real earned capacity, and entity-managed health, persistence, AI and movement. Neither a new ability ID nor an unlocked summon is introduced. No global combat or enemy-scaling change.

### Local verification receipt

Java 21 standalone compilation and execution: combat controller 3,665 assertions, beam geometry 319 assertions (26 directions, origin/range, target bounds, blocked endpoints, invalid numeric inputs). Geometry checks are also wired into JUnit. The native adapter is source-reviewed against the existing API but not compiled against Minecraft/SoloCraft here. No in-game verification, native payment proof, merged build or Test Studio activation is claimed.

## Third implementation checkpoint — attackable body and motion

- Added native `ColossusBody` (PathfinderMob), separate paid `ColossusLeaseAnchor`, owner-session scheduler retention and swept-volume movement. The anchor checks standard level 50/Advanced mastery, paid funding, ownership and safe body geometry; cleanup retires the body. Native finite controller lifetimes remain unchanged except a narrowly guarded, explicit funded Sans Colossus opt-in.
- Body source includes follow/guard/attack/hold/land intent, collision-aware local ground/flight step selection, target protection, physical strike geometry, a shared synced mouth-ray frame and paid beam resolution. The physical damage attribution and native stats require real integration verification. There is no arbitrary lifetime on the paid anchor. One body is allowed pending earned multi-summon challenges.
- These classes are not yet registered with the entity/ability catalog. A real renderer/model, native registration, paid spawn rollback/transaction review, safe mount/dismount, durable health/defeat recovery across sessions, navigation around complex geometry, compression-aware level eligibility and real native tests remain blocking. Session-only health retention is not a durable anti-healing guarantee. Current follow motion is local obstacle avoidance, not full pathfinding. No other family is made persistent.
- Local Java 21 compilation and execution of the exact motion source/check files: **3,652 assertions passed**. Git blob identities must match the verified files. Minecraft-linked body, anchor and native runtime source has not been compiled against the pinned dependencies; no gameplay acceptance is claimed.

## Fourth implementation checkpoint — original skeletal rig

Added original procedural bone geometry (no donor assets), 12 articulated joints, skull/eye sockets, swept crests, open rib cage, teeth, wings, claws and segmented tail. Two mesh budgets: 15,552 close and 5,328 distant triangles. The renderer reads the authoritative phase and mouth/endpoint frame, and uses the saved Sans material palette. The model shares the default mouth transform with the body and aligns the skull to the actual synchronized ray during charge/fire. Wings/limbs/tail and jaw pose are driven by the existing flight, walk and attack phases. This is a first-pass model; it is not a verified HD art result.

Java 21 local run: 21,593 assertions passed on the exact rig/check files (Git blobs d8631ba261ffff239a67a9e01b4d46c3f0909872 and 7949a995a24efac1c49c6c02832467d15cb48866). Checks include 26 directions, all joint bases, mesh face integrity and attack pose differences. The Minecraft-linked renderer is source only and still unregistered, because native entity registration, paid admission, safety, full client rendering, art review and release checks remain pending. The environment has Java 21 but cannot resolve GitHub from the build container; pinned dependencies are not available for a full native build. No installed game, pack pin or other family was changed.

## Fifth implementation checkpoint — recovery, riding and registrations

Added a versioned player attachment with copy-on-death health fraction and a world-time defeat recovery deadline. Ordinary dismissal/rejoin cannot intentionally refill a wounded body. Defeat recovery is a proposed 60-second world-time delay with 25% starting health; only admitted bodies update the saved state. Unknown versions fail closed. Native save, clone, logout and canceled-spawn behavior still require real tests.

Owner-only mounting and native input intent are wired to the body. The first implementation limits mounted movement to loaded swept volumes with standing passenger clearance and a nearby revalidated supported dismount. Forward plus look pitch controls climb/descent; no automatic attacks are admitted while riding. Voluntary dismissal refuses unsafe dismount; forced lease retirement still uses native dismount/fall behavior if the terrain changed. High-altitude travel, mounted explicit attacks, complete emergency dismount guarantees, input/network and collision verification remain pending.

The body and paid anchor types, attribute listener, dormant family handler and client renderer registrations are now written. Both types are unsaved and cannot be summoned by commands. No native catalogue skill is added yet: real funding, body admission rollback, movement, riding, save/rejoin, target protection and visual acceptance are required. Other family runtimes are unchanged. A separate commit synchronizes only the previously stale Spirit Arsenal derived records from their existing authored JSON, addressing the exact three catalogue-drift errors reported by workflow 46923663029 without changing authored content.

Java 21 local tests on exact source blobs: 3,017 recovery assertions and 35,678 riding-input assertions passed. These verify recovery math, codec, time lock and bounded input/movement selection, not Minecraft gameplay. Native-linked source and registrations remain uncompiled until the hosted build passes.
