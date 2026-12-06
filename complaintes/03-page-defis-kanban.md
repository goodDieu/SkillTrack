# 03 — Page Défis : Tableau Kanban façon Notion (`ChallengesPanel`)

## Complainte recueillie

> Permettre aux utilisateurs de saisir des tâches et de les organiser comme sur Notion avec un **drag & drop entre 3 colonnes** (*Pas encore*, *En cours*, *Terminé*), avec la possibilité de choisir/gérer 3 priorités ou 3 statuts clairs.

---

## Architecture & UX recommandée

### 1. Double vue : Kanban (par défaut) + Liste (optionnelle)
Un simple sélecteur en haut à droite (`[ Kanban | Tableau ]`) permet de garder la recherche/tri tabulaire pour les gros volumes tout en offrant par défaut une expérience visuelle moderne.

### 2. Les 3 colonnes Kanban + correspondance métier
| Colonne Kanban | Statut SQLite (`DefiStatut`) | Couleur d'en-tête |
|---|---|---|
| **Pas encore** (*À faire*) | `OUVERT` | Bleu-ardoise |
| **En cours** | `EN_COURS` | Ambre / Indigo |
| **Terminé** | `RÉSOLU` | Vert émeraude |

*(Les défis `ABANDONNÉ` sont masqués dans un tiroir « Archives / Abandonnés » pour ne pas polluer le tableau principal.)*

### 3. Saisie rapide + « Top 3 Focus »
- **Bouton `+ Ajouter une tâche` en bas de chaque colonne** (comme sur Notion/Trello) : tapez un titre + `Entrée` pour créer directement dans la bonne colonne.
- **Badge « Focus (max 3) » :** Chaque carte possède une icône étoile/épingle permettant à l'utilisateur de sélectionner jusqu'à **3 tâches prioritaires du moment** (mises en avant en haut de colonne et sur la page d'Accueil).

### 4. Drag & Drop natif en Java Swing (100% faisable !)
- Chaque carte est un `JPanel` arrondi affichant : Titre, Catégorie (pill), Difficulté (`● ● ● ○ ○`), temps cumulé, et badge Focus.
- Implémentation via `javax.swing.TransferHandler` (`DataFlavor` personnalisé portant l'`id` du défi) + surbrillance de la colonne cible au survol (`DropTargetListener`).
- **Attention à la règle métier actuelle (`DefiService`) :** Aujourd'hui, `DefiService.resolve()` bloque le passage à `RÉSOLU` s'il n'y a aucune démarche `SUCCÈS`.
  - *Correction UX indispensable :* Quand l'utilisateur glisse une carte vers **Terminé** :
    - Si c'est une **tâche simple** (ou si elle a déjà une démarche réussie) → transition fluide immédiate.
    - Si c'est un **défi complexe** sans démarche réussie → ouvrir une mini-boîte rapide *« Note de résolution (1 ligne) »* qui crée automatiquement la démarche `SUCCÈS` et clôture le défi en 1 geste au lieu d'afficher une erreur bloquante !
