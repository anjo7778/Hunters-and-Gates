# Neutral effect-gallery particle isolation — review candidate

Source: head `e0755649b1cef59c35c5ab5963cbc15c585ad6fc`, synthetic merge `77ebeba5b90fc0187697308573ea5eedd3e791d0`. Original rendered job [147022635077](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47931941637/job/147022635077), original artifact [16116571675](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47931941637/artifacts/16116571675).

Original ZIP SHA-256: `3845618888b631168561705f83df6a650197770f98c74c090ca794c30b8fb493`. The original 960x540 PNGs were inspected and the existing Java sample region/stride and red/cyan predicates independently applied to their RGB bytes.

| Original PNG | SHA-256 | Red | Cyan |
| --- | --- | ---: | ---: |
| fx_color_reference.png | 0de2eadafa4f350839365dd419db6e3b6e499cdef0ae477cb25c92279e5cd7a9 | 0 | 2883 |
| fx_gallery_low.png | c832a8ee40a988a8965377adbf0e313026ab76665891d15a7172f3feb72ee79a | 92 | 1126 |
| diagnostic-fx_gallery_cinematic.png | b82781fd900e1eeba35fad49fc91e8c124a2be593eacf4f853884755ce06c37d | 2 | 16796 |

The neutral frame shows large cyan pixelated spiral particles; Low shows the same shape above the red and cyan beam ribbons; Cinematic shows a large close-camera cyan particle covering the beam region. This establishes framebuffer contamination, consistent with native status-effect particles. The exact effect registry identity and emission owner have not been established from the images. A production beam defect is not ruled out.

The disposable post-ore-trial gallery setup now logs and removes visible native player status effects through the server API, waits for client synchronization, allows 80 normal client ticks for existing particles to expire, and explicitly rejects renewed visible effects in the reference, beam and animation gallery captures with a retained PNG. This occurs after all original live ore-trial receipts; it neither disables particles nor changes production gameplay, beam meshes, palettes, blend modes, pixel thresholds, capture identities, original per-step/overall deadlines or required acceptance inventory. Hidden effects are not removed. Other active workers' source and player saves remain untouched.

This is an uncompiled review candidate. The same original full rendered-client test and complete combined qualification must pass; the original failed evidence remains failed. If a provider continuously reintroduces a visible effect or a different emitter is implicated, preserve that failure and identify the emitting owner rather than suppressing the original visual predicate.
