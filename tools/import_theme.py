#!/usr/bin/env python3
"""
Importe un thème de tuiles dans l'appli.

Usage :
    python3 tools/import_theme.py <dossier_source> <id_du_theme> "<Nom affiché>"

Exemple :
    python3 tools/import_theme.py Docs/Thème2 ninja "Ninja"

Le dossier source contient 42 images (jpeg, png, webp), nommées en français ou en anglais :
    Cercle1..9   Bambou1..9   Caractère1..9          (ou dots_1, bamboo_1, characters_1…)
    VentdelEst  VentduSud  VentdOuest  VentduNord    (ou wind_east, wind_south…)
    DragonFeu (rouge)  DragonBois (vert)  DragonAir (blanc)
    Fleur1..4   Saison-Printemps  Saison-Eté  Saison-Automne  Saison-Hiver
Majuscules, accents, tirets et espaces sont ignorés.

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

# Nom standard (utilisé par l'appli) -> noms acceptés (normalisés : minuscules, sans accents ni ponctuation)
ALIASES: dict[str, list[str]] = {}
for n in range(1, 10):
    ALIASES[f"dots_{n}"] = [f"cercle{n}", f"dots{n}"]
    ALIASES[f"bamboo_{n}"] = [f"bambou{n}", f"bamboo{n}"]
    ALIASES[f"characters_{n}"] = [f"caractere{n}", f"characters{n}"]
for std, fr in [("east", "ventdelest"), ("south", "ventdusud"), ("west", "ventdouest"), ("north", "ventdunord")]:
    ALIASES[f"wind_{std}"] = [fr, f"wind{std}"]
for std, fr in [("red", "dragonfeu"), ("green", "dragonbois"), ("white", "dragonair")]:
    ALIASES[f"dragon_{std}"] = [fr, f"dragon{std}"]
for n in range(1, 5):
    ALIASES[f"flower_{n}"] = [f"fleur{n}", f"flower{n}"]
for n, fr in enumerate(["printemps", "ete", "automne", "hiver"], start=1):
    ALIASES[f"season_{n}"] = [f"saison{fr}", f"season{n}"]

# Repli du thème simplifié (36 dessins).
FALLBACK = {**{f"flower_{n}": ["fleur", "flower"] for n in range(1, 5)},
            **{f"season_{n}": ["saison", "season"] for n in range(1, 5)}}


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

    files = {normalize(f.name): f for f in source.iterdir()
             if f.suffix.lower() in {".jpg", ".jpeg", ".png", ".webp"}}
    chosen: dict[str, Path] = {}
    missing = []
    for std, names in ALIASES.items():
        found = next((files[n] for n in names + FALLBACK.get(std, []) if n in files), None)
        if found is None:
            missing.append(f"{std} ({names[0]})")
        else:
            chosen[std] = found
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

    unused = sorted(set(files.values()) - set(chosen.values()))
    total = sum(f.stat().st_size for f in out.glob("*.webp"))
    print(f"Thème « {display_name} » : {len(chosen)} images, {total // 1024} Ko -> {out.relative_to(ROOT)}")
    if unused:
        print("Images ignorées (nom non reconnu) : " + ", ".join(f.name for f in unused))


if __name__ == "__main__":
    main()
