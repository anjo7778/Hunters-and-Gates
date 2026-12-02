# Private Kuro check on Windows

This is a source-reviewed procedure for a **display-capable Windows machine**.
It has not been executed against the private artwork in the cloud workspace:
that environment cannot create the display socket required by the native
client. The original private render and physical playtest remain pending.

Use implementation commit
`e00aa1e2f8aa7c28ad411046caeaf0e93f2b2c8d`. The separate checkout below uses its
real [Windows wrapper](../addon/gradlew.bat), not the managed Test Studio
instance. The [wrapper properties](../addon/gradle/wrapper/gradle-wrapper.properties)
pin Gradle 9.2.1 and its distribution checksum; no separate Gradle installation
is required. The [native task](../addon/build.gradle) compiles the development
addon and prepares only its disposable `addon/build/client-test-world` folder.
Each rerun recreates that folder.

## Prerequisites and exact original input

- Git, JDK **21**, and Python **3.12** with the Windows `py` launcher.
- A working native desktop display and access to download the pinned mod,
  Gradle, NeoForge and Minecraft dependencies. These Python tools use the
  standard library; no `pip install` step is required.
- The unchanged `Kuro_Crimson_Techwear_1024_crown_fixed.appearance (1).json`
  on the local machine, outside the new checkout. Its SHA-256 must be
  `f922fdf728c6acc6c8e188be822930f593ae794dd91aa3e418f20245b1202993`.

The original Studio v2 project is **Classic / Cinematic**, with a 1024 PNG and
`artworkFirst=false`. Preserve its stored `bodyContour=false`: the original
Cinematic rule enables the effective contour. Do not convert it to Slim or
edit/export a replacement to satisfy a test. Chest depth is 0.85, width 1.0
and position 7.85. The file hash below enforces the exact original bytes.

## Run in local PowerShell

Use an ordinary local terminal. If `CI` or `GITHUB_ACTIONS` exists, stop;
the native probe and private verifier reject either variable even when its
value is empty or false. Do not remove markers to bypass this guard.

Replace the two example paths for the installed JDK and original project.
The new checkout directory must not already exist. Do not point it at a
launcher profile, save folder or the managed Test Studio instance.

```powershell
$ErrorActionPreference = 'Stop'

if ((Test-Path Env:CI) -or (Test-Path Env:GITHUB_ACTIONS)) {
    throw 'Private-profile testing requires an ordinary local non-CI session. Do not remove CI markers to bypass the guard.'
}

$expected = 'e00aa1e2f8aa7c28ad411046caeaf0e93f2b2c8d'
$originalProjectSha = 'f922fdf728c6acc6c8e188be822930f593ae794dd91aa3e418f20245b1202993'
$testRoot = Join-Path $env:USERPROFILE 'hg-phase2-e00-private'

# Replace these two example paths.
$env:JAVA_HOME = 'C:\Path\To\jdk-21'
$project = (Resolve-Path -LiteralPath 'C:\Path\To\Kuro_Crimson_Techwear_1024_crown_fixed.appearance (1).json').Path

if (Test-Path -LiteralPath $testRoot) {
    throw 'Choose a new empty test-checkout location.'
}

$javaVersion = @(& "$env:JAVA_HOME\bin\java.exe" --version)
if ($LASTEXITCODE -ne 0 -or $javaVersion[0] -notmatch '^(openjdk|java) 21(?:[.\s]|$)') {
    throw 'Set JAVA_HOME to a JDK 21 installation.'
}
py -3.12 --version
if ($LASTEXITCODE -ne 0) { throw 'Python 3.12 prerequisite failed.' }

$projectBeforeHash = (Get-FileHash -LiteralPath $project -Algorithm SHA256).Hash.ToLowerInvariant()
if ($projectBeforeHash -ne $originalProjectSha) {
    throw 'The selected file is not the exact unchanged original Kuro project.'
}

git clone --no-checkout https://github.com/anjo7778/Hunters-and-Gates.git $testRoot
if ($LASTEXITCODE -ne 0) { throw 'Clone failed.' }

Set-Location -LiteralPath $testRoot
git checkout --detach $expected
if ($LASTEXITCODE -ne 0) { throw 'Exact-source checkout failed.' }

$actual = git rev-parse --verify HEAD
if ($LASTEXITCODE -ne 0 -or $actual -ne $expected) {
    throw 'Unexpected source commit.'
}
$sourceStatus = @(git status --porcelain)
if ($LASTEXITCODE -ne 0 -or $sourceStatus.Count -ne 0) {
    throw 'The test checkout is not clean.'
}

$selected = Get-Content -LiteralPath $project -Raw -Encoding UTF8 | ConvertFrom-Json
if ($selected.settings.body -ne 'classic' -or $selected.mode -ne 'cinematic') {
    throw 'The selected original must retain Classic/Cinematic settings.'
}

py -3.12 tools/fetch_addon_dependencies.py --full-pack
if ($LASTEXITCODE -ne 0) { throw 'Pinned dependency verification failed.' }

$env:HG_PHASE2_APPEARANCE_PROJECT = $project
$env:GITHUB_SHA = $actual

.\addon\gradlew.bat -p .\addon --no-daemon --max-workers=2 '-PfullPackRuntime=true' runClientSmoke
if ($LASTEXITCODE -ne 0) { throw 'Native client run failed.' }

py -3.12 tools/verify_client_smoke.py
if ($LASTEXITCODE -ne 0) { throw 'General native-client evidence failed.' }

py -3.12 tools/verify_phase2_appearance.py --local-profile --expected-source $expected
if ($LASTEXITCODE -ne 0) { throw 'Private-profile Phase 2 evidence failed.' }

if ((Get-FileHash -LiteralPath $project -Algorithm SHA256).Hash.ToLowerInvariant() -ne $originalProjectSha) {
    throw 'The original project changed during the run.'
}
$sourceStatus = @(git status --porcelain)
if ($LASTEXITCODE -ne 0 -or $sourceStatus.Count -ne 0) {
    throw 'The source checkout changed during the run.'
}
```

The [dependency downloader](../tools/fetch_addon_dependencies.py) checks the
committed byte size and SHA-256 of every selected dependency. Gradle checks
the pinned runtime bytes again before compilation and verifies configuration
hashes before launching. Keep both environment variables set through both
verifiers; keep the original project unchanged throughout the run.

Let the automated client finish and close itself. Do not resize its window or
supply keyboard/mouse input during its synthetic sequence. The task can close
after a failed assertion too, so a closed window alone is not acceptance:
the native task and **both** verifiers must exit successfully.

## Inspect the local result and retain its limits

The output is under the new checkout:

```text
addon\build\client-test-world\client-evidence\
```

The [general verifier](../tools/verify_client_smoke.py) checks the complete
native client receipt. The [private Phase 2 verifier](../tools/verify_phase2_appearance.py)
checks the selected project and embedded PNG hashes, exact effective body
settings, Classic model, dimensions and actual saved selection after rejoin.
It also retains the combat, parkour, camera, controls, native geometry and
render-budget assertions. Initial synthetic 64/1024/8192 texture tests remain
required; the private file replaces only the selected-project cases.

Review the original private captures for chest/body shape, first-person arms,
armor, clothing edges and animated poses. Keep the project, captures, raw logs
and local paths on that machine; do not commit or upload them to public GitHub
or Actions artifacts. The commands invoke no upload or managed-pack installer.

Successful automation is distinct from physical keyboard/mouse testing and
subjective first-/third-person camera and combat acceptance. Those still need
an actual local playtest, including stairs, low ceilings, tight corridors,
obstacles, weapon transitions and casting. Eye blinking remains optional.
This procedure does not merge source, publish a release, validate a downloaded
public JAR or activate/update the managed Test Studio pack. Continue from the
[completion gates](PHASE2_NEXT_CHAT_HANDOFF.md#completion-gates) afterward.
