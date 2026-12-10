import importlib.util
from pathlib import Path
import unittest

spec=importlib.util.spec_from_file_location("player_smoke",Path(__file__).resolve().parents[1]/"tools/smoke_city_player_package.py")
smoke=importlib.util.module_from_spec(spec);spec.loader.exec_module(smoke)

class PlayerPackageArgumentTests(unittest.TestCase):
    def native(self):
        return ["cpw.mods.bootstraplauncher.BootstrapLauncher","--launchTarget","forgeclientdev","--gameDir","user-world","--username","player",
                "--quickPlaySingleplayer","do-not-open","--fml.fmlVersion","4.0.45",
                "--fml.mcVersion","1.21.1","--fml.neoForgeVersion","21.1.259",
                "--fml.neoFormVersion","20240808.144430"]

    def test_only_disposable_headless_directory_and_native_versions_survive(self):
        args=smoke.dedicated_arguments(self.native()+["--world","other-save","--universe","outside"],"scratch-world")
        self.assertEqual("cpw.mods.bootstraplauncher.BootstrapLauncher",args[0])
        self.assertEqual("forgeserverdev",args[args.index("--launchTarget")+1])
        self.assertEqual("scratch-world",args[args.index("--gameDir")+1])
        self.assertIn("--nogui",args)
        for value in ("user-world","--username","--quickPlaySingleplayer","do-not-open","--world","--universe","outside"):
            self.assertNotIn(value,args)
        self.assertEqual("21.1.259",args[args.index("--fml.neoForgeVersion")+1])

    def test_missing_native_identity_cannot_start_a_different_launcher(self):
        args=self.native();args[args.index("--launchTarget")+1]="unknown"
        with self.assertRaisesRegex(ValueError,"native client"):
            smoke.dedicated_arguments(args,"scratch")
        args=self.native();position=args.index("--fml.mcVersion");del args[position:position+2]
        with self.assertRaisesRegex(ValueError,"platform version"):
            smoke.dedicated_arguments(args,"scratch")

    def test_missing_or_changed_devlaunch_entrypoint_is_rejected(self):
        for entry in (None,"example.UnreviewedLauncher"):
            args=self.native()
            if entry is None:args.pop(0)
            else:args[0]=entry
            with self.assertRaisesRegex(ValueError,"BootstrapLauncher"):
                smoke.dedicated_arguments(args,"scratch")

    def test_missing_game_directory_is_rejected(self):
        args=self.native();position=args.index("--gameDir");del args[position:position+2]
        with self.assertRaisesRegex(ValueError,"game directory"):
            smoke.dedicated_arguments(args,"scratch")

if __name__=="__main__":unittest.main()
