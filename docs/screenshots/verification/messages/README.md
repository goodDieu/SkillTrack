# Messages en ligne et jalons

Captures prises dans l'application réelle (Xvfb, profil temporaire).

- `prog-erreur.png`, `prog-succes.png` : durée invalide signalée sur le champ, puis création réussie ; l'erreur a disparu.
- `sombre-programmes-erreur.png` : même erreur en thème sombre.
- `of-erreur2.png` : formulaire d'objectif resté ouvert, champ titre signalé.
- `jalons-programme-clair.png` : jalons d'un programme en lecture seule.
- `ed-date-err.png` : date de réalisation future refusée près du champ.
- `suppression-jalon.png` : suppression d'un jalon, progression recalculée (33 % vers 50 %).
- `inscription-erreur-puis-saisie.png`, `auth-long-c.png` : connexion et inscription.

## Cycle erreur, correction, succès (décembre 2026)

Application réelle sous Xvfb, profil temporaire, fenêtre 1280 x 800 (et 1024 x 700 pour
Programmes). Thème sombre, puis bascule à chaud vers le clair, puis retour au sombre.

Largeur et mise en page :

- `sombre-programmes-1024-erreur.png` : Programmes à la largeur minimale avec une erreur ; plus de
  barre horizontale, la rangée Mes programmes passe à la ligne.
- `clair-programme-avant-ligne-reservee.png` puis `clair-programme-erreur-correction-succes.png` :
  avant, le bouton Créer remontait quand l'erreur disparaissait ; après, la ligne du message est
  réservée et rien ne bouge.
- `sombre-notifications-tableau-stable.png` : le message de page ne pousse plus le tableau.

Thème sombre :

- `sombre-defi-erreur-puis-correction.png`, `sombre-defi-succes.png`
- `sombre-methode-erreur-puis-correction.png`, `sombre-methode-succes.png`
- `sombre-competence-correction-succes.png` (Carrière)
- `sombre-objectif-date-invalide.png`
- `sombre-jalon-modifier-erreur-puis-succes.png`, `sombre-jalon-supprime.png`
- `sombre-parametres-erreur-correction-succes.png` : le premier champ en erreur revient à l'écran.
  Le chemin du fichier de journal, qui pointait vers le profil de test temporaire, est masqué.
- `sombre-apparence-erreur-photo-puis-succes.png` : image refusée expliquée en français, puis photo
  acceptée ; `sombre-apparence-enregistrement.png` : succès après l'enregistrement.
- `sombre-historique-demarches-vide.png`, `sombre-phrase-secrete-oeil-dans-champ.png`

Thème clair, après bascule à chaud :

- `clair-defi-apres-bascule.png`, `clair-methode-et-carriere.png`, `clair-profil-erreur-correction.png`
- `clair-jalons-ajout-modification-suppression.png`
- `clair-notifications-parametres-apparence.png` : bouton Clair marqué dans Paramètres.
- `bascule-chaud-erreur-apparence-et-parametres.png` : retour au sombre avec une erreur affichée ;
  le message garde un contraste lisible, Sombre est marqué dans Paramètres.

Inscription :

- `inscription-legende-fr-en-clair-sombre.png` : légende du mot de passe repliée, FR et EN, clair et
  sombre ; `sombre-mot-de-passe-legende.png` : même légende dans Changer le mot de passe.
- `inscription-titre.png` : titre Créer un compte, puis Connexion au retour.
