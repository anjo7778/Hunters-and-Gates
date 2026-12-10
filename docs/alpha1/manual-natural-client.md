# Manual Alpha 1 client and passive journey observation

`runAlpha1NaturalClient` opens a development client at the normal title screen.
It loads the reviewed reduced Alpha dependencies and production Alpha profile,
makes the optional generated resource-pack ZIPs available, and enables the passive
`Alpha1NaturalJourneyObservation` from the client test source set. It does not
create or select a world, press a control, start a fixture/watchdog, relocate a
player, grant resources or change progression.

This is a way to collect observations during actual manual play. It is **not a
packaged-JAR client test or an automatic natural-survival acceptance**. The
full [natural survival route](natural-survival-qualification.md) and independent
review of its causal actions still apply. `runAlpha1Client` remains the separate
automatic rendered component and must not be used as the manual launcher.

## Windows PowerShell: fresh development session

Use a clean checkout of the exact source being qualified, Java 21, Git and
Python 3.11 or later. `JAVA_HOME` must name the installed Java 21 directory.
Run these commands from that checkout's root. The Python launcher command below
selects its actual Python executable for the Gradle preparation tasks.

```powershell
$ErrorActionPreference = 'Stop'
$AlphaSource = (git rev-parse HEAD).Trim()
if ($LASTEXITCODE -ne 0) { throw 'Open the intended source checkout first.' }
if (git status --porcelain --untracked-files=all) { throw 'Commit or isolate the local source changes first.' }
$env:GITHUB_SHA = $AlphaSource
$AlphaPython = (py -3 -c 'import sys; assert sys.version_info >= (3, 11); print(sys.executable)').Trim()
if ($LASTEXITCODE -ne 0) { throw 'Python 3.11 or later is required.' }
& $AlphaPython tools/fetch_addon_dependencies.py --full-pack
if ($LASTEXITCODE -ne 0) { throw 'Original dependency verification failed.' }
$AlphaRun = [guid]::NewGuid().ToString()
Write-Host "Retain this source: $AlphaSource"
Write-Host "Retain this natural-client UUID: $AlphaRun"
& .\addon\gradlew.bat -p addon --no-daemon -Palpha1Runtime=true `
    "-Palpha1NaturalRun=$AlphaRun" "-PcityPackPython=$AlphaPython" `
    -PfoodHeap=4G :runAlpha1NaturalClient
if ($LASTEXITCODE -ne 0) { throw 'The client process or its preparation failed; preserve its directory and logs.' }
```

The run uses `addon/build/alpha1-natural/<UUID>`. Omitting
`-Palpha1NaturalRun` generates a new UUID; the preparation output reports it.
The directory must not already exist for a fresh invocation. The dependency
fetch also obtains compile APIs used by the development project; the selected
Alpha runtime still excludes physical transport and uses exactly its reviewed
24 external archives. The source-built first-party addon and its provider stay
development outputs, not an installed production addon JAR.

At the title screen, create a **new normal Overworld Survival** world with
generated structures and seed **9**, leaving cheats disabled and the reviewed
native progression defaults intact. Give the world a recognizable name. Use
Minecraft's actual Controls screen to inspect the installed combat/movement
bindings, then follow the documented survival route with physical inputs.
Do not copy another save into this session. The development username is fixed
as `HG_Alpha1_Play` so a deliberate restart keeps the same development player.

The task enables only `huntersgates.alpha1NaturalObservation=true`; it never
enables `huntersgates.alpha1Client`. The test entrypoint requires exactly one
client mode and rejects combinations of manual observation with an automatic
fixture. Client settings remain ordinary native settings. The existing Alpha
development runtime uses the requested heap (4 GiB above) and a two-processor
JVM cap; record those conditions rather than treating its performance as a
measurement of the packaged Windows client.

### Optional art packs

None of the copied ZIPs is required for the baseline natural-survival test.
They start **disabled** because the manual launcher does not create or alter
the native resource-pack selection. Keep them disabled for the baseline run.
The automatic Alpha rendered component likewise copies these files without
activating them; the separate historical artwork fixture owns activation tests.

For a deliberately separate visual variant, use **Options → Resource Packs**
to enable the chosen ZIPs and wait for the native resource reload to finish.
The available names are `HG-City-Architecture.zip`, `HG-City-Roads.zip`,
`HG-Dungeon-Environments.zip`, `HG-SLR-Skill-Art.zip`,
`HG-Forgeworks-Materials.zip`, `HG-EpicFight-Skill-Art.zip`,
`HG-WoM-Skill-Art.zip` and `HG-HunterSociety-Office-Materials.zip`.
Record the selected names and their visible priority order, capture the
selection screen, and retain the corresponding `resourcePacks` entry in
`options.txt` with that variant's evidence. The launcher preserves native
options on resume. A passive state trace does not attest which textures were
active; neither copying ZIPs nor this manual variant certifies visual acceptance.

## Deliberate whole-process resume

Use **Save and Quit to Title**, then **Quit Game**, and wait for Gradle to return.
Keep the same checkout path, source commit and complete session directory. In
a new PowerShell session, set `$AlphaRun` to the UUID retained above, then run:

```powershell
$ErrorActionPreference = 'Stop'
$AlphaRun = 'REPLACE-WITH-THE-RETAINED-LOWERCASE-UUID'
$AlphaMarker = Get-Content ".\addon\build\alpha1-natural\$AlphaRun\alpha1-natural-client.json" -Raw | ConvertFrom-Json
$env:GITHUB_SHA = $AlphaMarker.source_commit
$AlphaPython = (py -3 -c 'import sys; assert sys.version_info >= (3, 11); print(sys.executable)').Trim()
if ($LASTEXITCODE -ne 0) { throw 'Python 3.11 or later is required.' }
& .\addon\gradlew.bat -p addon --no-daemon -Palpha1Runtime=true `
    "-Palpha1NaturalRun=$AlphaRun" -Palpha1NaturalResume=true `
    "-PcityPackPython=$AlphaPython" -PfoodHeap=4G :runAlpha1NaturalClient
if ($LASTEXITCODE -ne 0) { throw 'Resume failed; preserve the retained session unchanged.' }
```

Open that session's existing world through the normal Singleplayer screen and
continue useful gameplay. Resume verifies the clean exact source/tree, its
own marker, same UUID/path/username, selected runtime identities and original
archive hashes. It verifies the reviewed configuration values and resource
packs, allowing native TOML comments/default expansion and the original
Lightman's Currency text parser's permitted expansion. It performs no writes
to the retained directory. Changed reviewed policy, missing or changed inputs,
linked saves, an unmarked folder, or an arbitrary path fail before launch.
It also rejects additional regular `.jar` files (case-insensitive suffix) in
the session's `mods` directory, matching the pinned native loader's actual
additional-mod discovery. The development dependencies already come from the
verified Gradle runtime; a second copy there would also be refused.
The task never repairs an old session into compliance or adopts a Studio or
managed launcher directory.

Each client process writes a new observation JSON in
`alpha1-natural-evidence`. Preserve both processes' files, logs, original
`alpha1-natural-client.json` and the actual screenshots/recordings needed to
review the route. The observer's source, run, player UUID and world-path/player
fingerprint help join those records. Repeated logins within one process remain
different from a whole-process restart. A marker does not prove fresh world
creation or earned rewards, and the observer always reports
`natural_survival_accepted: false`.

## Packaged Windows client: separate manual installation

`tools/alpha1_candidate_delivery.py` prepares the actual unpublished candidate
files into a new folder that does not yet exist, inside an existing parent. It
requires the prepared candidate descriptor, the
exact matching clean source checkout and the actual built addon identity. For
example, after replacing the paths and identities with the reviewed candidate:

```powershell
& $AlphaPython tools/alpha1_candidate_delivery.py `
    --candidate 'C:\AlphaCandidates\REVIEWED-CANDIDATE' `
    --destination 'C:\AlphaPlaytests\NEW-EMPTY-DESTINATION' `
    --source 'REVIEWED-FULL-SOURCE-SHA' --addon-sha256 'REVIEWED-ADDON-SHA256'
if ($LASTEXITCODE -ne 0) { throw 'Candidate preparation failed.' }
```

That tool copies 25 production archives (the addon plus 24 reviewed external
dependencies), configurations and `ALPHA1-CLIENT.txt`. It does not install a
Minecraft launcher or NeoForge, select an account, or launch the game. Use the
player's existing account in a separate manual **Minecraft 1.21.1 / NeoForge
21.1.259 / Java 21** client profile whose game directory is the newly prepared
folder. Create a new qualification world there and collect its real launch,
controls, gameplay, persistence and target-platform performance evidence.

The passive observer and launcher above are test-source code, absent from the
production addon. Adding `-Dhuntersgates.alpha1NaturalObservation=true` to a
packaged launcher does not install an observer. A successful development run
therefore does not close packaged-artifact or Windows delivery acceptance.
Neither path publishes a release or activates Test Studio.
