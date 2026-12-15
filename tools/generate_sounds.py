#!/usr/bin/env python3
"""
Synthétise les sons du jeu (aucun fichier externe, donc aucune licence à gérer).

Usage :
    python3 tools/generate_sounds.py

Écrit des WAV mono 16 bits, 22 050 Hz, dans app/src/main/res/raw/. Le tirage du bruit est
déterministe : relancer le script redonne exactement les mêmes fichiers.
"""
import math
import random
import struct
import wave
from pathlib import Path

RATE = 22050
OUT = Path(__file__).resolve().parent.parent / "app/src/main/res/raw"
rng = random.Random(7)


def silence(seconds):
    return [0.0] * int(RATE * seconds)


def mix(*tracks):
    n = max(len(t) for t in tracks)
    return [sum(t[i] for t in tracks if i < len(t)) for i in range(n)]


def delayed(track, seconds):
    return silence(seconds) + track


def tone(freq, seconds, decay, partials=((1, 1.0),), attack=0.004):
    """Son de cloche ou de bois : somme de partiels qui s'éteignent exponentiellement."""
    out = []
    for i in range(int(RATE * seconds)):
        t = i / RATE
        env = min(1.0, t / attack) * math.exp(-t / decay)
        out.append(env * sum(a * math.sin(2 * math.pi * freq * m * t) for m, a in partials))
    return out


def click(seconds, brightness, decay):
    """Impact bref : bruit filtré (passe-bas à un pôle) qui s'éteint très vite."""
    out, last = [], 0.0
    for i in range(int(RATE * seconds)):
        t = i / RATE
        last += brightness * (rng.uniform(-1, 1) - last)
        out.append(last * math.exp(-t / decay))
    return out


def wood(freq, seconds=0.09, level=1.0):
    """Choc de deux tuiles : impact + résonance courte du bois."""
    body = tone(freq, seconds, 0.018, ((1, 0.6), (2.76, 0.3), (5.4, 0.1)), attack=0.001)
    return [level * x for x in mix(click(seconds, 0.55, 0.006), body)]


def normalize(track, peak=0.8):
    m = max(abs(x) for x in track) or 1.0
    return [x * peak / m for x in track]


def fade_out(track, seconds=0.02):
    n = int(RATE * seconds)
    for i in range(min(n, len(track))):
        track[-1 - i] *= i / n
    return track


def save(name, track, peak=0.8):
    track = fade_out(normalize(track, peak))
    OUT.mkdir(parents=True, exist_ok=True)
    with wave.open(str(OUT / f"{name}.wav"), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, x)) * 32767)) for x in track))


BELL = ((1, 1.0), (2.0, 0.35), (3.01, 0.18), (4.2, 0.08))
PENTATONIC = [523.25, 587.33, 659.25, 783.99, 880.00, 1046.50]  # do ré mi sol la do

# Sélection d'une tuile : petit clic de bois clair.
save("son_selection", wood(1650, 0.07), peak=0.55)
# Paire retirée : deux tuiles qui s'entrechoquent.
save("son_paire", mix(wood(1250, 0.12), delayed(wood(1500, 0.1, 0.8), 0.045)), peak=0.75)
# Tuile posée dans la barre (mode triple).
save("son_barre", wood(980, 0.08), peak=0.6)
# Trois tuiles identiques : petit carillon montant.
save("son_triple", mix(
    tone(PENTATONIC[2] * 2, 0.45, 0.12, BELL),
    delayed(tone(PENTATONIC[3] * 2, 0.4, 0.12, BELL), 0.06),
    delayed(tone(PENTATONIC[5] * 2, 0.5, 0.16, BELL), 0.12),
), peak=0.6)
# Tuile bloquée : choc sourd et grave.
save("son_bloquee", mix(click(0.1, 0.12, 0.012), tone(180, 0.1, 0.02, ((1, 1.0), (1.5, 0.3)))), peak=0.6)
# Remélange : cascade de petits chocs.
save("son_melange", mix(*[
    delayed(wood(rng.uniform(900, 1800), 0.06, rng.uniform(0.3, 0.8)), 0.03 * k + rng.uniform(0, 0.015))
    for k in range(14)
]), peak=0.6)
# Indice : clochette douce.
save("son_indice", tone(1318.5, 0.5, 0.15, BELL), peak=0.45)
# Annuler : clic grave.
save("son_annuler", wood(700, 0.08), peak=0.5)
# Victoire : arpège pentatonique puis accord tenu.
arp = [delayed(tone(f, 0.7, 0.25, BELL), 0.09 * k) for k, f in enumerate(PENTATONIC)]
chord = [delayed(tone(f, 1.4, 0.45, BELL), 0.6) for f in (PENTATONIC[0], PENTATONIC[2], PENTATONIC[3])]
save("son_victoire", mix(*arp, *chord), peak=0.7)
# Défaite : deux notes graves descendantes.
save("son_defaite", mix(tone(392.0, 0.6, 0.2, BELL), delayed(tone(293.66, 0.9, 0.3, BELL), 0.25)), peak=0.55)

print("Sons écrits dans", OUT.relative_to(Path(__file__).resolve().parent.parent))
