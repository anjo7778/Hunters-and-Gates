#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
build="$(mktemp -d)"
trap 'rm -rf "$build"' EXIT
javac --release 21 -d "$build" \
  addon/src/main/java/com/huntersandgates/progression/UncappedProgressionRules.java \
  addon/src/main/java/com/huntersandgates/progression/NativeLevelBatchPlan.java \
  addon/src/main/java/com/huntersandgates/progression/UncappedStatChannels.java \
  addon/src/main/java/com/huntersandgates/progression/RangedJudgmentBudget.java \
  addon/src/test/java/com/huntersandgates/progression/UncappedProgressionRulesProbe.java \
  addon/src/test/java/com/huntersandgates/progression/NativeLevelBatchPlanProbe.java \
  addon/src/test/java/com/huntersandgates/progression/UncappedStatChannelsProbe.java
java -cp "$build" com.huntersandgates.progression.UncappedProgressionRulesProbe
java -cp "$build" com.huntersandgates.progression.NativeLevelBatchPlanProbe
java -cp "$build" com.huntersandgates.progression.UncappedStatChannelsProbe
