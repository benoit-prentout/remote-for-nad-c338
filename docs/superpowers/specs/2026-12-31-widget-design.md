# Remote for NAD C 338 0.3.0 : widget et bouton de réglages rapides

Date : 2026-12-31. Statut : en pause, le widget n’est pas retenu pour le moment.
Les points marqués **(choix proposé)** sont des décisions de rédaction, pas des demandes explicites.

![Aperçu](2026-12-31-widget-mockup.png)

## Intention

Régler l'ampli sans ouvrir l'app : baisser le son, le couper ou mettre en veille en un geste, depuis l'écran d'accueil ou le volet du haut de l'écran.

## Objectifs

- Un widget qui prolonge la façade de l'ampli : volume, son coupé, veille.
- Un bouton de réglages rapides qui coupe et remet le son.
- La limite de volume est respectée partout, comme dans l'app.
- Première version publiée sous le nom « Remote for NAD C 338 ».

## Hors périmètre

Choix des sources et BASS EQ dans le widget, prise en charge d'autres amplis, affichage permanent sur l'écran verrouillé, montre, changement de `targetSdk`.

## À éviter

- Un chiffre ancien présenté comme le volume actuel.
- Une commande envoyée en retard, quand l'ampli redevient joignable.
- Une connexion permanente ou une vérification régulière qui use la batterie.

## Contraintes

Android 8.0 minimum, aucune nouvelle dépendance dans l'app, aucune nouvelle autorisation demandée à l'utilisateur, textes en français et en anglais, ni traceur ni compte.

## Le widget

### Apparence

- Un seul widget, redimensionnable **(choix proposé)**. Grand format sur deux lignes par défaut ; réduit à une ligne, il garde les mêmes commandes.
- Il prend la finition choisie dans l'app : graphite, noir pur, claire ou automatique.
- Zones tactiles de 48 dp au moins dans le grand format. Dans le petit, elles se partagent toute la largeur et toute la hauteur disponibles.
- Chaque commande a un nom et l'afficheur une description traduits, pour TalkBack.

### Commandes

| Appui | Effet |
|---|---|
| − ou + | 1 dB, comme les mêmes boutons dans l'app |
| MUTE | Coupe le son, ou le remet |
| POWER | Met en veille, ou rallume |
| Afficheur | Ouvre l'app |

- L'app lit toujours l'état réel de l'ampli avant d'envoyer une commande. Un appui sur + part donc du vrai volume, même s'il a été changé entre-temps à la télécommande.
- La règle de volume est celle de l'app (`VolumeControl`) : jamais au-dessus de la limite, et rien en veille.
- MUTE ne fait rien en veille.
- Des appuis rapides s'additionnent.
- POWER agit au premier appui, sans confirmation **(choix proposé)**. Il est à l'écart de − et + en grand format.

### Affichage

Un widget n'est pas relié en permanence à l'ampli. L'afficheur montre donc **la dernière valeur lue et l'heure de cette lecture**, par exemple « −27.0 dB · 21:04 » **(choix proposé)**. Il se met à jour :

- à chaque appui sur une commande ;
- pendant que l'app est ouverte, que le bouton de réglages rapides est visible, ou que les touches de volume en arrière-plan sont actives.

| Situation | Afficheur |
|---|---|
| Allumé | Volume et heure |
| Son coupé | Volume, MUTE allumé, heure |
| En veille | « EN VEILLE » et heure |
| Limite atteinte après un appui sur + | « LIMIT » allumé, comme dans l'app |
| Pas de réponse en 5 s | « AMPLI INJOIGNABLE » |
| Aucun ampli enregistré | « OUVRIR L'APP » ; tout appui ouvre l'app |

Un échec abandonne la commande et tous les appuis faits en l'attendant : rien n'est rejoué. Le widget ne cherche pas lui-même l'ampli sur le réseau. Si l'ampli a changé d'adresse, il faut ouvrir l'app, qui le retrouve.

Choisir un autre ampli dans l'app efface la valeur affichée. Changer la finition ou la langue redessine le widget.

## Le bouton de réglages rapides

- Nom : « Son de l'ampli ». Allumé quand le son passe, éteint quand il est coupé.
- Dessous, à partir d'Android 10 : le volume, « Coupé », « En veille » ou « Injoignable ». Dans les deux derniers cas, il est grisé.
- Il se connecte quand Android l'affiche et se déconnecte quand il disparaît. Son état est donc le vrai, en direct.
- Un appui coupe ou remet le son, y compris téléphone verrouillé **(choix proposé)**. Un appui long ouvre l'app.
- Sans ampli enregistré, un appui ouvre l'app.

## Dans l'app

MENU gagne une rubrique « Raccourcis » avec « Ajouter le widget » et, à partir d'Android 13, « Ajouter le bouton de réglages rapides ». Sur les versions plus anciennes, une phrase explique comment ajouter ce bouton. « Ajouter le widget » n'apparaît que si l'écran d'accueil accepte cette demande.

## Approches étudiées

Pour joindre l'ampli depuis le widget :

- **A. Connexion à la demande.** Un appui ouvre la connexion, lit l'état, envoie la commande et attend la confirmation. La connexion reste ouverte quelques secondes pour les appuis suivants. Aucune consommation au repos, mais le premier appui est un peu plus lent et la valeur affichée peut dater.
- **B. Connexion permanente.** Volume toujours à jour, mais il faut un service actif en continu et sa notification.
- **C. Vérification régulière.** Android n'actualise un widget que toutes les 30 minutes au mieux : la valeur serait presque toujours ancienne quand même.

**Proposition : A**, avec l'heure de lecture pour rester exact.

Pour dessiner le widget : la bibliothèque Glance, plus proche du code de l'app, ou les vues de widget d'Android, sans dépendance. **Proposition : les vues d'Android**, pour garder l'app légère.

## Points techniques fixés

- Android accorde moins de 10 s au traitement d'un appui et, depuis Android 15, bloque le réseau d'une app inactive. Le traitement de l'appui reste donc ouvert jusqu'à la confirmation de l'ampli, et se termine en 8 s au plus dans tous les cas.
- Android peut retenir un appui tant que le précédent n'est pas terminé. Les appuis retenus pendant un échec sont ignorés, pas rejoués.
- L'enchaînement « lire l'état, décider, envoyer, confirmer ou abandonner » vit dans `protocol`, sans Android, et réutilise `NadClient` et `VolumeControl`.
- Les appuis du widget passent par un composant non accessible aux autres apps.

**Risque principal :** la rapidité des appuis successifs dépend d'Android et ne peut pas être mesurée ici, faute de téléphone. La première étape produit donc une version d'essai du widget, à tester sur le Pixel 8 avant de finir le reste. Si elle est trop lente, le repli est un service de courte durée lancé par l'appui, qu'Android autorise depuis un widget.

## Ordre de réalisation

1. Logique dans `protocol`, puis widget fonctionnel : **APK d'essai**.
2. Finitions, petit format, accessibilité, bouton de réglages rapides, rubrique « Raccourcis » : **second APK d'essai**.
3. Publication 0.3.0 : notes de version, README et site dans ses sept langues.

## Vérification

Tests automatiques, avec un faux ampli :

- + part du volume réel et ne dépasse pas la limite, même si l'ampli est déjà au-dessus ;
- cinq appuis rapides donnent cinq pas ;
- veille : ni volume ni MUTE envoyés, POWER rallume ;
- ampli muet ou absent : fin dans le délai, aucune commande envoyée ensuite ;
- chaque situation du tableau d'affichage, dans les deux formats et les trois finitions (captures) ;
- bouton de réglages rapides : états, appui, fermeture de la connexion quand il disparaît.

Sur le Pixel 8 :

- premier appui confirmé en moins d'une seconde environ en Wi-Fi, appuis suivants sans attente sensible ;
- le widget fonctionne encore après une nuit sans ouvrir l'app et après un redémarrage ;
- hors de la maison, il annonce « AMPLI INJOIGNABLE » et ne fait rien de plus.
