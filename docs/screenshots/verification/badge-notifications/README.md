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

## Génération en arrière-plan (cycle d'une minute)

Scénario rejoué le 7 décembre 2026 sous Xvfb (1366 x 868), dossier personnel temporaire,
préférences Java isolées, base chiffrée neuve et profil fictif « Awa Diallo » ; ni
`~/.local/share/SkillTrack` ni les préférences réelles ne sont utilisés. Le canal « Enregistrer dans
un fichier » est activé pour compter les envois.

| Fichier | Ce qui est vérifié |
|---|---|
| `fr-cycle-1-demarrage-clair` | au démarrage, seul le récapitulatif est dû : pastille « 1 » ; l'objectif « Certification Kubernetes » arrive à échéance dans 7 jours et 75 s, hors de la fenêtre de rappel |
| `fr-cycle-2-rappel-du-clair` | le rappel devient dû pendant la session : au cycle suivant la pastille passe à « 2 » sur le tableau de bord, sans ouvrir l'écran Notifications |
| `fr-cycle-3-ecran-ouvert-avant-clair` | écran Notifications ouvert, récapitulatif sélectionné ; un second objectif (« Rapport de veille ») devient dû 20 s plus tard |
| `fr-cycle-4-ecran-ouvert-apres-clair` | au cycle suivant, la liste se recharge seule (3 lignes, pastille « 3 ») et le récapitulatif reste sélectionné |
| `fr-cycle-5-deconnecte-clair` | après la déconnexion, le fil `skilltrack-notifications` est arrêté ; un objectif dû créé pendant ce temps ne produit aucune notification |
| `fr-cycle-6-reconnecte-clair` | après la reconnexion par le dialogue, le cycle repart aussitôt : le rappel de « Soutenance projet » est créé, pastille « 2 » |

Journal fichier en fin de scénario : trois lignes pour trois notifications (récapitulatif, deux
rappels), donc un seul envoi par notification malgré les cycles répétés. À la fermeture de la
fenêtre, le fil du cycle est terminé avant la fermeture de la base.
