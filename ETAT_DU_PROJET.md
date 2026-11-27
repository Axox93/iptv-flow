# État du projet

Cette version est une application native fonctionnelle. Elle n'est pas encore une version de production entièrement qualifiée sur tous les appareils et fournisseurs.

## Fonctionnel et vérifié localement

- Connexion à une API Xtream de test et synchronisation réelle du catalogue dans Room.
- Conservation des personnalisations après actualisation ; filtres indépendants TV / Films / Séries, nouveaux groupes et masquage réversible.
- Favoris, historique, progression et informations de séries / épisodes.
- Chiffrement des identifiants avec Android Keystore et préférences DataStore.
- Navigation tactile et navigation D-pad avec les composants Compose for TV sur émulateur.
- Décodage MP4 dans le lecteur Media3, déplacement dans la vidéo, changement de source et traitement des touches de zapping.
- Icône de lancement vectorielle et bannière Android TV incluses.

La validation locale comprend 13 tests unitaires et 10 tests Android instrumentés. Voir [le rapport détaillé](VALIDATION.md).

## Implémenté, mais à valider avec un fournisseur et des appareils réels

- Compatibilité des différentes variantes Xtream et des URLs de flux.
- HLS, MPEG-TS, MKV, pistes audio / sous-titres et codecs propres aux appareils.
- EPG courant / suivant, guide complet et rattrapage, selon les données et routes du fournisseur.
- Reconnexion sur coupure réseau, passage automatique à l'épisode suivant et reprise après interruption.
- Gestes de volume / luminosité, verrouillage tactile, Picture-in-Picture et lecteur externe.
- Actualisations WorkManager et comportement en veille sur les différents téléviseurs.
- Fluidité sur un catalogue fournisseur réel de très grande taille, et écrans physiques 1080p / 4K.

## À compléter ou améliorer

- **Restauration durable de toute la navigation** : les listes sauvegardent leurs positions de défilement et certaines fiches restaurent le focus, mais la dernière catégorie / le dernier groupe / le dernier écran ne sont pas intégralement persistés pour une nouvelle ouverture.
- **Traduction anglaise complète** : les principaux libellés sont traduits ; les libellés dynamiques et les éléments natifs liés à la langue système ne sont pas tous couverts. Le français est la langue par défaut.
- **Signature de production** : les APK actuels utilisent une signature de développement. Une clé stable et privée doit être configurée avant des mises à jour publiques durables ou une publication en boutique.
- **Finitions et qualification TV** : tester les télécommandes physiques, l'immersion du lecteur, les transitions Picture-in-Picture, les tailles de texte et les cas de retour / focus sur plusieurs modèles.

## Compilation GitHub

Le workflow [Android APK](.github/workflows/android.yml) compile le projet, exécute les tests unitaires et Lint, et publie l'APK dans les artefacts du run. Il ne lance pas les tests sur émulateur Android : les sept résultats instrumentés indiqués ci-dessus proviennent de la validation locale.

Les APK GitHub utilisent un certificat de développement généré par le runner. Il peut différer du certificat de l'APK local et de celui d'un autre run. Une installation par-dessus un APK signé avec une autre clé est refusée par Android ; utiliser une clé de production stable pour résoudre ce point. Aucune clé privée ou donnée d'abonnement n'est publiée dans le dépôt.
