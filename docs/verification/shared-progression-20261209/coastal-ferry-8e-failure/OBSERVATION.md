# Original coastal ferry failure and focused diagnosis

Source `8e484afde605f77270f5cdfa8c541942a9f55fa2` failed the original rendered coastal ferry gate in [run 48493510961, job 148969999786](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48493510961/job/148969999786).

The native process completed, but its result correctly reports failure: the disposable passenger died while attempting the first paid outbound boarding. The actual native death message is `HG_Modern_Test drowned`. It bought one original ticket for 2 Gold. There is no successful boarding or completed ride evidence.

The earliest client diagnostic already reports void air below the setup position at x2944.5/z-1674.5, followed by a long fall while client health remains20. Later observations show the passenger in water, then at gravel y50 with declining health before drowning. Zero mob damage events were cancelled. This does not establish why the position was unsupported or whether native chunk delivery, actual construction, or another cause is responsible.

Original artifact16387092311 was retained unchanged (174122bytes, SHA256 `e23ac4b5c915a1276afe2c16ff5f5c0b570ed6d42cbd5ba59adef7bd8b72b5b5`), together with the original job log, result and two captures. Failure evidence remains authoritative.

The additive clientTest diagnostics read the original server setup through getChunkNow only, then reuse the existing bounded read-only native observer for ferry client/server support, posture, applied damage and push history. They do not force chunks, change input, heal, cancel damage, move the actor, invent geometry, alter native admission, extend the timetable, or change any original verifier. Existing setup teleport remains unchanged.

The separate push/manual diagnostic workflow is restricted to the authorized progression development branch. Its coastal ferry job steps and native/verifier bodies are identical to the original modern-world workflow; only its branch condition and independent concurrency group differ. It is focused diagnosis, not full foundation, merge or release qualification. All original combined acceptance requirements remain mandatory.
