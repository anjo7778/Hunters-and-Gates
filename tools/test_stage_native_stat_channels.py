import unittest
from stage_native_stat_channels import verify_class

class ShapeChecks(unittest.TestCase):
    def setUp(self):
        self.contract=[("compute","(D)D",[("NativeStat.read:()D",1)])]
        self.source='''public class Fixture {
  public static double compute(double);
    descriptor: (D)D
    Code:
       0: invokestatic #1 // Method NativeStat.read:()D
       3: dreturn
  public static int compute(int);
    descriptor: (I)I
    Code:
       0: iconst_0
       1: ireturn
}'''
    def test_exact_overload(self): self.assertEqual(verify_class(self.source,self.contract),["compute (D)D"])
    def test_missing_call(self):
        with self.assertRaises(ValueError):verify_class(self.source.replace("NativeStat.read","NativeStat.other"),self.contract)
    def test_changed_descriptor(self):
        with self.assertRaises(ValueError):verify_class(self.source.replace("(D)D","(F)D"),self.contract)
    def test_duplicate(self):
        with self.assertRaises(ValueError):verify_class(self.source.replace("       3: dreturn","       2: invokestatic #1 // Method NativeStat.read:()D\n       3: dreturn"),self.contract)
    def test_absent_method(self):
        with self.assertRaises(ValueError):verify_class(self.source,[("missing",None,[])])
if __name__=="__main__":unittest.main()
