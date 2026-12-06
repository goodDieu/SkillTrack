# Dossier des Complaintes & Retours Utilisateurs — SkillTrack

Ce dossier centralise, trie et analyse les retours bruts recueillis auprès des testeurs, avec pour chaque sujet : le problème exact constaté, la piste de solution concrète, la faisabilité technique dans Java 25 / Swing et la priorité produit.

## Sommaire du dossier

| Fichier | Domaine | Points clés | Priorité |
|---|---|---|---|
| [01-ux-general-et-auth.md](01-ux-general-et-auth.md) | UX global & Auth | Bouton **Copier** sur le code de récupération, adoucissement des contours carrés trop « pro/corporate », idées d'interactivité du gestionnaire de tâches | **P0 / P1** |
| [02-page-accueil.md](02-page-accueil.md) | Page d'Accueil (`DashboardPanel`) | Diagrammes circulaires / donut (progression tâches, défis, objectifs) + **Journal des semaines** (vue hebdomadaire + régularité) | **P1** |
| [03-page-defis-kanban.md](03-page-defis-kanban.md) | Page Défis (`ChallengesPanel`) | Vue Kanban façon Notion avec **drag & drop** entre 3 colonnes (`Pas encore`, `En cours`, `Terminé`) + mode focus « 3 priorités » | **P1** |
| [04-page-objectifs-templates.md](04-page-objectifs-templates.md) | Page Objectifs (`ObjectivesPanel`) | 3 modèles prêts à l'emploi avec temps accumulé : **Nouvelle Langue** (30/60/90j + 60 mots), **Sécuriser ses finances** (20 dépenses / 5 revenus / épargne 10-20-30%), **Lire la Bible / le Coran en 30 jours** | **P1 / P2** |
| [05-studio-avatar-et-faisabilite.md](05-studio-avatar-et-faisabilite.md) | Studio & Faisabilité | Pourquoi le Studio a déçu (thèmes non appliqués à l'app + retrait de *Exporter HTML*), vraie personnalisation d'avatar dans l'app, et matrice de faisabilité Swing vs Web | **P0 / P1** |
| [06-brainstorming-produit-et-vente.md](06-brainstorming-produit-et-vente.md) | Produit & Monétisation | Stress-test du positionnement, comment éviter l'application « Frankenstein », fonctionnalités à forte rétention et stratégie de vente réaliste | **Stratégique** |

## Synthèse rapide des quick wins vs gros chantiers

- **Quick Wins (< 1–2 jours, impact immédiat sur la perception utilisateur) :**
  1. Ajouter le bouton **Copier** (+ feedback « Copié ! ») sur la fenêtre du code de récupération dans [`AuthDialog.java`](../src/main/java/com/skilltrack/ui/AuthDialog.java).
  2. Adoucir le design FlatLaf global (rayons `arc` 14–18px au lieu de 9px, cartes aérées, badges arrondis, couleurs plus chaleureuses).
  3. Brancher l'**avatar personnalisé** directement dans la barre du haut (`MainFrame`) et le profil, et appliquer les **4 palettes/thèmes du Studio en direct sur l'interface de l'app** tout en retirant le bouton *Exporter HTML*.
  4. Ajouter un **diagramme circulaire (Donut)** `JFreeChart` + un **journal des 7 jours / semaines** sur `DashboardPanel`.
- **Chantiers structurants (1–2 semaines) :**
  1. **Kanban 3 colonnes avec Drag & Drop** sur `ChallengesPanel` (avec bascule Tableau ↔ Kanban).
  2. **Moteur de Parcours/Templates** (Langue 30/60/90j + 60 mots, Lecture 30j Bible/Coran, et module Défi Budget/Épargne 10-20-30%).

## Statut au 6 décembre 2026 (version 1.1.0)

Chaque fichier commence par le détail de ses points. Synthèse :

| Fichier | Fait | Partiel | Non fait | Écarté |
|---|---|---|---|---|
| [01-ux-general-et-auth.md](01-ux-general-et-auth.md) | 3 | 3 | 2 | 0 |
| [02-page-accueil.md](02-page-accueil.md) | 3 | 0 | 0 | 0 |
| [03-page-defis-kanban.md](03-page-defis-kanban.md) | 7 | 0 | 0 | 0 |
| [04-page-objectifs-templates.md](04-page-objectifs-templates.md) | 1 | 0 | 1 | 3 |
| [05-studio-avatar-et-faisabilite.md](05-studio-avatar-et-faisabilite.md) | 5 | 0 | 0 | 1 |
| [06-brainstorming-produit-et-vente.md](06-brainstorming-produit-et-vente.md) | 0 | 3 | 2 | 2 |

Points écartés : module Finances (non prioritaire), modèles préremplis de langue et de lecture
(remplacés par les programmes personnalisés), animations 3D (hors de portée de Swing). L'export
HTML a été retiré comme demandé : ce point est donc noté Fait dans le fichier 05.
