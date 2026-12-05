# Published checkpoint input binding

`tools/capture_infinite_evolution_checkpoint.py` binds one checkpoint execution
to its published source and actual compiled inputs. It is shared by the whole
checkpoint; feature-specific readers consume the relevant source subset and
their actual native outputs.

Run `capture` after the existing unit/compilation phase, including
`:classes :compileGameTestJava :processGameTestResources`, and before launching
`:runGameTestServer`. The requested source must equal actual Git HEAD. Any
tracked change, staged change or nonignored untracked input rejects the
published-source claim. Every tracked file is hashed, including inputs outside
the feature's immediate Java package. Empty tracked files remain legitimate.

The selected native profile is exactly
`pack-no-cities-no-transport-society-no-tacz`. Class inputs come from:

- `addon/build/classes/java/main`
- `addon/build/classes/java/gameTest-pack-no-cities-no-transport-society-no-tacz`

Processed resources come from the original Gradle `main` and `gameTest`
resource directories. A guessed generic GameTest class directory is not
accepted. The primary mod, native Epic fixture and existing PvP fixture classes,
both mod metadata files and the required core/optional mixin resources must
exist. Linked inputs and oversized inventories are rejected.

The manifest contains source mode `published_commit`, exact HEAD, original
source hashes, all selected class hashes, and processed-resource hashes. It is
compatible with the independent Epic reader. Capture can append its exact
manifest SHA-256 to the GitHub step output file, allowing the later stages to
bind the unchanged manifest itself as well as the source and compiled inputs.

After the native JVM, `verify-unchanged` checks that same manifest hash and
commit, then inventories the same source, class and resource sets. Changed,
added or removed outputs fail the gate. Neither the initial manifest nor an
earlier receipt is overwritten; retries need separate output paths. Ignored
build output and `test-results` do not become untracked source inputs.

The tool captures inputs and detects drift. It does not claim that a native
case ran or passed. The existing checkpoint XML verifier must still require all
named cases, and `verify_epic_physical.py` must verify the default complete set
of five actual Epic journeys. The raw native proof directory, actual XML,
capture manifest, unchanged-input receipt and independent reader report must
be retained together. Original compiled classes and processed resources can be
uploaded once with the checkpoint for direct inspection.

The focused 22 controls use disposable local Git repositories and bounded
binary placeholders only to exercise source/output identity checks. They run
no Java or native server, do not mutate the main repository, and do not establish
a gameplay qualification claim.
