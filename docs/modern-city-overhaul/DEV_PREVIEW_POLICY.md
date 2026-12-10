# User development previews

At meaningful verified checkpoints, provide a new standalone dev free-roam session/world so the user can explore functioning additions. Include a concise changelog and honest pending-work notes. This is an ongoing project preference; do not schedule automatic milestone-watching jobs.

Keep each preview versioned and separate on E:. Snapshot mutable runtime inputs, preserve previous worlds, and never attach automated tests, timers, progression grants or input controllers to a user free-roam session. Save copies must be explicit development worlds, never overwrite a player save. Automated test worlds and receipts remain separate. A generator audition must be labelled as such and cannot be represented as a finished combined civilization.

Do not close a user-controlled Minecraft session to make room for a test. Run tests in another owned window or CI, observing available resources. Preserve prior free-roam worlds until the user requests their deletion.


The civilization preview now measures actual FULL-chunk rooftop columns and uses an oblique roof/street fit at an actual ten-chunk native view. All required visible chunks and renderer work still complete before capture. A high aerial view that hides its ground in native fog was manually rejected despite its automated preview pass; its original evidence remains frozen.

Countryside selection uses the actual Tellus 0.8.4 generator's public `sampleVisualCoverClass` for metadata preference, followed by sixteen physical generated-block observations with dry support and actual natural-soil coverage. It excludes existing city, road, facility and rail reservations. The original `getBaseColumn` intentionally describes stone/water volume and must not be treated as a surface-material query. No terrain blocks are painted or substituted for this scene. A saved-world diagnostic is useful for checking a corrected probe but remains ineligible for fresh-preview acceptance. The original search range, search deadline, phase deadlines and total run budget remain unchanged.
