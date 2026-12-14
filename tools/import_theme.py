#!/usr/bin/env python3
"""
Importe un thème de tuiles dans l'appli.

Usage :
    python3 tools/import_theme.py <dossier_source> <id_du_theme> "<Nom affiché>"

Exemple :
    python3 tools/import_theme.py Docs/Thème2 ninja "Ninja"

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

Chaque image est recadrée au format de la face (86 × 116), réduite à 360 × 486 px et enregistrée
en WebP dans app/src/main/assets/themes/<id>/. Le fichier theme.json (nom, style, pastille,
couleurs, cadrage) est créé s'il n'existe pas ; sinon seul le nom est mis à jour.

Cadrage : les images carrées ou en portrait sont recadrées au centre. Pour les images en paysage,
le script cherche la zone la plus sombre et détaillée (le sujet). Pour corriger une image, ajouter
dans theme.json : "cadrage": {"dots_9": 0.7}  (0 = bord gauche, 0.5 = centre, 1 = bord droit),
puis relancer le script.

Nécessite Pillow (python3-pil).
"""
import json
import sys
import unicodedata
from pathlib import Path

from PIL import Image, ImageChops, ImageFilter, ImageOps

OUT_W, OUT_H = 360, 486
ROOT = Path(__file__).resolve().parent.parent
THEMES_DIR = ROOT / "app/src/main/assets/themes"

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


def main() -> None:
    if len(sys.argv) != 4:
        sys.exit(__doc__)
    source, theme_id, display_name = Path(sys.argv[1]), sys.argv[2], sys.argv[3]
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

    out = THEMES_DIR / theme_id
    out.mkdir(parents=True, exist_ok=True)
    manifest = out / "theme.json"
    data = json.loads(manifest.read_text(encoding="utf-8")) if manifest.exists() else {
        "style": "illustration",
        "badge": True,
        "colors": {"face": "#F8F2E1", "side": "#369374", "edge": "#D9B36F"},
    }
    data["name"] = display_name
    manual_crops = data.get("cadrage", {})

    for std, path in chosen.items():
        image = ImageOps.exif_transpose(Image.open(path)).convert("RGB")
        x = crop_position(image, manual_crops.get(std))
        image = ImageOps.fit(image, (OUT_W, OUT_H), Image.LANCZOS, centering=(x, 0.5))
        image.save(out / f"{std}.webp", quality=85, method=6)

    manifest.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    total = sum(f.stat().st_size for f in out.glob("*.webp"))
    print(f"Thème « {display_name} » : {len(chosen)} images, {total // 1024} Ko -> {out.relative_to(ROOT)}")
    if unused:
        print("Images ignorées (nom non reconnu) : " + ", ".join(f.name for f in unused))


if __name__ == "__main__":
    main()
