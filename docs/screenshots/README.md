# Captures d'écran

Toutes les captures sont prises dans l'application réelle (version 1.1.0), avec un profil de
démonstration et des données fictives, jamais avec un profil réel.

## `reference/`

Captures de référence de l'interface actuelle, utilisées par le README et le guide utilisateur.
Chaque écran principal existe en thème clair (`*-clair.png`) et sombre (`*-sombre.png`), pris au
démarrage dans le thème concerné, fenêtre de 1366 x 868.

| Écran | Fichiers |
|---|---|
| Connexion | `connexion-*.png`, `connexion-premier-lancement-clair.png`, `passphrase-sombre.png` |
| Tableau de bord | `accueil-*.png` |
| Défis | `defis-*.png`, `dialogue-nouveau-defi-liste-sombre.png`, `defis-menu-carte-sombre.png`, `defis-tableau-sombre.png` |
| Objectifs et jalons | `objectifs-*.png`, `dialogue-jalons-sombre.png` |
| Méthodes, Carrière | `methodes-*.png`, `carriere-*.png` |
| Programmes | `programmes-*.png` |
| Apparence | `apparence-*.png` |
| Notifications | `notifications-*.png` |
| Paramètres | `parametres-*.png`, `parametres-sauvegardes-*.png` |
| Divers | `menu-compte-sombre.png`, `dialogue-securite-sombre.png`, `dialogue-confirmation-sombre.png`, `infobulle-sombre.png` |

Les captures `parametres-sauvegardes-*.png` sont prises avec le dossier personnel de
démonstration `/home/demo` : les chemins affichés (journal des notifications, dossier des
sauvegardes) ne révèlent aucun dossier réel ou temporaire.

## `verification/`

Captures qui documentent la vérification de corrections précises. Chaque dossier a son propre
README.

- `bascule-a-chaud/` : écrans et dialogues après un changement de thème sans redémarrage.
- `messages/` : messages en ligne, cycle erreur, correction, succès, et jalons modifiables.
- `barre-laterale/` : barre latérale repliable en français et en anglais, aux largeurs 880, 1024
  et 1280 px, et points corrigés de la même série (`points-a/`).
- `badge-notifications/` : pastille des notifications non lues, barre agrandie et réduite, clair
  et sombre, français et anglais, « 99+ » et pastille masquée une fois tout lu.

Les anciennes captures (palette avant la refonte, thème sombre avant correction) ont été retirées ;
elles restent disponibles dans l'historique Git.
