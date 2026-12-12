#!/usr/bin/env python3
"""
48kHz 16-bit Spatial Audio DSP Synthesizer
Project: Santa Drop Rush MR (《圣诞老人空投大作战 MR》)
License: CC0 1.0 Universal — 100% Original Procedural DSP Audio

Generates:
  Stereo (2ch, 48kHz 16-bit PCM):
    - bgm_rush.wav         Upbeat holiday chiptune/bell loop (public-domain Jingle Bells motif)
  Mono (1ch, 48kHz 16-bit PCM — optimized for PICO ObjectAudioComponent 3D HRTF):
    - sfx_catch_1.wav      Combo chime tier 1
    - sfx_catch_2.wav      Combo chime tier 2
    - sfx_catch_3.wav      Combo chime tier 3 (sparkle peak)
    - sfx_gold_gift.wav    Golden VIP gift radiant arpeggio
    - sfx_bomb_hit.wav     Playful snow-imp bomb frost bonk/puff
    - sfx_fever_start.wav  Golden Gift Rain Fever activation fanfare
    - sfx_round_end.wav    30-second round completion celebration chord
    - sfx_ui_click.wav     Crisp spatial frosted-glass tap tick

Copies all generated WAV files into both `assets-src/audio/` and `app/app/src/main/assets/audio/`.
"""

from __future__ import annotations

import math
import os
import shutil
import wave
from typing import List, Tuple

import numpy as np

SR = 48000


def note_freq(midi: float) -> float:
    return 440.0 * (2.0 ** ((midi - 69.0) / 12.0))


def write_wav_pcm16(path: str, samples: np.ndarray, channels: int) -> None:
    arr = np.asarray(samples, dtype=np.float32)
    peak = float(np.max(np.abs(arr))) if arr.size else 0.0
    if peak > 0.95:
        arr = arr * (0.95 / peak)
    pcm = np.clip(arr * 32767.0, -32768.0, 32767.0).astype("<i2")
    with wave.open(path, "wb") as wf:
        wf.setnchannels(channels)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(pcm.tobytes())


def bell_tone(freq: float, dur: float, amp: float = 0.5, decay: float = 6.5) -> np.ndarray:
    """Bright glockenspiel / holiday sleigh-bell FM-harmonic tone."""
    n = int(SR * dur)
    t = np.arange(n, dtype=np.float32) / SR
    attack = np.minimum(t / 0.004, 1.0)
    env = attack * np.exp(-decay * t)
    sig = (
        0.60 * np.sin(2.0 * math.pi * freq * t)
        + 0.25 * np.sin(2.0 * math.pi * freq * 2.0 * t) * np.exp(-decay * 1.4 * t)
        + 0.12 * np.sin(2.0 * math.pi * freq * 3.01 * t) * np.exp(-decay * 2.1 * t)
        + 0.06 * np.sin(2.0 * math.pi * freq * 5.42 * t) * np.exp(-decay * 3.5 * t)
    )
    return (amp * env * sig).astype(np.float32)


def chip_lead(freq: float, dur: float, amp: float = 0.24) -> np.ndarray:
    """Warm playful arcade pulse-triangle hybrid voice."""
    n = int(SR * dur)
    t = np.arange(n, dtype=np.float32) / SR
    phase = (freq * t) % 1.0
    tri = 4.0 * np.abs(phase - 0.5) - 1.0
    pulse = np.where(phase < 0.25, 0.7, -0.7)
    env = np.minimum(t / 0.006, 1.0) * np.exp(-3.8 * t) * np.minimum((dur - t) / 0.015, 1.0)
    env = np.clip(env, 0.0, 1.0)
    return (amp * env * (0.58 * tri + 0.42 * pulse)).astype(np.float32)


def bouncy_bass(freq: float, dur: float, amp: float = 0.28) -> np.ndarray:
    n = int(SR * dur)
    t = np.arange(n, dtype=np.float32) / SR
    env = np.minimum(t / 0.005, 1.0) * np.exp(-5.5 * t)
    sig = 0.78 * np.sin(2.0 * math.pi * freq * t) + 0.22 * np.sin(2.0 * math.pi * freq * 2.0 * t)
    return (amp * env * sig).astype(np.float32)


def sleigh_shaker(dur: float, amp: float = 0.10, seed: int = 7) -> np.ndarray:
    """Crisp metallic high-passed sleigh jingle burst."""
    rng = np.random.default_rng(seed)
    n = int(SR * dur)
    t = np.arange(n, dtype=np.float32) / SR
    noise = rng.standard_normal(n).astype(np.float32)
    # Simple 2nd-order high-pass difference + metallic shimmer partials
    hp = np.diff(noise, n=2, prepend=[0.0, 0.0])
    shimmer = (
        np.sin(2.0 * math.pi * 6200.0 * t)
        + 0.8 * np.sin(2.0 * math.pi * 7950.0 * t)
        + 0.6 * np.sin(2.0 * math.pi * 9420.0 * t)
    )
    env = np.minimum(t / 0.004, 1.0) * np.exp(-26.0 * t)
    return (amp * env * (0.55 * hp + 0.45 * shimmer * (0.5 + 0.5 * noise))).astype(np.float32)


def mix_at(buf: np.ndarray, sig: np.ndarray, start_sample: int) -> None:
    if start_sample >= len(buf) or start_sample < 0:
        return
    end = min(len(buf), start_sample + len(sig))
    buf[start_sample:end] += sig[: end - start_sample]


def synth_bgm_rush() -> np.ndarray:
    """
    12.8-second seamless upbeat stereo holiday arcade loop at 150 BPM (32 beats = 8 bars of 4/4).
    Public-domain Jingle Bells chorus + festive arcade cadence in C major.
    """
    bpm = 150.0
    beat_sec = 60.0 / bpm  # 0.40 s per beat
    total_beats = 32
    total_samples = int(round(total_beats * beat_sec * SR))
    left = np.zeros(total_samples, dtype=np.float32)
    right = np.zeros(total_samples, dtype=np.float32)

    # Melody: (start_beat, midi_note, dur_beats) — Jingle Bells chorus (public domain 1857)
    melody: List[Tuple[float, int, float]] = [
        # Bar 1-2: E E E - | E E E -
        (0.0, 76, 0.8), (1.0, 76, 0.8), (2.0, 76, 1.6),
        (4.0, 76, 0.8), (5.0, 76, 0.8), (6.0, 76, 1.6),
        # Bar 3-4: E G C D | E - - -
        (8.0, 76, 0.8), (9.0, 79, 0.8), (10.0, 72, 1.2), (11.5, 74, 0.5),
        (12.0, 76, 3.0),
        # Bar 5-6: F F F F | F E E E E
        (16.0, 77, 0.8), (17.0, 77, 0.8), (18.0, 77, 1.2), (19.5, 77, 0.5),
        (20.0, 77, 0.8), (21.0, 76, 0.8), (22.0, 76, 0.8), (23.0, 76, 0.45), (23.5, 76, 0.45),
        # Bar 7-8: G G F D | C - G(pickup)
        (24.0, 79, 0.8), (25.0, 79, 0.8), (26.0, 77, 0.8), (27.0, 74, 0.8),
        (28.0, 72, 2.5), (31.0, 79, 0.8),
    ]

    # Add lead + sparkling counter-bell with gentle stereo pan
    for beat, midi, dur_b in melody:
        idx = int(beat * beat_sec * SR)
        f = note_freq(midi)
        lead = chip_lead(f, dur_b * beat_sec * 0.95, amp=0.19)
        bell = bell_tone(f * 2.0, min(0.42, dur_b * beat_sec + 0.14), amp=0.14, decay=8.5)
        mix_at(left, lead * 0.92, idx)
        mix_at(right, lead * 0.88, idx)
        # Pan sparkle bell slightly opposite
        mix_at(left, bell * 0.65, idx)
        mix_at(right, bell * 0.95, idx)

    # Chord progression per bar (C, C, C, C, F, C, G7, C) -> lively oom-pah bass & arpeggio
    bars = [
        (48, [60, 64, 67]),  # C
        (48, [60, 64, 67]),  # C
        (48, [60, 64, 67]),  # C
        (48, [60, 64, 67]),  # C
        (53, [65, 69, 72]),  # F
        (48, [60, 64, 67]),  # C
        (55, [62, 67, 71]),  # G
        (48, [60, 64, 67]),  # C
    ]
    for bar_i, (root_midi, chord) in enumerate(bars):
        b0 = bar_i * 4.0
        for step in range(4):
            t_beat = b0 + step
            idx = int(t_beat * beat_sec * SR)
            # Alternating root & fifth bass on beats 1, 2, 3, 4
            bass_m = root_midi if step % 2 == 0 else root_midi + 7
            b_sig = bouncy_bass(note_freq(bass_m), beat_sec * 0.72, amp=0.22)
            mix_at(left, b_sig, idx)
            mix_at(right, b_sig, idx)

            # Off-beat chiptune chord stabs & sleigh shakers
            off_idx = int((t_beat + 0.5) * beat_sec * SR)
            arp_m = chord[step % len(chord)]
            arp = bell_tone(note_freq(arp_m), 0.22, amp=0.09, decay=11.0)
            pan_l = 0.85 if step % 2 == 0 else 0.45
            pan_r = 0.45 if step % 2 == 0 else 0.85
            mix_at(left, arp * pan_l, off_idx)
            mix_at(right, arp * pan_r, off_idx)

            sh = sleigh_shaker(0.10, amp=0.075, seed=100 + bar_i * 4 + step)
            mix_at(left, sh * 0.75, off_idx)
            mix_at(right, sh * 0.90, off_idx)

    # Smooth micro-fade at loop edges so looping is click-free
    fade = int(0.015 * SR)
    ramp = np.linspace(0.0, 1.0, fade, dtype=np.float32)
    left[:fade] *= ramp
    right[:fade] *= ramp
    left[-fade:] *= ramp[::-1]
    right[-fade:] *= ramp[::-1]

    stereo = np.stack([left, right], axis=1) * 0.82
    return stereo


def synth_catch_chime(notes_midi: List[int]) -> np.ndarray:
    dur = 0.48
    buf = np.zeros(int(SR * dur), dtype=np.float32)
    for i, m in enumerate(notes_midi):
        start = int(i * 0.055 * SR)
        mix_at(buf, bell_tone(note_freq(m), dur - i * 0.055, amp=0.45, decay=8.5), start)
    mix_at(buf, sleigh_shaker(0.09, amp=0.12, seed=notes_midi[0]), 0)
    return buf


def synth_gold_gift() -> np.ndarray:
    dur = 0.82
    buf = np.zeros(int(SR * dur), dtype=np.float32)
    arp = [72, 76, 79, 84, 88, 91]  # Radiant C major 9 sparkle
    for i, m in enumerate(arp):
        start = int(i * 0.048 * SR)
        mix_at(buf, bell_tone(note_freq(m), dur - i * 0.048, amp=0.34, decay=5.8), start)
    mix_at(buf, sleigh_shaker(0.16, amp=0.16, seed=77), int(0.04 * SR))
    return buf


def synth_bomb_hit() -> np.ndarray:
    """Playful comic descending frost-bonk + snow puff (never ear-piercing)."""
    dur = 0.46
    n = int(SR * dur)
    t = np.arange(n, dtype=np.float32) / SR
    # Pitch-dropping cartoon boing/thud 220Hz -> 62Hz
    f_inst = 62.0 + 165.0 * np.exp(-11.0 * t)
    phase = 2.0 * math.pi * np.cumsum(f_inst) / SR
    thud = 0.65 * np.sin(phase) * np.exp(-7.5 * t)
    # Soft frosty crunch puff
    rng = np.random.default_rng(404)
    noise = rng.standard_normal(n).astype(np.float32)
    # Simple moving-average lowpass for snowy puff
    kernel = np.ones(14, dtype=np.float32) / 14.0
    puff = np.convolve(noise, kernel, mode="same") * 0.45 * np.exp(-10.0 * t)
    # Minor dissonant tiny ice clink
    clink = bell_tone(note_freq(61), 0.18, amp=0.20, decay=18.0)
    buf = (thud + puff).astype(np.float32)
    mix_at(buf, clink, 0)
    return buf


def synth_fever_start() -> np.ndarray:
    """Exhilarating 1.25s Golden Gift Rain Fever fanfare."""
    dur = 1.25
    buf = np.zeros(int(SR * dur), dtype=np.float32)
    # Rising pentatonic sweep
    notes = [67, 72, 74, 76, 79, 84, 88, 91]
    for i, m in enumerate(notes):
        start = int(i * 0.055 * SR)
        mix_at(buf, bell_tone(note_freq(m), 0.55, amp=0.28, decay=5.0), start)
        mix_at(buf, chip_lead(note_freq(m), 0.25, amp=0.16), start)
    # Final triumphant C major chord shimmer
    chord_t = int(0.46 * SR)
    for m in (72, 76, 79, 84, 91):
        mix_at(buf, bell_tone(note_freq(m), 0.78, amp=0.24, decay=3.6), chord_t)
    mix_at(buf, sleigh_shaker(0.24, amp=0.22, seed=2025), chord_t)
    return buf


def synth_round_end() -> np.ndarray:
    """Festive 1.45s holiday victory fanfare."""
    dur = 1.45
    buf = np.zeros(int(SR * dur), dtype=np.float32)
    # Ta-da-da-DAAA! (G5 - C6 - E6 - G6)
    hits = [(0.00, 79, 0.22), (0.14, 84, 0.22), (0.28, 88, 0.26), (0.44, 91, 0.95)]
    for t_s, m, d in hits:
        idx = int(t_s * SR)
        mix_at(buf, bell_tone(note_freq(m), d, amp=0.38, decay=3.2), idx)
        mix_at(buf, chip_lead(note_freq(m - 12), min(d, 0.45), amp=0.18), idx)
    # Full warm chord bloom at 0.44s
    for m in (60, 64, 67, 72, 76, 79):
        mix_at(buf, bell_tone(note_freq(m), 0.98, amp=0.16, decay=2.8), int(0.44 * SR))
    mix_at(buf, sleigh_shaker(0.28, amp=0.18, seed=999), int(0.44 * SR))
    return buf


def synth_ui_click() -> np.ndarray:
    """Ultra-crisp 85ms frosted glass spatial tap tick."""
    dur = 0.085
    n = int(SR * dur)
    t = np.arange(n, dtype=np.float32) / SR
    env = np.minimum(t / 0.002, 1.0) * np.exp(-48.0 * t)
    sig = 0.65 * np.sin(2.0 * math.pi * 1568.0 * t) + 0.35 * np.sin(2.0 * math.pi * 3136.0 * t)
    return (0.55 * env * sig).astype(np.float32)


def main() -> None:
    here = os.path.dirname(os.path.abspath(__file__))
    project_root = os.path.dirname(here)
    src_audio_dir = os.path.join(here, "audio")
    app_audio_dir = os.path.join(project_root, "app", "app", "src", "main", "assets", "audio")
    os.makedirs(src_audio_dir, exist_ok=True)
    os.makedirs(app_audio_dir, exist_ok=True)

    specs = [
        ("bgm_rush.wav", synth_bgm_rush(), 2),
        ("sfx_catch_1.wav", synth_catch_chime([84, 88]), 1),
        ("sfx_catch_2.wav", synth_catch_chime([86, 91]), 1),
        ("sfx_catch_3.wav", synth_catch_chime([88, 93, 96]), 1),
        ("sfx_gold_gift.wav", synth_gold_gift(), 1),
        ("sfx_bomb_hit.wav", synth_bomb_hit(), 1),
        ("sfx_fever_start.wav", synth_fever_start(), 1),
        ("sfx_round_end.wav", synth_round_end(), 1),
        ("sfx_ui_click.wav", synth_ui_click(), 1),
    ]

    print(f"{'Audio File':<24} {'Ch':>3} {'Dur (s)':>8} {'Size (B)':>10}")
    print("-" * 50)
    for filename, samples, ch in specs:
        src_path = os.path.join(src_audio_dir, filename)
        app_path = os.path.join(app_audio_dir, filename)
        write_wav_pcm16(src_path, samples, channels=ch)
        shutil.copy2(src_path, app_path)
        dur_s = (samples.shape[0]) / float(SR)
        print(f"{filename:<24} {ch:>3} {dur_s:>8.2f} {os.path.getsize(src_path):>10,}")

    print("-" * 50)
    print("OK: All 9 48kHz 16-bit WAV audio files synthesized and copied into Android assets.")


if __name__ == "__main__":
    main()
