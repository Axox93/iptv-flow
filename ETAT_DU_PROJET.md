# État du projet

Cette version est une application native fonctionnelle. Elle n'est pas encore une version de production entièrement qualifiée sur tous les appareils et fournisseurs.

## Fonctionnel et vérifié localement

- Connexion à une API Xtream de test et synchronisation réelle du catalogue dans Room.
- Conservation des personnalisations après actualisation ; filtres indépendants TV / Films / Séries, nouveaux groupes et masquage réversible.
- Favoris, historique, progression et informations de séries / épisodes.
- Chiffrement des identifiants avec Android Keystore et préférences DataStore.
- Navigation tactile et navigation D-pad avec les composants Compose for TV sur émulateur. Sur TV, clavier uniquement après OK et focus initial sur Regarder dans les fiches de films/séries.
- Décodage MP4 dans le lecteur Media3, déplacement dans la vidéo, changement de source et traitement des touches de zapping.
- Icône de lancement vectorielle et bannière Android TV incluses.

La validation comprend 17 tests unitaires, 21 tests Android instrumentés et trois phases de contrôle après arrêt du processus réalisées pour la version 1.1.0. Voir [le rapport détaillé](VALIDATION.md).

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

Le workflow [Android APK](.github/workflows/android.yml) compile le projet, exécute les tests unitaires et Lint, et publie l'APK dans les artefacts du run. Il ne lance pas les tests sur émulateur Android : les résultats instrumentés et les contrôles réseau du rapport proviennent de la validation locale.

Les anciens artefacts bruts GitHub Actions utilisent un certificat de développement généré par le runner. Il peut différer du certificat de l’APK local et de celui d’un autre run. Depuis le 2 décembre 2026, les nouveaux workflows publient uniquement leurs rapports, sans APK ; les applications installables sont distribuées dans Releases. Une mise à jour par-dessus une application signée autrement est refusée par Android. Générer une nouvelle clé ne résout pas la compatibilité avec une installation existante : il faut identifier et conserver sa clé de signature, ou préparer une migration adaptée. Aucune clé privée ou donnée d’abonnement n’est publiée dans le dépôt.

## Demande retenue pour une étape ultérieure : consultation à distance

Une page web privée, en consultation seule, doit permettre au propriétaire de consulter le serveur, l’identifiant et le mot de passe en clair après authentification. Pas de modification distante ni de synchronisation descendante vers Android TV ou tablette. Cette page et son backend ne sont pas inclus dans la version 1.1.0 et aucune donnée d’abonnement ne leur est envoyée. Un projet backend et la gestion d’une clé de chiffrement accessible aux appareils autorisés restent à configurer ; la clé locale Android Keystore ne se transfère pas telle quelle dans un navigateur. Supabase Auth et des règles RLS sont une possibilité pour ce futur espace privé : https://supabase.com/docs/guides/database/postgres/row-level-security .

Les APK joints aux releases sont compilés sur GitHub puis signés localement avec le certificat des versions précédentes, pour permettre la mise à jour sans désinstallation. Les notices et le contenu compilé sont conservés.
