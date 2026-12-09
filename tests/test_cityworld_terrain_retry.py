import subprocess
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from tools import build_cityworld_terrain as terrain


class CityWorldTerrainRetryTests(unittest.TestCase):
    def setUp(self):
        scratch = Path(__file__).resolve().parents[1] / 'work'
        scratch.mkdir(exist_ok=True)
        self.directory = tempfile.TemporaryDirectory(dir=scratch)
        self.addCleanup(self.directory.cleanup)
        self.log = Path(self.directory.name) / 'build.log'
        self.command = ['gradlew', 'jar']

    def failing_process(self, message):
        def process(command, **kwargs):
            kwargs['stdout'].write(message)
            raise subprocess.CalledProcessError(1, command)
        return process

    def test_throttle_then_success_preserves_the_original_diagnostics(self):
        calls = []
        def process(command, **kwargs):
            calls.append((command, kwargs))
            if len(calls) == 1:
                kwargs['stdout'].write(b'Received status code 429 from server: Too Many Requests\n')
                raise subprocess.CalledProcessError(1, command)
            kwargs['stdout'].write(b'BUILD SUCCESSFUL\n')
        with patch.object(terrain.subprocess, 'run', side_effect=process), patch.object(terrain.time, 'sleep') as sleep:
            terrain.run_gradle(self.command, self.log)
        self.assertEqual([self.command, self.command], [call[0] for call in calls])
        self.assertTrue(all(0 < call[1]['timeout'] <= 900 for call in calls))
        sleep.assert_called_once_with(2)
        self.assertIn(b'Received status code 429', self.log.read_bytes())
        self.assertIn(b'BUILD SUCCESSFUL', self.log.read_bytes())

    def test_compiler_errors_fail_on_the_original_attempt(self):
        with patch.object(terrain.subprocess, 'run', side_effect=self.failing_process(b'error: cannot find symbol\n')) as run, patch.object(terrain.time, 'sleep') as sleep:
            with self.assertRaises(subprocess.CalledProcessError):
                terrain.run_gradle(self.command, self.log)
        self.assertEqual(1, run.call_count)
        sleep.assert_not_called()

    def test_a_prior_throttle_cannot_retry_a_later_compiler_error(self):
        errors = iter([b'Received status code 429\n', b'error: incompatible types\n'])
        def process(command, **kwargs):
            kwargs['stdout'].write(next(errors))
            raise subprocess.CalledProcessError(1, command)
        with patch.object(terrain.subprocess, 'run', side_effect=process) as run, patch.object(terrain.time, 'sleep') as sleep:
            with self.assertRaises(subprocess.CalledProcessError):
                terrain.run_gradle(self.command, self.log)
        self.assertEqual(2, run.call_count)
        self.assertEqual(1, sleep.call_count)

    def test_throttling_has_three_attempts_with_one_total_deadline(self):
        with patch.object(terrain.subprocess, 'run', side_effect=self.failing_process(b'Received status code 429\n')) as run, patch.object(terrain.time, 'sleep') as sleep:
            with self.assertRaises(subprocess.CalledProcessError):
                terrain.run_gradle(self.command, self.log)
        self.assertEqual(3, run.call_count)
        self.assertEqual([2, 4], [call.args[0] for call in sleep.call_args_list])

    def test_backoff_cannot_extend_the_original_build_deadline(self):
        with patch.object(terrain.subprocess, 'run', side_effect=self.failing_process(b'Received status code 429\n')) as run, patch.object(terrain.time, 'monotonic', side_effect=[0, 0, 899]), patch.object(terrain.time, 'sleep') as sleep:
            with self.assertRaises(subprocess.CalledProcessError):
                terrain.run_gradle(self.command, self.log)
        self.assertEqual(1, run.call_count)
        sleep.assert_not_called()

    def test_same_attempt_compiler_error_is_not_masked_by_a_throttle(self):
        with patch.object(terrain.subprocess, 'run', side_effect=self.failing_process(b'Received status code 429\nerror: cannot find symbol\n')) as run, patch.object(terrain.time, 'sleep') as sleep:
            with self.assertRaises(subprocess.CalledProcessError):
                terrain.run_gradle(self.command, self.log)
        self.assertEqual(1, run.call_count)
        sleep.assert_not_called()

    def test_the_second_process_receives_only_the_remaining_budget(self):
        calls = []
        def process(command, **kwargs):
            calls.append(kwargs['timeout'])
            if len(calls) == 1:
                kwargs['stdout'].write(b'Received status code 429\n')
                raise subprocess.CalledProcessError(1, command)
        with patch.object(terrain.subprocess, 'run', side_effect=process), patch.object(terrain.time, 'monotonic', side_effect=[0, 0, 3, 7]), patch.object(terrain.time, 'sleep'):
            terrain.run_gradle(self.command, self.log)
        self.assertEqual([900, 893], calls)


if __name__ == '__main__':
    unittest.main()
