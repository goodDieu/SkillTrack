# 02 — Page d'Accueil (`DashboardPanel`)

## Statut au 6 décembre 2026 (version 1.1.0)

Statuts : **Fait**, **Partiel**, **Non fait**, **Écarté**. Les retours d'origine ci-dessous ne sont pas modifiés.

| Point | Statut | Détail |
|---|---|---|
| 1. Diagrammes circulaires | **Fait** | Anneaux Défis par statut et Objectifs par statut, couleurs du thème actif. |
| 2. Journal des semaines | **Fait** | Navigation semaine par semaine, sept jours avec activité et temps, détail du jour au clic. |
| Bloc Objectifs de la semaine | **Fait** | Objectifs prioritaires avec progression et jours restants. |

---

## Complaintes recueillies

1. **Pas de diagrammes circulaires (Pie / Donut charts)** pour visualiser d'un coup d'œil la répartition et la progression des tâches, défis et objectifs.
2. **Pas de « Journal des semaines »** pour suivre son rythme semaine après semaine et voir les objectifs/tâches accomplis sur la durée.

---

## Proposition de refonte concrète (`DashboardPanel.java`)

`JFreeChart` est **déjà** dans [`pom.xml`](../pom.xml#L21) — aucune dépendance externe supplémentaire n'est nécessaire !

### 1. Diagrammes circulaires (Donut Charts `RingPlot`)
- **Donut 1 — Répartition des Défis / Tâches :**
  - Segments colorés : *Pas encore / Ouvert* (gris-bleu), *En cours* (amber/violet), *Terminé / Résolu* (vert émeraude), avec le **% de complétion affiché au centre de l'anneau**.
- **Donut 2 — Progression des Objectifs actifs :**
  - Affiche le taux moyen d'avancement des jalons + répartition *Planifié / En cours / Atteint*.
- *Design :* Supprimer les bordures carrées, les légendes lourdes et les fonds gris par défaut de JFreeChart ; utiliser `RingPlot` avec `sectionDepth = 0.28`, labels propres et couleurs adaptées au thème actif.

### 2. Journal des semaines (Weekly Activity Journal)
Remplacer (ou compléter) la simple liste statique par une vraie carte **« Journal de la semaine »** :
- **Bandeau de sélection de semaine :** `< Semaine 48 (23–29 Nov) >` permettant de feuilleter les semaines passées.
- **Frise des 7 jours (Lun → Dim) :** Pastilles visuelles (style calendrier de streak) indiquant pour chaque jour :
  - Nombre de tâches/défis terminés
  - Temps total accumulé (ex. `1h 20`)
  - Jalons d'objectifs cochés
- **Cliquer sur un jour** filtre la mini-timeline juste en dessous pour afficher le détail exact de ce qui a été fait ce jour-là (*« Ce que j'ai accompli mardi »*).
- **Bloc « Objectifs de la semaine » :** Affiche les 3 objectifs prioritaires avec leur barre de progression et le temps restant avant l'échéance.
