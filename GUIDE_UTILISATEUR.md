# Guide utilisateur SkillTrack

## Installation sur Windows

L’installeur MSI actuel n’est pas signé avec un certificat Authenticode. Windows peut donc afficher **Éditeur inconnu** ou un avertissement SmartScreen. Le nom NIKIEMA ARSEN du paquet est une information descriptive, pas une signature vérifiée. Téléchargez l’installeur uniquement depuis la publication officielle du projet; la signature pourra être ajoutée quand un certificat de signature sera configuré.

## Premier lancement

Avant l’écran de compte, SkillTrack demande une **phrase secrète de base de données** d’au moins 14 caractères. C’est normal même si vous n’avez pas encore de compte : elle chiffre les données locales dès le premier lancement et protège les sauvegardes. Elle est différente du mot de passe de votre compte SkillTrack :

1. À la première ouverture, saisissez la phrase secrète et confirmez-la.
2. Aux ouvertures suivantes, saisissez la même phrase pour déverrouiller la base et ses sauvegardes.
3. Utilisez l’icône en forme d’œil pour afficher temporairement la phrase pendant la saisie; l’icône permet ensuite de la masquer de nouveau.

Cette phrase n’est pas enregistrée par l’application. Conservez-la dans un endroit sûr : si vous la perdez, la base chiffrée et ses sauvegardes ne pourront pas être récupérées. Il n’existe pas de procédure de réinitialisation de cette phrase.

Si vous mettez à niveau une installation existante, la base et les sauvegardes en clair du dossier de sauvegarde géré par SkillTrack sont converties au premier démarrage. Pour garder une copie inchangée ou pouvoir revenir à l’ancienne version, faites au préalable une copie indépendante de vos données et conservez-la dans un endroit protégé.

Après le déverrouillage, si aucun compte n’existe encore, créez un compte local : nom, adresse électronique, objectif professionnel et mot de passe. Ce compte ne nécessite aucun serveur.

Le mot de passe doit contenir au moins 12 caractères, avec une majuscule, une minuscule, un chiffre et un symbole.

Lors des ouvertures suivantes, connectez-vous avec l’adresse électronique et le mot de passe configurés.
L’icône en forme d’œil dans les champs permet aussi d’afficher temporairement le mot de passe du compte pendant la saisie.
À la connexion, cochez **Se souvenir de moi sur cet appareil** pour rouvrir votre session automatiquement sur cet ordinateur pendant 30 jours après la dernière utilisation. La clé de session est conservée dans un fichier local accessible uniquement à votre compte utilisateur et n’est ni le mot de passe de connexion ni la phrase de chiffrement. Lorsqu’une session est mémorisée, SkillTrack affiche une fenêtre de démarrage avec **Continuer avec la session mémorisée** et **Restaurer une sauvegarde**. Utilisez **Se déconnecter** pour supprimer cette session mémorisée. Un changement ou une réinitialisation du mot de passe l’invalide également.

Au premier chargement, les réglages de notification sont initialisés avec des valeurs par défaut. Un message **Impossible de charger la configuration** n’est pas attendu; il indique un problème de lecture de la configuration locale ou de sa clé de chiffrement. Si ce message apparaît, les boutons d’enregistrement et de test restent désactivés pour éviter d’écraser des données qui n’ont pas pu être lues.

## Changer le mot de passe

Dans l’écran du compte, choisissez **Changer le mot de passe**, saisissez votre adresse électronique, votre mot de passe actuel et le nouveau mot de passe deux fois.

## Mot de passe oublié

Depuis l’écran de connexion, choisissez **Mot de passe oublié ?**. Saisissez l’adresse du compte local et choisissez un nouveau mot de passe. Cette réinitialisation reste locale à l’ordinateur : aucune demande d’e-mail n’est envoyée.

![Inscription](docs/screenshots/auth-registration.png)

![Connexion](docs/screenshots/auth-login.png)

![Mot de passe oublié](docs/screenshots/auth-forgot-password.png)

## Tableau de bord

Le tableau de bord présente les défis actifs, les défis résolus, les résolutions de la semaine et le taux de résolution. La courbe reflète les défis réellement résolus au cours des sept derniers jours. Les icônes de navigation et d’action ont une infobulle descriptive au survol.

![Tableau de bord](docs/screenshots/dashboard-home.png)

## Barre latérale

Le bouton en bas de la barre latérale (infobulle « Réduire le menu ») ou le raccourci Ctrl+B réduit la barre à ses icônes ; le nom de chaque écran apparaît alors au survol. Le même bouton (« Agrandir le menu ») ou Ctrl+B la rétablit. SkillTrack retient ce choix d’un lancement à l’autre. Quand la fenêtre fait moins de 900 pixels de large, la barre se réduit d’elle-même, puis reprend l’état choisi quand la fenêtre est de nouveau assez large. Ctrl+D bascule entre les thèmes clair et sombre.

## Créer un défi

1. Sélectionnez **Défis**.
2. Cliquez sur **Nouveau défi**.
3. Renseignez le titre, la catégorie, la difficulté et la description.
4. Utilisez la recherche et le filtre de statut pour retrouver un défi. Double-cliquez sur une ligne ou sélectionnez **Détails et démarches** pour ouvrir son historique.
5. Les actions **Modifier**, **Ajouter une démarche**, **Résoudre**, **Abandonner** et **Supprimer** s’appliquent au défi sélectionné.

## Documenter une démarche

Dans les détails du défi, sélectionnez **Ajouter une démarche**. Enregistrez la description de l’essai, son résultat, des notes et, facultativement, le temps passé. Une démarche réussie est la condition nécessaire pour résoudre un défi.

## Résoudre un défi

Le défi ne peut passer à **RÉSOLU** qu'après l'ajout d'au moins une démarche dont le résultat est **SUCCÈS**.

## Créer un objectif

Dans **Objectifs**, créez un objectif avec son type, sa date de début, sa date d’échéance et son heure d’échéance sélectionnables, sa priorité et sa description. La date cible ne peut pas précéder la date de début. Ouvrez **Jalons et progression** pour ajouter, cocher ou décocher une étape. Un jalon sélectionné peut aussi être supprimé après confirmation; les jalons suivants sont renumérotés. Les jours d’un programme se modifient depuis **Programmes**. Passer le statut à **ATTEINT** valide automatiquement tous les jalons et fixe sa progression à 100 %. Un motif est demandé avant de marquer un objectif comme abandonné.

## Notifications

La boîte de réception génère un rappel local pour les objectifs planifiés ou en cours dont l’échéance est passée ou arrive dans les sept jours. Vous pouvez marquer une notification comme lue, tout marquer comme lu ou supprimer une entrée. Un rappel n’est créé qu’une seule fois par objectif.

Dans **Paramètres > Canaux de notification**, vous pouvez activer une ou plusieurs sorties pour les nouveaux rappels d’échéance :

- **E-mail** : configurez l’hôte et le port SMTP, les adresses d’expéditeur et de destinataire et, si nécessaire, l’identifiant et le mot de passe SMTP. Le mode par défaut utilise STARTTLS (souvent le port 587) ; cochez SSL/TLS implicite pour un serveur configuré ainsi (souvent le port 465).
- **Telegram** : renseignez le jeton du bot et l’identifiant de la conversation. Le bot doit avoir accès à cette conversation.
- **Notifications système** : utilise la zone de notification du bureau si l’environnement graphique la prend en charge.
- **Journal fichier** : ajoute les messages dans le fichier de votre choix.

Enregistrez puis utilisez **Enregistrer et tester les canaux actifs** pour vérifier les sorties activées. Les identifiants SMTP et le jeton Telegram sont chiffrés dans les paramètres locaux ; la protection du compte système et du dossier local reste nécessaire. Les stratégies d’autres événements (récapitulatif hebdomadaire, inactivité ou défi stagnant) ne génèrent pas encore de rappels dans cette version.

## Sauvegarde

Dans **Paramètres**, créez une copie chiffrée de la base et consultez les sauvegardes existantes. Elles utilisent la phrase secrète de la base, sont conservées dans le dossier `backups` et les copies de plus de 30 jours sont supprimées automatiquement. Le thème clair ou sombre est également mémorisé entre les lancements.

Pour transférer vos données vers un autre ordinateur, copiez une sauvegarde `.db` vers celui-ci, ouvrez SkillTrack puis choisissez **Restaurer une sauvegarde** sur l’écran de connexion. Saisissez la phrase secrète qui a servi à créer cette sauvegarde; le champ de saisie apparaît dans la fenêtre. Elle peut être différente de la phrase de la nouvelle installation. SkillTrack vérifie le fichier, crée une sauvegarde de sécurité de la base locale, puis restaure les données. Vous pourrez ensuite vous connecter avec le compte présent dans la sauvegarde; aucun compte en ligne n’est nécessaire.

La nouvelle installation conserve sa propre phrase secrète de base : après restauration, la sauvegarde importée est rechiffrée avec cette phrase. Gardez donc cette phrase pour les prochains démarrages. La phrase de la sauvegarde reste nécessaire pour l’importer, mais n’est pas enregistrée par l’application. Une restauration remplace les données locales; la copie de sécurité créée avant le remplacement est conservée dans le dossier local `backups`.

Dans **Paramètres**, sélectionnez une sauvegarde de cette installation puis choisissez **Préparer la restauration** pour remplacer la base à la prochaine ouverture de SkillTrack. Cette restauration locale exige la phrase secrète de la base.

Choisissez **Exporter les données en JSON** pour enregistrer les tables métier dans un fichier JSON. Cet export est en clair, n’est pas chiffré par la phrase secrète, ne contient pas les empreintes, sels ou paramètres associés aux mots de passe et ne peut pas être utilisé pour restaurer directement la base. Protégez ce fichier comme toute autre copie de vos données personnelles.

## Méthodes et carrière

Dans **Méthodes**, associez une solution à un défi, décrivez-la, conservez un extrait et ses sources, puis marquez-la comme validée. Une méthode peut être exportée en Markdown.

Dans **Carrière**, mettez à jour votre objectif professionnel et gérez vos compétences avec un niveau actuel et un niveau cible de 1 à 5.


## Programmes personnalisés

La section **Programmes** vous permet de créer un parcours sans modèle ni valeur préremplie. Saisissez un nom, une durée de 1 à 366 jours et une étape par jour, une ligne par étape. SkillTrack crée un objectif avec un jalon pour chaque étape.

### Fonctionnement

1. **Création** : donnez un nom, indiquez le nombre de jours et entrez exactement une étape par jour.
2. **Consultation et modification** : choisissez un programme dans la liste; **Modifier le programme** permet de changer le nom, la durée et les étapes. La progression des jours conservés est gardée.
3. **Réduction de durée** : après confirmation, les jalons et sessions des jours supprimés sont effacés.
4. **Chronomètre de session** : utilisez le bouton **Démarrer le chrono**, puis **Arrêter et enregistrer** pour consigner le temps et une note facultative.
5. **Validation** : sélectionnez une étape puis marquez-la comme terminée. Son jalon se met à jour dans les objectifs et sur le tableau de bord.
6. **Suppression** : **Supprimer le programme** retire aussi l’objectif, ses jalons et le temps enregistré.
7. **Report** : les étapes manquées restent disponibles; la progression n’est pas perdue.

## Version portable sur Windows

Pour tester ou utiliser SkillTrack sans passer par le service d’installation Windows (qui peut se figer si une instance tourne en arrière-plan ou lors des vérifications SmartScreen), utilisez directement la version portable `dist\SkillTrack\SkillTrack.exe` : elle se lance sans installation.