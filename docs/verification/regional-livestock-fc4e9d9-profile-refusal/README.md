# Rejected native invocation: missing focused Food profile

Source `fc4e9d9acd8a928d2de3608dd267410064f09ba6` was invoked through the
baseline GameTest profile with two Food method names. The baseline deliberately
excludes all `Food*GameTests` holders. Its diagnostic selector rejected the empty
selection before the native test server started. There is no GameTest XML and
**zero executed cases**. Gradle returned zero despite Minecraft's startup error;
the independent selector/result check correctly returned unqualified.

The earlier ordinary build and 1,712 tests remain valid at that source. Its
baseline GameTest compilation did not compile either new/modified Food holder.
The next attempt must use the existing focused Food profile and retain only
its diagnostic selection mixin. This refusal is not a gameplay failure or a
native custody pass.

The command, original full compressed log, result summary and exact launcher
inputs are retained unchanged. `SHA256SUMS` binds these bytes.
