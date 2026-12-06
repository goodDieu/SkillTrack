# 06 — Brainstorming Produit, Stress-Test & Stratégie de Vente

## Statut au 6 décembre 2026 (version 1.1.0)

Statuts : **Fait**, **Partiel**, **Non fait**, **Écarté**. Les retours d'origine ci-dessous ne sont pas modifiés.

| Point | Statut | Détail |
|---|---|---|
| Parcours guidés en packs JSON | **Écarté** | Remplacés par des programmes définis par l'utilisateur. |
| Bilan du dimanche | **Partiel** | Récapitulatif hebdomadaire dans les notifications et journal des semaines ; pas d'écran rituel. |
| Reste à vivre par jour | **Écarté** | Dépend du module Finances, non prioritaire. |
| Mode anti-procrastination | **Partiel** | Chronomètre de Programmes ; pas de session de 25 min sur une carte. |
| Version mobile | **Non fait** | Horizon V2. |
| Monétisation et plan commercial | **Non fait** | Hors du périmètre du code. |
| Corriger les blocages de confiance | **Partiel** | Sécurité P0, bouton Copier et installeurs faits ; signature Authenticode non faite. |

---

## 1. Stress-Test Impitoyable (Ce qu'il faut corriger dans ta vision)

Regarde objectivement les retours que tu viens de récolter :
- *RU (Restaurant Universitaire)*, *bien-être moto*, *eFootball*, *envoi de famille*, *bourse*, *lire la Bible/Coran en 30 jours*, *apprendre une langue*, *sécuriser ses finances*.

**Ce que ça révèle (c'est énorme) :**
Tu n'es plus en train de construire un « journal d'apprentissage pour développeurs ». Tes vrais testeurs sont des **étudiants et jeunes actifs francophones (notamment en Afrique de l'Ouest)** qui veulent **reprendre le contrôle de leur vie quotidienne hors-ligne** : études, discipline personnelle, budget mensuel serré et vie spirituelle !

**Le piège mortel à éviter :**
Si tu empiles 5 fonctionnalités à moitié finies (un faux Notion + un faux Duolingo + un faux YNAB + un faux YouVersion) en gardant un positionnement flou « journal d'apprentissage », tu vas te faire écraser sur chaque terrain par des apps gratuites.

**L'angle gagnant (qui rend ton produit unique) :**
> **SkillTrack = Le « Compagnon de Discipline & Budget 100% Hors-Ligne » pour Étudiants & Jeunes Actifs.**
> *Zéro abonnement obligatoire, zéro connexion requise, données chiffrées sur ton PC, pensé pour ta vraie réalité (bourse, RU, moto, études, défis 30 jours).*

---

## 2. Brainstorming de Fonctionnalités à Forte Rétention (Utiles, pas Gadgets)

1. **Système de « Parcours Guidés 30/60/90 jours » (Packs importables)**
   - Au lieu de coder chaque thème en dur, crée un format de **Pack JSON** (ex. `Langue Anglais 30j`, `Coran 30j`, `Bible 30j`, `Révision Examens 30j`, `Zéro Dette Étudiant`). Demain, tu pourras vendre ou distribuer de nouveaux packs sans recompiler l'application !
2. **Bilan du Dimanche (Revue hebdomadaire guidée en 3 minutes)**
   - Chaque dimanche soir, SkillTrack propose un écran rituel : *Tes 3 victoires de la semaine · Temps investi · État de ton caisson d'épargne (10/20/30%) · Tes 3 priorités pour la semaine prochaine*. C'est ça qui crée une vraie habitude.
3. **Simulateur « Reste à vivre par jour » (dans Finances)**
   - Au-delà du caisson 10/20/30%, afficher en gros : **« Tu peux dépenser 1 450 FCFA / jour jusqu'au 30 du mois sans toucher ton épargne »**. Simple, brutal, ultra-utile pour un étudiant.
4. **Mode « Anti-Procrastination » (Session 25 min + verrouillage de focus)**
   - Chrono intégré sur une tâche Kanban ou un objectif (Langue/Lecture) qui alimente automatiquement le temps accumulé et les graphes de l'Accueil.
5. **Version Mobile Companion (horizon V2)**
   - **Réalité business :** Les dépenses quotidiennes (RU, collation, essence, eFootball) et la lecture 30 jours se font **sur téléphone**, pas sur un PC de bureau ! Si le module Finances doit exploser, pense très tôt à une **app Android Flutter/Capacitor** synchronisée localement (Wi-Fi local / backup chiffré QR/fichier) avec SkillTrack Desktop.

---

## 3. Aspects Ventes & Monétisation (Comment vraiment encaisser)

### Pourquoi quelqu'un paierait alors que Notion / Excel / Duolingo sont gratuits ?
1. **100% Hors-Ligne & Ultra-Rapide :** Notion sur une connexion instable ou sans forfait data est inutilisable. SkillTrack marche partout sans internet.
2. **Prêt à l'emploi pour LEUR réalité :** Notion est une page blanche intimidante ; personne n'a un template Notion prêt avec *RU, bien-être moto, bourse, envoi de famille, caisson 10/20/30% et Bible/Coran 30j*.
3. **Confidentialité absolue :** Leurs finances, leurs défis personnels et leur journal restent chiffrés sur leur machine — zéro cloud, zéro revente de données.

### Modèles de Monétisation réalistes (Marché Francophone / Afrique + Diaspora)

| Modèle | Offre & Prix indicatif | Verdict |
|---|---|---|
| **1. Freemium + Licence « À Vie » (Recommandé en V1)** | **Gratuit :** Accueil + Kanban 3 colonnes + 1 objectif actif + 1 thème clair/sombre.<br>**SkillTrack Pro (paiement unique) :** **3 000 – 5 000 FCFA** (Afrique de l'Ouest via Orange Money / Wave / Moov Money) ou **9 € – 15 €** (Europe/Diaspora via Gumroad/LemonSqueezy) → Débloque le module Finances complet, les 4 thèmes Studio, tous les Parcours 30/60/90j illimités et les sauvegardes chiffrées avancées. | **Meilleur taux de conversion.** Les étudiants détestent les abonnements mensuels par carte bancaire ; un paiement unique Mobile Money passe tout seul. |
| **2. Boutique de Packs de Parcours** | Packs spécialisés à **1 000 – 2 000 FCFA** (ex. *Pack Prépa Concours*, *Pack Anglais Pro 90j*, *Pack Gestion Salaire Premier Emploi*). | Excellent complément une fois la base installée (500+ utilisateurs). |
| **3. Licences Campus / Associations / Écoles** | Vendre des licences groupées (ex. **50 000 – 150 000 FCFA / promo**) à des BDE, clubs informatiques, universités ou associations étudiantes pour équiper leurs étudiants en suivi de projets & discipline. | **Le raccourci B2B le plus rentable** pour encaisser vite sans courir après 100 ventes individuelles. |

### Plan d'action commercial concret (Les 30 prochains jours)
1. **Corriger d'abord les blocages de confiance :**
   - P0 sécurité (**Track A**), bouton **Copier**, installateur rapide (fait !), signature Authenticode dès les premiers revenus.
2. **Recruter 15–20 bêta-testeurs étudiants (même cible que tes retours actuels) :**
   - Crée un petit groupe WhatsApp/Telegram fermé. Donne-leur la version gratuite avec Kanban + Finances 10/20/30% + 1 parcours au choix en échange de 3 retours honnêtes par semaine.
3. **Valider la volonté de payer AVANT de coder 6 mois de fonctionnalités :**
   - Ajoute une page *« Débloquer SkillTrack Pro »* ou propose une prévente à **2 500 FCFA** à tes 20 premiers testeurs. Si **au moins 5 sur 20** sortent réellement leur téléphone pour payer via Wave/Orange Money, tu as un vrai produit rentable. S'ils disent tous *« c'est cool mais je paierai pas »*, ajuste la proposition de valeur avant d'investir plus de code !
4. **Distribution organique à 0 FCFA :**
   - Courtes vidéos TikTok / Reels / YouTube Shorts (30s) montrant : *« Comment je gère ma bourse + mon RU + mes défis sur mon PC sans internet »* avec lien direct vers la page de téléchargement.
