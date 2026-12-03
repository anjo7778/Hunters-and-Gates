# Windows native save and restart qualification

The first actual Windows job for PR #183 did **not** qualify the complete save
and restart path. At exact source
`05738461fe233bff07ff08f79282ada89981d8f3`, all 50 required native cases and
eight of the nine required checkpoint unit cases passed. The separate-JVM
restart case failed before its first checkpoint operation. Its original failed
qualification remains preserved; no passing verdict has been substituted.

## Original observation

The actual runner reported Windows Server 2025, Java 21.0.13.1,
`sun.nio.fs.WindowsFileSystemProvider`, and NTFS. The Windows-only
`NOSHARE_DELETE` test passed: a real held file denied replacement, preserved
the original bytes and file identity, and allowed publication after release.
The native suite passed every one of its 50 then-required identities exactly
once, including the autonomous workshop scheduler.

`failedCheckpointSurvivesAbruptJvmExitAndFreshProcessRetry` failed because its
first child exited with code 1 instead of the required `Runtime.halt(73)`.
The stack trace ends in the worker's initial `NbtIo.readCompressed` call with
`NoSuchFileException` for the Unicode `world-save-世界-å/society.dat` path.
The parent had already published that original native checkpoint. The child
had not reached its deliberately invalid serialization, so this result does
not demonstrate a Windows failure in atomic publication or restart recovery.
It also does not qualify that recovery: the required child lifecycle never ran.

The complete original artifact, source-bound failed qualification, three unit
XML reports, native XML, job log, and SHA-256 manifest are retained under
[`evidence/phase6-windows-save-restart-05738461/`](evidence/phase6-windows-save-restart-05738461/manifest.json).
The original artifact SHA-256 is
`44d07f9447cff1520c5f517e2a13d4bd71487b126e3ac321b7fa19e78a9c1450`.
The GitHub run is `47067460109`, job `144118016283`, artifact `15699884053`.

## Encoding boundary and repair

The previous harness wrote the Unicode filename into a Java launcher argument
file with `Files.writeString`, whose default is UTF-8. Java 21 documents that
launcher argument files must use ASCII or the system's ASCII-compatible
encoding. This launcher boundary precedes application startup; choosing a
Java API's UTF-8 default does not establish the launcher's decoding contract.
Java 21 also documents that redirected standard output and standard error can
use `native.encoding`, independently of the default Java charset. See the
[Java 21 launcher argument-file specification](https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html#java-command-line-argument-files)
and [Java 21 encoding documentation](https://docs.oracle.com/en/java/javase/21/intl/supported-encodings.html).

The retained job did not record the child's argument code points or native
encoding. Therefore the precise encoding mismatch remains an inference from
the observed failure and the unsupported boundary. In particular, decoding
UTF-8 path bytes as Windows-1252 and later printing those characters as
Windows-1252 can produce bytes that look like the original path when the
parent reads the log as UTF-8. A visually correct exception is insufficient
to prove the child received the correct filename.

`AtomicSocietySaveProviderTest` now transports the exact filename as ASCII
Base64 of its UTF-8 bytes. The actual child decodes it explicitly as UTF-8
and still opens the same real Unicode directory and native `society.dat`.
There is no ASCII substitute file, copied checkpoint, mocked filesystem,
alternative serializer, or skipped Windows case. Child output and the
parent's log reader use explicit UTF-8.

After successfully reading the original native snapshot, each child emits an
ASCII `HG_WORKSHOP_RESTART_PATH=` receipt containing its mode and its actual
canonical filename encoded as UTF-8 Base64. The parent requires exactly one
receipt per child, equal to the parent's canonical filename. These receipts
also appear in the final JUnit output. This distinguishes successful access
to the intended original file from a merely readable exception message.

The test still requires:

- A genuine serialization failure followed by abrupt `Runtime.halt(73)` in
  the first separate JVM, without graceful shutdown cleanup.
- Byte-for-byte preservation of the parent's original checkpoint, complete
  native NBT readback, and no temporary or second ledger file.
- A second fresh JVM that first reads the original checkpoint, publishes its
  valid retry through the production writer, and exits successfully.
- Complete native readback after retry and the same bounded worker lifetime.

`AtomicSocietySave` and `AtomicSocietySaveTest` are unchanged by this repair.
Strict modified-UTF failure, byte-exact native compressed representation,
required atomic replacement, file force, and old-or-new provider assertions
remain in place. The exact-source Windows verifier still rejects any failed,
skipped, missing, duplicate, or unexpected case.

## Validation status

The repair passed source review and whitespace validation. A new Java
compilation and an actual Windows run are still required; the original
Windows artifact does not validate this changed test. The first run's native
50-case pass and Windows lock pass remain evidence for their original source
only. A later expanded native matrix must be qualified at its own exact head.

Even a completed checkpoint restart test would cover failure and retry of
the native Society file. It does not establish physical power-loss ordering
across independent Society and region files, or termination at every workshop
transaction boundary.
