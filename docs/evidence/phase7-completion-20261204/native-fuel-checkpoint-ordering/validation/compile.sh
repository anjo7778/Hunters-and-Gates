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
 :compileGameTestJava :compileClientTestJava :verifyGameTestRuntimeIsolation \
 > /workspace/scratch/72d8675a9424/phase7-fixture-ordering-proof/compile.log 2>&1
phase7_ordering_compile_exit=$?
printf 'PHASE7_ORDERING_COMPILE_EXIT=%s\n' "$phase7_ordering_compile_exit"
exit "$phase7_ordering_compile_exit"
