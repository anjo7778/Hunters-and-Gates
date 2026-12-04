#!/usr/bin/env bash
set -u
cd /workspace/scratch/72d8675a9424/phase7/addon
env JAVA_HOME=/workspace/scratch/1b79c3526799/toolchain/jdk-21.0.13.1+2 \
 GRADLE_USER_HOME=/workspace/scratch/72d8675a9424/phase7-gradle \
 GITHUB_SHA=47ddf7f054d64a4809f417082ce95631ba898459 \
 timeout --signal=TERM --kill-after=30s 20m \
 bash /workspace/scratch/1b79c3526799/toolchain/gradle-9.2.1/bin/gradle \
 --no-daemon --offline --max-workers=2 -Dorg.gradle.jvmargs=-Xmx1536m -Dorg.gradle.parallel=false \
 -I /workspace/scratch/72d8675a9424/runtime-maven/verified-neoforge.init.gradle \
 -I /workspace/scratch/72d8675a9424/runtime-maven/verified-junit.init.gradle \
 -PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true \
 '-PgameTestFilter=^(rejectedNativeCivilianBoardingPreservesItsOriginalAiAndPaidTicket|actualCivilianTripBoardsItsExistingViewAndSurvivesTheRoutineAndNativeReload|nativeAutopilotPreservesALivingBodyWithoutSignalAssistance)$' \
 :runGameTestServer \
 > /workspace/scratch/72d8675a9424/phase7-road-boarding-proof/fixed-code.log 2>&1 &
phase7_mount_fixed_pid=$!
python /workspace/scratch/72d8675a9424/phase7-road-boarding-proof/observe-native-shutdown.py "$phase7_mount_fixed_pid" &
phase7_mount_watchdog_pid=$!
wait "$phase7_mount_fixed_pid"
phase7_mount_fixed_exit=$?
kill "$phase7_mount_watchdog_pid" 2>/dev/null || true
wait "$phase7_mount_watchdog_pid" 2>/dev/null || true
printf 'PHASE7_MOUNT_FIXED_EXIT=%s\n' "$phase7_mount_fixed_exit"
exit "$phase7_mount_fixed_exit"
