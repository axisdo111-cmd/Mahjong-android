#!/usr/bin/env python3
"""
Importe un thème de tuiles dans l'appli.

Usage :
    python3 tools/import_theme.py <dossier_source> <id_du_theme> "<Nom affiché>" [--photo] [--perso]

Exemple :
    python3 tools/import_theme.py Docs/ThèmeFairy fairy "Fées"

Versions : par défaut le thème va dans app/src/main/assets/themes/ (versions play et perso).
Avec --perso, il va dans app/src/perso/assets/themes/ (version perso seulement, jamais sur le
Play Store, comme Ninja). Un thème déjà présent dans perso y reste lors d'un réimport.

Le dossier source contient 42 images (jpeg, png, webp). Le nom commence par la famille, suivie
d'un numéro ou d'un mot-clé ; ce qui est entre les deux est libre (CercleNinja3, BambouSamourai7…) :
    Cercle 1..9 · Bambou 1..9 · Caractère 1..9
    Vent : Est, Sud, Ouest, Nord                  (VentEst, VentdelEst…)
    Dragon : Rouge/Feu, Vert/Bois, Blanc/Air
    Fleur : 1..4 ou Prunier, Orchidée, Chrysanthème, Bambou
    Saison : 1..4 ou Printemps, Été, Automne, Hiver
Les noms anglais marchent aussi (dots_1, bamboo_1, characters_1, wind_east, dragon_red,
flower_1, season_1…). Majuscules, accents, tirets et espaces sont ignorés.

Thème simplifié à 36 dessins : une seule image « Fleur » et une seule « Saison » suffisent,
elles servent alors pour les 4 fleurs / les 4 saisons.

Chaque image est recadrée au format de la face (100 × 130, soit 10:13), réduite à 360 × 468 px et enregistrée
en WebP dans app/src/main/assets/themes/<id>/. Le fichier theme.json (nom, style, pastille,
couleurs, cadrage) est créé s'il n'existe pas ; sinon seul le nom est mis à jour.

Cadrage : les images carrées ou en portrait sont recadrées au centre. Pour les images en paysage,
le script cherche la zone la plus sombre et détaillée (le sujet). Pour corriger une image, ajouter
dans theme.json : "cadrage": {"dots_9": 0.7}  (0 = bord gauche, 0.5 = centre, 1 = bord droit),
puis relancer le script.

Photos de tuiles en relief (--photo, mémorisé dans theme.json : "redressement": true) : le script
repère la face ivoire de la tuile, en trouve les 4 coins et redresse la perspective pour obtenir la
face vue de dessus. Il repère ensuite le cadre gravé et recadre autour avec une marge
"marge_cadre" (0.035 par défaut) : toutes les faces sont ainsi centrées de la même façon ; marge
propre à une tuile : "marges": {"season_4": 0.0}. Sans
cadre net, il retire simplement une marge "rognage" (0.03) sur chaque bord. Si la détection échoue (fond clair…), donner les coins dans l'image source :
"coins": {"dragon_white": [[x, y], [x, y], [x, y], [x, y]]}  (haut-gauche, haut-droit, bas-droit,
bas-gauche, en pixels), puis relancer le script.

Nécessite Pillow (python3-pil).
"""
import json
import math
import sys
import unicodedata
from pathlib import Path

from PIL import Image, ImageChops, ImageFilter, ImageOps

# Format de la face dessinée par l'appli (TileSize.WIDTH × HEIGHT = 100 × 130), que l'image couvre entièrement.
# Format conseillé pour les sources : 10:13 en portrait (ex. 1800 × 2340) ; une image 3:4 convient aussi
# (environ 1 % rogné en haut et en bas). Garder chiffres et idéogrammes à ~8 % des bords (coins arrondis).
OUT_W, OUT_H = 360, 468
DETECT_W = 720  # largeur de travail pour repérer le cadre gravé
ROOT = Path(__file__).resolve().parent.parent
THEMES_DIR = ROOT / "app/src/main/assets/themes"
PERSO_THEMES_DIR = ROOT / "app/src/perso/assets/themes"

# Familles : préfixes acceptés (normalisés) -> famille standard. Les fleurs passent avant les
# bambous (« FleurBambou » est une fleur).
FAMILIES = [
    (("fleur", "flower"), "flower"),
    (("saison", "season"), "season"),
    (("cercle", "dots", "dot"), "dots"),
    (("bambou", "bamboo"), "bamboo"),
    (("caractere", "characters", "character"), "characters"),
    (("vent", "wind"), "wind"),
    (("dragon",), "dragon"),
]
# Mots-clés -> suffixe standard (« ouest » avant « est », qui en est la fin).
KEYWORDS = {
    "wind": [("ouest", "west"), ("west", "west"), ("est", "east"), ("east", "east"),
             ("sud", "south"), ("south", "south"), ("nord", "north"), ("north", "north")],
    "dragon": [("rouge", "red"), ("feu", "red"), ("red", "red"), ("vert", "green"), ("bois", "green"),
               ("green", "green"), ("blanc", "white"), ("air", "white"), ("white", "white")],
    "flower": [("prunier", "1"), ("orchidee", "2"), ("chrysantheme", "3"), ("chrisantheme", "3"),
               ("bambou", "4"), ("bamboo", "4")],
    "season": [("printemps", "1"), ("ete", "2"), ("automne", "3"), ("hiver", "4")],
}
COUNTS = {"dots": 9, "bamboo": 9, "characters": 9, "flower": 4, "season": 4}
STANDARD_NAMES = (
    [f"{family}_{n}" for family in ("dots", "bamboo", "characters") for n in range(1, 10)]
    + [f"wind_{w}" for w in ("east", "south", "west", "north")]
    + [f"dragon_{d}" for d in ("red", "green", "white")]
    + [f"flower_{n}" for n in range(1, 5)] + [f"season_{n}" for n in range(1, 5)]
)


def classify(name: str) -> str | None:
    """Nom standard d'une image (« cercleninja3 » -> « dots_3 »), « flower_* » / « season_* »
    pour une image de fleur ou de saison sans numéro, ou None si le nom n'est pas reconnu."""
    for prefixes, family in FAMILIES:
        prefix = next((p for p in prefixes if name.startswith(p)), None)
        if prefix is None:
            continue
        rest = name[len(prefix):]
        digits = "".join(c for c in rest if c.isdigit())
        if family in COUNTS and digits and 1 <= int(digits[-1]) <= COUNTS[family]:
            return f"{family}_{digits[-1]}"
        for word, suffix in KEYWORDS.get(family, []):
            if rest.endswith(word):
                return f"{family}_{suffix}"
        return f"{family}_*" if family in ("flower", "season") else None
    return None


def normalize(name: str) -> str:
    text = unicodedata.normalize("NFD", Path(name).stem)
    return "".join(c for c in text if c.isalnum() and not unicodedata.combining(c)).lower()


def subject_position(image: Image.Image) -> float:
    """Position horizontale (0 à 1) de la fenêtre la plus sombre et détaillée, pour une image en paysage."""
    small = image.convert("L").resize((300, max(1, 300 * image.height // image.width)))
    edges = small.filter(ImageFilter.FIND_EDGES).filter(ImageFilter.BoxBlur(3))
    score = ImageChops.multiply(edges, ImageOps.invert(small)).load()
    w, h = small.size
    window = min(w, int(h * OUT_W / OUT_H))
    columns = [sum(score[x, y] for y in range(h)) for x in range(w)]
    if window >= w:
        return 0.5
    best = max(range(w - window + 1), key=lambda x: sum(columns[x:x + window]))
    return best / (w - window)


def crop_position(image: Image.Image, manual: float | None) -> float:
    if manual is not None:
        return min(max(float(manual), 0.0), 1.0)
    if image.width / image.height > 1.2:
        return subject_position(image)
    return 0.5


# --- Redressement des photos de tuiles ---

def ivory_mask(image: Image.Image) -> Image.Image:
    """Pixels clairs, peu saturés et chauds (la face ivoire), nettoyés des petits points."""
    r, g, b = image.split()
    high = ImageChops.lighter(r, ImageChops.lighter(g, b))
    low = ImageChops.darker(r, ImageChops.darker(g, b))
    bright = high.point(lambda v: 255 if v > 150 else 0)
    pale = ImageChops.subtract(high, low).point(lambda v: 255 if v < 70 else 0)
    warm = ImageChops.subtract(b, r).point(lambda v: 255 if v < 8 else 0)
    mask = ImageChops.multiply(ImageChops.multiply(bright, pale), warm)
    return mask.filter(ImageFilter.MinFilter(5)).filter(ImageFilter.MaxFilter(5))


def convex_hull(points):
    points = sorted(set(points))
    def cross(o, a, b):
        return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0])
    lower, upper = [], []
    for p in points:
        while len(lower) >= 2 and cross(lower[-2], lower[-1], p) <= 0:
            lower.pop()
        lower.append(p)
    for p in reversed(points):
        while len(upper) >= 2 and cross(upper[-2], upper[-1], p) <= 0:
            upper.pop()
        upper.append(p)
    return lower[:-1] + upper[:-1]


def simplify(points, epsilon):
    """Douglas-Peucker sur une ligne ouverte."""
    if len(points) < 3:
        return points
    (x1, y1), (x2, y2) = points[0], points[-1]
    length = math.hypot(x2 - x1, y2 - y1) or 1.0
    dists = [abs((y2 - y1) * x - (x2 - x1) * y + x2 * y1 - y2 * x1) / length for x, y in points[1:-1]]
    i = max(range(len(dists)), key=dists.__getitem__)
    if dists[i] <= epsilon:
        return [points[0], points[-1]]
    return simplify(points[:i + 2], epsilon)[:-1] + simplify(points[i + 1:], epsilon)


def intersect(a1, a2, b1, b2):
    d = (a1[0] - a2[0]) * (b1[1] - b2[1]) - (a1[1] - a2[1]) * (b1[0] - b2[0])
    if abs(d) < 1e-9:
        return None
    t = ((a1[0] - b1[0]) * (b1[1] - b2[1]) - (a1[1] - b1[1]) * (b1[0] - b2[0])) / d
    return (a1[0] + t * (a2[0] - a1[0]), a1[1] + t * (a2[1] - a1[1]))


def face_corners(image: Image.Image):
    """Coins de la face (haut-gauche, haut-droit, bas-droit, bas-gauche), ou None si introuvables.

    Contour convexe de la zone ivoire, simplifié ; ses 4 plus longs côtés sont les bords de la
    tuile et leurs intersections donnent les coins, même arrondis ou chanfreinés."""
    scale = image.width / 512
    small = image.resize((512, max(1, round(image.height / scale))))
    mask = ivory_mask(small)
    w, h = mask.size
    px = mask.load()
    edge = []
    for y in range(h):
        xs = [x for x in range(w) if px[x, y]]
        if xs:
            edge += [(xs[0], y), (xs[-1], y)]
    if len(edge) < 8:
        return None
    hull = convex_hull(edge)
    if len(hull) < 4:
        return None
    # Contour fermé : on le coupe en deux au point le plus éloigné du premier.
    far = max(range(len(hull)), key=lambda i: math.dist(hull[0], hull[i]))
    eps = 0.015 * max(w, h)
    ring = simplify(hull[:far + 1], eps)[:-1] + simplify(hull[far:] + [hull[0]], eps)[:-1]
    if len(ring) < 4:
        return None
    sides = [(ring[i], ring[(i + 1) % len(ring)]) for i in range(len(ring))]
    longest = sorted(range(len(sides)), key=lambda i: -math.dist(*sides[i]))[:4]
    longest.sort()
    corners = []
    for k in range(4):
        a, b = sides[longest[k]], sides[longest[(k + 1) % 4]]
        p = intersect(a[0], a[1], b[0], b[1])
        if p is None:
            return None
        corners.append((p[0] * scale, p[1] * scale))
    return order_corners(corners)


def order_corners(corners):
    """Remet les coins dans l'ordre haut-gauche, haut-droit, bas-droit, bas-gauche (tuile en portrait)."""
    cx = sum(p[0] for p in corners) / 4
    cy = sum(p[1] for p in corners) / 4
    ring = sorted(corners, key=lambda p: math.atan2(p[1] - cy, p[0] - cx))  # sens horaire à l'écran
    # Le haut est le côté court dont le milieu est le plus haut.
    def side(i):
        return ring[i], ring[(i + 1) % 4]
    short = [i for i in range(4) if math.dist(*side(i)) <= math.dist(*side((i + 1) % 4))]
    top = min(short, key=lambda i: (side(i)[0][1] + side(i)[1][1]) / 2)
    return [ring[(top + k) % 4] for k in range(4)]


def solve(rows, values):
    n = len(values)
    m = [list(r) + [v] for r, v in zip(rows, values)]
    for c in range(n):
        p = max(range(c, n), key=lambda r: abs(m[r][c]))
        m[c], m[p] = m[p], m[c]
        for r in range(n):
            if r != c:
                f = m[r][c] / m[c][c]
                m[r] = [a - f * b for a, b in zip(m[r], m[c])]
    return [m[i][n] / m[i][i] for i in range(n)]


def unwarp(image: Image.Image, corners, margin: float) -> Image.Image:
    """Face redressée au format de sortie, sans une marge [margin] (fraction) sur chaque bord."""
    mx, my = margin * OUT_W, margin * OUT_H
    target = [(-mx, -my), (OUT_W + mx, -my), (OUT_W + mx, OUT_H + my), (-mx, OUT_H + my)]
    rows, values = [], []
    for (x, y), (u, v) in zip(target, corners):
        rows += [[x, y, 1, 0, 0, 0, -u * x, -u * y], [0, 0, 0, x, y, 1, -v * x, -v * y]]
        values += [u, v]
    return image.transform((OUT_W, OUT_H), Image.PERSPECTIVE, solve(rows, values), Image.BICUBIC)


def first_line(profile, from_end: bool):
    """Position du premier trait fin et sombre (creux étroit entre deux zones claires) en partant
    du bord, dans le premier tiers du profil ; None si aucun."""
    n = len(profile)
    order = range(n - 9, n * 2 // 3, -1) if from_end else range(8, n // 3)
    for i in order:
        left = max(profile[i - 8:i - 3])
        right = max(profile[i + 4:i + 9])
        if left > 140 and right > 140 and profile[i] < min(left, right) - 18:
            # Descend au fond du creux.
            while 0 < i < n - 1 and min(profile[i - 1], profile[i + 1]) < profile[i]:
                i = i - 1 if profile[i - 1] < profile[i + 1] else i + 1
            return i
    return None


def band_profile(px, size, vertical: bool, band):
    """Profil de luminosité (médiane sur une bande) le long des colonnes ou des lignes."""
    w, h = size
    out = []
    for i in range(w if vertical else h):
        values = sorted(px[i, j] if vertical else px[j, i] for j in range(band[0], band[1], 2))
        out.append(values[len(values) // 2])
    return out


def frame_quad(face: Image.Image):
    """Coins du cadre gravé de la face (haut-gauche, haut-droit, bas-droit, bas-gauche).

    Chaque côté du cadre est repéré à deux hauteurs (ou largeurs), ce qui donne son inclinaison ;
    les coins sont les intersections des quatre droites. None si le cadre n'est pas net."""
    gray = face.convert("L")
    w, h = gray.size
    px = gray.load()
    bands_y = [(h * 25 // 100, h * 42 // 100), (h * 58 // 100, h * 75 // 100)]
    bands_x = [(w * 25 // 100, w * 42 // 100), (w * 58 // 100, w * 75 // 100)]
    lines = {}
    for side, vertical, bands, from_end in (
        ("left", True, bands_y, False), ("right", True, bands_y, True),
        ("top", False, bands_x, False), ("bottom", False, bands_x, True),
    ):
        points = []
        for band in bands:
            pos = first_line(band_profile(px, (w, h), vertical, band), from_end)
            if pos is None:
                return None
            mid = (band[0] + band[1]) / 2
            points.append((pos, mid) if vertical else (mid, pos))
        a, b = points
        if abs((a[0] - b[0]) if vertical else (a[1] - b[1])) > 0.04 * (w if vertical else h):
            return None
        lines[side] = points
    corners = []
    for s1, s2 in (("top", "left"), ("top", "right"), ("bottom", "right"), ("bottom", "left")):
        p = intersect(*lines[s1], *lines[s2])
        if p is None:
            return None
        corners.append(p)
    tl, tr, br, bl = corners
    if min(tr[0] - tl[0], br[0] - bl[0]) < 0.6 * w or min(bl[1] - tl[1], br[1] - tr[1]) < 0.6 * h:
        return None
    return corners


def homography(target, source):
    """Coefficients PIL qui envoient les points [target] (sortie) sur [source] (image d'origine)."""
    rows, values = [], []
    for (x, y), (u, v) in zip(target, source):
        rows += [[x, y, 1, 0, 0, 0, -u * x, -u * y], [0, 0, 0, x, y, 1, -v * x, -v * y]]
        values += [u, v]
    return solve(rows, values)


def frame_crop(image: Image.Image, corners, padding: float):
    """Redresse la face avec de la marge, repère son cadre gravé, puis redresse une seconde fois
    sur ce cadre avec une marge [padding] identique pour toutes les tuiles. None sans cadre net."""
    big_w, big_h = OUT_W * 2, OUT_H * 2
    mx, my = 0.01 * big_w, 0.01 * big_h
    first = [(mx, my), (big_w - mx, my), (big_w - mx, big_h - my), (mx, big_h - my)]
    face = image.transform((big_w, big_h), Image.PERSPECTIVE, homography(first, corners), Image.BICUBIC)
    # Détection sur une copie de taille fixe : les seuils sont en pixels.
    k = big_w / DETECT_W
    quad = frame_quad(face.resize((DETECT_W, round(big_h / k))))
    if quad is None:
        return None
    quad = [(x * k, y * k) for x, y in quad]
    px_, py_ = padding * OUT_W, padding * OUT_H
    inner = [(px_, py_), (OUT_W - px_, py_), (OUT_W - px_, OUT_H - py_), (px_, OUT_H - py_)]
    return face.transform((OUT_W, OUT_H), Image.PERSPECTIVE, homography(inner, quad), Image.BICUBIC)


def border_color(images) -> str:
    """Couleur moyenne d'une bande le long des bords (l'ivoire des faces), en #RRGGBB."""
    total = [0, 0, 0]
    count = 0
    for image in images:
        small = image.resize((36, 48))
        px = small.load()
        for x in range(36):
            for y in list(range(2)) + list(range(46, 48)):
                total = [t + c for t, c in zip(total, px[x, y])]
                count += 1
    return "#" + "".join(f"{round(t / count):02X}" for t in total)


def main() -> None:
    args = [a for a in sys.argv[1:] if a not in ("--photo", "--perso")]
    if len(args) != 3:
        sys.exit(__doc__)
    source, theme_id, display_name = Path(args[0]), args[1], args[2]
    if not theme_id.isascii() or not theme_id.replace("_", "").isalnum() or not theme_id.islower():
        sys.exit("L'identifiant doit être en minuscules, sans accents ni espaces (ex. : ninja)")

    images = sorted(f for f in source.iterdir() if f.suffix.lower() in {".jpg", ".jpeg", ".png", ".webp"})
    found: dict[str, list[Path]] = {}
    unused = []
    for f in images:
        std = classify(normalize(f.name))
        if std is None:
            unused.append(f)
        else:
            found.setdefault(std, []).append(f)

    duplicates = [f"{std} : " + ", ".join(p.name for p in paths) for std, paths in found.items() if len(paths) > 1]
    if duplicates:
        sys.exit("Plusieurs images pour la même tuile :\n  " + "\n  ".join(duplicates))

    chosen: dict[str, Path] = {}
    missing = []
    for std in STANDARD_NAMES:
        # Thème simplifié : une seule Fleur / une seule Saison sert pour les 4.
        paths = found.get(std) or found.get(std.split("_")[0] + "_*")
        if paths:
            chosen[std] = paths[0]
        else:
            missing.append(std)
    if missing:
        sys.exit("Images manquantes :\n  " + "\n  ".join(missing))

    perso = "--perso" in sys.argv or (PERSO_THEMES_DIR / theme_id).is_dir()
    if perso and (THEMES_DIR / theme_id).is_dir():
        sys.exit(f"Le thème {theme_id} existe déjà dans la version play : {THEMES_DIR / theme_id}")
    out = (PERSO_THEMES_DIR if perso else THEMES_DIR) / theme_id
    out.mkdir(parents=True, exist_ok=True)
    manifest = out / "theme.json"
    data = json.loads(manifest.read_text(encoding="utf-8")) if manifest.exists() else {
        "style": "illustration",
        "badge": True,
        "colors": {"face": "#F8F2E1", "side": "#369374", "edge": "#D9B36F"},
    }
    new_theme = not manifest.exists()
    data["name"] = display_name
    if "--photo" in sys.argv:
        data["redressement"] = True
    photo = data.get("redressement", False)
    if photo:
        data.setdefault("rognage", 0.03)
        data.setdefault("marge_cadre", 0.035)
    manual_crops = data.get("cadrage", {})
    manual_corners = data.get("coins", {})

    results = []
    failed = []
    no_frame = []
    for std, path in chosen.items():
        image = ImageOps.exif_transpose(Image.open(path)).convert("RGB")
        if photo:
            corners = manual_corners.get(std) or face_corners(image)
            if corners is None:
                failed.append(f"{std} ({path.name})")
                continue
            corners = [tuple(c) for c in corners]
            framed = frame_crop(image, corners, data.get("marges", {}).get(std, data["marge_cadre"]))
            if framed is None:
                no_frame.append(std)
                framed = unwarp(image, corners, data["rognage"])
            image = framed
        else:
            x = crop_position(image, manual_crops.get(std))
            image = ImageOps.fit(image, (OUT_W, OUT_H), Image.LANCZOS, centering=(x, 0.5))
        image.save(out / f"{std}.webp", quality=85, method=6)
        results.append(image)

    if photo and new_theme and results:
        # Face des tuiles dessinées assortie à l'ivoire des photos.
        data["colors"]["face"] = border_color(results)

    manifest.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    total = sum(f.stat().st_size for f in out.glob("*.webp"))
    print(f"Thème « {display_name} » : {len(chosen)} images, {total // 1024} Ko -> {out.relative_to(ROOT)}")
    if unused:
        print("Images ignorées (nom non reconnu) : " + ", ".join(f.name for f in unused))
    if no_frame:
        print("Cadre gravé non trouvé (recadrage simple par « rognage ») : " + ", ".join(no_frame))
    if failed:
        sys.exit("Coins introuvables, à donner dans \"coins\" de theme.json :\n  " + "\n  ".join(failed))


if __name__ == "__main__":
    main()
