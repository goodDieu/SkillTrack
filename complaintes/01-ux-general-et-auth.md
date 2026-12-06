# 01 — UX Général, Authentification & Interactivité

## Statut au 6 décembre 2026 (version 1.1.0)

Statuts : **Fait**, **Partiel**, **Non fait**, **Écarté**. Les retours d'origine ci-dessous ne sont pas modifiés.

| Point | Statut | Détail |
|---|---|---|
| 1. Bouton Copier du code de récupération | **Fait** | `RecoveryCodeDialog` : bouton Copier, libellé Copié pendant 2 s. |
| 1. Téléchargement en .txt et case de confirmation avant Fermer | **Non fait** | Non retenu pour cette version. |
| 2. Contours carrés jugés austères | **Partiel** | Rayon uniforme de 8 px, cartes et badges arrondis. La refonte a choisi une palette neutre à un seul accent plutôt qu'un style plus chaleureux à 14 à 18 px. |
| Interactivité 1. Saisie rapide | **Fait** | Ajouter une tâche sous chaque colonne du Kanban : titre puis Entrée. |
| Interactivité 2. Micro-célébrations et retour immédiat | **Partiel** | Messages de réussite en ligne qui s'effacent seuls, progression recalculée aussitôt, série dans Programmes. Pas d'animation ni de notification flottante. |
| Interactivité 3. Chronomètre de session | **Partiel** | Chronomètre dans Programmes ; le temps d'un défi se saisit dans ses démarches. |
| Interactivité 4. Focus 3 du jour | **Fait** | Trois priorités au maximum, épinglées sur les cartes et affichées sur l'accueil. |
| Interactivité 5. Palette de commandes Ctrl+K et filtres en pastilles | **Non fait** | Recherche et filtre de statut ; raccourcis Ctrl+B, Ctrl+D et Ctrl+F seulement. |

---

## Complaintes recueillies

1. **Absence de bouton « Copier » pour l'identifiant unique / code de récupération**
   - *Constat code :* Dans [`AuthDialog.java`](../src/main/java/com/skilltrack/ui/AuthDialog.java#L316) (`showRecoveryCode`), le code unique de récupération à 20 caractères s'affiche à l'inscription et après réinitialisation, mais l'utilisateur doit le sélectionner manuellement (ou le recopier à la main — source énorme d'erreurs).
   - *Action concrète :*
     - Ajouter un bouton **« Copier »** (`Toolkit.getDefaultToolkit().getSystemClipboard().setContents(...)`) qui change temporairement en **« Copié ✓ »** pendant 2 secondes.
     - Ajouter un bouton secondaire **« Télécharger en .txt »** (optionnel, avec avertissement de confidentialité) et une case *« J'ai bien sauvegardé ce code »* avant d'activer le bouton *Fermer*.

2. **Contours carrés jugés trop « professionnels / austères »**
   - *Constat code :* [`MainFrame.configureFlatLaf()`](../src/main/java/com/skilltrack/ui/MainFrame.java#L367-L370) fixe `Button.arc = 9`, `Component.arc = 9`, `TextComponent.arc = 9`, et plusieurs panneaux utilisent `BorderFactory.createLineBorder(...)` (angles strictement droits à 90° !).
   - *Action concrète :*
     - Remplacer les `LineBorder` carrés par une bordure arrondie personnalisée (`RoundedCardBorder`, rayon 16–20px) + fond légèrement contrasté (effet carte flottante douce).
     - Passer FlatLaf à `Button.arc = 14`, `Component.arc = 14`, `TextComponent.arc = 14`, `ScrollBar.thumbArc = 999`.
     - Remplacer les tableaux gris uniformes par des **cartes de tâches** et des **pastilles de statut colorées** (pills arrondies).

---

## Comment rendre le centre de gestion de tâches plus interactif et utile ?

Un gestionnaire de tâches en tableau statique donne l'impression de remplir un tableur Excel. Voici 5 leviers concrets à fort effet « vivant » :

1. **Saisie ultra-rapide (« Quick Capture ») en haut de l'écran**
   - Une barre directe *« + Ajouter un défi ou une tâche... »* + touche `Entrée` crée instantanément la tâche sans ouvrir une fenêtre modale de 7 champs. Les détails restent éditables au clic.
2. **Micro-célébrations & feedback immédiat**
   - Cocher un jalon ou passer une tâche dans *Terminé* doit déclencher une mise à jour instantanée de la barre de progression, un badge de série (**Streak : 5 jours consécutifs**), et un petit toast non bloquant en bas à droite (plus agréable que des `JOptionPane` bloquants à répétition).
3. **Chronomètre de session intégré (Pomodoro 25/5 ou libre)**
   - Bouton ▶ sur n'importe quelle tâche/objectif pour accumuler automatiquement le temps passé (sans demander à l'utilisateur d'estimer ses minutes dans un `JSpinner`).
4. **Règle du « Focus 3 du jour »**
   - L'utilisateur épingle **au maximum 3 tâches clés** pour aujourd'hui. Ça lutte contre la paralysie face à une longue liste et donne un objectif clair dès l'ouverture de l'app.
5. **Command Palette (`Ctrl+K`) & filtres en 1 clic**
   - Pastilles cliquables (*Tout*, *Aujourd'hui*, *En retard*, *Priorité haute*) au lieu de listes déroulantes cachées.
