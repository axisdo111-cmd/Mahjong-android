# Mahjong solitaire — Fiche de conception

Cible : Samsung Galaxy S23 Ultra, **portrait uniquement**, langue **français**, usage personnel (assets à licence propre pour une éventuelle publication future).

## Technique
- Kotlin + Jetpack Compose ; plateau, barre et animations dessinés dans un `Canvas`.
- minSdk 26, targetSdk = dernière version installée.
- Persistance : fichiers JSON (kotlinx.serialization, écriture atomique) dans le stockage privé : `partie.json`, `statistiques.json`, `reglages.json`. Pas de base de données.
- Un seul module, paquets : `engine` (règles, sans UI, testé), `layouts` (plateaux), `ui` (écrans).

## Plateau et tuiles
- Chaque tuile a une position (x, y, z) sur une demi-grille (décalages d'une demi-tuile possibles).
- Effet 3D : chaque couche est décalée vers le haut-gauche, avec épaisseur et ombre portée ; dessin de bas en haut.
- **Tuile libre** : rien au-dessus ET côté gauche ou droit dégagé → **éclairée** ; sinon **assombrie**.
- Plateaux pensés pour le portrait (≈ 2:1) : plus hauts que larges, 8 à 9 tuiles de large maximum.
- **Caméra** : après chaque coup, recentrage et zoom animés sur la boîte englobante des tuiles restantes. Zoom manuel à deux doigts ; bouton « Recentrer » pour revenir au cadrage automatique (le double appui retarderait chaque sélection de tuile).

## Modes de jeu
- **Paires** : deux tuiles libres identiques disparaissent (fleurs entre elles, saisons entre elles).
- **Triple** : la tuile touchée va dans la barre de réserve ; trois identiques dans la barre disparaissent ; barre pleine = défaite.
- Nombre de tuiles de chaque plateau = **multiple de 6** (compatible avec les deux modes).

## Hasard et solvabilité
- Choix d'un plateau, ou « Plateau surprise » (tirage parmi tous les plateaux).
- Tuiles mélangées à chaque partie par **génération à rebours** (on vide virtuellement le plateau puis on attribue les motifs) → toute partie est **gagnable**.
- Le remélange conserve une solution possible.
- Générateur aléatoire à graine (seed) pour rendre une partie reproductible.

## Difficultés (valeurs à ajuster en jouant)

| | Facile | Normal | Difficile | Expert |
|---|---|---|---|---|
| Remélanges | illimités | 3 | 1 | 0 |
| Indices | illimités | 3 | 1 | 0 |
| Annuler | oui | oui | 1 fois | non |
| Barre de réserve (triple) | 9 | 7 | 6 | 5 |
| Temps limite (si activé) | large | normal | serré | très serré |

Options indépendantes avant chaque partie : **chrono affiché** (oui/non) et **temps limite** (oui/non, durée calculée selon le nombre de tuiles et la difficulté).

## Fonctions de confort (version 1)
- Annuler, indice (montre une paire / un coup possible).
- **Défi du jour** : même plateau et même mélange pour une date donnée (graine = date + mode), difficulté Normal, sans temps limite. Mode Paires ou Triple au choix.
- **Étoiles** par plateau et par mode : ★ victoire, ★ sans aide (indice, remélange, annulation), ★ en moins de 5 s par tuile. Meilleur temps conservé.
- Pas de déblocage : tous les plateaux sont ouverts dès le départ (choix du 15/12/2026).
- Sauvegarde automatique (passage en arrière-plan, retour au menu) et reprise de la partie en cours ; l'historique d'annulation n'est pas conservé. Au retour dans l'appli, la partie est en pause (plateau caché).
- Une partie abandonnée après au moins un coup (nouvelle partie lancée) compte comme perdue.
- Mode **fort contraste** (accessibilité) : tuiles bloquées plus sombres, liseré blanc sur les tuiles jouables, contours de sélection et d'indice plus épais.
- Vibrations et sons courts, désactivables (Réglages) : sélection, paire, barre, triple, tuile bloquée, remélange, indice, annulation, victoire, défaite. Vibrations par le retour haptique du système (aucune permission).
- Animations : paire qui s'efface en grossissant, tuile bloquée qui tremble, tuile sélectionnée soulevée, tuiles qui se retournent au remélange, contour d'indice qui pulse, carte de fin en fondu, pétales de prunier à la victoire.
- Statistiques par mode : parties, victoires, séries, temps moyen ; défis réussis et série de jours ; records par plateau ; remise à zéro.

## Plateaux (100 et plus)
- Format texte compact (une grille par couche) dans `assets/layouts/`.
- Sources : formes dessinées à la main (`pagode.txt`) et **générateur** `python3 tools/generate_layouts.py [--planche fichier.png]` : 23 formes (losange, cœur, lanterne, pont, temple, vague…), base droite ou en quinconce, empilements en retrait (pyramide), décalés d'une demi-tuile ou en tours ; total ramené à un multiple de 6 par retraits symétriques au sommet ; jeu à vide simulé dans les deux modes ; noms évocateurs. Les fichiers générés commencent par « # Généré » et sont remplacés à chaque exécution ; les autres ne sont jamais touchés.
- **Éditeur intégré** (version debug) : reporté, après les plateaux.
- 139 plateaux livrés (50 petits, 63 moyens, 26 grands).
- Catégories : petits (36–72 tuiles), moyens (78–120), grands (126–144).
- Plateaux originaux : aucune copie case par case d'un plateau de jeu commercial.

## Graphismes et licences
- Tuiles **dessinées par le code** (vectoriel) ; caractères chinois via **Noto Serif CJK** (licence OFL), réduite aux caractères utiles.
- Style par défaut : chinois traditionnel. Architecture **thèmes** (dessins, couleurs, fond) prévue dès le départ ; un seul thème en version 1.
- Sons **synthétisés par le script** `tools/generate_sounds.py` (WAV dans `res/raw/`, 248 Ko) : entièrement originaux, aucune licence à gérer. Écran « Licences » pour la police (OFL) et les bibliothèques (Apache 2.0).
- Les images du dossier `Docs/` (non suivi par git) servent **uniquement de référence visuelle** : elles ne sont pas libres de droits et ne doivent jamais être intégrées à l'appli.

## Thèmes de tuiles
- **Classique** (par défaut) : symboles traditionnels dessinés par le code, caractères en Noto Serif CJK (sous-ensemble, licence OFL jointe dans `assets/licenses/`).
- **Thèmes importés** : un dossier `app/src/main/assets/themes/<id>/` contenant `theme.json` et 42 images WebP (`dots_1` … `season_4`).
- Import : `python3 tools/import_theme.py <dossier_source> <id> "<Nom>"` — accepte les noms français (Cercle1, VentdelEst, DragonFeu, Saison-Eté…), recadre au format de la face (zone sombre et détaillée pour les images en paysage), compresse.
- `theme.json` : `name`, `style` (`illustration` ou `symbole`), `badge` (pastille numéro + famille sur Cercles, Bambous, Caractères ; icône sur Fleurs et Saisons), `colors` (`face`, `side`, `edge`), `cadrage` (corrections manuelles du recadrage, 0 = gauche, 1 = droite).
- Thème simplifié possible avec 36 images (une seule Fleur, une seule Saison).
- Format des images : celui de la face, 10:13 en portrait (script : 360 × 468) ; l'appli les affiche sans déformation, centrées, le surplus coupé. Sources conseillées : 10:13 (ex. 1800 × 2340) ou 3:4 ; chiffres et idéogrammes à ~8 % des bords (coins arrondis).
- **Deux versions** (product flavors) : `play` (`fr.moncv.net.mahjong`, publiée sur le Play Store) et `perso` (`fr.daniel.mahjong`, l'identifiant d'origine qui garde les parties du téléphone, « Mahjong perso », installable à côté). Les thèmes de `app/src/main/assets/themes/` sont dans les deux ; ceux de `app/src/perso/assets/themes/` (Ninja, non publiable) seulement dans `perso`. Import dans perso : option `--perso` de `tools/import_theme.py`.
- Photos de tuiles en relief (images générées) : option `--photo` du script, qui redresse la perspective puis recale la face sur son cadre gravé ; coins et marges réglables par tuile dans `theme.json`.
- Thèmes livrés : Classique, Samouraï, Ivoire, Fées, Manga, Bishōjo, Hanfu (versions play et perso) ; Ninja (version perso seulement).

## Écrans
1. Accueil : Continuer, Nouvelle partie, Défi du jour (choix Paires / Triple), Plateaux, Statistiques, Réglages.
2. Choix du plateau : vignettes, filtre par taille, meilleur temps et étoiles.
3. Nouvelle partie : plateau (Surprise ou choisi), mode, difficulté, chrono, temps limite.
4. Jeu : Pause (plateau caché ; Reprendre ou Menu), plateau, barre de réserve (triple), Annuler, Indice, Remélanger.
5. Fin de partie : temps, étoiles, record, Rejouer (même plateau), Suivant (plateau suivant), Menu.
6. Statistiques ; Réglages (thème des tuiles, licences ; sons, vibrations, fort contraste à l'étape 7).
- Bouton Retour d'Android : écran précédent ; depuis le jeu, retour à l'accueil (partie sauvegardée).

## Hors version 1
Thèmes supplémentaires, publication Play Store, publicités, sauvegarde en ligne.

## Étapes (test sur le S23 à chaque étape)
1. Moteur + tests : format des plateaux, tuiles libres, deux modes, mélange gagnable, remélange.
2. Prototype jouable : un plateau, mode paires, ombre/lumière, caméra (tuiles provisoires).
3. Mode triple + barre, réglage des difficultés.
4. Vraies tuiles (style chinois traditionnel).
5. Écrans, sauvegarde, statistiques, défi du jour.
6. Éditeur + générateur, puis création progressive des 100+ plateaux.
7. Finitions : animations, sons, vibrations, fort contraste.
