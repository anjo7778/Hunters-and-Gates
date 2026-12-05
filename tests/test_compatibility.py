"""Failure controls for the published-pack server reopen gate; no Minecraft fixture."""
from pathlib import Path
import hashlib
import io
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'tools'))
import compatibility as c


WITNESS = '0123456789abcdef' * 2


def native(message, thread='Server thread'):
    return f'[12:00:00] [{thread}/INFO] [minecraft/MinecraftServer]: {message}\n'


def value_reply(witness=WITNESS):
    return f'Storage {c.STORAGE_ID} has the following contents: "{witness}"'


class NativeServerPassTests(unittest.TestCase):
    def start(self, phase):
        state = c.NativeServerPass(phase, WITNESS)
        state.observe(native('Done (4.125s)! For help, type "help"'), 10)
        commands = state.next_commands(10)
        self.assertEqual(commands[0], 'list')
        self.assertEqual(commands[-1], f'data get storage {c.STORAGE_ID} witness')
        return state

    def stop(self, state):
        self.assertEqual(state.next_commands(24.999), [])
        self.assertEqual(state.next_commands(25), ['save-all flush', 'stop'])
        state.observe(native('Saved the game'), 26)

    def test_initial_write_and_query_need_real_ordered_native_replies(self):
        state = self.start('initial')
        self.assertEqual(state.commands[1],
                         f'data modify storage {c.STORAGE_ID} witness set value "{WITNESS}"')
        state.observe(native(value_reply()), 11)
        self.assertFalse(state.confirmed)
        state.observe(native(f'Modified storage {c.STORAGE_ID}'), 12)
        state.observe(native(value_reply()), 13)
        self.stop(state)
        state.require_complete(0)
        self.assertEqual(state.replies, [f'Modified storage {c.STORAGE_ID}', value_reply(), 'Saved the game'])

    def test_reopen_only_queries_and_confirms_the_original_witness(self):
        state = self.start('reopen')
        self.assertEqual(len(state.commands), 2)
        state.observe(native(value_reply()), 11)
        self.stop(state)
        state.require_complete(0)
        self.assertFalse(state.modified)
        self.assertFalse(any('modify' in command or 'set value' in command for command in state.commands))
        self.assertEqual(state.next_commands(100), [])

    def test_wrong_value_namespace_echo_or_logger_cannot_confirm_reopen(self):
        wrong = [native(value_reply('f' * 32)), native(value_reply().replace(c.STORAGE_ID, 'other:world')),
                 f'data get storage {c.STORAGE_ID} witness\n', value_reply() + '\n',
                 native(value_reply(), 'Worker-Main-1'), native(value_reply() + ' trailing')]
        for line in wrong:
            with self.subTest(line=line):
                state = self.start('reopen')
                state.observe(line, 12)
                self.stop(state)
                with self.assertRaisesRegex(c.packlib.PackError, 'witness was not confirmed'):
                    state.require_complete(0)

    def test_value_seen_before_query_does_not_satisfy_reopen(self):
        state = c.NativeServerPass('reopen', WITNESS)
        state.observe(native(value_reply()), 1)
        state.observe(native('Done (1.0s)!'), 10)
        state.observe(native(value_reply()), 10)
        state.next_commands(10)
        self.stop(state)
        with self.assertRaisesRegex(c.packlib.PackError, 'witness was not confirmed'):
            state.require_complete(0)

    def test_first_boot_requires_native_write_acknowledgement(self):
        state = self.start('initial')
        state.observe(native(value_reply()), 11)
        self.stop(state)
        with self.assertRaisesRegex(c.packlib.PackError, 'witness was not confirmed'):
            state.require_complete(0)

    def test_save_success_must_follow_our_flush_request(self):
        for early in (False, True):
            with self.subTest(early=early):
                state = self.start('reopen')
                state.observe(native(value_reply()), 11)
                if early:
                    state.observe(native('Saved the game'), 12)
                state.next_commands(25)
                with self.assertRaisesRegex(c.packlib.PackError, 'save-all flush did not confirm'):
                    state.require_complete(0)

    def test_startup_full_tick_window_and_zero_exit_remain_required(self):
        never_ready = c.NativeServerPass('reopen', WITNESS)
        self.assertEqual(never_ready.next_commands(100), [])
        with self.assertRaisesRegex(c.packlib.PackError, 'startup or clean shutdown'):
            never_ready.require_complete(0)
        state = self.start('reopen')
        state.observe(native(value_reply()), 11)
        with self.assertRaisesRegex(c.packlib.PackError, 'startup or clean shutdown'):
            state.require_complete(0)
        self.stop(state)
        for code in (None, 1, -9):
            with self.subTest(code=code), self.assertRaisesRegex(c.packlib.PackError, 'startup or clean shutdown'):
                state.require_complete(code)

    def test_unrecognized_pass_and_unsafe_witness_cannot_send_commands(self):
        for phase, witness in [('initial', WITNESS + '\nstop'), ('reopen', ''), ('retry', WITNESS)]:
            with self.subTest(phase=phase, witness=witness), self.assertRaises(c.packlib.PackError):
                c.NativeServerPass(phase, witness)


class SavedWorldReopenTests(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.work = Path(temporary.name).resolve()
        self.output = self.work / 'evidence'
        self.output.mkdir()
        self.argfile = self.work / 'unix_args.txt'

    def saved_files(self):
        for name in c.PERSISTENCE_FILES:
            path = self.work / c.WORLD_NAME / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(('saved native bytes: ' + name).encode())
        return c.saved_world_snapshot(self.work)

    def test_saved_level_and_native_storage_are_both_hashed(self):
        snapshot = self.saved_files()
        self.assertEqual(set(snapshot), set(c.PERSISTENCE_FILES))
        for name, value in snapshot.items():
            data = (self.work / c.WORLD_NAME / name).read_bytes()
            self.assertEqual(value, {'size': len(data), 'sha256': hashlib.sha256(data).hexdigest()})

    def test_missing_empty_or_oversized_save_fails(self):
        for name in c.PERSISTENCE_FILES:
            for invalid in ('missing', 'empty', 'oversized'):
                with self.subTest(name=name, invalid=invalid):
                    self.saved_files()
                    path = self.work / c.WORLD_NAME / name
                    if invalid == 'missing':
                        path.unlink()
                    else:
                        with path.open('wb') as stream:
                            stream.truncate(0 if invalid == 'empty' else c.MAX_LOG_BYTES + 1)
                    with self.assertRaisesRegex(c.packlib.PackError, 'saved persistence file'):
                        c.saved_world_snapshot(self.work)

    def test_changed_saved_bytes_block_second_process_before_launch(self):
        for name in c.PERSISTENCE_FILES:
            with self.subTest(name=name):
                snapshot = self.saved_files()
                (self.work / c.WORLD_NAME / name).write_bytes(b'changed between JVMs')
                receipt = {}
                with patch.object(c.subprocess, 'Popen') as launch:
                    with self.assertRaisesRegex(c.packlib.PackError, 'changed before the reopen process'):
                        c.boot_server('java', self.argfile, self.work, self.output,
                                      'reopen', WITNESS, 240, receipt, saved=snapshot)
                    launch.assert_not_called()
                self.assertEqual(receipt['status'], 'fail')

    def test_reopen_requires_the_first_shutdown_snapshot(self):
        self.saved_files()
        with patch.object(c.subprocess, 'Popen') as launch:
            with self.assertRaisesRegex(c.packlib.PackError, 'changed before the reopen process'):
                c.boot_server('java', self.argfile, self.work, self.output, 'reopen', WITNESS, 240, {})
            launch.assert_not_called()

    def test_two_passes_reuse_world_launcher_witness_and_timeout_without_reinstall(self):
        calls = []
        def boot(java, argfile, work, output, phase, witness, seconds, receipt, *, saved=None):
            calls.append((java, argfile, work, output, phase, witness, seconds))
            if phase == 'initial':
                self.saved_files()
            else:
                self.assertEqual(c.saved_world_snapshot(work), saved)
            receipt.update(phase=phase, status='pass')
        result = {'stages': {}}
        with patch.object(c, 'boot_server', side_effect=boot):
            c.qualify_same_world('java', self.argfile, self.work, self.output, 240, result)
        self.assertEqual([call[4] for call in calls], ['initial', 'reopen'])
        self.assertEqual(calls[0][:4], calls[1][:4])
        self.assertEqual(calls[0][5:], calls[1][5:])
        self.assertEqual(calls[0][6], 240)
        self.assertEqual(result['stages'], {'startup': 'pass', 'tick_save_shutdown': 'pass', 'same_world_reopen': 'pass'})

    def test_failure_of_either_pass_cannot_report_same_world_reopen(self):
        for failed_phase in ('initial', 'reopen'):
            with self.subTest(phase=failed_phase), tempfile.TemporaryDirectory() as directory:
                work = Path(directory).resolve()
                calls = []
                def boot(java, argfile, work, output, phase, witness, seconds, receipt, *, saved=None):
                    calls.append(phase)
                    if phase == failed_phase:
                        raise c.packlib.PackError('native pass failed')
                    for name in c.PERSISTENCE_FILES:
                        path = work / c.WORLD_NAME / name
                        path.parent.mkdir(parents=True, exist_ok=True)
                        path.write_bytes(b'native saved bytes')
                result = {'stages': {}}
                with patch.object(c, 'boot_server', side_effect=boot):
                    with self.assertRaisesRegex(c.packlib.PackError, 'native pass failed'):
                        c.qualify_same_world('java', self.argfile, work, self.output, 240, result)
                self.assertNotIn('same_world_reopen', result['stages'])
                self.assertEqual(calls, ['initial'] if failed_phase == 'initial' else ['initial', 'reopen'])

    def test_existing_world_is_never_repurposed_as_a_fresh_gate(self):
        self.saved_files()
        with patch.object(c, 'boot_server') as boot:
            with self.assertRaisesRegex(c.packlib.PackError, 'fresh disposable world'):
                c.qualify_same_world('java', self.argfile, self.work, self.output, 240, {'stages': {}})
            boot.assert_not_called()

    def test_deadline_kills_unresponsive_process_and_keeps_failure_log_hash(self):
        class IdleProcess:
            pid, returncode = 123, None
            stdin, stdout = io.StringIO(), io.StringIO()
            def poll(self): return self.returncode
            def kill(self): self.returncode = -9
            def wait(self): return self.returncode
        process = IdleProcess()
        receipt = {}
        with patch.object(c.subprocess, 'Popen', return_value=process), \
                patch.object(c.time, 'monotonic', side_effect=[0, 241]):
            with self.assertRaisesRegex(c.packlib.PackError, 'timed out'):
                c.boot_server('java', self.argfile, self.work, self.output, 'initial', WITNESS, 240, receipt)
        self.assertEqual(receipt['status'], 'fail')
        self.assertEqual(receipt['exit_code'], -9)
        self.assertEqual(receipt['log_sha256'], hashlib.sha256(b'').hexdigest())
        self.assertEqual(receipt['timeout_seconds'], 240)


if __name__ == '__main__':
    unittest.main()
