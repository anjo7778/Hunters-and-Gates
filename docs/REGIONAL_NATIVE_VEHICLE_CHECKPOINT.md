# Original regional vehicle checkpoint reconciliation

Food and Society primary files and Minecraft's native entity storage are
separate durability owners. An actual stopped regional carrier can be saved
in Society before its entity chunk has saved the same accident, position and
ticket tag. Loading the older native row must not resume driving or invent a
second body.

## Exact checkpoint and original authority

After the actual original carrier is stopped, empty and registered,
`NativeRegionalVehicleCheckpoint.markObserved` installs a bounded schema-1
marker into its native persistent data. The marker binds the vehicle,
incident, positive generation and original trip. It owns no inventory,
invoice, ticket, payment or recovery progress. The complete actual native
snapshot remains in the existing `TransportState.Vehicle.nativeData` field.

The first Society checkpoint retains that snapshot and the original
incident. Food then records its original recovery custody. The final Society
checkpoint cancels the original ticket and saves a copy of the same snapshot
with only `TRIP` detached. Native component types and installed inventory do
not change at these steps.

The bridge independently decodes the original Food and Society primary files
and requires exact agreement with the live original owners. Authorization
includes the finite unpaid source manifest, original regional route and
receiver, unapplied City receipt, exact vehicle record and original
unresolved incident. Only the following interrupted states qualify:

| Saved original Food state | Saved original Society state | Native snapshot |
| --- | --- | --- |
| `CARRIER` or `AT_DESTINATION` | Exact original materialized trip and travelling vehicle | Same original trip tag and actual accident checkpoint |
| `RECOVERY` for that exact predecessor | Same still-materialized trip and travelling vehicle | Same original trip tag and actual accident checkpoint |
| `RECOVERY` for that exact predecessor | Exact cancelled trip, parked vehicle and no passengers | Same actual accident checkpoint with trip tag absent |

Unknown, conflicting, paid, delivered, rebooked, different-generation or
already picked-up records do not authorize this repair.

## Same incoming native body

The original `EntityJoinLevelEvent.loadedFromDisk()` flag reaches the road
owner. Native Minecraft posts this event before registering the incoming
UUID or section. Only an actual disk join whose original vehicle already
contains a checkpoint marker uses this repair. Other joins retain their
existing policy.

The native helper requires the same incoming Automobile UUID and generation,
an unpublished body with no passengers or generated hitboxes, and no current
visible or HIDDEN native owner of that UUID. It never constructs or publishes
another vehicle.

An **absent incoming marker** can identify an older native row. The helper
validates the complete original snapshot, finite bounded position and motion,
stopped speed and exact identities. It also requires identical original
frame, wheels, engine, front attachment type, rear attachment NBT and saved
original front attachment. Those checks prevent the native load method from
running an attachment removal callback that could drop or duplicate items.
It then calls the native load method on that same incoming object, restoring
the exact already-observed position and native state before registration.

A **matching incoming marker** is evidence that the native row may be a later
actual save. Its position and installed components remain intact. Only an
independently cancelled original trip can detach its obsolete matching trip
tag. A still-materialized checkpoint requires the exact incoming trip tag.
A present malformed or different marker is a conflict, never permission to
overwrite the incoming body.

The native manager can register the restored original object at its saved
position in a HIDDEN section without requesting terrain chunks. This retains
the only original publication opportunity even when that saved scene is not
yet visible. It does not prove ticking, movement, pickup, tow progress or
arrival. All ordinary physical and independently funded recovery gates still
apply after the same body becomes observable.

## Marker lifetime

An existing conflicting marker cannot be replaced within the same journey
and generation. The two original road admission paths clear it only when
they assign a genuinely new native generation, before taking the new
authoritative snapshot.

There is also an earlier save cut: native entity storage can save the new
marker before the first Society checkpoint succeeds. The existing
missing-incident path clears such an orphan only after both independent
original owners prove the unchanged materialized carrier, the absence of
that incident and every conflicting recorded checkpoint, and no recovery
custody for that marker. Otherwise it preserves both marker and accident
tag, keeping the body stopped. Completed predecessor recovery references on
a replacement carrier are distinct from the new marker and remain intact.

If live ticket cancellation succeeds but its final Society save fails, the
actual body can still retain its old trip tag. A later parked retry removes
that tag only after independent primary verification of the exact cancelled
checkpoint. A non-destroying native departure preserves the already detached
original snapshot while that matching stale body tag remains; it cannot
recapture the tag over the cancelled record. Genuine native destruction still
uses its original inventory-drop and wreck path.

Original accident interruption remains reachable independently of the City
medical response loop: the active road tick handles an actual accident tag
before its normal cargo-driving guard and calls public incident preparation.
The dedicated original police response and tow still require their actual
workers, physical attendance, funding and current native route evidence.

## Verification scope

`RegionalVehicleCheckpointTest` exercises nine pure NBT controls: original
round trips, missing-marker replay, later native-state retention, conflicting
identities and versions, attachment/inventory mismatch, malformed or moving
snapshots, exact cancelled-trip detach and refusal of a missing materialized
trip tag. These tests do not establish a native collision or a disk restart.

`NativeRegionalVehicleCheckpointGameTests` contains two separate controls
using real Automobile entities, original native NBT and actual native section
registration. They exercise registered-body marking, same-object restore,
HIDDEN registration/reveal, duplicate UUID refusal, exact installed chest
inventory without dropped items, later-state retention and conflict
refusals. Their explicitly declared snapshot fixture supplies no claim of
independently saved primary authority or an actual driven accident. Runtime
execution results must be reported for their exact tested source separately
from compilation or the original-owner authorization controls.

Both checkpoint controls and the two original receiver/recovery body controls
[passed with normal native shutdown on `519d94a6`](verification/regional-native-body-controls-519d94a6-passed/README.md).
The complete ordinary suite on that same production source passed 1,667 tests,
including fifteen original-owner save-boundary and refusal controls. The
earlier four-control invocation that passed assertions but stalled during
shutdown is retained separately; its cause remains unproven.
