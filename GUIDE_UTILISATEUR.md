# Guide utilisateur SkillTrack

Ce guide décrit SkillTrack 1.1.0. Les libellés cités en gras sont ceux de l’interface en français ;
l’interface existe aussi en anglais (**Paramètres > Langue**).

## Installation

### Linux

Installez le paquet Debian avec `sudo apt install ./skilltrack_1.1.0_amd64.deb`, puis lancez
SkillTrack depuis le menu des applications ou avec la commande `skilltrack`.

### Windows

Deux possibilités :

- l’installeur `SkillTrack-1.1.0.msi` ou `SkillTrack-1.1.0.exe`, installé pour l’utilisateur courant
  sans droits d’administrateur ;
- la version portable `SkillTrack-1.1.0-windows-portable.zip` : décompressez-la puis lancez
  `SkillTrack.exe`, sans installation. Elle est utile si l’installation Windows se bloque, par
  exemple pendant une vérification SmartScreen.

Les installeurs ne sont pas signés avec un certificat Authenticode. Windows peut donc afficher
**Éditeur inconnu** ou un avertissement SmartScreen. Le nom NIKIEMA ARSEN du paquet est une
information descriptive, pas une signature vérifiée. Téléchargez SkillTrack uniquement depuis la
publication officielle du projet.

## Premier lancement

### Phrase secrète de la base

Avant l’écran de compte, la fenêtre **Déverrouiller SkillTrack** demande une phrase secrète
d’au moins 14 caractères. Elle chiffre les données locales dès le premier lancement et protège les
sauvegardes. Elle est différente du mot de passe de votre compte.

1. À la première ouverture, saisissez la phrase secrète, puis **Confirmez la phrase secrète**.
2. Aux ouvertures suivantes, saisissez la même phrase pour déverrouiller la base.
3. L’icône en forme d’œil, dans le champ, affiche ou masque la phrase pendant la saisie.

Cette phrase n’est pas enregistrée par l’application. Conservez-la dans un endroit sûr : si vous la
perdez, la base chiffrée et ses sauvegardes ne peuvent pas être récupérées, et il n’existe aucune
procédure de réinitialisation.

Si vous mettez à niveau une installation existante, la base et les sauvegardes en clair du dossier
de sauvegarde géré par SkillTrack sont converties au premier démarrage. Pour garder une copie
inchangée, faites au préalable une copie indépendante de vos données.

![Phrase secrète, thème sombre](docs/screenshots/reference/passphrase-sombre.png)

### Créer un compte

Si aucun compte n’existe, choisissez **Pas encore de compte ? Créer un compte**. Le formulaire
**Créer un compte** demande le nom, l’adresse électronique, l’objectif professionnel et le mot de
passe, à saisir deux fois. Validez avec **Créer mon espace**. Ce compte reste sur l’ordinateur et
ne nécessite aucun serveur.

Le mot de passe doit contenir 12 caractères minimum, avec majuscule, minuscule, chiffre et symbole.

À la création du compte, SkillTrack affiche un **Code de récupération** une seule fois. Le bouton
**Copier** le place dans le presse-papiers. Conservez-le en lieu sûr : il est indispensable pour
réinitialiser un mot de passe oublié.

### Se connecter

Saisissez l’adresse électronique et le mot de passe, puis **Se connecter**. Cochez **Se souvenir
de moi sur cet appareil** pour rouvrir la session automatiquement pendant 30 jours après la
dernière utilisation. La clé de session est conservée dans un fichier local accessible uniquement
à votre compte utilisateur ; ce n’est ni le mot de passe ni la phrase secrète. Lorsqu’une session
est mémorisée, l’écran de démarrage propose **Continuer avec la session mémorisée** et
**Restaurer une sauvegarde**. **Se déconnecter**, dans le menu du compte, supprime la session
mémorisée ; un changement ou une réinitialisation du mot de passe l’invalide aussi.

| Thème clair | Thème sombre |
|---|---|
| ![Connexion, thème clair](docs/screenshots/reference/connexion-clair.png) | ![Connexion, thème sombre](docs/screenshots/reference/connexion-sombre.png) |

## Compte et mot de passe

Le bouton du compte, en haut à droite, ouvre un menu : **Mon profil**, **Mes objectifs**,
**Parcours professionnel**, **Sécurité et mot de passe** et **Se déconnecter**.

### Changer le mot de passe

Choisissez **Sécurité et mot de passe**, onglet **Changer le mot de passe**. Saisissez l’adresse
électronique, le **Mot de passe actuel**, le **Nouveau mot de passe** et sa **Confirmation**, puis
**Mettre à jour**. Le lien **Générer un nouveau code de récupération** remplace l’ancien code ;
les comptes créés avant la version 1.1.0 doivent en générer un.

### Mot de passe oublié

Sur l’écran de connexion, choisissez **Mot de passe oublié ?**. Saisissez l’adresse du compte, le
**Code de récupération** et le nouveau mot de passe, puis **Réinitialiser le mot de passe**. Le
code est à usage unique : un nouveau code est affiché après la réinitialisation. Aucune demande
n’est envoyée par e-mail ; tout reste sur l’ordinateur.

Après 5 tentatives de connexion échouées, le compte est verrouillé 5 minutes, puis 10, 20, 40 et
60 minutes en cas de nouveaux échecs.

## Navigation

La barre latérale donne accès aux écrans **Tableau de bord**, **Défis**, **Objectifs**,
**Méthodes**, **Carrière**, **Programmes**, **Apparence**, **Notifications** et **Paramètres**.

Le bouton en bas de la barre (**Réduire le menu**) ou Ctrl+B la réduit à ses icônes ; le nom de
chaque écran apparaît alors au survol. Le même bouton (**Agrandir le menu**) ou Ctrl+B la rétablit.
SkillTrack retient ce choix d’un lancement à l’autre. Quand la fenêtre fait moins de 900 pixels de
large, la barre se réduit d’elle-même, puis reprend l’état choisi quand la fenêtre est de nouveau
assez large.

| Raccourci | Action |
|---|---|
| Ctrl+B | Réduire ou agrandir la barre latérale |
| Ctrl+D | Passer du thème clair au thème sombre, et inversement |
| Ctrl+F | Ouvrir l’écran Défis |

### Messages et confirmations

Les erreurs et confirmations s’affichent dans l’écran ou la fenêtre concernés, près du champ en
cause, qui est entouré et reçoit le focus. Un formulaire refusé reste ouvert et garde ce que vous
avez saisi. Une erreur disparaît à la prochaine action réussie ou dès que vous corrigez le champ ;
un message de réussite s’efface seul après quelques secondes.

Les actions destructives (suppression, remplacement d’un fichier, restauration, réinitialisation
du mot de passe, raccourcissement d’un programme) demandent une confirmation. Le bouton de
l’action est nommé (**Supprimer**, **Remplacer**, **Restaurer**, **Réinitialiser**,
**Raccourcir**) et **Annuler** est le bouton par défaut : Entrée ou Échap annulent.

## Tableau de bord

Le tableau de bord présente les **Défis actifs**, les **Défis résolus**, les défis résolus
**Cette semaine** et le **Taux de résolution**, deux anneaux **Défis par statut** et **Objectifs
par statut**, les **Objectifs prioritaires** et le **Journal des semaines**. Les flèches
**Semaine précédente** et **Semaine suivante** parcourent les semaines, **Cette semaine** revient
à la semaine en cours, et un clic sur un jour affiche ce qui a été accompli ce jour-là.

| Thème clair | Thème sombre |
|---|---|
| ![Tableau de bord, thème clair](docs/screenshots/reference/accueil-clair.png) | ![Tableau de bord, thème sombre](docs/screenshots/reference/accueil-sombre.png) |

## Défis

L’écran **Défis** affiche par défaut un tableau **Kanban** en trois colonnes : **À faire**,
**En cours** et **Terminé**. Le bouton **Tableau** affiche les mêmes défis sous forme de liste. Le champ de recherche (titre ou catégorie) et le filtre **Tous les statuts** aident à retrouver un défi.

- **Nouveau défi** ouvre le formulaire complet : titre, catégorie, difficulté et description.
- **Ajouter une tâche**, sous une colonne, crée un défi dans cette colonne : saisissez le titre
  puis Entrée.
- Glissez une carte d’une colonne à l’autre, ou utilisez ses flèches **Déplacer à gauche** et
  **Déplacer à droite**.
- L’épingle d’une carte l’ajoute aux priorités, trois au maximum (**Priorités 1/3**). **Afficher
  uniquement les priorités** masque les autres cartes.
- Le menu **Plus d’actions** d’une carte propose **Détails et démarches**, **Modifier**,
  **Ajouter une démarche**, **Abandonner** et **Supprimer**. Un double-clic sur une carte ouvre
  ses détails.
- Les défis abandonnés sont rangés dans **Archives**, d’où **Remettre à faire** les ramène dans
  la première colonne.

| Thème clair | Thème sombre |
|---|---|
| ![Défis, thème clair](docs/screenshots/reference/defis-clair.png) | ![Défis, thème sombre](docs/screenshots/reference/defis-sombre.png) |

### Documenter une démarche

Dans les détails du défi, choisissez **Ajouter une démarche**. Décrivez l’essai, choisissez son
**Résultat** (**Échec**, **Partiel** ou **Succès**), ajoutez des notes et, si vous cochez
**Renseigner le temps passé**, la durée.

### Résoudre un défi

Un défi ne passe à **Résolu** qu’après au moins une démarche dont le résultat est **Succès**. Si
vous déposez dans **Terminé** une carte qui n’en a pas encore, la fenêtre **Clôturer** demande le
**Résultat obtenu** et le **Temps passé (minutes)**, puis enregistre la démarche réussie et résout
le défi en une seule fois.

## Objectifs et jalons

Dans **Objectifs**, **Nouvel objectif** crée un objectif avec son titre, son type (**Court terme**,
**Moyen terme**, **Long terme**), sa date de début, son échéance (date et heure), sa priorité, ses
compétences liées et sa description. La date d’échéance ne peut pas précéder la date de début. Un
motif est demandé avant de marquer un objectif comme **Abandonné** ; le statut **Atteint** valide
tous les jalons et fixe la progression à 100 %.

Sélectionnez un objectif puis **Jalons et progression** (ou double-cliquez sur la ligne) :

- **Ajouter un jalon** ajoute une étape ;
- **Marquer / décocher** change son état ;
- **Modifier le jalon** (ou un double-clic) renomme le jalon et, s’il est fait, corrige sa **Date
  de réalisation**, qui ne peut pas être dans le futur ;
- **Supprimer le jalon** le retire après confirmation ; les jalons suivants sont renumérotés et la
  progression est recalculée.

Les jalons d’un objectif créé par un programme sont les jours de ce programme. Ils sont en lecture
seule dans cette fenêtre et se modifient depuis l’écran **Programmes**.

| Objectifs, thème clair | Jalons, thème sombre |
|---|---|
| ![Objectifs, thème clair](docs/screenshots/reference/objectifs-clair.png) | ![Jalons, thème sombre](docs/screenshots/reference/dialogue-jalons-sombre.png) |

## Programmes

L’écran **Programmes** crée un parcours sans modèle ni valeur préremplie. Sous **Construire mon
programme**, saisissez un **Nom**, une **Durée (jours)** de 1 à 366 et exactement une étape par
jour, une ligne par étape, puis **Créer le programme**. SkillTrack crée un objectif avec un jalon
pour chaque jour.

1. **Consultation** : choisissez un programme dans **Mes programmes** ; l’étape du jour, la série,
   le temps cumulé et l’avancement s’affichent.
2. **Validation** : **Marquer l’étape comme terminée** coche le jalon du jour, visible aussi dans
   **Objectifs** et sur le tableau de bord.
3. **Chronomètre** : **Démarrer le chrono**, puis **Arrêter et enregistrer** consigne le temps et
   une note facultative.
4. **Report** : les jours manqués restent disponibles ; l’écran indique le retard sans rien
   perdre.
5. **Modification** : **Modifier le programme** change le nom, la durée et les étapes. La
   progression des jours conservés est gardée. Réduire la durée demande confirmation
   (**Raccourcir**) et efface les jalons et le temps des jours supprimés.
6. **Suppression** : **Supprimer le programme** retire aussi l’objectif, ses jalons et le temps
   enregistré.

![Programmes, thème clair](docs/screenshots/reference/programmes-clair.png)

## Méthodes et carrière

Dans **Méthodes**, **Nouvelle méthode** rattache une solution à un défi existant, avec une
description, un extrait de code, des sources et la case **Méthode validée**. **Exporter en
Markdown** enregistre la méthode sélectionnée dans un fichier ; si le fichier existe, SkillTrack
demande avant de le **Remplacer**.

Dans **Carrière**, **Modifier mon profil** met à jour votre objectif professionnel, et **Ajouter
une compétence** gère vos compétences avec un **Niveau actuel** et un **Niveau cible** de 1 à 5.

## Apparence

L’écran **Apparence** propose quatre thèmes : **Clair** (gris neutres, accent bleu), **Sombre**
(fond sombre, contraste élevé), **Ardoise** (gris froids, accent indigo) et **Sable** (gris chauds,
accent prune). Le thème choisi s’applique immédiatement ; **Enregistrer** le conserve pour les
prochains lancements.

**Photo de profil** : **Choisir une photo** importe une image PNG, JPG ou GIF de 10 Mo au plus,
affichée dans l’en-tête et sur l’accueil ; **Réinitialiser** revient aux initiales. La section
**Images personnelles** accepte une bannière et une texture de carte.

Ctrl+D, le bouton en bas de la barre latérale et **Paramètres > Apparence** basculent aussi entre
clair et sombre ; l’écran Apparence suit ce changement.

| Thème clair | Thème sombre |
|---|---|
| ![Apparence, thème clair](docs/screenshots/reference/apparence-clair.png) | ![Apparence, thème sombre](docs/screenshots/reference/apparence-sombre.png) |

## Notifications

La boîte de réception crée un rappel pour les objectifs planifiés ou en cours dont l’échéance est
passée ou arrive dans les sept jours, ainsi qu’un récapitulatif par semaine. Un rappel n’est créé
qu’une fois par objectif, et le récapitulatif une fois par semaine : une notification supprimée ne
revient pas. Vous pouvez **Marquer comme lu**, **Tout marquer comme lu** ou **Supprimer la
notification**. Un double clic sur une notification la marque aussi comme lue.

Ces notifications sont créées en arrière-plan pendant que l’application est ouverte : toutes les
minutes, SkillTrack vérifie les échéances du profil connecté. Un rappel qui devient dû pendant la
session apparaît donc dans la pastille au plus tard une minute après, sans ouvrir l’écran
**Notifications**. Si cet écran est ouvert, sa liste se met à jour et garde la notification
sélectionnée et la position de défilement. La vérification s’arrête à la déconnexion et reprend à
la connexion suivante.

Une pastille rouge sur l’entrée **Notifications** de la barre latérale indique le nombre de
notifications non lues (99+ au-delà de 99). Elle se place à droite du libellé quand la barre est
agrandie et en haut à droite de l’icône quand elle est réduite ; l’infobulle l’annonce aussi, par
exemple « Notifications, 3 non lues ». La pastille disparaît quand tout est lu. Elle se met à jour
sans redémarrer : à la création d’un rappel ou du récapitulatif, quand vous marquez ou supprimez
une notification, et à chaque vérification en arrière-plan.

| Barre agrandie | Barre réduite |
|---|---|
| ![Pastille, barre agrandie](docs/screenshots/verification/badge-notifications/fr-agrandie-clair.png) | ![Pastille, barre réduite](docs/screenshots/verification/badge-notifications/fr-reduite-infobulle-clair.png) |

Dans **Paramètres > Canaux de notification**, vous pouvez activer une ou plusieurs sorties pour les
nouveaux rappels d’échéance et récapitulatifs. Chaque notification y est envoyée une seule fois, au
moment de sa création :

- **Activer l’e-mail** : **Serveur SMTP**, **Port**, **Identifiant (facultatif)**, **Mot de passe
  SMTP**, **Adresse expéditeur** et **Adresse destinataire**. Le mode par défaut utilise STARTTLS
  (souvent le port 587) ; cochez **SSL/TLS implicite** pour un serveur configuré ainsi (souvent le
  port 465).
- **Activer Telegram** : **Jeton du bot** et **Identifiant de conversation**. Le bot doit avoir
  accès à cette conversation.
- **Activer les notifications système** : utilise la zone de notification du bureau si elle est
  prise en charge.
- **Enregistrer dans un fichier** : ajoute les messages au **Fichier de journal** choisi.

**Enregistrer** conserve les réglages ; **Enregistrer et tester les canaux actifs** envoie en plus
une notification de test. En cas d’erreur, le premier champ concerné est affiché et sélectionné.
Les identifiants SMTP et le jeton Telegram sont chiffrés dans les paramètres locaux ; la protection
du compte système reste nécessaire.

## Paramètres et sauvegardes

L’écran **Paramètres** regroupe **Apparence** (**Clair** ou **Sombre**), **Langue**, **Canaux de
notification** et **Sauvegardes locales**.

![Sauvegardes locales, thème clair](docs/screenshots/reference/parametres-sauvegardes-clair.png)

**Créer une sauvegarde** enregistre une copie chiffrée de la base dans le dossier `backups`
indiqué à l’écran. Les sauvegardes utilisent la phrase secrète de la base, et celles de plus de 30
jours sont supprimées automatiquement.

**Préparer la restauration** remplace la base par la sauvegarde sélectionnée au prochain lancement
de SkillTrack (confirmation **Restaurer**). Cette restauration utilise la phrase secrète de
l’installation actuelle.

**Exporter les données en JSON** enregistre les tables métier dans un fichier. Cet export est en
clair, n’est pas chiffré, ne contient ni empreintes ni sels de mots de passe et ne permet pas de
restaurer la base. Protégez ce fichier comme toute copie de données personnelles.

### Transférer ses données vers un autre ordinateur

Copiez un fichier de sauvegarde `.db` vers l’autre ordinateur, ouvrez SkillTrack et choisissez
**Restaurer une sauvegarde** sur l’écran de connexion. Saisissez la phrase secrète qui a servi à
créer cette sauvegarde ; elle peut être différente de celle de la nouvelle installation.
SkillTrack vérifie le fichier, crée une sauvegarde de sécurité de la base locale, puis restaure les
données et les rechiffre avec la phrase de la nouvelle installation. Connectez-vous ensuite avec le
compte présent dans la sauvegarde.

Les données se trouvent dans :

- Windows : `%APPDATA%\SkillTrack\`
- Linux : `~/.local/share/SkillTrack/`
