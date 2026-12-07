#!/usr/bin/env bash
# Disposable CI only; does not alter managed pack/config, publish, or activate.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${RUNNER_TEMP:?Need an isolated runner temp directory}"
: "${GITHUB_SHA:?Need exact source commit}"
profile="${1:?Supply baseline, auras, hunterlife or both}"
case "$profile" in
    baseline|auras|hunterlife|both) ;;
    *) echo 'Unknown qualification profile' >&2; exit 2 ;;
esac
test "$(git rev-parse HEAD)" = "$GITHUB_SHA"
args=(-PfullPackRuntime=true)
if [[ "$profile" != baseline ]]; then args+=("-PslrAddonTrial=$profile"); fi
if [[ "$profile" == auras || "$profile" == both ]]; then
    python tools/prepare_slr_auras_trial.py --directory "$RUNNER_TEMP/slr-auras"
    args+=("-PslrAurasTrialJar=$RUNNER_TEMP/slr-auras/SLR Aura - 1.0.0.jar"
        -PslrAurasTrialSha256=4cf324ace098537f1f46a3502c580760efe27913a539d75fb88a77c3f313a84e
        -PslrAurasTrialModIds=slr_aura)
fi
if [[ "$profile" == hunterlife || "$profile" == both ]]; then
    python tools/prepare_hunterlife_trial.py --directory "$RUNNER_TEMP/hunterlife-trial"
    args+=("-PhunterLifeTrialDir=$RUNNER_TEMP/hunterlife-trial"
        "-PslrHunterLifeTrialJar=$RUNNER_TEMP/hunterlife-trial/SLR-HunterLife-1.3.0.jar"
        -PslrHunterLifeTrialSha256=640cf5df6dd663d1e3c93b00ddce091bf12932aef593d6e1a29ce38264c600d3
        -PslrHunterLifeTrialModIds=hunterbond -PmcaPopulationTrial=true)
fi
if [[ "$profile" == both ]]; then
    args+=(-PslrCombinedTrial=true)
fi

# Same-source exact baseline and independent candidate. Explicit root paths
# prevent accidental parallel invocation of the separate Wukong test world.
(
    cd addon
    ./gradlew --no-daemon --console=plain --max-workers=2 -PfullPackRuntime=true :runGameTestServer
    if [[ "$profile" != baseline ]]; then
        ./gradlew --no-daemon --console=plain --max-workers=2 "${args[@]}" :runGameTestServer
    fi
)
python tools/verify_slr_consolidated_trial.py --source "$GITHUB_SHA" --profile "$profile" --stage native \
    > "$RUNNER_TEMP/slr-native-$profile.json"
(
    cd addon
    timeout --signal=TERM --kill-after=30s 40m xvfb-run -a -s '-screen 0 1280x720x24' \
        ./gradlew --no-daemon --console=plain --max-workers=2 "${args[@]}" \
        -PslrSystemOrderTrial=true :runClientSmoke
)
python tools/verify_slr_consolidated_trial.py --source "$GITHUB_SHA" --profile "$profile" --stage rendered \
    > "$RUNNER_TEMP/slr-rendered-$profile.json"
