# Original native runtime gate refused a split test package

The two explicitly selected stair component methods were invoked on clean source `4074922032a740da311e86e43c37243a8c5354f3`. The original `verifyGameTestRuntimeIsolation` gate refused the test module because `NativePedestrianColumnTestAccess` occupied production package `com.huntersandgates.city.infrastructure`.

The invocation exited normally with status 1 in 13.116 seconds, selected **zero executed test cases**, and never started a native server. This is a retained launch failure, not a failed physical navigation observation and not a passing native component run. No shutdown interruption occurred.

The command, exact selected method names, launcher-input hashes, full compressed build log, result, and original launcher files are retained. Source/runtime input hashes for the same revision are preserved in `../regional-native-integration-40749220/source-manifest.json.gz`. The fix must place test access in a test-owned package while leaving the original module-isolation gate and production observation logic intact.
