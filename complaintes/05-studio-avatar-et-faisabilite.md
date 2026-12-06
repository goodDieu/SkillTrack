# 05 — Studio, Personnalisation d'Avatar & Étude de Faisabilité

## Statut au 6 décembre 2026 (version 1.1.0)

Statuts : **Fait**, **Partiel**, **Non fait**, **Écarté**. Les retours d'origine ci-dessous ne sont pas modifiés.

| Point | Statut | Détail |
|---|---|---|
| 1. Les modèles ne changent pas l'application | **Fait** | Quatre thèmes appliqués en direct : Clair, Sombre, Ardoise, Sable. |
| 2. Pas d'aperçu des styles | **Fait** | Miniature de chaque thème dans l'écran Apparence. |
| 3. Retirer Exporter HTML | **Fait** | Export HTML supprimé du code et des traductions. |
| 4. Avatar réellement utilisé | **Fait** | Photo de profil dans l'en-tête et sur l'accueil, Réinitialiser revient aux initiales. |
| Studio renommé | **Fait** | L'écran s'appelle désormais Apparence. |
| Animations 3D ou pâte à modeler | **Écarté** | Hors de portée de Swing, comme l'indique l'étude de faisabilité. |

---

## Complaintes recueillies sur le Studio

1. **« Les templates ne changent pas le design de l'application elle-même »**
   - *Diagnostic honnête :* L'implémentation actuelle de `StudioPanel` applique les 4 styles uniquement à la vitrine HTML exportée — pas à l'application Swing. Pour un utilisateur lambda, cliquer sur « Claymation » ou « Papier découpé » dans un onglet *Design/Studio* et voir l'app rester identique ressemble à un **bug**.
2. **« La section Design ne laisse pas paraître un aperçu des styles »**
   - Les 4 cartes actuelles dans `StudioPanel` ne montrent qu'une minuscule bande bicolore de 44px de haut : impossible de ressentir le style avant de cliquer.
3. **« Retirer le bouton Exporter HTML »**
   - Signal utilisateur très clair : l'export HTML n'est pas ce que les utilisateurs attendent ici. Ils veulent **personnaliser leur app en direct**.
4. **« Activer une personnalisation d'avatar qui fonctionne vraiment »**
   - Aujourd'hui, l'avatar importé dans `StudioPanel` est stocké dans `template_asset`, mais le bouton de profil en haut à droite de [`MainFrame.java`](../src/main/java/com/skilltrack/ui/MainFrame.java#L269-L291) continue d'afficher de simples initiales dans un rond violet !

---

## Plan de correction concret pour le Studio (en Java 25 / Swing)

1. **Appliquer les 4 styles EN DIRECT sur l'app Swing (`ThemeEngine`) :**
   - Chaque style (`Papier découpé`, `Studio Sombre 3D`, `Vectoriel Net`, `Clay Doux`) modifie immédiatement les propriétés FlatLaf (`Panel.background`, `Component.borderColor`, `Button.arc`, `Component.arc`, couleurs d'accent, bordures de cartes, fond de sidebar et couleurs des graphes JFreeChart) + sauvegarde le choix en base (`template_settings`).
2. **Vrai aperçu visuel dans le Studio :**
   - Remplacer la mini-bande couleur par une **miniature illustrée** (rendu `BufferedImage` / vignette stylisée de chaque thème + carte de prévisualisation interactive qui reflète instantanément le style choisi, l'avatar et la bannière).
3. **Retirer « Exporter HTML »** (et garder uniquement **Appliquer le thème à l'app** + **Réinitialiser**).
4. **Avatar réellement fonctionnel partout :**
   - Lire `TemplateImageSlot.PROFILE_AVATAR` depuis `TemplateStudioService` dans `MainFrame.buildAccountButton()` (rond anti-aliasé `Ellipse2D` clippé dans `paintComponent`), dans `DashboardPanel` (en-tête de bienvenue) et dans `ProfileDialog`.
   - Dès qu'on importe ou réinitialise l'avatar dans le Studio (ou dans Mon Profil), `MainFrame.refreshAccountAvatar()` met à jour l'icône en temps réel !

---

## Étude de Faisabilité Technique (Vérité sans filtre)

| Demande | Faisable en Java 25 / Swing ? | Niveau d'effort | Limite / Risque honnête |
|---|---|---|---|
| **Bouton Copier code de récupération** | **OUI (Trivial)** | 2 heures | Aucun risque. Gain UX immédiat. |
| **Contours arrondis + design chaleureux** | **OUI (Très propre)** | 1 jour | FlatLaf gère nativement `arc`, ombres légères et couleurs. |
| **Avatar personnalisé en direct dans l'app** | **OUI (Très propre)** | 0,5 jour | Déjà stocké en BLOB chiffré via `V8`, il suffit de le brancher sur `MainFrame` & `DashboardPanel`. |
| **4 thèmes visuels appliqués à l'app + aperçus** | **OUI (Propre en 2D)** | 2–3 jours | **Attention :** On peut reproduire les *palettes, arrondis, ombres douces, contours vectoriels et textures*, **PAS** de vraies animations 3D WebGL ou physique claymation à 60fps en Swing. |
| **Donut charts + Journal des semaines** | **OUI (Natif via JFreeChart)** | 2 jours | `JFreeChart` est déjà inclus. Aucune dépendance à ajouter. |
| **Kanban 3 colonnes avec Drag & Drop** | **OUI (`TransferHandler`)** | 3–4 jours | Le drag & drop Swing fonctionne bien, mais demande du soin pour le rendu visuel du glisser (ghost card / zone de dépôt). |
| **Templates Langue (60 mots) & Lecture 30j** | **OUI (Moteur commun)** | 3–4 jours | Très propre si stocké comme packs JSON + tables de suivi génériques. |
| **Module Finances (20 catégories / 5 revenus / 10-20-30%)** | **OUI techniquement** | 4–6 jours | **Risque produit majeur :** C'est presque un deuxième logiciel entier (tables `budget_entry`, calculs mensuels, devises, rapports). À isoler dans un onglet/pack dédié. |
| **Vraies animations 3D / Claymation / Paper stop-motion fluides dans toute l'app** | **NON en Swing** | 4–8 semaines (refonte) | Nécessite une bascule UI vers **Tauri / Electron (React + CSS/WebGL/Lottie)** ou **Flutter Desktop**, en gardant le même modèle SQLite chiffré. |
