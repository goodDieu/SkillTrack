# 04 — Page Objectifs : Modèles Personnalisés avec Temps Accumulé (`ObjectivesPanel`)

## Statut au 6 décembre 2026 (version 1.1.0)

Statuts : **Fait**, **Partiel**, **Non fait**, **Écarté**. Les retours d'origine ci-dessous ne sont pas modifiés.

| Point | Statut | Détail |
|---|---|---|
| Socle commun (temps accumulé, jalons quotidiens, série, progression) | **Fait** | Écran Programmes (migration V10). |
| Modèle 1. Nouvelle langue, 60 mots | **Écarté** | Les programmes sont définis par l'utilisateur, sans contenu prérempli. |
| Modèle 2. Sécuriser ses finances | **Écarté** | Module Finances jugé non prioritaire (voir 05 et 06). |
| Modèle 3. Lire la Bible ou le Coran en 30 jours | **Écarté** | Remplacé par les programmes personnalisés ; les anciens packs de lecture restent lisibles pour les programmes déjà créés. |
| Rappel quotidien d'un programme | **Non fait** | Prévu via `NotificationService`. |

---

## Complainte recueillie

Créer des modèles d'objectifs/défis prêts à l'emploi avec suivi du **temps accumulé** :
1. **Apprendre une nouvelle langue** (durée au choix + programme structuré + 60 mots prêts par domaines variés).
2. **Sécuriser ses finances** (revenus + dépenses quotidiennes, 20 catégories de dépenses, 5 sources de revenus, caisson objectif d'épargne `10%`, `20%` ou `30%`).
3. **Lire la Bible / le Coran en 30 jours**.

> **Note d'architecture :** Pour éviter de dupliquer du code, tous les modèles doivent s'appuyer sur un socle commun (`temps_accumule_min`, jalons quotidiens, streak, progression %) + des extensions ciblées (liste de vocabulaire pour Langue, grand-livre simplifié pour Finances, plan 30 jours pour Lecture).

---

## Modèle 1 — Apprendre une Nouvelle Langue (30 / 60 / 90 jours)

### Programme conséquent (basé sur la répétition espacée + routine quotidienne)
L'utilisateur choisit sa langue cible (Anglais, Espagnol, Arabe, Allemand, etc.) et sa durée :
- **30 jours (Survie & Habitude — 30 min/jour, ~15h cumulées) :** Prononciation, 60 mots fondamentaux + 20 phrases réflexes, présent simple, se présenter / acheter / demander son chemin.
- **60 jours (Expansion — 35 min/jour, ~35h cumulées) :** Passé & futur, connecteurs (*parce que, mais, si*), 300+ mots par contexte, mini-journal écrit 5 lignes/jour.
- **90 jours (Fluidité fonctionnelle — 45 min/jour, ~67h cumulées) :** Immersion podcasts/vidéos courtes, expression orale 2 min/jour, résumé de textes, conversation autonome de 5–10 min.

**Routine quotidienne en 4 blocs (avec chrono intégré) :**
1. **5–10 min** : Révision de cartes mots (Répétition Espacée : *Oublié / Difficile / Acquis*).
2. **15 min** : 1 règle de grammaire / structure de phrase en contexte.
3. **10 min** : Écoute ou lecture active (immersion).
4. **5–10 min** : Production active (écrire 3 phrases ou parler à voix haute).

### Banque prête à l'emploi : 60 mots essentiels (6 domaines × 10 mots)
*(Exemple préparé en Français → Anglais, déclinable facilement vers d'autres langues dans un fichier JSON de pack)*

| Domaine | 10 mots préparés (FR → EN) |
|---|---|
| **1. Quotidien & Salutations** | Bonjour (*Hello*), Merci (*Thank you*), S'il vous plaît (*Please*), Excusez-moi (*Excuse me*), Aujourd'hui (*Today*), Demain (*Tomorrow*), Toujours (*Always*), Jamais (*Never*), Maintenant (*Now*), Maison (*Home*) |
| **2. Études & Travail** | Apprendre (*To learn*), Comprendre (*To understand*), Projet (*Project*), Échéance (*Deadline*), Réunion (*Meeting*), Compétence (*Skill*), Exercice (*Exercise*), Objectif (*Goal*), Réussir (*To succeed*), Progrès (*Progress*) |
| **3. Déplacements & Ville** | Rue (*Street*), Station (*Station*), Gauche (*Left*), Droite (*Right*), Billet (*Ticket*), Proche (*Near*), Loin (*Far*), Arriver (*To arrive*), Partir (*To leave*), Carte (*Map*) |
| **4. Nourriture & Achats** | Eau (*Water*), Pain (*Bread*), Repas (*Meal*), Marché (*Market*), Prix (*Price*), Cher (*Expensive*), Bon marché (*Cheap*), Payer (*To pay*), Monnaie (*Change*), Commander (*To order*) |
| **5. Temps, Santé & Bien-être** | Santé (*Health*), Fatigue (*Tiredness*), Repos (*Rest*), Sport (*Sport*), Dormir (*To sleep*), Médecin (*Doctor*), Pharmacie (*Pharmacy*), Heure (*Hour*), Semaine (*Week*), Énergie (*Energy*) |
| **6. Relations & Communication** | Ami (*Friend*), Famille (*Family*), Aider (*To help*), Expliquer (*To explain*), Question (*Question*), Réponse (*Answer*), Écouter (*To listen*), Parler (*To speak*), Partager (*To share*), Confiance (*Trust*) |

---

## Modèle 2 — Sécuriser ses Finances (Budget Étudiant / Jeune Actif)

### Fonctionnement
1. L'utilisateur choisit un **caisson objectif d'épargne** : **`10%`**, **`20%`** ou **`30%`** de ses entrées.
2. Dès qu'il saisit une entrée d'argent, le système calcule automatiquement :
   - **Objectif d'épargne à verrouiller** (ex. pour `50 000 FCFA` à `20%` → `10 000 FCFA` bloqués dans le caisson).
   - **Budget réellement disponible** (`40 000 FCFA`), avec jauge quotidienne et alerte si les dépenses entament le caisson d'épargne !
3. Graphique circulaire des dépenses par catégorie + suivi du temps consacré à la revue hebdomadaire du budget.

### Les 5 Sources de Revenus
1. **Prêt**
2. **Envoi de famille**
3. **Bourse**
4. **Collation / Petit job / Freelance**
5. **Économies (reprise d'épargne)**

### Les 20 Catégories de Dépenses (12 fournies + 8 compléments réalistes)
1. **Loyer**
2. **RU (Restaurant Universitaire)**
3. **Nourriture externe**
4. **Collation / Snacks**
5. **Essence / Carburant**
6. **Bien-être moto (entretien, vidange, pièces)**
7. **Wi-Fi / Internet**
8. **Eau**
9. **Courant / Électricité**
10. **Loisirs & Sorties**
11. **eFootball / Jeux vidéo**
12. **Dons / Aumône / Solidarité**
13. **Transport urbain (taxi, bus, moto-taxi)** *(complément)*
14. **Crédit d'appel / Forfait mobile** *(complément)*
15. **Santé & Pharmacie** *(complément)*
16. **Scolarité, Polycopiés & Fournitures** *(complément)*
17. **Vêtements & Chaussures** *(complément)*
18. **Coiffure & Hygiène personnelle** *(complément)*
19. **Abonnements & Services numériques** *(complément)*
20. **Imprévus & Urgences** *(complément)*

---

## Modèle 3 — Lire la Bible ou le Coran en 30 Jours

### Fonctionnement
L'utilisateur sélectionne son parcours au lancement :
- **Parcours Coran (30 jours) :** Découpage naturel en **30 Juz** (1 Juz / jour, soit ~20 pages/jour, ~35–45 min/jour). Possibilité de cocher par *Hizb* (demi-Juz matin / soir) et de noter une réflexion personnelle.
- **Parcours Bible (30 jours) :** Choix entre 2 modes réalistes (car lire toute la Bible intégrale en 30j exige ~40 chapitres/jour, ce qui décourage 90% des utilisateurs) :
  - *Mode Essentiel 30 jours (recommandé, ~20 min/jour)* : Nouveau Testament complet (~9 chapitres/jour) ou Évangiles + Psaumes + Proverbes.
  - *Mode Intensif Intégral (30 jours, ~2h/jour)* : 1 189 chapitres répartis en 30 blocs (~40 chapitres/jour).
- **Suivi commun :** Calendrier 30 cases (Jour 1 → Jour 30), chronomètre de lecture qui incrémente le temps accumulé, rattrapage automatique si 1 jour est manqué, et rappel quotidien via `NotificationService`.
