# 01 — UX Général, Authentification & Interactivité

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
