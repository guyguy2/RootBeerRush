#!/usr/bin/env python3
"""
Deterministic 44.1 kHz physical-modeling DSP generator for Root Beer Rush SFX.
Produces peak-normalized (-0.7 dB), 16-bit mono PCM WAV files in app/src/main/assets/sfx/.
Does not touch music/arcade_theme.wav.
"""

from __future__ import annotations

import os
import wave
import numpy as np
from scipy import signal

SR = 44100
TARGET_PEAK = 10.0 ** (-0.7 / 20.0)  # ~0.92257 (-0.7 dB)

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sfx")


def t_axis(dur_sec: float) -> np.ndarray:
    n = int(round(dur_sec * SR))
    return np.arange(n, dtype=np.float64) / SR


def bandpass(x: np.ndarray, lo_hz: float, hi_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    lo = max(20.0, min(lo_hz, nyq - 150.0)) / nyq
    hi = max(lo + 0.005, min(hi_hz, nyq - 50.0) / nyq)
    sos = signal.butter(order, [lo, hi], btype="bandpass", output="sos")
    return signal.sosfilt(sos, x)


def highpass(x: np.ndarray, cutoff_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    c = max(20.0, min(cutoff_hz, nyq - 50.0)) / nyq
    sos = signal.butter(order, c, btype="highpass", output="sos")
    return signal.sosfilt(sos, x)


def lowpass(x: np.ndarray, cutoff_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    c = max(20.0, min(cutoff_hz, nyq - 50.0)) / nyq
    sos = signal.butter(order, c, btype="lowpass", output="sos")
    return signal.sosfilt(sos, x)


def resonant_bp(x: np.ndarray, center_hz: float, q: float) -> np.ndarray:
    nyq = 0.5 * SR
    w0 = max(20.0, min(center_hz, nyq - 80.0)) / nyq
    b, a = signal.iirpeak(w0, q)
    return signal.lfilter(b, a, x)


def time_varying_bp(
    x: np.ndarray,
    freq_curve: np.ndarray,
    q: float = 4.0,
    block_size: int = 64,
) -> np.ndarray:
    """Piecewise-stationary biquad bandpass filter for resonant liquid/wood sweeps."""
    n = len(x)
    out = np.zeros(n, dtype=np.float64)
    nyq = 0.5 * SR
    zi = np.zeros(2, dtype=np.float64)
    for start in range(0, n, block_size):
        end = min(n, start + block_size)
        fc = float(np.mean(freq_curve[start:end]))
        w0 = max(30.0, min(fc, nyq - 100.0)) / nyq
        b, a = signal.iirpeak(w0, q)
        y, zi = signal.lfilter(b, a, x[start:end], zi=zi)
        out[start:end] = y
    return out


def sine_sweep(f_start: float, f_end: float, dur_sec: float, exp_curve: bool = True) -> np.ndarray:
    t = t_axis(dur_sec)
    u = t / max(dur_sec, 1e-6)
    if exp_curve:
        freq = f_start * ((f_end / f_start) ** u)
    else:
        freq = f_start + (f_end - f_start) * u
    phase = 2.0 * np.pi * np.cumsum(freq) / SR
    return np.sin(phase)


def place(buf: np.ndarray, src: np.ndarray, start_sec: float, gain: float = 1.0) -> None:
    idx = int(round(start_sec * SR))
    if idx >= len(buf) or idx + len(src) <= 0:
        return
    src_start = max(0, -idx)
    dst_start = max(0, idx)
    count = min(len(src) - src_start, len(buf) - dst_start)
    if count > 0:
        buf[dst_start : dst_start + count] += gain * src[src_start : src_start + count]


def modal_ring(
    dur_sec: float,
    freqs: list[float],
    amps: list[float],
    decays_sec: list[float],
    rng: np.random.Generator,
    attack_ms: float = 0.8,
) -> np.ndarray:
    t = t_axis(dur_sec)
    out = np.zeros_like(t)
    attack_n = max(1, int(round(attack_ms * 0.001 * SR)))
    for f, a, dec in zip(freqs, amps, decays_sec):
        if f >= 0.48 * SR:
            continue
        phase = rng.uniform(0.0, 2.0 * np.pi)
        env = np.exp(-t / max(dec, 1e-4))
        out += a * np.sin(2.0 * np.pi * f * t + phase) * env
    if attack_n > 1:
        ramp = np.linspace(0.0, 1.0, min(attack_n, len(out)))
        out[: len(ramp)] *= ramp
    return out


def finalize_and_save(name: str, audio: np.ndarray, fade_in_ms: float = 1.0, fade_out_ms: float = 10.0) -> None:
    x = np.nan_to_num(audio.astype(np.float64), nan=0.0, posinf=0.0, neginf=0.0)
    # Remove DC offset
    x = x - np.mean(x)
    # Apply gentle edge fades to guarantee click-free boundaries
    fi = min(len(x) // 4, max(4, int(round(fade_in_ms * 0.001 * SR))))
    fo = min(len(x) // 3, max(16, int(round(fade_out_ms * 0.001 * SR))))
    x[:fi] *= np.linspace(0.0, 1.0, fi)
    x[-fo:] *= np.linspace(1.0, 0.0, fo)

    # Gentle soft-saturation on extreme transient spikes (> 3.5x RMS) before peak norm
    rms = np.sqrt(np.mean(x * x)) + 1e-9
    crest_cap = rms * 4.5
    if np.max(np.abs(x)) > crest_cap and crest_cap > 0:
        x = np.tanh(x / (crest_cap * 1.15)) * (crest_cap * 1.15)

    peak = np.max(np.abs(x))
    if peak < 1e-8:
        raise ValueError(f"Generated silent waveform for {name}")
    x = x * (TARGET_PEAK / peak)
    pcm = np.clip(np.round(x * 32767.0), -32767, 32767).astype(np.int16)

    os.makedirs(OUT_DIR, exist_ok=True)
    path = os.path.join(OUT_DIR, f"{name}.wav")
    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(pcm.tobytes())


def synth_shatter(seed: int, base_pitch: float, dur_sec: float, shard_count: int) -> np.ndarray:
    """
    Five-layer physical model of a heavy glass mug shattering on a wood bar floor:
    1. Heavy impact thud + sharp brittle crack impulse
    2. Resonant inharmonic glass-body modal bank (2-10.5 kHz)
    3. Poisson micro-fracture crackle burst
    4. 20-26 cascading falling & bouncing glass shards
    5. Early wooden floor reflections
    """
    rng = np.random.default_rng(seed)
    n = int(round(dur_sec * SR))
    out = np.zeros(n, dtype=np.float64)

    # Layer 1: Impact thud (280-680 Hz) + sharp brittle crack (> 3.5 kHz)
    t_imp = t_axis(0.045)
    thud = bandpass(rng.standard_normal(len(t_imp)), 260.0, 680.0, order=2) * np.exp(-t_imp / 0.008)
    thud += np.sin(2.0 * np.pi * 195.0 * t_imp) * np.exp(-t_imp / 0.007) * 0.7
    crack = highpass(rng.standard_normal(len(t_imp)), 3600.0, order=3) * np.exp(-t_imp / 0.0028)
    crack[0:3] += np.array([1.2, -0.9, 0.5])
    place(out, thud, 0.0, gain=0.65)
    place(out, crack, 0.0, gain=1.25)

    # Layer 2: Resonant inharmonic glass-body modal bank
    ratios = [1.00, 1.31, 1.72, 2.23, 2.86, 3.55, 4.41, 5.38, 6.45]
    body_freqs = [base_pitch * r * rng.uniform(0.97, 1.03) for r in ratios]
    body_amps = [0.65 / (1.0 + 0.25 * i) for i in range(len(ratios))]
    body_decays = [rng.uniform(0.032, 0.088) / (1.0 + 0.14 * i) for i in range(len(ratios))]
    body_noise = rng.standard_normal(int(round(0.16 * SR)))
    body_exc = highpass(body_noise, 1800.0, order=2) * np.exp(-t_axis(0.16) / 0.018)
    body_modes = modal_ring(0.16, body_freqs, body_amps, body_decays, rng, attack_ms=0.5)
    place(out, body_modes * 0.75 + bandpass(body_exc, 2000.0, 9500.0) * 0.55, 0.002, gain=0.95)

    # Layer 3: Brittle fracture crackle (Poisson micro-impulses, 0-130 ms)
    crackle_len = int(round(0.14 * SR))
    t_cr = t_axis(0.14)
    impulses = np.zeros(crackle_len, dtype=np.float64)
    num_micro = 52
    micro_times = rng.exponential(0.028, size=num_micro)
    micro_times = np.clip(micro_times, 0.0, 0.132)
    for mt in micro_times:
        idx = int(mt * SR)
        if idx < crackle_len:
            impulses[idx] += rng.choice([-1.0, 1.0]) * rng.uniform(0.4, 1.0)
    crackle_bp = highpass(impulses, 3200.0, order=3)
    crackle_bp = resonant_bp(crackle_bp, 5800.0 * rng.uniform(0.9, 1.15), q=1.8)
    crackle_bp *= np.exp(-t_cr / 0.045)
    place(out, crackle_bp, 0.001, gain=1.05)

    # Layer 4: Cascading falling and bouncing glass shards (55-580 ms)
    for i in range(shard_count):
        # Cluster earlier shards denser, sparser tail later
        u = (i / max(1, shard_count - 1)) ** 1.25
        hit_t = 0.048 + u * (dur_sec - 0.16) + rng.uniform(-0.014, 0.018)
        hit_t = max(0.035, min(dur_sec - 0.10, hit_t))
        is_large = (i % 4 == 0)
        f0 = rng.uniform(3100.0, 5200.0) if is_large else rng.uniform(5200.0, 10800.0)
        shard_freqs = [f0, f0 * rng.uniform(1.36, 1.62), f0 * rng.uniform(2.05, 2.48)]
        shard_amps = [1.0, 0.62, 0.35]
        base_dec = rng.uniform(0.038, 0.068) if is_large else rng.uniform(0.016, 0.038)
        shard_decs = [base_dec, base_dec * 0.72, base_dec * 0.50]

        shard_gain = rng.uniform(0.28, 0.55) * (1.0 - 0.45 * u)
        shard_sig = modal_ring(0.11, shard_freqs, shard_amps, shard_decs, rng, attack_ms=0.4)
        # Micro-click on shard floor contact
        t_click = t_axis(0.006)
        click = highpass(rng.standard_normal(len(t_click)), 4200.0) * np.exp(-t_click / 0.0014)
        place(shard_sig, click, 0.0, gain=0.45)
        place(out, shard_sig, hit_t, gain=shard_gain)

        # 1 to 2 bounces per shard
        bounces = 2 if rng.random() < 0.55 else 1
        b_t = hit_t
        b_gain = shard_gain
        for b in range(bounces):
            b_t += rng.uniform(0.042, 0.088) / (1.0 + 0.35 * b)
            b_gain *= rng.uniform(0.36, 0.54)
            if b_t < dur_sec - 0.05:
                b_freqs = [f * rng.uniform(0.98, 1.05) for f in shard_freqs]
                b_decs = [d * 0.65 for d in shard_decs]
                b_sig = modal_ring(0.075, b_freqs, shard_amps, b_decs, rng, attack_ms=0.35)
                place(out, b_sig, b_t, gain=b_gain)

    # Layer 5: Two subtle wooden-floor early reflections (11 ms and 23 ms)
    dry_hi = highpass(out, 850.0, order=2)
    ref1 = np.zeros_like(out)
    ref2 = np.zeros_like(out)
    d1 = int(round(0.011 * SR))
    d2 = int(round(0.023 * SR))
    ref1[d1:] = dry_hi[:-d1] * (10.0 ** (-11.0 / 20.0))
    ref2[d2:] = dry_hi[:-d2] * (10.0 ** (-16.0 / 20.0))
    out = out + ref1 + ref2

    return out


def synth_pour() -> np.ndarray:
    rng = np.random.default_rng(101)
    dur = 0.26
    t = t_axis(dur)
    out = np.zeros_like(t)

    # Brass/wood keg tap clack (0-18 ms)
    t_cl = t_axis(0.025)
    clack = modal_ring(0.025, [420.0, 1180.0, 2950.0], [0.8, 0.6, 0.45], [0.008, 0.005, 0.003], rng, 0.3)
    clack += bandpass(rng.standard_normal(len(t_cl)), 1200.0, 4200.0) * np.exp(-t_cl / 0.0035) * 0.5
    place(out, clack, 0.0, gain=0.85)

    # Rising resonant liquid-fill cavity sweep (450 -> 1450 Hz)
    noise = rng.standard_normal(len(t))
    freq_curve = 450.0 * ((1450.0 / 450.0) ** (t / dur))
    liquid = time_varying_bp(noise, freq_curve, q=4.5)
    liquid *= np.sin(np.pi * np.clip(t / dur, 0.0, 1.0)) ** 0.55
    place(out, liquid, 0.012, gain=0.95)

    # Sparkling root-beer foam fizz + micro bubble pops
    fizz = highpass(rng.standard_normal(len(t)), 5400.0, order=3)
    fizz *= np.exp(-np.maximum(0.0, t - 0.02) / 0.14) * (1.0 - np.exp(-t / 0.015))
    place(out, fizz, 0.01, gain=0.42)

    for bt in np.linspace(0.03, 0.22, 11):
        jitter_t = float(bt + rng.uniform(-0.008, 0.008))
        bf = rng.uniform(1350.0, 3400.0)
        pop = sine_sweep(bf, bf * 1.38, 0.012) * np.exp(-t_axis(0.012) / 0.0035)
        place(out, pop, jitter_t, gain=rng.uniform(0.18, 0.34))

    return out


def synth_slide() -> np.ndarray:
    rng = np.random.default_rng(202)
    dur = 0.24
    t = t_axis(dur)
    out = np.zeros_like(t)

    # Firm palm-push thunk (180 -> 95 Hz) + brief glass clink
    t_th = t_axis(0.03)
    thunk = sine_sweep(185.0, 92.0, 0.03) * np.exp(-t_th / 0.009)
    place(out, thunk, 0.0, gain=0.75)

    clink = modal_ring(0.03, [2420.0, 4180.0], [0.5, 0.25], [0.012, 0.007], rng, 0.3)
    place(out, clink, 0.002, gain=0.35)

    # Dual-bandpass polished-wood friction whoosh with subtle wood-grain ripple
    noise = rng.standard_normal(len(t))
    f_low = 1100.0 * ((420.0 / 1100.0) ** (t / dur))
    f_high = 2800.0 * ((1200.0 / 2800.0) ** (t / dur))
    whoosh_lo = time_varying_bp(noise, f_low, q=2.6)
    whoosh_hi = time_varying_bp(noise, f_high, q=3.2)
    env = (1.0 - np.exp(-t / 0.012)) * np.exp(-t / 0.095)
    grain = 0.85 + 0.15 * np.sin(2.0 * np.pi * 46.0 * t)
    place(out, (whoosh_lo * 0.9 + whoosh_hi * 0.45) * env * grain, 0.004, gain=1.0)
    return out


def synth_catch_mug() -> np.ndarray:
    rng = np.random.default_rng(303)
    dur = 0.18
    out = np.zeros(int(round(dur * SR)), dtype=np.float64)

    # Bare palm slap / thump
    t_sl = t_axis(0.035)
    palm = sine_sweep(230.0, 108.0, 0.035) * np.exp(-t_sl / 0.010)
    slap = bandpass(rng.standard_normal(len(t_sl)), 700.0, 1900.0) * np.exp(-t_sl / 0.005)
    place(out, palm * 0.85 + slap * 0.55, 0.0, gain=0.95)

    # Hollow empty glass mug modal ring
    mug = modal_ring(
        0.14,
        [1680.0, 2940.0, 4410.0],
        [0.65, 0.42, 0.18],
        [0.052, 0.038, 0.022],
        rng,
        attack_ms=0.5,
    )
    place(out, mug, 0.003, gain=0.72)

    # Crisp subtle arcade confirm sparkle
    sparkle = modal_ring(0.09, [1568.0, 2349.0], [0.22, 0.16], [0.045, 0.04], rng, attack_ms=1.0)
    place(out, sparkle, 0.035, gain=0.38)
    return out


def synth_gulp() -> np.ndarray:
    rng = np.random.default_rng(404)
    dur = 0.28
    out = np.zeros(int(round(dur * SR)), dtype=np.float64)

    # Quick mug-grab bump
    bump = sine_sweep(190.0, 115.0, 0.022) * np.exp(-t_axis(0.022) / 0.008)
    place(out, bump, 0.0, gain=0.35)

    # Two liquid glug formant sweeps
    for start, f_lo, f_hi, f_end in [(0.015, 270.0, 640.0, 350.0), (0.125, 320.0, 760.0, 410.0)]:
        gd = 0.095
        gt = t_axis(gd)
        u = gt / gd
        # Smooth rise-and-fall pitch contour
        freq = f_lo + (f_hi - f_lo) * np.sin(np.pi * (u ** 0.75)) + (f_end - f_lo) * (u ** 2) * 0.4
        phase = 2.0 * np.pi * np.cumsum(freq) / SR
        formant = (np.sin(phase) + 0.35 * np.sin(2.0 * phase) + 0.12 * np.sin(3.0 * phase))
        env = np.sin(np.pi * u) ** 0.75 * np.exp(-gt / 0.065)
        place(out, formant * env, start, gain=0.85)

        # Bubble pop at formant peak
        pop = sine_sweep(f_hi * 1.6, f_hi * 2.3, 0.016) * np.exp(-t_axis(0.016) / 0.0045)
        place(out, pop, start + 0.042, gain=0.45)

    return out


def synth_door_exit() -> np.ndarray:
    rng = np.random.default_rng(505)
    dur = 0.26
    out = np.zeros(int(round(dur * SR)), dtype=np.float64)

    # Wooden saloon swinging-door double flap/thump (0 ms and 95 ms)
    for i, start in enumerate([0.0, 0.095]):
        g = 0.85 if i == 0 else 0.62
        wood = modal_ring(0.06, [185.0, 520.0, 940.0], [0.7, 0.45, 0.2], [0.024, 0.015, 0.008], rng, 0.6)
        t_w = t_axis(0.06)
        whoosh = bandpass(rng.standard_normal(len(t_w)), 400.0, 1400.0) * np.exp(-t_w / 0.018)
        place(out, wood + whoosh * 0.45, start, gain=g)

    # Cheerful upbeat fifth chime (G5 -> D6)
    for start, freq, dec in [(0.025, 783.99, 0.075), (0.095, 1174.66, 0.115)]:
        chime = modal_ring(0.14, [freq, freq * 2.0, freq * 3.0], [0.65, 0.22, 0.08], [dec, dec * 0.65, dec * 0.4], rng, 1.0)
        place(out, chime, start, gain=0.55)

    return out


def synth_tip() -> np.ndarray:
    rng = np.random.default_rng(606)
    dur = 0.36
    out = np.zeros(int(round(dur * SR)), dtype=np.float64)

    # Three staggered silver coin clinks
    for start, base in [(0.0, 3520.0), (0.042, 4180.0), (0.088, 4860.0)]:
        freqs = [base, base * 1.48, base * 2.13]
        coin = modal_ring(0.11, freqs, [0.55, 0.38, 0.22], [0.042, 0.028, 0.018], rng, 0.4)
        place(out, coin, start, gain=0.7)

    # Bright brass cash-register bell
    bell = modal_ring(
        0.28,
        [2093.0, 4186.0, 5820.0, 7450.0],
        [0.85, 0.48, 0.25, 0.12],
        [0.14, 0.095, 0.065, 0.040],
        rng,
        attack_ms=0.5,
    )
    place(out, bell, 0.055, gain=0.95)
    return out


def synth_tack_note(freq: float, dur_sec: float, rng: np.random.Generator, brightness: float = 1.0) -> np.ndarray:
    t = t_axis(dur_sec)
    detune = 1.0035
    sig = (
        0.55 * np.sin(2.0 * np.pi * freq * t)
        + 0.35 * np.sin(2.0 * np.pi * (freq * detune) * t + 0.4)
        + 0.28 * brightness * np.sin(2.0 * np.pi * 2.0 * freq * t) * np.exp(-t / 0.09)
        + 0.16 * brightness * np.sin(2.0 * np.pi * 3.0 * freq * t) * np.exp(-t / 0.05)
    )
    # Tack-hammer attack transient
    t_ham = t_axis(min(dur_sec, 0.012))
    hammer = bandpass(rng.standard_normal(len(t_ham)), 2200.0, 6200.0) * np.exp(-t_ham / 0.0025)
    sig[: len(hammer)] += hammer * 0.25
    env = (1.0 - np.exp(-t / 0.003)) * np.exp(-t / max(0.08, dur_sec * 0.65))
    return sig * env


def synth_show_fanfare() -> np.ndarray:
    rng = np.random.default_rng(707)
    dur = 0.62
    out = np.zeros(int(round(dur * SR)), dtype=np.float64)

    notes = [
        (0.00, 523.25, 0.14),   # C5
        (0.10, 659.25, 0.14),   # E5
        (0.20, 783.99, 0.16),   # G5
        (0.30, 1046.50, 0.30),  # C6
    ]
    for start, freq, nd in notes:
        note = synth_tack_note(freq, nd, rng, brightness=1.1)
        # Brass harmonic layer
        t = t_axis(nd)
        brass = (np.tanh(1.8 * np.sin(2.0 * np.pi * freq * t)) * 0.4) * (1.0 - np.exp(-t / 0.012)) * np.exp(-t / (nd * 0.7))
        place(out, note * 0.8 + brass * 0.45, start, gain=0.9)

    # Light snare brush accent on final hit
    t_br = t_axis(0.09)
    brush = highpass(rng.standard_normal(len(t_br)), 3800.0) * np.exp(-t_br / 0.025)
    place(out, brush, 0.30, gain=0.35)
    return out


def synth_stage_clear() -> np.ndarray:
    rng = np.random.default_rng(808)
    dur = 0.82
    out = np.zeros(int(round(dur * SR)), dtype=np.float64)

    melody = [
        (0.00, 523.25, 0.12),   # C5
        (0.09, 659.25, 0.12),   # E5
        (0.18, 783.99, 0.12),   # G5
        (0.27, 1046.50, 0.14),  # C6
        (0.38, 783.99, 0.10),   # G5
        (0.47, 1046.50, 0.34),  # C6
    ]
    for start, freq, nd in melody:
        place(out, synth_tack_note(freq, nd, rng, brightness=1.15), start, gain=0.85)

    # Warm bass root support
    bass_notes = [(0.00, 130.81, 0.25), (0.27, 196.00, 0.18), (0.47, 130.81, 0.34)]
    for start, freq, nd in bass_notes:
        t = t_axis(nd)
        bass = (np.sin(2.0 * np.pi * freq * t) + 0.3 * np.sin(4.0 * np.pi * freq * t)) * np.exp(-t / (nd * 0.65))
        place(out, bass, start, gain=0.42)

    # Final major chord shimmer (E5 + G5)
    for freq in [659.25, 783.99]:
        place(out, synth_tack_note(freq, 0.33, rng, brightness=0.85), 0.47, gain=0.42)

    return out


def synth_extra_life() -> np.ndarray:
    rng = np.random.default_rng(909)
    dur = 0.52
    out = np.zeros(int(round(dur * SR)), dtype=np.float64)

    # Classic crystalline 1-UP arpeggio (E5 - G5 - E6 - C6 - D6 - G6)
    notes = [
        (0.00, 659.25, 0.085),
        (0.075, 783.99, 0.085),
        (0.150, 1318.51, 0.085),
        (0.225, 1046.50, 0.085),
        (0.300, 1174.66, 0.085),
        (0.375, 1567.98, 0.145),
    ]
    for start, freq, nd in notes:
        t = t_axis(nd)
        # FM crystalline bell chime
        mod = 0.35 * np.sin(2.0 * np.pi * (freq * 2.0) * t) * np.exp(-t / 0.03)
        tone = np.sin(2.0 * np.pi * freq * t + mod) + 0.22 * np.sin(2.0 * np.pi * freq * 2.0 * t)
        env = (1.0 - np.exp(-t / 0.0025)) * np.exp(-t / max(0.045, nd * 0.65))
        place(out, tone * env, start, gain=0.85)
    return out


def synth_life_lost() -> np.ndarray:
    rng = np.random.default_rng(1010)
    dur = 0.58
    out = np.zeros(int(round(dur * SR)), dtype=np.float64)

    # Expressive descending saloon-brass wah cadence (Eb4 -> D4 -> Db4 -> C4)
    steps = [
        (0.00, 311.13, 306.0, 0.125),
        (0.12, 293.66, 288.0, 0.125),
        (0.24, 277.18, 271.0, 0.125),
        (0.36, 261.63, 232.0, 0.215),  # final comedic droop
    ]
    for start, f0, f1, nd in steps:
        t = t_axis(nd)
        u = t / nd
        freq = f0 + (f1 - f0) * (u ** 1.4)
        phase = 2.0 * np.pi * np.cumsum(freq) / SR
        # Brass saw-like harmonics via tanh shaping
        raw = np.sin(phase) + 0.55 * np.sin(2.0 * phase) + 0.35 * np.sin(3.0 * phase) + 0.2 * np.sin(4.0 * phase)
        brass = np.tanh(1.5 * raw)
        brass = lowpass(brass, 1650.0, order=2)
        env = (1.0 - np.exp(-t / 0.010)) * np.exp(-t / (nd * 0.72))
        place(out, brass * env, start, gain=0.82)

    return out


def synth_game_over() -> np.ndarray:
    rng = np.random.default_rng(1111)
    dur = 0.95
    out = np.zeros(int(round(dur * SR)), dtype=np.float64)

    # Ragtime descending chromatic cadence (G4 -> F#4 -> F4 -> E4 -> C4)
    steps = [
        (0.00, 392.00, 392.00, 0.15),
        (0.15, 369.99, 369.99, 0.15),
        (0.30, 349.23, 349.23, 0.15),
        (0.45, 329.63, 329.63, 0.15),
        (0.60, 261.63, 248.00, 0.34),
    ]
    for start, f0, f1, nd in steps:
        t = t_axis(nd)
        freq = f0 + (f1 - f0) * ((t / nd) ** 1.6)
        phase = 2.0 * np.pi * np.cumsum(freq) / SR
        brass = lowpass(np.tanh(1.4 * (np.sin(phase) + 0.5 * np.sin(2.0 * phase) + 0.25 * np.sin(3.0 * phase))), 1500.0)
        piano = synth_tack_note(f0, nd, rng, brightness=0.8)
        env = (1.0 - np.exp(-t / 0.008)) * np.exp(-t / (nd * 0.75))
        place(out, brass * env * 0.65 + piano * 0.50, start, gain=0.85)

    # Low final bass C3 support
    t_b = t_axis(0.34)
    bass = np.sin(2.0 * np.pi * 130.81 * t_b) * np.exp(-t_b / 0.22)
    place(out, bass, 0.60, gain=0.45)
    return out


def synth_bonus_swap() -> np.ndarray:
    rng = np.random.default_rng(1212)
    dur = 0.12
    t = t_axis(dur)
    out = np.zeros_like(t)

    # Hollow aluminum soda-can metallic ping
    can_ping = modal_ring(0.05, [2150.0, 3820.0, 5340.0], [0.65, 0.35, 0.15], [0.018, 0.012, 0.008], rng, 0.3)
    place(out, can_ping, 0.0, gain=0.7)

    # Snappy counter skid zip (1800 -> 900 Hz)
    noise = rng.standard_normal(len(t))
    f_curve = 1800.0 * ((900.0 / 1800.0) ** (t / dur))
    skid = time_varying_bp(noise, f_curve, q=3.0)
    skid *= (1.0 - np.exp(-t / 0.006)) * np.exp(-t / 0.048)
    place(out, skid, 0.004, gain=0.95)
    return out


def synth_soda_fizz() -> np.ndarray:
    rng = np.random.default_rng(1313)
    dur = 0.62
    t = t_axis(dur)
    out = np.zeros_like(t)

    # Layer 1: Metallic pull-tab snap-crack (0-22 ms)
    tab = modal_ring(0.032, [3850.0, 7250.0], [0.6, 0.45], [0.009, 0.005], rng, 0.25)
    can_pop = sine_sweep(520.0, 210.0, 0.025) * np.exp(-t_axis(0.025) / 0.008)
    place(out, tab, 0.0, gain=0.95)
    place(out, can_pop, 0.0, gain=0.62)

    # Layer 2: Explosive pressurized carbonation spray PSSSHHH! (15-580 ms)
    t_spray = t_axis(0.58)
    noise = rng.standard_normal(len(t_spray))
    nozzle_freq = 6500.0 * ((3200.0 / 6500.0) ** (t_spray / 0.58))
    spray_bp = time_varying_bp(noise, nozzle_freq, q=1.2)
    spray_hi = highpass(noise, 4800.0, order=2)
    spray_env = (1.0 - np.exp(-t_spray / 0.012)) * np.exp(-t_spray / 0.24)
    # Frothy sputtering bursts
    sputter = 0.80 + 0.20 * np.sin(2.0 * np.pi * 24.0 * t_spray)
    place(out, (spray_bp * 0.65 + spray_hi * 0.60) * spray_env * sputter, 0.014, gain=1.0)

    # Layer 3: Comedic descending foam splat + bubble pops (160-420 ms)
    t_sp = t_axis(0.26)
    splat_f = 420.0 * ((140.0 / 420.0) ** (t_sp / 0.26))
    splat = time_varying_bp(rng.standard_normal(len(t_sp)), splat_f, q=3.8)
    splat *= np.sin(np.pi * t_sp / 0.26) ** 0.7
    place(out, splat, 0.16, gain=0.55)
    for bt in np.linspace(0.08, 0.46, 12):
        bf = rng.uniform(1100.0, 2800.0)
        pop = sine_sweep(bf, bf * 1.4, 0.014) * np.exp(-t_axis(0.014) / 0.004)
        place(out, pop, float(bt), gain=rng.uniform(0.15, 0.30))

    return out


def synth_ui_click() -> np.ndarray:
    rng = np.random.default_rng(1414)
    dur = 0.065
    out = np.zeros(int(round(dur * SR)), dtype=np.float64)

    wood = modal_ring(0.04, [950.0, 1850.0], [0.75, 0.35], [0.012, 0.007], rng, 0.3)
    switch = modal_ring(0.025, [3400.0, 5600.0], [0.5, 0.28], [0.006, 0.003], rng, 0.2)
    place(out, wood, 0.0, gain=0.9)
    place(out, switch, 0.0, gain=0.65)
    return out


def main() -> None:
    specs = {
        "shatter": lambda: synth_shatter(seed=11, base_pitch=1920.0, dur_sec=0.58, shard_count=22),
        "shatter_2": lambda: synth_shatter(seed=29, base_pitch=2140.0, dur_sec=0.60, shard_count=24),
        "shatter_3": lambda: synth_shatter(seed=47, base_pitch=1780.0, dur_sec=0.62, shard_count=26),
        "pour": synth_pour,
        "slide": synth_slide,
        "catch_mug": synth_catch_mug,
        "gulp": synth_gulp,
        "door_exit": synth_door_exit,
        "tip": synth_tip,
        "show_fanfare": synth_show_fanfare,
        "stage_clear": synth_stage_clear,
        "extra_life": synth_extra_life,
        "life_lost": synth_life_lost,
        "game_over": synth_game_over,
        "bonus_swap": synth_bonus_swap,
        "soda_fizz": synth_soda_fizz,
        "ui_click": synth_ui_click,
    }
    for name, fn in specs.items():
        audio = fn()
        finalize_and_save(name, audio)
    print(f"Generated {len(specs)} 44.1 kHz SFX files in {OUT_DIR}")


if __name__ == "__main__":
    main()
