#!/usr/bin/env python3
"""
Génère les plateaux de l'appli dans app/src/main/assets/layouts/.

Usage :
    python3 tools/generate_layouts.py [--planche fichier.png]

Chaque plateau part d'une forme (losange, cœur, pagode…) posée sur une grille de tuiles,
éventuellement en quinconce, puis empilée couche par couche selon un schéma :
    retrait   : une tuile reste si elle est entourée (pyramide classique) ;
    décalé    : une tuile se pose à cheval sur quatre tuiles (décalage d'une demi-tuile) ;
    tours     : quelques piles de tuiles sur les bords ou au centre.
Le nombre de tuiles est ramené à un multiple de 6 en retirant des tuiles du sommet, par paires
symétriques. Un plateau est gardé seulement s'il est jouable dans les deux modes (simulation du
« jeu à vide » du moteur) et s'il tient en portrait.

Les fichiers générés commencent par « # Généré » : ils sont remplacés à chaque exécution.
Les autres fichiers (dessinés à la main, comme pagode.txt) ne sont jamais touchés.
Le tirage est déterministe : relancer le script redonne les mêmes plateaux.
"""
import math
import random
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT_DIR = ROOT / "app/src/main/assets/layouts"
HEADER = "# Généré par tools/generate_layouts.py — ne pas modifier (relancer le script)"

MIN_TILES, MAX_TILES = 36, 144
MAX_WIDTH = 18          # demi-cases : 9 tuiles de large au plus
TILE_W, TILE_H = 100, 130


# --- Formes : u, v dans [-1, 1] (centre de la case), vrai si la case est dans la forme ---

def heart(u, v):
    x, y = u * 1.25, -v * 1.25 + 0.3
    return (x * x + y * y - 1) ** 3 - x * x * y ** 3 <= 0


def arrow(u, v):
    return (v < 0.05 and abs(u) <= (v + 1) * 0.95) or (v >= 0.05 and abs(u) <= 0.3)


def tree(u, v):
    if v > 0.7:
        return abs(u) <= 0.2
    t = (v + 1) / 1.7 * 2  # deux étages de triangles
    return abs(u) <= ((t % 1.0) * 0.6 + 0.25 + 0.25 * (t >= 1))


def lantern(u, v):
    return (u * u + (v * 1.25) ** 2 <= 1.0) or (abs(v) > 0.82 and abs(u) <= 0.35)


def bridge(u, v):
    return v > -0.45 and not (u * u + ((v - 1.05) * 1.1) ** 2 < 0.42)


def temple(u, v):
    return (v > -0.2 and abs(u) <= 0.8) or (v <= -0.2 and abs(u) <= (v + 1.05) * 1.15)


def crown(u, v):
    spikes = v < -0.3 and abs(abs(u) - 0.0) % 0.66 < 0.34
    return v >= -0.3 or (v < -0.3 and (abs(u) < 0.2 or abs(abs(u) - 0.75) < 0.2))


def crescent(u, v):
    return u * u + v * v <= 1.0 and (u - 0.45) ** 2 + v * v > 0.55


def wave(u, v):
    return abs(u - 0.5 * math.sin(v * math.pi)) <= 0.42


def butterfly(u, v):
    return abs(v) <= abs(u) * 1.1 + 0.18 and abs(u) <= 1.0


def ring(u, v):
    return not (abs(u) < 0.42 and abs(v) < 0.5)


def double_diamond(u, v):
    w = (v + 1) % 1.0 * 2 - 1
    return abs(u) + abs(w) <= 1.05


def star(u, v):
    r = math.hypot(u, v * 0.9)
    a = math.atan2(v, u)
    return r <= 0.62 + 0.38 * abs(math.cos(2.5 * a))


SHAPES = {
    # id : (fonction, noms possibles)
    "rectangle": (lambda u, v: True, ["Terrasse", "Grand Palais", "Muraille", "Cour carrée", "Esplanade", "Rizière", "Palais d'été"]),
    "losange": (lambda u, v: abs(u) + abs(v) <= 1.05, ["Losange de jade", "Cerf-volant", "Diamant", "Écaille", "Tuile d'or", "Sceau impérial"]),
    "ovale": (lambda u, v: u * u + v * v <= 1.05, ["Lune pleine", "Perle", "Œuf de dragon", "Miroir de bronze", "Galet", "Gong"]),
    "croix": (lambda u, v: abs(u) <= 0.36 or abs(v) <= 0.24, ["Carrefour", "Croisée des vents", "Quatre chemins", "Rose des vents", "Boussole", "Quatre mers"]),
    "sautoir": (lambda u, v: abs(abs(u) - abs(v)) <= 0.34, ["Baguettes croisées", "Sabres croisés", "Éventail double", "Ciseaux", "Moulin", "Libellule croisée"]),
    "sablier": (lambda u, v: abs(u) <= abs(v) + 0.22, ["Sablier", "Tambour", "Clepsydre", "Diabolo", "Taille de guêpe", "Toupie"]),
    "coeur": (heart, ["Cœur de lotus", "Cœur de jade", "Pivoine", "Cœur de dragon", "Pétale", "Cœur d'or"]),
    "fleche": (arrow, ["Flèche", "Pointe de lance", "Pinceau", "Hallebarde", "Fusée", "Plume"]),
    "montagne": (lambda u, v: abs(u) <= (v + 1) / 2 * 1.08, ["Mont Tai", "Montagne jaune", "Pic du Hua", "Volcan", "Mont Emei", "Kunlun"]),
    "entonnoir": (lambda u, v: abs(u) <= (1 - v) / 2 * 1.08, ["Bol de riz", "Cascade", "Coupe de thé", "Entonnoir", "Gorge", "Bassin"]),
    "cadre": (ring, ["Cour intérieure", "Rempart", "Puits", "Jardin clos", "Siheyuan", "Cloître"]),
    "h": (lambda u, v: abs(u) >= 0.45 or abs(v) <= 0.22, ["Portique", "Échelle", "Double tour", "Porte du ciel", "Paifang", "Torii"]),
    "papillon": (butterfly, ["Papillon", "Phalène", "Libellule", "Papillon de soie", "Nœud papillon", "Ailes"]),
    "sapin": (tree, ["Pin noir", "Cyprès", "Bonsaï", "Pin du Huangshan", "Cèdre", "Sapin de neige"]),
    "lanterne": (lantern, ["Lanterne", "Lampion", "Lanterne rouge", "Lanterne de soie", "Fête des lanternes", "Veilleuse"]),
    "pont": (bridge, ["Pont de jade", "Pont de la lune", "Arche", "Pont des pies", "Aqueduc", "Pont de pierre"]),
    "temple": (temple, ["Temple", "Pavillon", "Sanctuaire", "Cité interdite", "Temple du ciel", "Monastère"]),
    "couronne": (crown, ["Couronne", "Trident", "Chandelier", "Diadème", "Fourche", "Sceptre"]),
    "croissant": (crescent, ["Croissant de lune", "Faucille", "Lune nouvelle", "Sourire", "Arc", "Corne"]),
    "vague": (wave, ["Vague", "Dragon d'eau", "Rivière Jaune", "Serpent", "Yangzi", "Ruban de soie"]),
    "double_losange": (double_diamond, ["Double losange", "Nœud chinois", "Gourde", "Calebasse", "Chapelet", "Pagode double"]),
    "etoile": (star, ["Étoile", "Fleur de prunier", "Chrysanthème", "Étoile polaire", "Feu d'artifice", "Flocon"]),
    "diagonale": (lambda u, v: abs(u + v * 0.8) <= 0.5, ["Escalier", "Pente", "Rampe du dragon", "Glissade", "Talus", "Cascade oblique"]),
}


# --- Construction d'un plateau en demi-cases ---

def base_layer(shape, cols, rows, stagger):
    fn = SHAPES[shape][0]
    tiles = set()
    for r in range(rows):
        for c in range(cols):
            u = (c + 0.5) / cols * 2 - 1
            v = (r + 0.5) / rows * 2 - 1
            if fn(u, v):
                shift = 1 if (stagger and r % 2 == 1) else 0
                tiles.add((2 * c + shift, 2 * r))
    return tiles


def op_inset(layer):
    """Tuiles entourées : voisines à gauche et à droite, et une tuile au-dessus et au-dessous."""
    out = set()
    for x, y in layer:
        if (x - 2, y) in layer and (x + 2, y) in layer:
            up = any((x + d, y - 2) in layer for d in (-1, 0, 1))
            down = any((x + d, y + 2) in layer for d in (-1, 0, 1))
            if up and down:
                out.add((x, y))
    return out


def op_center(layer):
    """Tuiles à cheval sur quatre tuiles (décalées d'une demi-tuile)."""
    out = set()
    for x, y in layer:
        if {(x + 2, y), (x, y + 2), (x + 2, y + 2)} <= layer:
            out.add((x + 1, y + 1))
    return out


def op_towers(layer, height):
    """Piles sur les tuiles d'angle et au centre de la couche."""
    if not layer:
        return []
    xs = [x for x, _ in layer]
    ys = [y for _, y in layer]
    cx, cy = (min(xs) + max(xs)) / 2, (min(ys) + max(ys)) / 2
    corners = set()
    for sx in (-1, 1):
        for sy in (-1, 1):
            corners.add(max(layer, key=lambda p: sx * (p[0] - cx) + sy * (p[1] - cy) * 0.7))
    corners.add(min(layer, key=lambda p: (p[0] - cx) ** 2 + (p[1] - cy) ** 2))
    return [set(corners) for _ in range(height)]


def build(shape, cols, rows, stagger, scheme):
    layers = [base_layer(shape, cols, rows, stagger)]
    if scheme == "plat":
        pass
    elif scheme.startswith("tours"):
        layers += op_towers(layers[0], int(scheme[-1]))
    else:
        ops = {"r": op_inset, "d": op_center}
        for step in scheme:
            nxt = ops[step](layers[-1])
            if not nxt:
                break
            layers.append(nxt)
    return [l for l in layers if l]


def to_positions(layers):
    return [(x, y, z) for z, layer in enumerate(layers) for x, y in sorted(layer)]


def symmetric_trim(layers):
    """Ramène le total à un multiple de 6 en retirant des tuiles du sommet, symétriquement."""
    total = sum(len(l) for l in layers)
    excess = total % 6
    if excess == 0:
        return layers
    for z in range(len(layers) - 1, -1, -1):
        layer = layers[z]
        above = layers[z + 1] if z + 1 < len(layers) else set()
        # Seules les tuiles non recouvertes peuvent partir.
        free = [p for p in layer if not any(abs(p[0] - q[0]) < 2 and abs(p[1] - q[1]) < 2 for q in above)]
        xs = [x for x, _ in layer]
        axis = min(xs) + max(xs)  # x + x' == axis pour deux tuiles symétriques
        singles = [p for p in free if 2 * p[0] == axis]
        pairs = []
        seen = set()
        for p in free:
            q = (axis - p[0], p[1])
            if p != q and q in free and q not in seen:
                pairs.append((p, q))
                seen.add(p)
        # Priorité aux tuiles extrêmes (haut et bas de la couche), pour garder la silhouette.
        ys = [y for _, y in layer]
        mid = (min(ys) + max(ys)) / 2
        pairs.sort(key=lambda pq: -abs(pq[0][1] - mid))
        singles.sort(key=lambda p: -abs(p[1] - mid))
        for n_pairs in range(excess // 2, -1, -1):
            n_single = excess - 2 * n_pairs
            if n_pairs <= len(pairs) and n_single <= len(singles) and n_single <= 1:
                remove = {p for pq in pairs[:n_pairs] for p in pq} | set(singles[:n_single])
                new = [set(l) for l in layers]
                new[z] -= remove
                return [l for l in new if l]
    return None


# --- Vérifications (mêmes règles que le moteur) ---

class Topology:
    def __init__(self, positions):
        self.positions = positions
        n = len(positions)
        self.above = [[] for _ in range(n)]
        self.left = [[] for _ in range(n)]
        self.right = [[] for _ in range(n)]
        for i, (ax, ay, az) in enumerate(positions):
            for j, (bx, by, bz) in enumerate(positions):
                if i == j:
                    continue
                if bz > az and abs(ax - bx) < 2 and abs(ay - by) < 2:
                    self.above[i].append(j)
                elif bz == az and abs(by - ay) < 2 and bx == ax - 2:
                    self.left[i].append(j)
                elif bz == az and abs(by - ay) < 2 and bx == ax + 2:
                    self.right[i].append(j)

    def free(self, i, present):
        if not present[i] or any(present[j] for j in self.above[i]):
            return False
        return not any(present[j] for j in self.left[i]) or not any(present[j] for j in self.right[i])

    def plan_ok(self, k, rng):
        """Un « jeu à vide » : retire des groupes de k tuiles libres, comme Dealer.plan."""
        n = len(self.positions)
        present = [True] * n
        for _ in range(n // k):
            free = [i for i in range(n) if self.free(i, present)]
            if len(free) < k:
                return False
            for _ in range(k):
                weights = [1 + 2 * self.positions[i][2] for i in free]
                i = rng.choices(free, weights)[0]
                free.remove(i)
                present[i] = False
        return True


def playable(positions):
    topo = Topology(positions)
    rng = random.Random(1)
    for k in (2, 3):
        successes = sum(topo.plan_ok(k, rng) for _ in range(12))
        if successes < 4:  # le moteur fait jusqu'à 500 essais : 1 sur 3 est très confortable
            return False
    return True


def supported(layers):
    """Chaque tuile d'une couche repose entièrement sur la couche du dessous."""
    for z in range(1, len(layers)):
        below = layers[z - 1]
        for x, y in layers[z]:
            for hx in (x, x + 1):
                for hy in (y, y + 1):
                    if not any(bx <= hx <= bx + 1 and by <= hy <= by + 1 for bx, by in below):
                        return False
    return True


_playable = {}


def playable_cached(item):
    key = tuple(item[3])
    if key not in _playable:
        _playable[key] = playable(item[3])
    return _playable[key]


def normalize(positions):
    mx = min(p[0] for p in positions)
    my = min(p[1] for p in positions)
    return sorted((x - mx, y - my, z) for x, y, z in positions)


def proportions_ok(positions):
    w = max(p[0] for p in positions) + 2
    h = max(p[1] for p in positions) + 2
    if w > MAX_WIDTH:
        return False
    ratio = (h * TILE_H) / (w * TILE_W)
    return 0.95 <= ratio <= 2.4


def render_text(name, positions):
    w = max(p[0] for p in positions) + 2
    h = max(p[1] for p in positions) + 2
    zs = max(p[2] for p in positions) + 1
    lines = [HEADER, f"nom: {name}"]
    for z in range(zs):
        grid = [["."] * w for _ in range(h)]
        for x, y, pz in positions:
            if pz == z:
                grid[y][x] = "X"
        lines.append("couche")
        lines += ["".join(row) for row in grid]
    return "\n".join(lines) + "\n"


# --- Choix des plateaux ---

SCHEMES = ["plat", "r", "rr", "rrr", "rrrr", "d", "dd", "ddd", "dddd", "rd", "rdd", "dr", "rdr", "tours2", "tours3"]


def candidates():
    for shape in SHAPES:
        for cols in range(4, 10):
            for rows in range(cols, 17):
                for stagger in (False, True):
                    for scheme in SCHEMES:
                        if stagger and "d" in scheme:
                            continue  # le décalage ne tombe pas juste sur une base en quinconce
                        yield shape, cols, rows, stagger, scheme


def main():
    sheet = None
    if "--planche" in sys.argv:
        sheet = Path(sys.argv[sys.argv.index("--planche") + 1])

    by_shape = {}
    seen = set()
    for shape, cols, rows, stagger, scheme in candidates():
        layers = build(shape, cols, rows, stagger, scheme)
        if not layers or not supported(layers):
            continue
        layers = symmetric_trim(layers)
        if not layers:
            continue
        positions = normalize(to_positions(layers))
        if not MIN_TILES <= len(positions) <= MAX_TILES or not proportions_ok(positions):
            continue
        key = tuple(positions)
        if key in seen:
            continue
        seen.add(key)
        by_shape.setdefault(shape, []).append((len(positions), len(layers), scheme, positions))

    # Par forme : des variantes réparties sur toute la gamme de tailles, en évitant les doublons
    # de taille et de nombre de couches.
    targets = [40, 64, 88, 108, 126, 144]
    chosen = []
    for shape, items in by_shape.items():
        names = SHAPES[shape][1]
        items.sort(key=lambda t: (t[0], t[1]))
        picked = []
        for target in targets:
            pool = [t for t in items if t not in picked and playable_cached(t)
                    and all(abs(t[0] - p[0]) > 6 or t[1] != p[1] for p in picked)]
            if not pool:
                continue
            # Proche de la taille visée ; les piles isolées (« tours ») en dernier recours.
            picked.append(min(pool, key=lambda t: (t[2].startswith("tours"), abs(t[0] - target) // 7, -t[1])))
        picked.sort(key=lambda t: t[0])
        for i, (count, nz, scheme, positions) in enumerate(picked[:len(names)]):
            chosen.append((f"{shape.replace('_', '-')}-{i + 1}", names[i], positions))

    for f in OUT_DIR.glob("*.txt"):
        if f.read_text(encoding="utf-8").startswith("# Généré"):
            f.unlink()
    for layout_id, name, positions in chosen:
        (OUT_DIR / f"{layout_id}.txt").write_text(render_text(name, positions), encoding="utf-8")

    sizes = [len(p) for _, _, p in chosen]
    small = sum(1 for s in sizes if s <= 72)
    large = sum(1 for s in sizes if s > 120)
    print(f"{len(chosen)} plateaux générés : {small} petits, {len(sizes) - small - large} moyens, {large} grands")
    if sheet:
        draw_sheet(chosen, sheet)


def draw_sheet(chosen, path):
    from PIL import Image, ImageDraw
    cell_w, cell_h, cols = 200, 260, 10
    rows = (len(chosen) + cols - 1) // cols
    img = Image.new("RGB", (cols * cell_w, rows * cell_h), (10, 17, 39))
    d = ImageDraw.Draw(img)
    for n, (layout_id, name, positions) in enumerate(chosen):
        ox, oy = (n % cols) * cell_w, (n // cols) * cell_h
        w = max(p[0] for p in positions) + 2
        h = max(p[1] for p in positions) + 2
        zmax = max(p[2] for p in positions) or 1
        s = min((cell_w - 20) / (w * 50 + 40), (cell_h - 50) / (h * 65 + 40))
        for x, y, z in sorted(positions, key=lambda p: (p[2], p[0] + p[1], p[0])):
            left = ox + 10 + (x * 50 - z * 10 + 30) * s
            top = oy + 10 + (y * 65 - z * 10 + 30) * s
            shade = int(120 + 135 * z / zmax)
            d.rectangle([left, top, left + 100 * s, top + 130 * s], fill=(shade, shade, int(shade * 0.85)),
                        outline=(20, 40, 50))
        d.text((ox + 6, oy + cell_h - 34), f"{name}", fill=(242, 201, 76))
        d.text((ox + 6, oy + cell_h - 18), f"{len(positions)} tuiles", fill=(230, 230, 230))
    img.save(path)


if __name__ == "__main__":
    main()
