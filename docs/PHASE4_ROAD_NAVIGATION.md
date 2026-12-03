# Phase 4 native road directions

Road directions use the saved physical road graph and the existing transport
closure ledger. A nearby generated terminal starts a session for its actual
player and selected destination. Directions only display guidance; they do not
move the player, charge gold, construct roads or load a destination corridor.

## Session and closure ownership

`CityNavigationService` retains the construction plan's exact fingerprint
separately from the path fingerprint. These are different identities: a path
includes its selected corners as well as its plan binding. Comparing them
directly previously ended every session at its first periodic update.

The initial route excludes `TransportState.closedRoadEdges()`. During guidance,
the server updates its cached closure set and reroutes only when a newly closed
cell affects the remaining path. Removing a closure, closing a road already
passed, or changing an unrelated incident does not discard a valid terminal
approach. An existing valid detour can remain after a road reopens.

Rerouting projects the actual player position onto its nearest paved road span
within the road's lane width. It can continue to either endpoint only through
open cells, then uses the existing physical graph. The short projection across
a turning apron must also avoid closed cells. A blocked route ends with an
unavailable message. No fallback connection crosses arbitrary terrain or
requests chunks. Routing work is bounded by the frozen graph and occurs when
an affected closure changes, rather than on every guidance update.

Arrival is checked against the actual endpoint before rerouting: within seven
blocks horizontally and three blocks vertically. A projection onto the last
road segment alone cannot award arrival to a player far above the entrance.
Changing dimension, losing the modern plan or changing its fingerprint ends
the old session. The terminal's **End directions** action removes the same
player's session.

## Retained native proof

The [source-specific receipt](evidence/phase4-native-navigation-0a1e65b.json)
records commit `0a1e65bfad0445e20b3f13b9bddf0b0bf74ddc08` and hashes of the
original [native XML](evidence/phase4-native-navigation-0a1e65b.xml),
[compressed full build log](evidence/phase4-native-navigation-0a1e65b.log.gz)
and [original JUnit XML archive](evidence/phase4-native-navigation-0a1e65b-junit.zip).
That source passed 380 Java tests in 59 suites, client/native compilation and
the one focused native navigation case. Seven Python journey-validator tests
also passed. The native run selected one case from 561 available cases; it is
not a complete native suite result.

`NativeSocietyNavigationGameTests` uses an explicit bounded frozen road fixture
and an actual native player, terminal authority, player-tick hook and outbound
connection. It verifies ordinary guidance across multiple updates, an existing
closure, a new mid-span closure, unaffected approaches, an unavailable detour,
remote request rejection and arrival timing. Player position, native gold and
loaded chunk count remain unchanged by each observed operation. The remote
planned detour stays unloaded. This fixture proves the native service boundary;
it is not naturally generated-world or rendered journey evidence.

The four router cases at that source check connected detours, mid-span
backtracking, blocked/off-road rejection and exact remaining closure cells.
The subsequent commit `a32d294f22401e493545174c5194681950b1821e` adds the short
apron projection guard and a fifth regression for open endpoints separated by
closed cells. The retained `0a1e65b` receipt does not claim that later guard ran.

## Generated-world acceptance

The normal rendered journey fixture now clicks **Road directions** for its
selected bus destination before buying the first bus ticket. It observes the
same native player, session and destination for at least 20 actual server and
player ticks, retains the original `road_directions_active` screenshot, then
clicks **Directory → End directions**. It checks both authenticated replies,
unchanged position/gold and no explicit route requests before continuing the
original paid journeys.

`verify_modern_journeys.py` requires this receipt and its decoded original
capture, binds the player and endpoints to the same vehicle owner and bus
journey, and rejects missing, cancelled or prematurely observed guidance.
Its synthetic negative controls do not substitute for the final source's
actual rendered run. That run and the remaining Phase 4 acceptance lanes stay
separate from the focused evidence above.
