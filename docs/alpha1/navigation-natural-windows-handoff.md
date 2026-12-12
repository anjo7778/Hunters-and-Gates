# Registered Gate navigation: local Codex and Windows playtest handoff

This is an execution handoff, **not a completed playthrough or an acceptance
receipt**. It qualifies the earned Gate navigation, reward, recovery and reopen
journey on the final reviewed source of
[PR #341](https://github.com/anjo7778/Hunters-and-Gates/pull/341).
The root reviewer must supply the final commit and artifact identities below.
Do not substitute a moving branch, an earlier passing source, or a prepared
GameTest player. The separate full Cartenon → level 40 → Igris qualification
remains described in [natural survival qualification](natural-survival-qualification.md).

## 1. Establish what local Codex can actually operate

In the local Windows Codex session, inspect the tools that are genuinely
available for the installed Minecraft/Test Studio environment. Verify whether
they can observe the Minecraft window and send ordinary keyboard/mouse input.
A shell, a repository connection, or a launcher installation does not establish
that capability. Do not invent remote-control endpoints or probe unrelated
accounts/sessions. If only preparation or launch is supported, complete those
steps and report the exact missing input/observation capability; retain the
profile and evidence for actual player input.

The source-review host could not start its disposable X display: creating an
AF_UNIX socket was denied with `Operation not permitted`, before any client
opened. Its attempted display is not rendering or input evidence. CI's supported
Xvfb rendered component remains useful for its declared component scope; logs,
test assertions and screenshots alone cannot certify this playthrough.

| Identity to retain before launch | Supplied value |
| --- | --- |
| Final reviewed PR #341 source commit and tree | Root reviewer to supply |
| Production addon filename, version, SHA-256 and size | Root reviewer to supply |
| Prepared candidate directory/descriptor and dependency/configuration hashes | Root reviewer to supply |
| Run UUID, exact checkout path and new client profile path | Record locally before launch |
| Java/NeoForge versions, Windows version, hardware and memory settings | Record actual values |
| Actual player identity and new world name/seed/path | Record during native world creation |

Use a new disposable profile and a new normal Overworld Survival world, seed
**9**, generated structures enabled and cheats disabled. Keep the reviewed
progression/currency policy and optional art packs disabled for the baseline.
Preserve existing installations, player saves, controls and account data. Do
not reset, copy in, or repurpose a player's old world to accelerate the route.

## 2. Choose and label the launch being exercised

### Development client with passive observation

Use a clean checkout at the supplied full commit, Java 21 and Python 3.11+.
The following PowerShell commands refuse an unspecified source. The complete
launcher contract is in [manual natural client](manual-natural-client.md).

```powershell
$ErrorActionPreference = 'Stop'
$AlphaSource = 'ROOT_TO_SUPPLY_FINAL_FULL_COMMIT'
if ($AlphaSource -notmatch '^[a-f0-9]{40}$') { throw 'Supply the reviewed final commit first.' }
if ((git rev-parse HEAD).Trim() -ne $AlphaSource) { throw 'Wrong source checkout.' }
if (git status --porcelain --untracked-files=all) { throw 'Use clean committed source.' }
$env:GITHUB_SHA = $AlphaSource
$AlphaPython = (py -3 -c 'import sys; assert sys.version_info >= (3, 11); print(sys.executable)').Trim()
if ($LASTEXITCODE -ne 0) { throw 'Python 3.11+ is required.' }
& $AlphaPython tools/fetch_addon_dependencies.py --full-pack
if ($LASTEXITCODE -ne 0) { throw 'Dependency verification failed.' }
$AlphaRun = [guid]::NewGuid().ToString()
Write-Host "Retain source $AlphaSource and run $AlphaRun"
& .\addon\gradlew.bat -p addon --no-daemon -Palpha1Runtime=true `
    "-Palpha1NaturalRun=$AlphaRun" "-PcityPackPython=$AlphaPython" `
    -PfoodHeap=4G :runAlpha1NaturalClient
if ($LASTEXITCODE -ne 0) { throw 'Preserve the failed session and logs.' }
```

This opens the normal title screen with the passive observer only. Create and
play the world through its real controls. It is a development-source launch,
not execution of the packaged addon JAR. Do not use `runAlpha1Client`: that is
the separate automatic fixture. The development username remains
`HG_Alpha1_Play` across deliberate resumes.

### Actual packaged Windows client

Prepare the supplied candidate into a new directory using
`tools/alpha1_candidate_delivery.py --candidate <reviewed-candidate> --destination <new-directory> --source <full-commit> --addon-sha256 <actual-hash>`.
Retain its successful receipt. Use a separate existing launcher profile for
Minecraft **1.21.1**, NeoForge **21.1.259**, Java **21**, with that directory as
its game directory. This tool copies verified artifacts; it does not install
a launcher, choose an account, or control the client.

The passive test observer is absent from the production addon. A JVM property
cannot add it to a packaged client. Keep packaged Windows evidence distinct
from development observations. Record actual launch, ordinary controls,
frame/tick/memory behavior and process reopen; do not infer them from delivery
or dedicated-server checks.

## 3. Play the earned navigation route

Inspect the installed **Options → Controls** mappings first, including attack,
use, movement, combat mode/class skills and **Open Hunter Tablet**. Native
Society and SLRDungeons declare conflicting H defaults, so do not assume that
pressing H opens the required screen. Use the actual chosen bindings. Review
the HUD at GUI scale **2** and a compact supported window size.

| Step | Ordinary action and evidence to keep |
| --- | --- |
| Awaken and register | Walk to the generated Association evaluator. Hold the real contact control, wait for its result, use **ACCEPT RESULT**, then **CLOSE RECORD**. Record class/rank and initial rewards. At the actual service lectern use **Association → Register → Collect license** when offered. Reopening must not duplicate rewards. |
| Earn the device | Gather materials and craft the original Hunter Tablet. Its recipe is `NGN / RCR / NIN`: four iron nuggets, one glass pane, two redstone dust, one copper ingot, one iron ingot. Include ordinary tools, food and preparation; no item, money or progression grants. |
| Accept a real job | Use the tablet and **Native Hunter Hub**. If the native career choice appears, choose **BECOME A RANKER**. In **Operations / Raids**, use **Accept Raid Contract** and record its actual type, target rank, acceptance/expiry terms and reward. Acceptance itself pays nothing. |
| Register and travel | Select a genuinely available native Gate and **Register**, or use the existing **Find Team** route when needed. Record the native Gate identity and entrance. Open **My assignment**, inspect its state and HUD toggle, then walk to that same entrance using bearing/distance. Empty results are not permission to spawn or assign a Gate. Record any permitted discovered-Waystone travel actually used. |
| Obtain native admission | Interact with the real entrance. Review the original readiness/refusal text. An eligible public party uses **Find Raid Team**, then **Enter With Party**; actual helper availability and power still apply. Registration does not grant a permit, team or admission. Accepted entry consumes the finder selection and establishes the active Gate. A short preparation phase may fall between periodic samples. |
| Fight and return | Use ordinary attacks, defense, movement and paid class skills. Where helpers are used, observe their real entry and participation. Defeat the original objective, collect actual drops and use its legitimate exit. Overworld guidance must stop during the dungeon session. If a real Cartenon offer replaces the normal exit, follow that encounter or record the route as unfinished; do not fabricate its outcome. |
| Verify reward and usefulness | Match the clear, native career/contract feedback and actual wallet change to the same run. Check the original contract's conditions and expiry. Buy or craft usable gear with earned currency/materials and use it in a subsequent encounter. Retain quote, transaction feedback, inventory change and before/after balances. Never add a second claim payment or label a balance increase as a unique receipt. |
| Recover and reopen | Exercise ordinary Survival death and recovery through the pack's normal rules, with no `/kill`, keep-inventory change, teleport or state repair. Then obtain a real new registration, set the HUD preference to a known value, save/quit, close the entire process and reopen the same world on the identical candidate. Check retained legitimate progress/resources and the HUD preference. Native logout cancels registration/team reservations: the previous target must not return. Make a fresh registration and resume useful play. |

An E hunter can qualify for the native D public-team route, but the reviewed
E/D roster still needs at least two eligible independent helpers and sufficient
combined power. Natural spawns, exploration and roster availability have no
fixed short completion timeout. Record the actual unavailable stage instead of
lowering requirements. The [native route owner review](natural-route-owner-review.md)
documents these admission and reward owners.

If entry is rejected, interrupted or abandoned, retain the actual message and
state. Do not invoke `finishRaid`, `confirmActiveEntry`, `markGateCleared`,
quest outcome handlers or NBT edits as player actions. In particular, Society
session cleanup is not a universal cancellation API for SLR's separately
queued procedural generation/entry work.

## 4. Whole-process resume and evidence limits

For the development route, retain the exact `$AlphaRun`, checkout, source and
complete `addon/build/alpha1-natural/<UUID>` directory. After **Save and Quit to
Title → Quit Game** has returned, launch in a new process with the same source
and arguments plus `-Palpha1NaturalResume=true`. Set `GITHUB_SHA` to the retained
source first. The launcher verifies the original marker/inputs and does not
repair a changed session. Open its existing world through Singleplayer. For
the packaged route, reopen the same isolated launcher profile and save with
the same authenticated production artifacts.

Retain original per-process logs, action recordings/screenshots, the launch
marker, exact source/artifact/configuration hashes and failure evidence. A
development process writes a separate `alpha1-natural-evidence` JSON. Join its
source/run/player/world fingerprint across processes; multiple logins in one
process are not a process reopen.

The passive `native_gate_journey` record reads original finder/active UUIDs,
entered flag, an existing HUD attachment, present field-contract terms and
already-loaded native completion/career owners. It remembers at most 64 Gate
UUIDs actually seen for this player, plus checks current UUIDs. Missing owners
or fields stay explicitly unobserved. Twenty-tick and lifecycle/dimension
samples can miss short-lived completion tokens; token absence is not proof
of failure. Native field-contract terms expose no unique contract/payout
receipt ID. Clear counters, career earnings and wallet samples do not by
themselves prove normal combat or causally earned payment.

Every observer document remains `observations_only_not_accepted` with
`natural_survival_accepted: false`. Local Codex must report separately what it
actually executed, what the original evidence supports, what requires human
review, and any genuine tool/input/platform blocker. Never promote a fixture,
an old playthrough or a launch-only session into an earned navigation pass.
