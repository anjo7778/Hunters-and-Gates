# Real malformed-regeneration reproduction and correction

Pinned SLR1.3.3 SHA25606faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb.
The original ManaRegenProcedure bytecode is retained alongside native XML/logs.

Two actual native regression fixtures failed before the implementation change.
A NaN flat manaregen contribution poisoned MP (actualNaN, expected124), and
an infinite saved MP balance was converted to2000 spendable native MP. The
earlier hypothesis that NaN itself refilled MP was incorrect; the real native
reproduction distinguishes NaN corruption from infinity conversion. Both
failures and their closed native world remain retained.

In adopted progression only, non-finite flat regeneration contributes zero
without changing its raw saved field. Valid native Intelligence recovery remains
permitted. Non-finite/negative saved MP or maximum capacity is preserved and
cannot be normalized by this regeneration path into usable mana. Finite flat
modifiers, including legitimate negative values, native equipment/cooldown
suppression, clamping and the original actual-gain stage hook remain native.

The first corrected-source rerun passed the new adopted-mode checks and both
original checks, but failed my new legacy-control expectation: original NaN
remains NaN rather than refilling to maximum. Only that new control was corrected
to the observed original behavior. Its failed XML/log/world remain retained;
no adopted-mode assertion or original acceptance requirement was weakened.

Final focused run:4 required actual native GameTests passed, zero skips,
clean process exit0,58.969seconds including compile/startup. This covers NaN/
positive/negative infinity flat contributions, preserved raw fields, finite
negative modifiers, bad bank/capacity values, original legacy behavior, and the
existing8-checkpoint Shadow/Goliath suppression and maximum-refresh cases.
The source-bound collector now automatically requires all31 progression native
cases in both original Society-present/absent profiles. Its focused controls pass.
These results bind parent2673f8557 plus exact two Java source hashes in receipts;
the full clean corrected-commit CI still must pass.

Separately, source2673f8557's focused three-process Windows numerical journey,
guarded adoption, real save/login/death and complete ZIP/extraction gate passed
in221.203seconds. ZIP SHA2563aa635dff4057be35851b7a75df905553c975008d411dadbabf09259f7219853,
2,415,079bytes,925entries including618directories, no audio/dependency JARs.
This is controlled numerical/custody proof, not earned Sans combat or full
acceptance. Original failed CI artifacts were not repaired or overwritten.
