#!/usr/bin/env bash
set -u
cd /workspace/scratch/72d8675a9424/phase7/addon
env JAVA_HOME=/workspace/scratch/1b79c3526799/toolchain/jdk-21.0.13.1+2 \
 GRADLE_USER_HOME=/workspace/scratch/72d8675a9424/phase7-gradle \
 timeout --signal=TERM --kill-after=30s 20m \
 bash /workspace/scratch/1b79c3526799/toolchain/gradle-9.2.1/bin/gradle \
 --no-daemon --offline --max-workers=2 -Dorg.gradle.jvmargs=-Xmx1536m -Dorg.gradle.parallel=false \
 -I /workspace/scratch/72d8675a9424/runtime-maven/verified-neoforge.init.gradle \
 -I /workspace/scratch/72d8675a9424/runtime-maven/verified-junit.init.gradle \
 -PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true \
 :compileClientTestJava :compileGameTestJava \
 :test --tests com.huntersandgates.test.client.ForgeCaptureSequenceTest \
 > /workspace/scratch/72d8675a9424/phase7-forge-capture-proof/final-compile.log 2>&1
phase7_forge_compile_exit=$?
printf 'PHASE7_FINAL_COMPILE_EXIT=%s\n' "$phase7_forge_compile_exit"
exit "$phase7_forge_compile_exit"
