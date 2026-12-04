#!/usr/bin/env python3
"""Optional local Piper 1.3 renderer. Invoked only after local user configuration.

No downloads, web clients, cloned voices, or remote services. Model and Python
environment are user supplied. The mod ships this original wrapper, not Piper.
"""
import os
os.environ["ORT_DISABLE_TELEMETRY"] = "1"  # Must precede the native library import.
os.environ["OMP_NUM_THREADS"] = "2"
import argparse
import importlib.metadata
import json
from pathlib import Path
import sys
import wave

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--model", required=True, type=Path)
    parser.add_argument("--config", required=True, type=Path)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    text = sys.stdin.read(8193)
    if not text.strip() or len(text) > 2048: raise ValueError("Unbounded or empty spoken line")
    if importlib.metadata.version("piper-tts") != "1.3.0":
        raise RuntimeError("This reviewed adapter requires piper-tts 1.3.0")
    import onnxruntime
    onnxruntime.disable_telemetry_events()
    from piper import PiperVoice, SynthesisConfig
    from piper.config import PiperConfig
    from piper.voice import ESPEAK_DATA_DIR
    options = onnxruntime.SessionOptions()
    options.intra_op_num_threads = 2
    options.inter_op_num_threads = 1
    voice = PiperVoice(session=onnxruntime.InferenceSession(str(args.model), sess_options=options,
                       providers=["CPUExecutionProvider"]),
                       config=PiperConfig.from_dict(json.loads(args.config.read_text())), espeak_data_dir=ESPEAK_DATA_DIR)
    with wave.open(str(args.output), "wb") as output:
        voice.synthesize_wav(text, output, SynthesisConfig(length_scale=1.0, noise_scale=.55, noise_w_scale=.65, volume=.75))

if __name__ == "__main__": main()
