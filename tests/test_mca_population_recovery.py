"""Negative controls for the exact donor method gate."""
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from inspect_mca_population_recovery import admission_shape

SAMPLE = """  public boolean addVillager(net.minecraft.world.entity.Entity);
    descriptor: (Lnet/minecraft/world/entity/Entity;)Z
    Code:
      0: getfield #12 // Field overwriteOriginalVillagers:Z
      3: getfield #13 // Field villagerSpawnQueue:Ljava/util/concurrent/ConcurrentLinkedQueue;
      6: invokevirtual #14 // Method java/util/concurrent/ConcurrentLinkedQueue.add:(Ljava/lang/Object;)Z
  public void tick();
    descriptor: ()V
"""


class NativeQueueShapeTests(unittest.TestCase):
    def test_requires_exact_method(self):
        self.assertTrue(admission_shape(SAMPLE))
        for candidate in (SAMPLE.replace("addVillager", "convert"),
                          SAMPLE.replace(";)Z", ";)V", 1),
                          SAMPLE.replace("overwriteOriginalVillagers", "other"),
                          SAMPLE.replace("ConcurrentLinkedQueue.add", "ConcurrentLinkedQueue.poll"),
                          SAMPLE + SAMPLE):
            with self.assertRaises(ValueError):
                admission_shape(candidate)


if __name__ == "__main__":
    unittest.main()
