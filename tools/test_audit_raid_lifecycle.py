import tempfile
import unittest
import zipfile
from pathlib import Path

from audit_raid_lifecycle import REQUIRED, MAX_EDGES_PER_METHOD, MAX_METHODS, lifecycle_symbols, select_classes


class LifecycleAuditTests(unittest.TestCase):
    def test_late_return_and_cleanup_references_have_separate_budgets(self):
        lines = ['  public void enter(net.minecraft.server.level.ServerPlayer);',
                 '    descriptor: (Lnet/minecraft/server/level/ServerPlayer;)V']
        lines += [f'       1: invokevirtual #1 // Method example/Native.enterEdge{i}:()V' for i in range(MAX_EDGES_PER_METHOD + 7)]
        lines += ['       2: ldc #2 // String hidden_content',
                  '  private java.lang.String returnAnchor;',
                  '    descriptor: Ljava/lang/String;',
                  '  public void requestReturn();', '    descriptor: ()V',
                  '       1: invokevirtual #1 // Method example/Native.returnAnchor:()V',
                  '       2: invokevirtual #1 // Method example/Native.returnAnchor:()V',
                  '  private void cleanupRaid();', '    descriptor: ()V',
                  '       1: getfield #1 // Field example/Native.participants:Ljava/util/List;']
        report = '\n'.join(lifecycle_symbols('\n'.join(lines)))
        self.assertIn('[omitted 7 additional method symbol edges]', report)
        self.assertIn('ServerPlayer;)V', report)
        self.assertEqual(report.count('ref: example/Native.returnAnchor:()V'), 1)
        self.assertIn('ref: example/Native.participants:', report)
        self.assertNotIn('hidden_content', report)
        self.assertNotIn('descriptor: Ljava/lang/String;', report)

    def test_method_name_not_parameter_or_return_type_and_method_cap(self):
        lines = ['  public void unrelated(example.ReturnRequest);', '    descriptor: (Lexample/ReturnRequest;)V']
        lines.extend(f'  public void resolve{i}();' for i in range(MAX_METHODS + 3))
        report = lifecycle_symbols('\n'.join(lines))
        self.assertFalse(any('unrelated' in line for line in report))
        self.assertEqual(sum(line.startswith('method: ') for line in report), MAX_METHODS)
        self.assertIn('[omitted 3 additional lifecycle methods]', report)

    def test_exact_unique_class_discovery_and_ambiguous_refusal(self):
        with tempfile.TemporaryDirectory() as tmp:
            paths = {1: Path(tmp) / 'one.jar', 2: Path(tmp) / 'two.jar'}
            names = sorted(REQUIRED)
            for project, path in paths.items():
                with zipfile.ZipFile(path, 'w') as jar:
                    for name in names[project - 1::2]:
                        jar.writestr(f'upstream/p{project}/{name}.class', b'fixture')
                    jar.writestr('META-INF/ignored/DatapackDungeonGateHandler.class', b'ignored')
            selected = select_classes(paths)
            self.assertEqual(sum(map(len, selected.values())), len(REQUIRED))
            self.assertEqual(selected, select_classes(dict(reversed(list(paths.items())))))
            with zipfile.ZipFile(paths[2], 'a') as jar:
                jar.writestr(f'foreign/{names[0]}.class', b'conflict')
            with self.assertRaisesRegex(ValueError, 'ambiguous'):
                select_classes(paths)
            with self.assertRaisesRegex(ValueError, 'Missing'):
                select_classes({1: paths[1]})


if __name__ == '__main__':
    unittest.main()
