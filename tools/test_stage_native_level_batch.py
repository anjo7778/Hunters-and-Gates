"""Synthetic parser controls only; no claim of inspecting the actual SLR JAR."""
import unittest
from pathlib import Path
import tempfile
from stage_native_level_batch import verify_disassembly, verify_jar

SYNTHETIC = '''Compiled from "LevelUpProcedure.java"
public class net.solocraft.procedures.LevelUpProcedure {
  private static void lambda$execute$0(net.minecraft.world.level.LevelAccessor, net.minecraft.world.entity.Entity, net.solocraft.network.SololevelingModVariables$PlayerVariables);
    descriptor: (Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;Lnet/solocraft/network/SololevelingModVariables$PlayerVariables;)V
    Code:
        16: invokestatic  #19                 // Method net/solocraft/util/LevelCapRules.isCapped:(II)Z
        19: ifne          48
        23: bipush        16
        25: imul
        49: invokestatic  #19                 // Method net/solocraft/util/LevelCapRules.isCapped:(II)Z
        52: return
      LocalVariableTable:
        Start  Length  Slot  Name   Signature
            5      50     7 newLevel   I
            8      47     8 remainingXp   D
  private static void announcePeak();
    descriptor: ()V
    Code:
        0: return
}
'''

class StagePreflightTests(unittest.TestCase):
    def test_reviewed_shape(self):
        self.assertEqual(16, verify_disassembly(SYNTHETIC)["loop_cap_site"])
    def test_wrong_method(self):
        with self.assertRaises(ValueError): verify_disassembly(SYNTHETIC.replace("lambda$execute$0", "lambda$execute$1"))
    def test_missing_second_call(self):
        with self.assertRaises(ValueError): verify_disassembly(SYNTHETIC.replace("49: invokestatic", "49: invokevirtual"))
    def test_missing_named_local(self):
        with self.assertRaises(ValueError): verify_disassembly(SYNTHETIC.replace("remainingXp", "unrelated"))
    def test_out_of_scope_local(self):
        with self.assertRaises(ValueError): verify_disassembly(SYNTHETIC.replace("8      47", "30      25"))
    def test_wrong_call_order(self):
        with self.assertRaises(ValueError): verify_disassembly(SYNTHETIC.replace("25: imul", "15: imul"))
    def test_missing_jar(self):
        with tempfile.TemporaryDirectory() as directory:
            with self.assertRaises(ValueError): verify_jar(Path(directory)/"absent.jar")
    def test_wrong_jar_size(self):
        with tempfile.TemporaryDirectory() as directory:
            jar=Path(directory)/"wrong.jar"; jar.write_bytes(b"not SLR")
            with self.assertRaises(ValueError): verify_jar(jar)
    def test_wrong_jar_hash(self):
        with tempfile.TemporaryDirectory() as directory:
            jar=Path(directory)/"wrong.jar"
            with jar.open("wb") as handle: handle.truncate(42_573_194)
            with self.assertRaisesRegex(ValueError, "SHA-256"): verify_jar(jar)

if __name__ == "__main__": unittest.main()
