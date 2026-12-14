# Mahjong solitaire — Fiche de conception

Cible : Samsung Galaxy S23 Ultra, **portrait uniquement**, langue **français**, usage personnel (assets à licence propre pour une éventuelle publication future).

## Technique
- Kotlin + Jetpack Compose ; plateau, barre et animations dessinés dans un `Canvas`.
- minSdk 26, targetSdk = dernière version installée.
- Persistance : DataStore + kotlinx.serialization (JSON) pour partie en cours, statistiques, réglages. Pas de base de données.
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
- **Défi du jour** : même plateau et même mélange pour une date donnée (graine = date).
- Étoiles / score par plateau, progression qui débloque les plateaux.
- Sauvegarde automatique et reprise de la partie en cours.
- Mode **fort contraste** (accessibilité).
- Vibrations et sons courts, désactivables.
- Statistiques : temps, victoires, séries.

## Plateaux (100 et plus)
- Format texte compact (une grille par couche) dans `assets/layouts/`.
- Sources : formes dessinées à la main (pyramide, tour, pagode, papillon, cœur, flèche…), **générateur** (symétries, empilements, variantes), **éditeur intégré** en version debug.
- Catégories : petits (36–72 tuiles), moyens (78–120), grands (126–144).
- Plateaux originaux : aucune copie case par case d'un plateau de jeu commercial.

## Graphismes et licences
- Tuiles **dessinées par le code** (vectoriel) ; caractères chinois via **Noto Serif CJK** (licence OFL), réduite aux caractères utiles.
- Style par défaut : chinois traditionnel. Architecture **thèmes** (dessins, couleurs, fond) prévue dès le départ ; un seul thème en version 1.
- Sons CC0 (Kenney.nl). Écran « Licences » pour les bibliothèques (Apache 2.0).
- Les images du dossier `Docs/` (non suivi par git) servent **uniquement de référence visuelle** : elles ne sont pas libres de droits et ne doivent jamais être intégrées à l'appli.

## Thèmes de tuiles
- **Classique** (par défaut) : symboles traditionnels dessinés par le code, caractères en Noto Serif CJK (sous-ensemble, licence OFL jointe dans `assets/licenses/`).
- **Thèmes importés** : un dossier `app/src/main/assets/themes/<id>/` contenant `theme.json` et 42 images WebP (`dots_1` … `season_4`).
- Import : `python3 tools/import_theme.py <dossier_source> <id> "<Nom>"` — accepte les noms français (Cercle1, VentdelEst, DragonFeu, Saison-Eté…), recadre au format de la face (zone sombre et détaillée pour les images en paysage), compresse.
- `theme.json` : `name`, `style` (`illustration` ou `symbole`), `badge` (pastille numéro + famille sur Cercles, Bambous, Caractères ; icône sur Fleurs et Saisons), `colors` (`face`, `side`, `edge`), `cadrage` (corrections manuelles du recadrage, 0 = gauche, 1 = droite).
- Thème simplifié possible avec 36 images (une seule Fleur, une seule Saison).

## Écrans
1. Accueil : Continuer, Nouvelle partie, Défi du jour, Plateaux, Statistiques, Réglages.
2. Choix du plateau : vignettes, filtre par taille, meilleur temps et étoiles.
3. Réglages de partie : mode, difficulté, chrono, temps limite.
4. Jeu : plateau, barre de réserve (triple), Annuler, Indice, Remélanger, Pause.
5. Fin de partie : temps, étoiles, Rejouer, Suivant.
6. Statistiques, Réglages (sons, vibrations, thème, fort contraste).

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
