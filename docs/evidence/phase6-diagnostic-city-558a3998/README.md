# Diagnostic CITY 558a3998 — compile failure

The original CITY job 144763803984 in run 47250239310 stopped in `:compileGameTestJava` on exact source `558a3998d492c184bb54294fd359381613b45ebf`. The new optional observation read `lot.workshopFor` from outside its Java package. The hosted compiler rejected both dereferences. No native test or fuel phase observation ran.

The full connector-decoded original job log is preserved as UTF-8, along with an exact bounded excerpt. Artifact 15803130997 is retained by its API and original upload metadata (5,098 bytes; SHA256 `0da205decf876197299a02894e0241b42c874fc5b576ed9bbe323e96a41aaf5c`). Its ZIP has not been independently downloaded or CRC-checked while the executor is unavailable.

The separately identified proposed correction removes only the optional `workshop_for` observation line. Every other source byte remains unchanged, including phase/status/count observations, the conditional settlement step, native custody assertions and existing 25/160-tick bounds. This is a static correction, with no new compile or native acceptance claim. The original failure remains preserved; the native scheduler sequence is still unobserved in this diagnostic.
