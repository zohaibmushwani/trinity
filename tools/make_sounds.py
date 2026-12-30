#!/usr/bin/env python3
"""Makes every sound that comes with Trinity, from nothing but arithmetic.

    python3 tools/make_sounds.py            writes app/src/main/assets/sounds
    python3 tools/make_sounds.py --check    measures what is there and fails if something is wrong

Needs numpy, and ffmpeg with libvorbis. The same numbers come out every time.
Music is written onto a ring: what rings on past the end comes back in at the start, so it repeats
without a gap.
"""
import json
import subprocess
import sys
from pathlib import Path

import numpy as np

RATE = 48000
OUT = Path(__file__).resolve().parent.parent / "app/src/main/assets/sounds"
WAVE_BARS = 32


# --- Parts -------------------------------------------------------------------------------------

def seconds(length):
    return np.arange(int(round(length * RATE))) / RATE


def noise(length, seed):
    return np.random.default_rng(seed).uniform(-1, 1, int(round(length * RATE)))


def midi(note):
    return 440.0 * 2 ** ((note - 69) / 12)


def shape(x, low=None, high=None, slope=2):
    """Keeps what is between [low] and [high] Hz. Works on a ring, so it leaves no edge."""
    f = np.fft.rfftfreq(len(x), 1 / RATE)
    gain = np.ones(len(f))
    if low:
        gain *= 1 / np.sqrt(1 + (low / np.maximum(f, 1e-6)) ** (2 * slope))
    if high:
        gain *= 1 / np.sqrt(1 + (f / high) ** (2 * slope))
    return np.fft.irfft(np.fft.rfft(x, axis=0) * (gain if x.ndim == 1 else gain[:, None]), len(x), axis=0)


def sweep(x, centers, width, blocks=1024):
    """Noise whose colour moves: a band around [centers] Hz, which has one value per sample."""
    out = np.zeros(len(x) + 2 * blocks)
    window = np.hanning(2 * blocks + 1)[:-1]
    padded = np.concatenate([x, np.zeros(2 * blocks)])
    f = np.fft.rfftfreq(2 * blocks, 1 / RATE)
    for at in range(0, len(x), blocks):
        center = centers[min(at + blocks, len(x) - 1)]
        band = np.exp(-0.5 * (np.log2(np.maximum(f, 20) / center) / width) ** 2)
        out[at:at + 2 * blocks] += np.fft.irfft(np.fft.rfft(padded[at:at + 2 * blocks] * window) * band)
    return out[:len(x)]


def phase(frequencies):
    return 2 * np.pi * np.cumsum(frequencies) / RATE


def soft(t, attack, decay=None, release=None):
    """Loudness of one note: a smooth start, then a fall."""
    out = 0.5 - 0.5 * np.cos(np.pi * np.minimum(1, t / attack))
    if decay:
        out = out * np.exp(-np.maximum(0, t - attack) / decay)
    if release:
        left = t[-1] - t
        out = out * (0.5 - 0.5 * np.cos(np.pi * np.minimum(1, left / release)))
    return out


def stereo(x, place=0.0):
    angle = (place + 1) * np.pi / 4
    return np.stack([x * np.cos(angle), x * np.sin(angle)], axis=1) * 2 ** 0.5


class Ring:
    """A piece of music that goes round."""

    def __init__(self, length):
        self.size = int(round(length * RATE))
        self.sound = np.zeros((self.size, 2))

    def add(self, at, x, gain=1.0, place=0.0):
        x = stereo(x, place) if x.ndim == 1 else x
        start = int(round(at * RATE)) % self.size
        for offset in range(0, len(x), self.size):
            piece = x[offset:offset + self.size]
            first = min(len(piece), self.size - start)
            self.sound[start:start + first] += piece[:first] * gain
            self.sound[:len(piece) - first] += piece[first:] * gain

    def room(self, length, amount, seed, low=250, high=5000):
        """A room around the sound, different on the left and on the right."""
        t = seconds(length * 1.5)
        tail = np.zeros((self.size, 2))
        for side in range(2):
            echo = noise(length * 1.5, seed + side) * np.exp(-t * 6.9 / length) * np.minimum(1, t / 0.012)
            echo = shape(np.concatenate([echo, np.zeros(RATE // 4)]), low, high)[:self.size]
            tail[:len(echo), side] = echo / np.sqrt(np.sum(echo ** 2))
        wet = np.fft.irfft(np.fft.rfft(self.sound, axis=0) * np.fft.rfft(tail, axis=0), self.size, axis=0)
        return self.sound + wet * amount

    def duck(self, times, depth, back):
        """Dips at each kick, which makes room for it."""
        gain = np.ones(self.size)
        t = seconds(back)
        dip = 1 - depth * (1 - t / back) ** 2
        for at in times:
            i = (int(round(at * RATE)) + np.arange(len(t))) % self.size
            gain[i] = np.minimum(gain[i], dip)
        self.sound *= gain[:, None]


# --- Instruments -------------------------------------------------------------------------------

def pluck(note, length, bright=0.5, seed=1, decay=0.996):
    """A plucked string: noise that goes round a loop as long as one period and loses its edge."""
    period = RATE / midi(note)
    whole = int(period)
    x = noise(whole / RATE, seed + note)
    x -= x.mean()
    x = shape(np.tile(x, 8), None, 900 + 7000 * bright)[:whole]
    out = np.empty(int(length * RATE) + whole)
    at = 0
    row = x
    while at < len(out):
        n = min(whole, len(out) - at)
        out[at:at + n] = row[:n]
        row = decay * (0.5 * row + 0.5 * np.roll(row, 1))
        at += whole
    # The loop above has a whole number of samples, plus half a sample from its filter.
    t = seconds(length)
    wanted = t * RATE * (whole + 0.5) / period
    base = np.minimum(wanted.astype(int), len(out) - 2)
    out = out[base] + (out[base + 1] - out[base]) * (wanted - base)
    return out / np.max(np.abs(out)) * soft(t, 0.001, release=min(0.05, length / 3))


def keys(note, length, wobble=4.5):
    """An electric piano: a bar with a bell in its first moment."""
    t = seconds(length)
    f = midi(note)
    bell = np.exp(-t * 7) * np.sin(2 * np.pi * f * 14 * t) * 0.18 * max(0.0, 1 - note / 100)
    tine = 0.9 * np.exp(-t * 2.2) * np.sin(2 * np.pi * f * t)
    x = np.sin(2 * np.pi * f * t + tine + bell) + 0.25 * np.sin(4 * np.pi * f * t) * np.exp(-t * 4)
    return x * soft(t, 0.004, 1.1, 0.12) * (1 + 0.12 * np.sin(2 * np.pi * wobble * t))


def warm(note, length, attack=0.8, release=1.5, voices=5, dark=1100, seed=3):
    """Slow strings: several saws, each a little out of tune."""
    t = seconds(length)
    out = np.zeros((len(t), 2))
    spread = np.linspace(-1, 1, voices)
    start = np.random.default_rng(seed + note).uniform(0, 1, voices)
    for v in range(voices):
        f = midi(note + spread[v] * 0.09)
        drift = 1 + 0.0015 * np.sin(2 * np.pi * (0.2 + 0.07 * v) * t + v)
        turns = np.cumsum(f * drift) / RATE + start[v]
        x = np.zeros(len(t))
        for n in range(1, min(24, int(9000 / f)) + 1):
            x += np.sin(2 * np.pi * n * turns) / n / np.sqrt(1 + (n * f / dark) ** 4)
        out += stereo(x, spread[v] * 0.7)
    return out / voices * soft(t, attack, release=release)[:, None]


def bass(note, length, growl=0.35):
    t = seconds(length)
    f = midi(note)
    x = np.sin(2 * np.pi * f * t) + growl * np.sin(4 * np.pi * f * t) * np.exp(-t * 5) + growl / 2 * np.sin(6 * np.pi * f * t) * np.exp(-t * 9)
    return x * soft(t, 0.006, 1.2, min(0.06, length / 3))


def bell(note, length, metal=1.0):
    t = seconds(length)
    f = midi(note)
    x = sum(
        a * np.sin(2 * np.pi * f * r * t) * np.exp(-t * d)
        for r, a, d in [(1, 1, 1.8), (2.0, 0.5, 2.6), (3.01, 0.3 * metal, 4.5), (4.17, 0.2 * metal, 7), (5.43, 0.12 * metal, 10)]
        if f * r < 16000
    )
    return x * soft(t, 0.002, release=min(0.2, length / 3))


def kick(length=0.35, high=140, low=48, click=0.3):
    t = seconds(length)
    x = np.sin(phase(low + (high - low) * np.exp(-t * 38))) * np.exp(-t * 9)
    return (x + click * shape(noise(length, 5), 1500, 6000) * np.exp(-t * 260)) * soft(t, 0.0008, release=0.05)


def snare(length=0.28, tone=185, seed=7, snap=18):
    t = seconds(length)
    skin = np.sin(phase(tone * (1 + 0.5 * np.exp(-t * 50)))) * np.exp(-t * 22)
    wires = shape(noise(length, seed), 1400, 9000) * np.exp(-t * snap)
    return (0.6 * skin + 0.9 * wires) * soft(t, 0.001, release=0.04)


def clap(seed=11):
    t = seconds(0.3)
    hands = sum(np.where(t >= d, np.exp(-np.maximum(0, t - d) * 180), 0) for d in (0, 0.011, 0.023))
    room = np.where(t >= 0.03, np.exp(-np.maximum(0, t - 0.03) * 20), 0) * 0.55
    return shape(noise(0.3, seed), 900, 6500) * (hands * 0.7 + room) * soft(t, 0.0008, release=0.05)


def hat(length=0.06, seed=13, low=7000):
    t = seconds(length)
    return shape(noise(length, seed), low, 14000) * np.exp(-t * 4.5 / length) * soft(t, 0.0008, release=length / 4)


def shaker(seed=17):
    t = seconds(0.11)
    return shape(noise(0.11, seed), 4500, 11000) * np.sin(np.pi * np.minimum(1, t / 0.11)) ** 1.5


def tabla_high(kind, seed=19):
    """The small drum. Its paste makes the overtones of the skin a near whole-number series."""
    length = {"na": 0.55, "tin": 0.8, "te": 0.12}[kind]
    t = seconds(length)
    f = midi(62)
    if kind == "te":
        x = np.sin(2 * np.pi * f * 1.4 * t) * np.exp(-t * 60) * 0.5
    else:
        modes = [(1, 0.35, 9), (2, 1.0, 10), (3, 0.75, 13), (4, 0.4, 18), (5.02, 0.25, 24)] if kind == "na" else \
            [(1, 1.0, 6), (2, 0.55, 8), (3, 0.2, 14), (4, 0.08, 20)]
        x = sum(a * np.sin(2 * np.pi * f * r * t) * np.exp(-t * d) for r, a, d in modes)
    slap = shape(noise(length, seed), 1800, 7000) * np.exp(-t * (90 if kind == "te" else 160))
    return (x + slap * (0.9 if kind == "te" else 0.45)) * soft(t, 0.0008, release=0.05)


def tabla_low(bend=0.35, seed=23):
    """The large drum: the heel of the hand slides over the skin and raises its note."""
    t = seconds(0.75)
    f = 78 * (1 + bend * np.sin(np.pi * np.minimum(1, t / 0.4)) ** 2 + 0.6 * np.exp(-t * 60))
    x = np.sin(phase(f)) * np.exp(-t * 5.5) + 0.25 * np.sin(phase(f * 2.02)) * np.exp(-t * 14)
    return (x + 0.3 * shape(noise(0.75, seed), 300, 1800) * np.exp(-t * 130)) * soft(t, 0.001, release=0.1)


# --- Loudness ----------------------------------------------------------------------------------

def weighted(x):
    """The sound as the ear weighs it (ITU-R BS.1770), worked out from the two filters it names."""
    z = np.exp(-2j * np.pi * np.fft.rfftfreq(len(x), 1 / RATE) / RATE)
    head = (1.53512485958697 - 2.69169618940638 * z + 1.19839281085285 * z ** 2) / (1 - 1.69065929318241 * z + 0.73248077421585 * z ** 2)
    rumble = (1 - 2 * z + z ** 2) / (1 - 1.99004745483398 * z + 0.99007225036621 * z ** 2)
    return np.fft.irfft(np.fft.rfft(x, axis=0) * (head * rumble)[:, None], len(x), axis=0)


def loudness(x):
    """LUFS of the whole sound, or of its loudest 400 ms when it is short."""
    y = weighted(np.concatenate([x, np.zeros((RATE // 2, 2))]))
    size, hop = int(0.4 * RATE), int(0.1 * RATE)
    power = np.array([np.sum(np.mean(y[i:i + size] ** 2, axis=0)) for i in range(0, max(1, len(x) - size + 1), hop)])
    blocks = -0.691 + 10 * np.log10(np.maximum(power, 1e-12))
    if len(x) < 5 * RATE:
        return blocks.max()
    loud = power[blocks > -70]
    gate = -0.691 + 10 * np.log10(loud.mean()) - 10
    return -0.691 + 10 * np.log10(power[(blocks > -70) & (blocks > gate)].mean())


def master(x, target, peak, ring):
    """Brings a sound to a loudness. The highest peaks are rounded, never cut."""
    x = x - x.mean(axis=0)
    for _ in range(6):
        x = x * 10 ** ((target - loudness(x)) / 20)
        size = np.abs(x)
        knee = peak * 0.6
        x = np.sign(x) * np.where(size > knee, knee + (peak - knee) * np.tanh((size - knee) / (peak - knee)), size)
    if not ring:
        n = int(0.004 * RATE)
        x[-n:] *= np.linspace(1, 0, n)[:, None]
    return x


# --- Music -------------------------------------------------------------------------------------

def lofi():
    beat = 0.8
    r, drums = Ring(32 * beat), Ring(32 * beat)
    chords = [[53, 60, 64, 67], [52, 59, 62, 67], [50, 57, 60, 65], [55, 59, 62, 65]] * 2
    chords[7] = [48, 58, 62, 64]
    kicks = []
    for bar, chord in enumerate(chords):
        at = bar * 4 * beat
        for i, note in enumerate(chord[1:]):
            r.add(at + 0.02 * i, keys(note, 2.4 * beat), 0.24, -0.3 + 0.3 * i)
            r.add(at + (2.66 + 0.02 * i) * beat, keys(note, 1.3 * beat), 0.15, 0.3 - 0.3 * i)
        r.add(at, bass(chord[0] - 12, 1.5 * beat), 0.34)
        r.add(at + 2.66 * beat, bass(chord[0] - 12 + (7 if bar % 2 else 0), 1.0 * beat), 0.27)
        for step in (0, 2.66) if bar % 2 == 0 else (0, 1.66, 2.66):
            kicks.append(at + step * beat)
            drums.add(kicks[-1], kick(0.3, 120, 50, 0.2), 0.62)
        for step in (1, 3):
            drums.add(at + step * beat + 0.012, snare(0.24, 170, 7 + bar), 0.4, 0.05)
        for step in range(8):
            late = 0.16 * beat if step % 2 else 0
            drums.add(at + step * beat / 2 + late, hat(0.05, 30 + step, 6000), 0.24 + 0.10 * (step % 2 == 0), 0.25)
    tune = [(0, 76), (1.66, 74), (2, 72), (4.66, 71), (6, 74), (8, 72), (9.66, 69), (10.66, 72), (12, 71), (14.66, 67),
            (16, 79), (17.66, 76), (18, 74), (20.66, 71), (22, 74), (24, 77), (25.66, 76), (26.66, 72), (28, 74)]
    for at, note in tune:
        r.add(at * beat, keys(note, 1.8 * beat, 5.5), 0.17, 0.35)
    r.duck(kicks, 0.25, 0.3)
    x = shape(r.room(0.9, 0.22, 1), 45, 6500) + drums.room(0.4, 0.12, 2)
    # A quiet record underneath.
    t = np.arange(r.size) / RATE
    dust = shape(noise(r.size / RATE, 77), 400, 6000) * 0.006
    ticks = np.where(np.random.default_rng(78).uniform(0, 1, r.size) > 0.99988, 0.25, 0.0)
    return x + stereo(dust + shape(ticks, 900, 7000), 0.1) * (1 + 0.3 * np.sin(2 * np.pi * t * 5 / t[-1]))[:, None]


def upbeat():
    beat = 0.5
    r, drums = Ring(48 * beat), Ring(48 * beat)
    chords = [[57, 60, 64], [53, 57, 60], [48, 55, 64], [55, 59, 62]] * 3
    roots = [45, 41, 36, 43] * 3
    kicks = []
    for bar, chord in enumerate(chords):
        at, part = bar * 4 * beat, bar // 4
        for step in range(4):
            kicks.append(at + step * beat)
            drums.add(kicks[-1], kick(0.32, 150, 52), 0.66)
            if step % 2:
                drums.add(at + step * beat, clap(40 + bar), 0.5)
            drums.add(at + (step + 0.5) * beat, hat(0.11, 50 + step), 0.5, 0.2)
        for step in range(16):
            if part:
                drums.add(at + step * beat / 4, shaker(60 + step), 0.24 + 0.10 * (step % 4 == 2), -0.35)
        for step in (0, 0.75, 1.5, 2.5, 3.25):
            for i, note in enumerate(chord):
                r.add(at + step * beat, pluck(note + 12, 0.42, 0.75, 5, 0.985), 0.32, -0.45 + 0.45 * i)
            r.add(at + step * beat, bass(roots[bar], 0.42 * beat * 2, 0.6), 0.32)
        for i, note in enumerate(chord):
            r.add(at, warm(note + 12, 4.2 * beat, 0.05, 0.25, 3, 1800), 0.16)
    hook = [(0, 76), (0.5, 76), (1, 79), (1.75, 76), (2.5, 74), (3, 72), (4, 72), (4.5, 74), (5, 76), (5.75, 72), (6.5, 69),
            (8, 67), (8.5, 72), (9, 76), (9.75, 79), (10.5, 76), (12, 74), (12.5, 76), (13, 74), (13.75, 71), (14.5, 67)]
    for part, level in ((1, 0.27), (2, 0.31)):
        for at, note in hook:
            r.add((part * 16 + at) * beat, bell(note, 0.8, 0.5), level, 0.15)
            if part == 2:
                r.add((part * 16 + at) * beat, bell(note + 12, 0.5, 0.3), 0.09, -0.3)
    r.duck(kicks, 0.45, 0.24)
    return shape(r.room(0.8, 0.2, 3), 35, 12000) + drums.room(0.35, 0.1, 4)


def ambient():
    r = Ring(28)
    chords = [[45, 57, 64, 71, 73], [41, 57, 60, 67, 72], [48, 55, 64, 67, 74], [43, 55, 62, 66, 71]]
    for i, chord in enumerate(chords):
        for n, note in enumerate(chord):
            r.add(i * 7 - 1.5, warm(note, 10.5, 3.0, 4.0, 5, 700 if n else 350, 9), 0.30 if n else 0.38)
        for n, note in enumerate((chord[2], chord[4], chord[3], chord[4] + 12, chord[2] + 12)):
            r.add(i * 7 + 0.6 + n * 1.25 + 0.13 * (n % 2), bell(note + 12, 4.0, 0.25), 0.10 - 0.008 * n, 0.6 * (-1) ** n)
    air = shape(noise(28, 91), 300, 2400) * (0.7 + 0.3 * np.sin(2 * np.pi * 2 * np.arange(r.size) / r.size))
    r.add(0, air, 0.02)
    return shape(r.room(4.5, 0.75, 5, 200, 4000), 40, 7000)


def acoustic():
    beat = 0.6
    r = Ring(48 * beat)
    chords = [[48, 55, 60, 64, 67], [43, 55, 59, 62, 67], [45, 52, 57, 60, 64], [41, 53, 57, 60, 65]] * 3
    order = [0, 2, 3, 4, 3, 2, 3, 2]
    for bar, chord in enumerate(chords):
        at, part = bar * 4 * beat, bar // 4
        for step, string in enumerate(order):
            strong = 1.0 if step in (0, 4) else 0.72
            human = 0.006 * ((step * 7 + bar * 3) % 5 - 2)
            r.add(max(0, at + step * beat / 2 + human), pluck(chord[string], 1.9, 0.45, 100 + step, 0.9975), 0.36 * strong, -0.3 + 0.1 * string)
        r.add(at, bass(chord[0] - (0 if chord[0] < 45 else 12), 1.8 * beat, 0.2), 0.26)
        r.add(at + 2 * beat, bass(chord[0] - (0 if chord[0] < 45 else 12), 1.6 * beat, 0.2), 0.2)
        for step in range(8):
            r.add(at + step * beat / 2, shaker(120 + step), 0.12 + 0.10 * (step % 2), 0.4)
        if part:
            for step in (1, 3):
                r.add(at + step * beat, clap(130 + bar), 0.10, -0.1)
    tune = [(0, 76), (1, 79), (1.5, 76), (2, 74), (3, 72), (4, 74), (5.5, 71), (6, 67), (8, 72), (9, 76), (9.5, 74), (10, 72), (11, 69),
            (12, 72), (13.5, 69), (14, 67)]
    for part in (1, 2):
        for at, note in tune:
            r.add((part * 16 + at) * beat, pluck(note, 1.6, 0.7, 150, 0.998), 0.30, 0.3)
            if part == 2:
                r.add((part * 16 + at) * beat + 0.012, pluck(note - 5 if note in (76, 72) else note - 3, 1.4, 0.6, 151, 0.998), 0.16, -0.35)
    return shape(r.room(1.1, 0.2, 6), 45, 11000)


def cinematic():
    beat = 0.75
    r, drums = Ring(32 * beat), Ring(32 * beat)
    chords = [[38, 50, 57, 62, 65], [34, 50, 58, 62, 65], [41, 48, 57, 60, 65], [36, 48, 55, 60, 64]] * 2
    for bar, chord in enumerate(chords):
        at, part = bar * 4 * beat, bar // 4
        for i, note in enumerate(chord):
            r.add(at - 0.25, warm(note, 4 * beat + 0.9, 0.6, 0.9, 5, 900 + 700 * part, 21), 0.27 if i else 0.36)
        for step in range(16):
            note = chord[[1, 3, 2, 3][step % 4]] + 12
            strong = 1.0 if step % 4 == 0 else 0.6
            r.add(at + step * beat / 4, warm(note, 0.2, 0.012, 0.12, 3, 2400, 25), 0.30 * strong * (0.8 + 0.35 * part), 0.35)
            r.add(at + step * beat / 4, pluck(note, 0.25, 0.4, 170, 0.98), 0.10 * strong, 0.35)
        hits = (0, 1.5, 3) if part else (0,)
        for step in hits:
            drums.add(at + step * beat, kick(0.9, 95, 41, 0.12), 0.85 if step == 0 else 0.55)
            drums.add(at + step * beat, shape(snare(0.5, 85, 33, 9), 60, 900), 0.35)
        if bar % 4 == 3:
            for step in range(6):
                drums.add(at + (2.5 + step * 0.25) * beat, kick(0.5, 130 - 8 * step, 62 - 3 * step, 0.12), 0.22 + 0.07 * step, 0.5 - 0.2 * step)
    tune = [(16, 69, 3), (19, 70, 1), (20, 69, 2), (22, 65, 2), (24, 67, 3), (27, 69, 1), (28, 67, 2), (30, 64, 2)]
    for at, note, length in tune:
        r.add(at * beat, warm(note, length * beat + 0.4, 0.18, 0.4, 5, 2600, 27), 0.55)
        r.add(at * beat, warm(note - 12, length * beat + 0.4, 0.18, 0.4, 5, 1500, 28), 0.3)
    t = seconds(4 * beat)
    r.add(12 * beat, stereo(sweep(noise(4 * beat, 29), 400 * 2 ** (t / t[-1] * 4), 0.7) * (t / t[-1]) ** 3), 0.5)
    return shape(r.room(2.2, 0.4, 7, 150, 5000), 30, 11000) + drums.room(1.6, 0.35, 8, 60, 3000)


def bazaar():
    beat = 0.3125  # Eighths; the cycle has eight.
    r, drums = Ring(80 * beat), Ring(80 * beat)
    root = 50
    for cycle in range(10):
        at = cycle * 8 * beat
        #       dha ge na tin na ke dhin na
        for step, (high, low) in enumerate([("na", 0.35), (None, 0.1), ("na", 0), ("tin", 0), ("na", 0), ("te", 0), ("tin", 0.5), ("na", 0)]):
            if high:
                drums.add(at + step * beat, tabla_high(high, 200 + step), 0.42 if step % 4 == 0 else 0.3, 0.2)
            if low:
                drums.add(at + step * beat, tabla_low(low), 0.75 if step == 0 else 0.55, -0.2)
            if cycle % 2 and step in (1, 3, 5, 7):
                drums.add(at + (step + 0.5) * beat, tabla_high("te", 210 + step), 0.17, 0.25)
            if cycle > 1:
                drums.add(at + step * beat, shaker(220 + step), 0.15 + 0.10 * (step % 2), -0.45)
        if cycle in (4, 9):
            for i in range(8):
                drums.add(at + (6 + i / 4) * beat, tabla_high("te" if i % 2 else "na", 230 + i), 0.16 + 0.03 * i, 0.2)
        for i, note in enumerate((root + 7, root + 12, root + 12, root)):
            r.add(at + i * 2 * beat, pluck(note - 12, 2.4, 0.55, 240 + i, 0.9985), 0.14, -0.5 + 0.25 * i)
    # Sa re ga ma pa dha ni, with a low ni.
    tune = [(0, 12, 2), (2, 14, 1), (3, 16, 3), (6, 14, 1), (7, 12, 1), (8, 10, 2), (10, 9, 2), (12, 7, 4),
            (16, 7, 1), (17, 9, 1), (18, 10, 2), (20, 12, 2), (22, 14, 1), (23, 12, 1), (24, 10, 1), (25, 9, 1), (26, 7, 2), (28, 12, 4),
            (32, 16, 2), (34, 17, 1), (35, 19, 3), (38, 17, 1), (39, 16, 1), (40, 14, 2), (42, 16, 1), (43, 14, 1), (44, 12, 4),
            (48, 10, 1), (49, 12, 1), (50, 14, 2), (52, 16, 1), (53, 14, 1), (54, 12, 1), (55, 10, 1), (56, 9, 2), (58, 10, 1), (59, 9, 1), (60, 7, 4),
            (64, 12, 1), (65, 12, 1), (66, 16, 2), (68, 19, 2), (70, 17, 1), (71, 16, 1), (72, 14, 1), (73, 16, 1), (74, 14, 1), (75, 10, 1), (76, 12, 4)]
    for at, step, length in tune:
        for echo, side in ((0, -0.15), (0.009, 0.25)):
            r.add(at * beat + echo, pluck(root + step + 12, length * beat + 0.5, 0.8, 250, 0.9965), 0.27, side)
    return shape(r.room(1.0, 0.22, 9), 40, 11000) + drums.room(0.6, 0.14, 10)


MUSIC = {"lofi": lofi, "upbeat": upbeat, "ambient": ambient, "acoustic": acoustic, "cinematic": cinematic, "bazaar": bazaar}


# --- Effects -----------------------------------------------------------------------------------

def rush(length, top, low, high, width=0.75, seed=1, pan=(-0.7, 0.7)):
    """Something that flies past. It is loudest at [top], a share of its length."""
    t = seconds(length)
    u = t / length
    near = np.where(u < top, (u / top) ** 2.2, np.exp(-(u - top) / (1 - top) * 4.5) * (1 - u) ** 0.5 / (1 - top) ** 0.5)
    x = sweep(noise(length, seed), low * (high / low) ** near, width) * near
    side = (np.linspace(pan[0], pan[1], len(t)) + 1) * np.pi / 4
    return np.stack([x * np.cos(side), x * np.sin(side)], axis=1)


def in_room(x, length, amount, seed=300, low=250, high=6000):
    """An effect with the end of its echo."""
    x = stereo(x) if x.ndim == 1 else x
    ring = Ring(len(x) / RATE + length * 1.3)
    ring.add(0, x)
    out = ring.room(length, amount, seed, low, high)
    return out * soft(seconds(len(out) / RATE)[:len(out)], 1e-4, release=0.05)[:, None]


def notes(items, length, make):
    ring = Ring(length + 1)
    for at, note, gain in items:
        ring.add(at, make(note), gain)
    return ring.sound[:int(length * RATE)] * soft(seconds(length), 1e-4, release=0.08)[:, None]


def pop():
    t = seconds(0.12)
    return np.sin(phase(320 + 900 * (t / 0.12) ** 0.6)) * soft(t, 0.002, 0.022, 0.02)


def click():
    t = seconds(0.05)
    return (shape(noise(0.05, 3), 1500, 9000) * np.exp(-t * 700) + 0.7 * np.sin(2 * np.pi * 2300 * t) * np.exp(-t * 350)) * soft(t, 0.0004, release=0.01)


def riser():
    t = seconds(2.6)
    u = t / 2.6
    tone = sum(np.sin(phase(f * 2 ** (u * 2.0))) for f in (110, 110.7, 165, 220.9)) / 4
    x = 0.55 * sweep(noise(2.6, 41), 300 * 2 ** (u * 3.8), 0.6) * 2.4 + 0.5 * tone * (0.75 + 0.25 * np.sin(phase(4 + 14 * u ** 2)))
    return x * u ** 1.8 * np.minimum(1, (2.6 - t) / 0.02)


def impact():
    t = seconds(1.2)
    x = np.sin(phase(42 + 110 * np.exp(-t * 26))) * np.exp(-t * 4) + 2.2 * shape(noise(1.2, 43), 200, 3500) * np.exp(-t * 18)
    return in_room(np.tanh(1.8 * x) * soft(t, 0.0008, release=0.2), 1.6, 0.4, 301, 80, 3000)


def shutter():
    t = seconds(0.3)
    x = np.zeros(len(t))
    for at, tone, level in ((0.0, 2600, 0.9), (0.028, 1700, 0.55), (0.105, 2100, 1.0), (0.13, 1300, 0.5)):
        s = np.maximum(0, t - at)
        x += (t >= at) * level * (shape(noise(0.3, int(tone)), 900, 9000) * np.exp(-s * 230) + 0.35 * np.sin(2 * np.pi * tone * s) * np.exp(-s * 190))
    return in_room(x, 0.15, 0.12)


def typewriter():
    ring = Ring(1.9)
    rng = np.random.default_rng(47)
    at = 0.01
    for key in range(9):
        t = seconds(0.09)
        tone = rng.uniform(900, 1500)
        x = shape(noise(0.09, 400 + key), 700, 8000) * np.exp(-t * 150) + 0.4 * np.sin(2 * np.pi * tone * t) * np.exp(-t * 90)
        x += 0.5 * np.where(t > 0.035, shape(noise(0.09, 450 + key), 1500, 9000) * np.exp(-np.maximum(0, t - 0.035) * 260), 0)
        ring.add(at, x * soft(t, 0.0006, release=0.01), rng.uniform(0.7, 1), rng.uniform(-0.3, 0.3))
        at += rng.choice([0.13, 0.15, 0.18, 0.24])
    return ring.room(0.2, 0.1, 302)[:int((at + 0.1) * RATE)]


def cash():
    t = seconds(0.16)
    drawer = shape(noise(0.16, 53), 500, 7000) * (np.exp(-t * 90) + 0.6 * np.where(t > 0.07, np.exp(-np.maximum(0, t - 0.07) * 70), 0))
    ring = Ring(1.8)
    ring.add(0, drawer * soft(t, 0.0008, release=0.03), 0.8)
    for at, note in ((0.15, 88), (0.24, 93)):
        ring.add(at, bell(note, 1.4, 1.6), 0.45)
    coins = np.random.default_rng(54)
    for i in range(7):
        ring.add(0.3 + 0.055 * i + coins.uniform(0, 0.03), bell(coins.integers(98, 106), 0.3, 1.5), 0.10, coins.uniform(-0.6, 0.6))
    return ring.room(0.3, 0.1, 303)[:int(1.55 * RATE)] * soft(seconds(1.55), 1e-4, release=0.3)[:, None]


def wrong():
    t = seconds(0.62)
    x = sum(np.sin(2 * np.pi * n * 117 * t) / n for n in range(1, 16, 2)) + sum(np.sin(2 * np.pi * n * 124 * t) / n for n in range(1, 16, 2))
    gate = soft(t, 0.006, release=0.03) * np.where((t > 0.2) & (t < 0.27), 0, 1)
    gate = np.convolve(gate, np.hanning(481) / np.hanning(481).sum(), "same")
    return shape(x, 90, 2600) * gate


def drum_roll():
    ring = Ring(3.6)
    rng = np.random.default_rng(59)
    at, i = 0.0, 0
    while at < 2.35:
        u = at / 2.35
        ring.add(at, snare(0.16, 190, 500 + i % 9, 26), (0.22 + 0.5 * u ** 1.6) * rng.uniform(0.85, 1.1), 0.12 * (-1) ** i)
        at += 0.043 + rng.uniform(-0.003, 0.003)
        i += 1
    ring.add(2.4, snare(0.35, 180, 61, 11) + 0.7 * np.pad(kick(0.3), (0, int(0.35 * RATE) - int(0.3 * RATE))), 1.3)
    t = seconds(1.0)
    ring.add(2.4, shape(noise(1.0, 62), 3500, 13000) * np.exp(-t * 4.5) * soft(t, 0.001, release=0.2), 0.7)
    return ring.room(0.5, 0.15, 304)[:int(3.4 * RATE)] * soft(seconds(3.4), 1e-4, release=0.2)[:, None]


def scratch():
    """A record pushed and pulled: one sound read forwards and backwards at a changing speed."""
    t = seconds(0.62)
    hand = 0.5 - 0.5 * np.cos(2 * np.pi * np.minimum(1, t / 0.62) ** 0.85 * 2.0)
    place = 0.05 + hand * 0.16
    groove = seconds(0.4)
    voice = sum(np.sin(2 * np.pi * 170 * n * groove) / n ** 0.8 for n in range(1, 22)) * (1 + 0.5 * np.sin(2 * np.pi * 11 * groove))
    voice = shape(voice + 1.5 * shape(noise(0.4, 67), 1200, 5000), 250, 6000)
    x = np.interp(place * RATE, np.arange(len(voice)), voice)
    speed = np.abs(np.gradient(place)) * RATE
    return x * np.minimum(1, speed * 1.2) * soft(t, 0.004, release=0.02)


def bubble():
    ring = Ring(1.4)
    rng = np.random.default_rng(71)
    for i, at in enumerate((0.0, 0.11, 0.2, 0.36, 0.44, 0.6, 0.82)):
        t = seconds(0.1)
        f = rng.uniform(420, 900)
        ring.add(at, np.sin(phase(f * (1 + 0.9 * (t / 0.1) ** 1.5))) * soft(t, 0.006, 0.03, 0.03), rng.uniform(0.55, 1), rng.uniform(-0.5, 0.5))
    return ring.sound[:int(0.98 * RATE)]


def round_noise(length, make):
    """Weather that can be repeated."""
    ring = Ring(length)
    make(ring)
    return ring.sound


def wind(ring):
    t = np.arange(ring.size) / ring.size * 2 * np.pi
    for side, seed in ((-0.8, 73), (0.8, 74)):
        gust = 0.55 + 0.25 * np.sin(2 * t + side) + 0.2 * np.sin(5 * t + 2 * side)
        x = noise(ring.size / RATE, seed)
        low, high = shape(x, 120, 420, 3), shape(x, 420, 1300, 4)
        ring.add(0, low * gust * 1.6 + high * gust ** 2.5 * 1.8, 1, side)


def rain(ring):
    for side, seed in ((-0.9, 75), (0.9, 76)):
        ring.add(0, shape(noise(ring.size / RATE, seed), 500, 4200, 1), 0.10, side)
    rng = np.random.default_rng(79)
    for _ in range(900):
        length = rng.uniform(0.008, 0.03)
        t = seconds(length)
        f = rng.uniform(1200, 5200)
        ring.add(rng.uniform(0, ring.size / RATE), np.sin(phase(f * (1 + 0.3 * t / length))) * soft(t, 0.0015, length / 4, length / 4),
                 rng.uniform(0.02, 0.13) ** 1.2, rng.uniform(-0.9, 0.9))


def heartbeat(ring):
    for beat in range(4):
        for at, f, level in ((0.0, 62, 1.0), (0.27, 74, 0.7)):
            t = seconds(0.3)
            thud = np.sin(phase(f * (1 + 0.7 * np.exp(-t * 45)))) * np.exp(-t * 15) + 0.9 * np.sin(phase(f * 3.6 * (1 + 0.4 * np.exp(-t * 45)))) * np.exp(-t * 24)
            ring.add(beat * 0.9 + at, thud * soft(t, 0.004, release=0.08), level)


def boom():
    t = seconds(2.2)
    x = np.sin(phase(34 + 62 * np.exp(-t * 9))) * np.exp(-t * 1.7)
    x = np.tanh(4 * x + 0.6) + 1.6 * shape(noise(2.2, 83), 60, 900) * np.exp(-t * 5)
    return in_room(x * soft(t, 0.003, release=0.6), 1.4, 0.3, 305, 50, 900)


def tick():
    t = seconds(0.09)
    return (np.sin(2 * np.pi * 1850 * t) * np.exp(-t * 130) + 0.5 * np.sin(2 * np.pi * 3730 * t) * np.exp(-t * 200)
            + 0.5 * shape(noise(0.09, 89), 2500, 9000) * np.exp(-t * 500)) * soft(t, 0.0004, release=0.02)


def sparkle():
    ring = Ring(2.4)
    rng = np.random.default_rng(97)
    for i, note in enumerate((84, 88, 91, 95, 98, 96, 100, 103, 107, 108)):
        ring.add(0.065 * i + rng.uniform(0, 0.012), bell(note, 1.1, 0.8), 0.34 - 0.018 * i, 0.7 * (-1) ** i)
    return ring.room(0.9, 0.3, 306, 1200, 11000)[:int(1.8 * RATE)] * soft(seconds(1.8), 1e-4, release=0.5)[:, None]


# Name, group in the app, sound, and whether it can be repeated.
EFFECTS = [
    ("whoosh_soft", "move", lambda: rush(0.75, 0.5, 250, 1300, 0.8, 21), False),
    ("whoosh_fast", "move", lambda: rush(0.38, 0.42, 500, 3800, 0.8, 22), False),
    ("whoosh_deep", "move", lambda: rush(1.15, 0.55, 90, 700, 0.9, 23), False),
    ("swoosh", "move", lambda: rush(0.5, 0.68, 700, 4600, 0.6, 24, (0.6, -0.6)), False),
    ("riser", "move", riser, False),
    ("impact", "move", impact, False),
    ("boom", "move", boom, False),
    ("pop", "tap", pop, False),
    ("click", "tap", click, False),
    ("tick", "tap", tick, False),
    ("bubble", "tap", bubble, False),
    ("shutter", "tap", shutter, False),
    ("typewriter", "tap", typewriter, False),
    ("ding", "sign", lambda: in_room(bell(88, 1.6, 0.7), 0.5, 0.12), False),
    ("notification", "sign", lambda: notes([(0, 81, 0.8), (0.13, 86, 1)], 1.1, lambda n: bell(n, 0.9, 0.3)), False),
    ("correct", "sign", lambda: notes([(0, 79, 0.8), (0.11, 84, 0.9), (0.22, 88, 1)], 1.2, lambda n: keys(n, 0.9, 6)), False),
    ("wrong", "sign", wrong, False),
    ("cash", "sign", cash, False),
    ("sparkle", "sign", sparkle, False),
    ("drum_roll", "fun", drum_roll, False),
    ("scratch", "fun", scratch, False),
    ("heartbeat", "fun", lambda: round_noise(3.6, heartbeat), True),
    ("wind", "fun", lambda: round_noise(8, wind), True),
    ("rain", "fun", lambda: round_noise(8, rain), True),
]


# --- Files -------------------------------------------------------------------------------------

def bars(x):
    """The sound as a few bars, for the picture on its tile."""
    parts = np.array_split(np.abs(x).max(axis=1), WAVE_BARS)
    levels = np.array([np.sqrt(np.mean(p ** 2)) for p in parts])
    return [round(float(v), 2) for v in levels / levels.max()]


def write(name, x, quality):
    samples = (np.clip(x, -1, 1) * 32767).round().astype("<i2").tobytes()
    subprocess.run(
        ["ffmpeg", "-v", "error", "-y", "-f", "s16le", "-ar", str(RATE), "-ac", "2", "-i", "-", "-map_metadata", "-1", "-fflags", "+bitexact",
         "-flags:a", "+bitexact", "-serial_offset", "1", "-c:a", "libvorbis", "-q:a", str(quality), str(OUT / f"{name}.ogg")],
        input=samples, check=True)


def read(name):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(OUT / f"{name}.ogg"), "-f", "s16le", "-ar", str(RATE), "-ac", "2", "-"],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, "<i2").reshape(-1, 2) / 32768


def make():
    OUT.mkdir(parents=True, exist_ok=True)
    index = []
    for name, compose in MUSIC.items():
        x = master(compose(), -14.0, 0.84, ring=True)
        write(name, x, 3.5)
        index.append({"id": name, "group": "music", "ms": round(len(x) / RATE * 1000), "repeats": True, "wave": bars(x)})
    for name, group, compose, repeats in EFFECTS:
        x = compose()
        x = stereo(x) if x.ndim == 1 else x
        if not repeats:
            # An echo is cut where nobody hears it any more.
            x = x[:np.max(np.nonzero(np.abs(x).max(axis=1) > np.abs(x).max() * 0.003)) + 1]
            x = x * soft(np.arange(len(x)) / RATE, 1e-5, release=min(0.06, len(x) / RATE / 6))[:, None]
        x = master(x[:len(x) // 48 * 48], -15.0 if not repeats else -20.0, 0.84, ring=repeats)
        wave = bars(x)
        # Long enough to be picked up on the timeline, and with room for a decoder that drops the last bit.
        if not repeats:
            x = np.concatenate([x, np.zeros((max(480, int(0.3 * RATE) - len(x)), 2))])
        write(name, x, 3)
        index.append({"id": name, "group": group, "ms": round(len(x) / RATE * 1000), "repeats": repeats, "wave": wave})
    (OUT / "index.json").write_text("[\n" + ",\n".join(json.dumps(i) for i in index) + "\n]\n")


def check():
    problems = []
    index = json.loads((OUT / "index.json").read_text())
    total = sum(f.stat().st_size for f in OUT.iterdir())
    print(f"{'name':14}{'s':>7}{'LUFS':>8}{'phone':>7}{'peak':>7}{'low':>6}{'mid':>6}{'high':>6}{'centre':>8}{'quiet':>7}{'join':>7}")
    for item in index:
        x = read(item["id"])
        peak, loud = np.abs(x).max(), loudness(x)
        power = np.abs(np.fft.rfft(x.mean(axis=1))) ** 2
        f = np.fft.rfftfreq(len(x), 1 / RATE)
        share = [power[(f >= a) & (f < b)].sum() / power.sum() for a, b in ((0, 250), (250, 4000), (4000, 24000))]
        centre = (power * f).sum() / power.sum()
        phone = loudness(shape(x, 220, None, 4))
        frames = np.abs(x[:len(x) // 480 * 480]).max(axis=1).reshape(-1, 480).max(axis=1)
        quiet = float(np.mean(frames < 0.003))
        # A step at the place where the end meets the start, against the usual steps around it.
        near = np.abs(np.diff(np.concatenate([x[-2400:], x[:2400]]), axis=0)).max(axis=1)
        join = near[min(2400, len(x)) - 1] / max(np.percentile(near, 99), 1e-4)
        print(f"{item['id']:14}{len(x) / RATE:7.2f}{loud:8.1f}{phone:7.1f}{peak:7.2f}{share[0]:6.0%}{share[1]:6.0%}{share[2]:6.0%}{centre:8.0f}{quiet:7.0%}{join:7.2f}")

        def expect(ok, what):
            if not ok:
                problems.append(f"{item['id']}: {what}")
        expect(abs(len(x) - item["ms"] * 48) <= (0 if item["repeats"] else 1024), "its length is not the one in the index")
        expect(phone > loud - 14, "too deep to be heard on a phone")
        expect(0.2 < peak < 0.99, "peak")
        expect(abs(x.mean()) < 0.005, "not centred on zero")
        if item["group"] == "music":
            expect(20 <= item["ms"] / 1000 <= 30, "length")
            expect(abs(loud + 14) < 0.7, "loudness")
            expect(quiet < 0.02, "silence")
        else:
            expect(-24 < loud < -11, "loudness")
            expect(frames[:4].max() > 0.003 or item["group"] == "move", "starts late")
            expect(np.abs(x[-1]).max() < 0.02 or item["repeats"], "ends with a click")
        if item["repeats"]:
            expect(join < 1.6, "a click where it repeats")
    print(f"{len(index)} sounds, {total / 1e6:.2f} MB")
    if total > 5_000_000:
        problems.append("more than 5 MB")
    print("\n".join(problems) or "all good")
    return not problems


if __name__ == "__main__":
    if "--check" not in sys.argv:
        make()
    sys.exit(0 if check() else 1)
