# Offline interval journal checkpoint

This child checkpoint extends the isolated Infinite Evolution branch at 6dc6bf222c2caa38100cfa91be76a0e13750ec0a. It deliberately has no world-side entrypoint or automatic activation. The selected default clock is still 60/35/5/5 minutes (126,000 simulation ticks). Offline progression remains disabled in existing worlds.

Implemented: immutable departure policy/clock stamp, capped elapsed-interval admission, one pending claim, monotonic accounted-through watermark, bounded contiguous receipt cursor, cancellation and abandoned-time accounting, strict versioned canonical serialization. Previously excluded time cannot be re-admitted by reopening. A later settings change does not change a saved claim. The cap is expressed in complete cycle equivalents, including fractional equivalents; it does not itself advance the solar calendar.

Local Java 21 compilation and standalone regression harness: PASS, 8,035 assertions. The three published prerequisite blobs (CalendarPhase, LivingTimeSettings, OfflineProgressionPolicy) were matched to the parent source. The harness exercises all four modes, disabled one-year absence, cap, replay, cancellation, invalid/future payloads, and large arithmetic. This is arithmetic/state-machine evidence only, not Minecraft execution. To reproduce from the repository root:

```sh
P=addon/src/main/java/com/huntersandgates/evolution/time
T=addon/src/test/java/com/huntersandgates/evolution/time
mkdir -p /tmp/hg-offline-check
javac -d /tmp/hg-offline-check "$P"/{CalendarPhase,LivingTimeSettings,OfflineProgressionPolicy,OfflineIntervalJournal,OfflineIntervalCodec}.java "$T"/OfflineIntervalCheck.java
java -cp /tmp/hg-offline-check com.huntersandgates.evolution.time.OfflineIntervalCheck
```

Remaining before an offline mode can run: world-owned persistence and clean shutdown/open hooks; exact calendar-anchor validation; authorized per-domain batch adapters; durable transaction intent and committed-receipt recovery; crash/reopen and player-campaign protection; actual native, rendered and cross-phase integration checks. A supplied receipt is not proof of a native commit; only future trusted domain adapters may invoke that cursor transition. The pure journal cannot mint a reward or advance a world. No live configuration, release pins, main branch or installation is changed. Keep the parent native test execution intact until it has returned its evidence.
