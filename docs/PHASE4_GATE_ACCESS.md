# Phase 4.2 gate access and permissions

**Status: development implementation.** Use the exact candidate's workflow
results and the acceptance requirements below when reviewing readiness. This
guide describes the implemented command interface and its validation boundaries;
it is not a release or pack-activation attestation.

Gate access adds temporary, explicit permissions around the existing native
gate system. Native gates, guild ownership and entry actions remain in charge of
their existing behavior. The command interface is registered only when Hunter
Society is present; the existing native gate screen is unchanged.

The current adapter targets **Minecraft 1.21.1**, **NeoForge 21.1.259**, **Java 21**,
**Solo Leveling: Reawakening 1.3.3** (`SLR1.3.3.jar`) and **Hunter Society 1.0.11**
(`SLHS-1.0.11.jar`). The native SLR/Society files are pinned by size and SHA-256 in
[pack.lock.json](../pack.lock.json); the additional integration dependencies are
pinned in [addon/dependencies.lock.json](../addon/dependencies.lock.json).

## Using a nearby gate

Stand within **16 blocks** of a gate in the **Overworld**. Commands use the
nearest currently loaded gate; they do not search distant terrain or generate
chunks. If several gates are close together, move nearer the one you intend to
manage and inspect its status before changing anything.

Use `/huntergates` or `/huntergates status` to read that gate's ownership,
additional restrictions and your permission status. `/huntergates help` explains
the commands in game.

| Command | Purpose and authority |
| --- | --- |
| `/huntergates` | Show the nearest gate's status. |
| `/huntergates status` | Same status view, explicitly selected. |
| `/huntergates help` | Show practical instructions and command syntax. |
| `/huntergates permit <solo\|party\|both>` | Request Association permission for one native world cycle, subject to current eligibility. This is not an unrestricted self-grant. |
| `/huntergates grant <player> <solo\|party\|both> <days>` | Grant entry for 1–30 world cycles. A native guild master controls their guild's gate permissions; the world owner controls permissions for authority-restricted gates. |
| `/huntergates revoke <player>` | Revoke a permission under the issuer's current authority. |
| `/huntergates policy <public\|association\|government>` | Change the gate's additional civic restriction. Restricted to the world owner by the existing country-policy ownership check. |

The `player` argument identifies an **online player**. Saved permissions use the
recipient's UUID, so their identity does not depend on keeping the same name.

`solo` and `party` authorize different entry modes; `both` covers either mode.
Permission lifetimes use the simulation's native world-cycle clock, not elapsed
real-world hours. A one-cycle permission expires when that clock reaches its
recorded expiry; it does not promise a full real-time day. Eligibility and any
remaining entry restrictions are checked again when the gate is used.

Every human member of a player party needs their own applicable permission.
The leader's permit does not cover the roster; party start rechecks each member
alongside the native readiness, online and distance rules. A one-person player
lobby with no NPC helpers uses **solo** permission; a group or a lobby with native
NPC helpers uses **party** permission. Choosing the party action alone does not
turn a solo entry into a party-authorized entry. Expiry or revocation
blocks a new entry, while return travel from an already committed raid remains
available.

### Association permission example

```text
/huntergates status
/huntergates permit solo
/huntergates status
```

The service can deny the request if the nearby gate or the Hunter's current
eligibility does not permit Association issuance. Self-service Association
issuance requires native awakening and an active Hunter license recognized by
the gate's current country. A command success means that
permission was issued; entering the gate is still a separate native action.

### Grant and revoke example

A currently authorized issuer can grant a nearby gate's party permission to an
online Hunter named `Alex` for two world cycles, then revoke that permission:

```text
/huntergates grant Alex party 2
/huntergates revoke Alex
```

Changing a civic policy does not transfer native guild ownership. In particular,
`policy public` removes the additional civic restriction; it does not make a
guild-owned gate unowned or replace the native entry rules.

Adding an `association` or `government` restriction requires an **unowned gate**
inside a generated country's jurisdiction. The world owner can remove an existing
restriction with `policy public` even if native guild ownership is present.
Native claims are blocked while an authority restriction remains in place.

### Native paid solo override

The native gate screen's **paid solo override** is a separate native action.
The permission commands neither charge that override fee nor convert a solo
override into party permission. Use the native screen for that existing option;
use the status command to inspect the additional gate restrictions.

## Implementation boundaries

`GateCommands` resolves the nearby loaded gate and passes every mutation to
`GateAccessService`. The command tree's visibility and argument suggestions are
not authorization. Grant and revoke recheck the issuer's identity, location,
current native ownership and civic authority. A grant records the recipient's
permission; it does not awaken or license the recipient. Their current civic
eligibility and remaining native entry requirements are checked when they use
the gate. Association self-requests also check the requesting Hunter's awakening
and recognized active license before issuance.

`CountryServer.canEdit` supplies the existing world-owner policy rule. An
operator permission level alone does not grant this authority. Grant and revoke
also require current native guild ownership or the appropriate civic authority;
being able to type or see a command does not establish either.

`GateRightsState` keeps bounded civic restrictions and temporary permission
records in the existing civic persistence model. Records distinguish guild,
Association and government authority, entry mode, recipient UUID, issue cycle
and expiry cycle. Guild grants are bound to their ownership identity; civic
grants are bound to the current restriction's mandate. Expiry, revocation,
ownership transitions and policy changes must be rechecked rather than trusting
an earlier status response.

Autonomous native gate selectors currently skip civic-restricted sites. These
selection methods have no candidate-specific permission context, so this
implementation does not authorize them from a gate-wide permit or the player's
permission. Candidate-aware autonomous permit management remains later work.

The native entry integration applies this permission decision at the actual
entry boundary. It must preserve native costs, gate state and the remaining
native entry conditions. A permission is not a gate claim, a mining concession,
a raid completion or a reward. This implementation provides no command to seize
a gate, create a dungeon, grant mining ownership or fabricate an entry outcome.

## Accepted scope for this implementation

The scope is nearby player entry permissions, owner-authorized civic restrictions,
revocation, expiration and persistence with the optional Hunter Society runtime.
Command feedback must distinguish a permission grant from actual successful gate
entry. The native GUI and native ownership model remain unchanged.

Physical Association buildings, gate containment facilities, mining rights,
ownership auctions, civilian travel and broader autonomous NPC gate-management
work retain their own later implementation and acceptance requirements.

## Local validation record

The implementation must not be called complete from this document or from
compilation alone. The current local candidate is
**`12ba89d8fb89afb3ddfb2f7a82fd43c5897d5543`**. The results below are local checks
of the Phase 4.2 implementation, not a hosted
exact-source acceptance or a full Phase 4 attestation.

| Local check | Observed result |
| --- | --- |
| Production and unit-test compilation | `compileJava` and `compileTestJava` passed with the pinned full-pack/city dependencies. |
| Integrated-client source compilation | `compileClientTestJava` passed, including the new real-owner command and save/rejoin probe. |
| Complete Java unit suite | **217 passed**, zero failures, errors or skips, across 32 XML suites. |
| New gate-rights unit suite | **14 passed** in `GateRightsStateTest`, included in the 217 total. |
| Full-pack/city native suite | **409 passed**, including **12 gate-rights native tests**. |
| Optional Hunter Society absent | **242 passed**, zero failures/errors/skips, in a separate worktree at the same local candidate. |
| Python repository suite | **230 passed**, including the new gate-evidence rejection tests. The earlier pre-client-probe run passed 227. |
| Client evidence verifier tests | **37 passed**, including three new methods covering incomplete authority, replacement persistence, changed identity/expiry and invalid lifecycle order. |

The Java command was `compileJava compileTestJava test`, with
`-PfullPackRuntime=true -PcityRuntime=true`. Its Gradle run completed in 24 seconds;
the native-test source set was deliberately left for the coordinated native run.
The later client compilation completed in 10 seconds. The complete Python suite
completed in 48.479 seconds; that suite validates code and evidence handling, not
native gate entry itself. The subsequent coordinated native run passed all 409
tests after correcting a test fixture's third-gate chunk visibility.
The native and optional-absence servers saved every dimension and shut down
normally. The absent-Society run contains the expected missing-target warnings
for optional pseudo-mixins, with no fatal classloading or mixin-application error.

The initial native attempts retained their failures. Their causes were test
fixture coordinates, chunk entity visibility, and reusing a disposable city
world whose generation had already completed. The final suite used a fresh
world and a native-loaded capital chunk; it did not weaken production checks,
assertions, city thresholds or deadlines. City native suites require fresh
disposable worlds because their first-generation assertions intentionally do
not accept previously restored generation as new work.

### Integrated client acceptance protocol

The new client probe runs around the existing actual singleplayer save and reopen.
It uses the real connected world owner and the Hunter license already registered
through the scenario's Association widget. A persistent native portal is placed
near that player inside a generated country's jurisdiction. Authenticated
Brigadier commands use permission level **0** to configure a government
restriction, grant and revoke entry, clear the restriction with `public`, then
request an Association `both` permit. Assertions check command results and
authoritative state without depending on fixed English feedback text.

The probe keeps only the gate UUID and immutable expected rule/grant records in
memory. After the existing world closure and reopen, it requires a newly loaded
entity with that UUID and the exact saved country, restriction, mandate,
recipient, authority, mode and expiry. It does not recreate the gate, substitute
a saved-data carrier or restore a manufactured permit. If the world clock crosses
the original expiry during reopening, the restored permission must correctly
deny new entry rather than silently renew itself.

Each command checks that currency, guild membership, registration, inventory,
native ownership and mining state remain unchanged. After reconnect, a real
status command sends feedback to the connected client; the required
`gate_access_status` frame records that same synchronized gate and its received
chat. Cleanup revokes the test permit, makes that gate public and removes only
the disposable portal. This proves authenticated server command dispatch and
client feedback; it does not claim physical keyboard entry, a client command
packet, generated dungeon combat or a completed raid.

The probe runs in the rendered-client workflow for each candidate. Its
`gate_access` evidence is required by the client verifier, with identity,
authority, original expiry, unchanged funds and real lifecycle ordering checked.
For local rendering, the temporary display harness restricts Xvfb's TCP sockets
to loopback and retains MIT-cookie authentication; both authenticated access and
rejection of a missing-cookie client were verified. That harness is scratch test
infrastructure and is not included in production code or the pack.

## Required acceptance for a review candidate

A ready candidate needs successful current-source unit/Python, native,
optional-absence, rendered-client and packaging jobs. The rendered client must
produce the authenticated host-command, original-permit save/reopen and received
status evidence described above; compilation alone is insufficient. The
existing city and compatibility jobs remain required and retain their thresholds.
The pull request's checks identify the hosted source SHA and downloadable
evidence for that candidate.

The native recorded-clear fixture exercises an instrumented completion boundary;
it is not generated-dungeon or combat acceptance. The earlier Phase 4.1 city
record likewise retains its city-generation scope. See the
[native contract audit](PHASE4_GATE_ACCESS_NATIVE_AUDIT.md) for the exact entry,
payment, ownership and persistence APIs underlying this implementation.
