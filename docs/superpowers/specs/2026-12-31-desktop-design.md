# Remote for NAD C 338 0.3.0 : app pour ordinateur

Date : 2026-12-31. Statut : à valider. L'approche (code partagé) est validée.
Les points marqués **(choix proposé)** sont des décisions de rédaction, pas des demandes explicites.

![Brouillon : l'écran actuel dans une fenêtre d'ordinateur](2026-12-31-desktop-draft.png)

Cette image vient d'un brouillon jetable lancé sous Linux, pas d'une maquette. Il a confirmé que les écrans de l'app Android s'affichent sur ordinateur presque sans retouche.

## Intention

Rendre la télécommande disponible sur les appareils courants, quand c'est possible gratuitement. NAD ne propose plus son app officielle sur Google Play.

## Objectifs

- Une app Windows, essayée avec un vrai C 338, puis Mac et Linux.
- Le même écran et les mêmes règles que sur Android, avec un seul code à corriger.
- Rien ne change pour les utilisateurs Android, à part le nouveau nom déjà prévu.

## Hors périmètre

App iPhone, page web pour iPhone et iPad, widget et bouton de réglages rapides, icône près de l'horloge, raccourcis clavier quand l'app n'est pas au premier plan, lancement au démarrage, mise à jour automatique, magasins d'applications, Mac à processeur Intel, Windows ou Linux 32 bits.

## À éviter

- Une montée brutale du son par la molette, un pavé tactile ou une touche maintenue.
- Une régression sur Android.
- Laisser croire que les versions Mac et Linux ont été testées avec un ampli.

## Contraintes

Aucun paiement, donc aucune signature reconnue par Microsoft ou Apple. L'app Android ne gagne aucune dépendance. Textes en français et en anglais, ni traceur ni compte, licence GPL-3.0-or-later.

## Ce que voit l'utilisateur

### Fenêtre

- La façade verticale, 420 × 820 à la première ouverture, réduite si l'écran est plus petit. Taille minimale 360 × 560.
- Élargie, elle passe d'elle-même à la disposition horizontale, comme une tablette.
- Taille et position sont retenues. Si l'écran qui la contenait n'est plus là, la fenêtre revient sur l'écran principal.
- Fermer la fenêtre quitte l'app.

### Commandes

| Geste | Effet |
|---|---|
| Glisser en cercle sur le bouton de volume | Comme au doigt sur Android |
| Molette au-dessus du bouton de volume | 1 dB par cran |
| Flèches haut et bas | 1 dB |
| M | Coupe ou remet le son |
| Échap | Ferme MENU |
| Tab, puis Entrée ou Espace | Parcourt et actionne les boutons ; celui qui est choisi est entouré |

- La limite de volume s'applique à tous ces gestes.
- La molette et une touche maintenue montent d'au plus 1 dB toutes les 80 ms, comme le bouton rotatif. Baisser n'est pas ralenti **(choix proposé)**.
- Flèches et M n'agissent que sur la façade : jamais dans MENU, ni pendant la saisie d'une adresse.
- En veille ou sans connexion, elles ne font rien.

### MENU

Identique, sans les deux réglages des boutons de volume du téléphone. Le changement de langue s'applique tout de suite. « Conservé sur ce téléphone » devient « conservé sur cet appareil », sur Android aussi. L'automatique suit le thème clair ou sombre du système, et la langue « Appareil » suit celle du système.

### Connexion

- La recherche fonctionne comme sur Android. Elle ignore le VPN et les réseaux virtuels (VirtualBox, VMware, Docker, WSL, Hyper-V).
- Au retour de veille de l'ordinateur ou au retour au premier plan, l'app se reconnecte sans attendre.
- L'app n'accepte aucune connexion entrante : le pare-feu Windows ne devrait rien demander.

### Mises à jour

Même vérification quotidienne que sur Android. L'avis ouvre la page de la version sur GitHub ; l'utilisateur télécharge et installe lui-même. Une nouvelle version remplace l'ancienne et garde les réglages.

## Installation

| Système | Fichier | À savoir |
|---|---|---|
| Windows 10 et 11, 64 bits | `.msi` | Pour l'utilisateur seul, sans droits d'administrateur. Avertissement au premier lancement. |
| Mac Apple Silicon, macOS 13 ou plus | `.dmg` | À autoriser dans Réglages, Confidentialité et sécurité. macOS demande aussi l'accès au réseau local. |
| Linux 64 bits | `.deb`, et `.tar.gz` pour les autres distributions | |

Mesuré avec le brouillon Linux : environ 60 Mo à télécharger et 120 Mo installés, car l'app embarque Java.

Le site et le README présentent la version Windows comme testée seulement après l'essai sur le PC du mainteneur. Mac et Linux portent la mention « pas encore testé avec un ampli ».

## Approches étudiées

- **A. Code partagé (retenue).** Une correction profite à toutes les versions.
- **B. App Windows séparée.** Plus légère, mais tout serait à écrire et à corriger deux fois, sans rien pour Mac et Linux.
- **C. Programme local affiché dans le navigateur.** Couvrirait l'iPhone, mais l'écran serait à refaire.

Pour partager le code, deux manières :

- **Un module multiplateforme classique.** C'est la voie habituelle, nécessaire le jour où une app iPhone se fera. Elle impose de changer l'outillage, les textes et les tests de l'app Android.
- **Un dossier de sources commun, compilé par les deux apps (choix proposé).** L'app Android garde ses outils, ses textes et ses tests. Le brouillon l'a validé avec les versions actuelles. Le passage au module classique reste possible.

## Points techniques fixés

- Compose Multiplatform 1.13.0, Java 17 embarqué. `protocol` ne change pas.
- La logique aujourd'hui dans l'activité Android (connexion, recherche, délais, mises à jour) passe dans une classe commune, `Session`. Android et ordinateur ne fournissent que le stockage, les délais, la liste des réseaux et l'ouverture des liens.
- Les textes restent dans les `strings.xml` d'Android ; ceux de l'ordinateur en sont générés à la compilation.
- Réglages et journal : `%APPDATA%`, `~/Library/Application Support` ou `~/.config`, dans un dossier propre à l'app. Un fichier illisible est ignoré : l'app démarre avec ses valeurs par défaut.
- Le numéro de version est défini à un seul endroit.
- Chaque système est construit sur GitHub, qui lance l'app et vérifie qu'elle reste ouverte.

## Ordre de réalisation

1. Code commun, sans changement visible sur Android.
2. App pour ordinateur, essayée ici sous Linux avec un faux ampli.
3. **Version d'essai Windows : arrêt, test sur le PC du mainteneur.**
4. Mac et Linux.
5. Publication 0.3.0 : Android sous son nouveau nom et versions pour ordinateur, site et README à jour.

## Risques

- **Smart App Control.** Sur certains PC Windows 11, cette protection bloque les apps non signées sans possibilité de passer outre. L'étape 3 le dira pour un PC ; le site l'indiquera pour les autres.
- **Lecteurs d'écran sur ordinateur.** Les noms des boutons sont repris d'Android, mais rien n'est garanti sans essai.
- **Mac et Linux** ne seront pas essayés avec un ampli avant qu'un utilisateur le fasse.
