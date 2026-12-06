# Current PR206 Curios dependency audit

The original audit job 144846392859 in run 47274969198 succeeded. Its exact hosted log records the 410,690-byte Curios 9.5.1+1.21.1 JAR, required SHA256 a45df212…0056fde, actual Minecraft/NeoForge dependency ranges, and the four required public API signatures. The complete log and its actual emitted JSON payload are retained.

This workflow intentionally has no checkout or artifact-upload step. Its current PR workflow blob is bound in the receipt; the empty Actions artifact list is expected. The audit is static dependency evidence, not a gameplay run or alpha.2 activation.
