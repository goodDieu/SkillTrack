# Barre latérale repliable et corrections de décembre 2026

Captures prises dans l'application réelle sous Xvfb, avec un profil temporaire (jamais le profil
de l'utilisateur) et des données de démonstration. Fenêtre de 1024 x 700 et de 1280 x 800.

Deux passages :

- français, démarrage en thème clair, puis bascule à chaud (Ctrl+D) vers le sombre ;
- anglais, démarrage en thème sombre, puis bascule à chaud vers le clair.

Sur chaque passage, les neuf écrans sont visités à 1024 et 1280 px, barre agrandie puis réduite.
Le scénario vérifie aussi, à chaque capture, qu'aucune zone défilante n'affiche de barre
horizontale et qu'aucun libellé de la barre n'est coupé : aucun cas relevé sur 144 captures.

## Planches (`planches/`)

Une planche par langue, thème, passage, largeur et état : les neuf écrans dans l'ordre de la barre.
Nom : `<langue>-<thème>-<demarrage|bascule>-<largeur>-<agrandie|reduite>.png`.

## Captures en taille réelle

- `*-1280-agrandie-1-tableau-de-bord-*`, `*-1280-reduite-1-tableau-de-bord-*` : même écran,
  barre agrandie puis réduite ; le contenu récupère la place libérée.
- `*-1024-agrandie-6-programmes-*`, `*-1024-reduite-6-programmes-*` : écran le plus large à la
  largeur minimale habituelle.
- `*-transition-milieu-*` : image prise pendant la transition de 150 ms (Ctrl+B).
- `*-etroite-880-auto-reduite-*` : fenêtre de 880 px, barre réduite d'elle-même ;
  `*-large-apres-etroite-*` : fenêtre élargie, la barre revient agrandie (choix de l'utilisateur
  conservé).
- `*-infobulle-reduite-*` : nom de l'écran en infobulle sur une icône.
- `fr-focus-clavier-reduite-clair.png`, `en-focus-clavier-reduite-sombre.png` : focus clavier
  visible sur une icône (Programmes) ; Espace ouvre l'écran.

## Points corrigés (`points-a/`)

- `*-validation-service-*` : message d'un service (adresse électronique invalide) dans la langue de
  l'interface, champ concerné signalé.
- `*-selecteur-fichiers-*` : sélecteur de fichiers entièrement traduit.
- `*-parametres-alignement-*` : champs des blocs e-mail et Telegram sur une même colonne.
- `*-confirmation-suppression-*` : bouton Supprimer (Delete) en style danger, Annuler (Cancel)
  focalisé et bouton par défaut ; Entrée annule, la compétence n'est pas supprimée.
- `fr-apparence-enregistrement-en-cours-clair.png` puis `*-apparence-enregistree-*` : état
  Enregistrement… pendant l'enregistrement, puis message de succès qui s'efface seul. Durée
  mesurée : 0,4 à 0,9 s (7,5 s avant correction).
