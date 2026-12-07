# Pastille des notifications non lues

Captures prises sous Xvfb dans la fenêtre principale réelle (`MainFrame`), fenêtre de 1366 x 868,
avec un dossier personnel temporaire de démonstration (`demo-like`), une base chiffrée créée pour
l'occasion, des préférences Java propres à ce dossier et le profil fictif « Awa Diallo ». Ni le
dossier `~/.local/share/SkillTrack` ni les préférences Java réelles ne sont utilisés. L'écran de
connexion est contourné : le scénario ouvre directement la fenêtre principale sur la base de
démonstration.

Données : deux rappels non lus et un rappel lu ; au démarrage, l'écran Notifications crée le
récapitulatif de la semaine, d'où trois notifications non lues.

Le thème change à chaud (Ctrl+D) et la barre se réduit avec Ctrl+B, par les actions réelles de la
fenêtre. Nom des fichiers : `<langue>-<cas>-<agrandie|reduite>-<clair|sombre>.png`.

| Fichiers | Ce qui est vérifié |
|---|---|
| `fr-agrandie-*`, `en-agrandie-*` | pastille « 3 » à droite du libellé, alignée sur la ligne |
| `fr-reduite-*`, `en-reduite-*` | petite pastille en haut à droite de l'icône, icônes à la même place |
| `*-reduite-infobulle-*` | infobulle « Notifications, 3 non lues » / « Notifications, 3 unread » |
| `fr-99plus-*` | 120 notifications de plus, comptage relancé en arrière-plan : « 99+ » |
| `fr-ecran-notifications-99plus-clair` | écran Notifications ouvert, pastille « 99+ » |
| `fr-tout-lu-*` | après « Tout marquer comme lu », pastille masquée sans redémarrer |

Nom accessible relevé pendant le scénario : « Ouvrir la section Notifications, 3 non lues » puis
« Ouvrir la section Notifications » une fois tout lu ; en anglais « Open the Notifications section,
3 unread ».

Les captures de référence `reference/notifications-clair.png` et `reference/notifications-sombre.png`
ont été reprises avec la pastille (deux notifications non lues).
