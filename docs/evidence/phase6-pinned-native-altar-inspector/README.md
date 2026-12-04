# Pinned native altar class recovery

This unlaunched, read-only helper recovers complete primary bytecode for DivineAltars and DungeonMobEntity from the exact locked Dungeons dependency. It does not run Minecraft, Gradle, native gameplay, a target class, or a local JVM.

The proposed helper is a sole child of final source7bffa218beb0731a061711d7f33fb78bca28f635/treeeb93802788290244bbd828dc177cac9c4586bbc6. Its only source-tree addition is .github/workflows/phase6-native-altar-class-inspection.yml, triggered solely by diagnostic/phase6-native-altar-class-inspection-20261204. All original source and canonical workflows must remain unchanged.

The source lock4f44c9054dabc6b0cb4e0d4e983cbb2d00dc7345 and provenance mapec7bdaefff41eb443a7ac109e5fdbf8964c91120 bind the89,310,737-byte slrdungeons-0.34.1-beta.jar at the official ForgeCDN URL, SHA256e11c44be97e7461913a83a6223432a6bf7377db1b33e27e466540ad3fe21b197. That full JAR is downloaded once, verified before class inspection, rehashed afterward, and retained under the always-upload90-day output.

DivineAltars.class must exactly match37,775 bytes/SHA2562276050385f2021628b0e4cafa7bdfb9695b26638c18c6225987940adb9048ff/Git890e693272f7beb75ec7090a847f016a97a4d45c. The latter is a prior computed identity, not a claim that the complete class was previously uploaded. DungeonMobEntity.class is selected by its established owner path and receives an actual computed identity after the JAR is verified; no class hash is invented.

Only these fixed members are read fully for their original CRCs. All central names are checked for ambiguity and unsafe paths. Full-JAR custody and SHA binding do not imply every unselected member CRC was separately inspected.

Hosted JDK21 javap runs on the two extracted filenames with -p -c -s -constants -sysinfo -v. This preserves complete private findSpot and the containing class's spawn/restore/upkeep code, together with the boss class's declared movement/hurt/knockback context. Inherited or external method behavior remains outside this two-class recovery. Official Java21 javap documentation confirms file-name input and those static disassembly options: https://docs.oracle.com/en/java/javase/21/docs/specs/man/javap.html

Output is bounded:2MiB per selected class,4MiB per javap file,90seconds per class,256MiB disassembler heap and15minute job. Any bound, missing input, timeout or nonzero result is explicit; a retained prefix is never labeled a complete disassembly. A4MiB total portable budget reserves128KiB for the derived receipt. Exact original class bytes and derived javap bytes carry separate kind labels, size/SHA256/Git identities and768-character base64 frames. Omitted bodies remain in90-day custody. The full89MiB JAR is not printed to the job log.

The original class bytes and source checkout are rechecked after disassembly. The GitHub token stays only on fixed GitHub metadata calls; the public dependency transfer has no credentials, and javap receives no token or inherited Java option variables.

Static preparation performed exact source/spec embedding and lock/action-pin checks in V8. No Python/YAML/JVM/native execution, dependency download, original Actions request, ref change or launch occurred. Root reviews the full tree and owns launch and original helper-log retrieval. This primary-code recovery cannot itself establish why a specific prior boss or altar moved.
