# Native fire fixture generation readiness

The original one-case native fire gameplay assertions now pass and the actual
GameTest server completes normal shutdown (process 0, original one-case XML,
no skips, 83.672 seconds including compilation/startup). Source HEAD was
ede5e5d11ad106e86a600de28a2e0d46668a7679 plus the exact two test-source changes
bound by the runner receipt. The new native progression journey class also
compiled in that same required test source set; its three-process journey
remains assigned to CI and has not yet executed.

The preceding interrupted server's retained thread dump matches the pinned
Minecraft ChunkMap.scheduleUnload/processUnloads completed-save-future/live-
generation-claim loop, already reproduced by LostCitiesUnloadDrainGameTests.
That production fix intentionally owns only its real draining city coordinator;
the fire fixture cannot acquire or broaden that production lifecycle scope.

Instead this short-lived test awaits original native holder.isReadyForSaving
in its existing 30-second preparation bound before beginning unchanged gameplay.
The test-only observer reads updatingChunkMap and pendingUnloads on the native
server thread. It never alters holders, generation references, save futures,
tickets, native callbacks or the production shutdown code. Every original
gameplay statement is byte-identical and its 350-tick gameplay budget remains.
The retained digest records that preservation. Full native, absence and client
profiles still require their complete source-bound CI qualification.
