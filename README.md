# IPTV Flow

## Message compact — 1.3.1

La demande de partage facultatif est plus compacte, avec « Autoriser » et « Sans partager ». Le destinataire et la consultation en clair des serveurs, identifiants et mots de passe restent visibles. « Détails du partage » développe les informations sur les envois automatiques, les données complémentaires et le retrait. Le refus reste sélectionné initialement sur TV. Le partage n'accélère pas à lui seul la connexion IPTV.

Pour consulter les données, utiliser le [portail privé](https://iptv-flow-administration-privee.rifemint2.chatgpt.site), puis « Afficher » près de l'appareil. Dans Supabase, Table Editor → schéma `iptv_private` → `devices` contient les métadonnées et le champ chiffré `encrypted_accounts`, pas de colonnes de mots de passe en clair. Ne pas modifier les politiques RLS pour rendre ce champ public.

## Partage facultatif — 1.3.0

Après une information explicite, l'utilisateur peut autoriser l'envoi de ses abonnements (serveur, identifiant et mot de passe) à l'administrateur IPTV Flow. Refuser laisse le lecteur entièrement utilisable. Après accord, les abonnements actuels et futurs sont synchronisés sans appairage. Dans Réglages, retirer l'accord bloque les envois et demande la suppression distante ; hors connexion, la demande reste en attente. Le portail privé permet à l'administrateur de consulter les champs en clair. Voir [architecture, déploiement et limites](backend/README.md).

Installer uniquement l'APK signé des **Releases**. La version 1.3.0 conserve le certificat des releases précédentes ; un APK provenant d'un ancien artefact Actions peut utiliser un autre certificat.

[![Android APK](https://github.com/Axox93/iptv-flow/actions/workflows/android.yml/badge.svg)](https://github.com/Axox93/iptv-flow/actions/workflows/android.yml)

<img src="docs/icon.svg" width="96" alt="Icône IPTV Flow" />

Application Android native indépendante, en Kotlin et Jetpack Compose, pour Android TV / Google TV et tablettes. Un seul APK, Android 8.0 (API 26) minimum. Interface française par défaut, thème sombre, choix d’un thème clair et des libellés principaux en anglais.

**Aucun abonnement, chaîne, film, affiche ou flux de démonstration n’est intégré à l’application.** Les données sont exclusivement celles du fournisseur Xtream configuré par l’utilisateur. La référence graphique guide les couleurs, les grandes cartes et la navigation ; ses films et logos de chaînes ne sont pas embarqués.

**État : version initiale fonctionnelle, à qualifier sur fournisseur et matériel réels.** Les fonctions développées, vérifiées et restant à compléter sont distinguées dans [État du projet](ETAT_DU_PROJET.md).

## Télécharger la version installable

Pour installer ou mettre à jour l’application, télécharger **IPTV-Flow-1.2.1.apk** dans [la version 1.2.1](https://github.com/Axox93/iptv-flow/releases/tag/v1.2.1-dev). Les APK joints aux releases 1.0.0 à 1.2.1 partagent le même certificat, vérifié le 2 décembre 2026. La mise à jour sans désinstallation suppose que l’application déjà installée utilise ce certificat. Cela ne peut pas être garanti pour un APK téléchargé ailleurs ou dans Actions.

En cas de message **« package en conflit »**, ne pas désinstaller immédiatement : vérifier la provenance et le certificat de l’APK installé afin de préserver les données. Les APK de test Actions utilisent une signature temporaire et ne constituent pas le téléchargement à utiliser pour une mise à jour de la release.

**Distribution : uniquement les [Releases](https://github.com/Axox93/iptv-flow/releases/latest).** Les nouveaux workflows Actions ne publient plus d’APK téléchargeables ; ils conservent uniquement les rapports techniques. Les artefacts des anciens runs peuvent toujours exister dans leur historique.

Pour une ancienne installation issue d’un artefact signé avec une clé temporaire non conservée, le passage à la signature des releases peut nécessiter une réinstallation unique. Avant cela, conserver les identifiants séparément et exporter **Réglages → Sauvegarder les préférences** vers un emplacement extérieur au dossier de l’application, pour chaque abonnement. Cet export contient les réglages et groupes, mais **pas les identifiants, favoris, historique, positions de lecture, PIN ou vidéos téléchargées**. Une désinstallation peut effacer ces données ; ne pas la lancer sans avoir pris en compte ces pertes.

## Actualisation du catalogue

Le bouton d’actualisation en haut de l’écran, ou **Réglages → Actualiser maintenant**, propose **Tout le catalogue**, **TV uniquement**, **Films uniquement** et **Séries uniquement**. Choisir une seule catégorie évite les appels réseau des deux autres. Les contenus déjà enregistrés restent consultables pendant le téléchargement. Aucune actualisation complète n’est déclenchée simplement en ouvrant l’application.

La synchronisation locale ajoute, modifie et retire uniquement les contenus concernés. L’index de recherche conserve ses lignes inchangées ; seuls les ajouts, suppressions et changements de titre nécessitent une réindexation. Les règles, noms locaux, ordre des groupes, favoris et progressions sont conservés. Une erreur pendant la récupération ne remplace pas le catalogue existant. Une liste vide valide signifie en revanche que le fournisseur a retiré les contenus de cette catégorie.

Une progression indique la récupération puis l’enregistrement. Le bilan affiche le nombre de contenus ajoutés, modifiés et supprimés, ainsi que le temps de récupération (authentification, réseau et décodage du catalogue) et le temps de traitement/stockage local. Ce bilan se ferme avec **Fermer**. La date d’actualisation de l’abonnement correspond à la dernière actualisation complète réussie.

Le fournisseur peut encore imposer le transfert complet de chaque catégorie sélectionnée : cette version utilise ses endpoints Xtream habituels, sans prétendre recevoir uniquement les nouveautés. Le premier import reste complet. Masquer un groupe réduit l’affichage, pas les données reçues. Le réglage automatique existant reste disponible, avec 24 h par défaut.

Sur Android TV, les champs se traversent avec les flèches sans ouvrir le clavier : appuyer sur **OK** pour saisir, puis sur **Retour** pour reprendre la navigation. Une fiche de film place le focus sur **Regarder** ; une fiche de série le place sur cette action dès que ses épisodes sont disponibles. Pour une série, Regarder lance le premier épisode ; les actions de reprise et la sélection d’un autre épisode restent disponibles.

## Compiler sur GitHub

Dans l'onglet **Actions**, ouvrir **Android APK**, puis lancer **Run workflow** sur `main` si nécessaire. Chaque push sur `main` déclenche également la compilation.

Le workflow utilise Java 21 et le SDK Android 36, exécute les tests unitaires et Lint, puis vérifie la compilation de l’APK universel. Aucun APK du runner n’est proposé en téléchargement. Pour installer ou mettre à jour l’application, prendre l’APK dans **Releases**. Les rapports sont disponibles dans **IPTV-Flow-rapports**.

L'APK GitHub est signé pour le développement. Le certificat du runner peut être différent de celui d'une installation existante : voir [les précisions sur la signature](ETAT_DU_PROJET.md#compilation-github). Aucun abonnement ni secret de connexion n'est nécessaire à la compilation. Les tests sur émulateur Android restent une commande séparée, décrite plus bas.

## Compiler

Prérequis : Android Studio, JDK 17 ou 21, Android SDK Platform 36, accès Internet pour les dépendances Gradle. Le wrapper Gradle 8.14.3 est inclus.

1. Ouvrir ce répertoire dans Android Studio.
2. Installer le SDK demandé et synchroniser Gradle.
3. Configurer `ANDROID_HOME`, ou créer `local.properties` avec `sdk.dir=C:/chemin/Android/Sdk`.
4. Depuis ce répertoire :

```powershell
.\gradlew.bat :app:assembleRelease :app:testDebugUnitTest :app:lintDebug
```

Sur macOS/Linux : `chmod +x gradlew`, puis `./gradlew` à la place de `.\gradlew.bat`.

APK : `app/build/outputs/apk/release/app-release.apk`.

Le profil release livré utilise la **signature de développement locale** pour permettre une installation directe. Il n’est pas débogable. Pour une publication ou des mises à jour publiques, remplacer `signingConfig` dans `app/build.gradle.kts` par votre clé privée de production, conservée hors du dépôt. Conserver la même clé pour les futures mises à jour. Aucune clé privée n’est incluse dans les sources.

## Installer

Copier l’APK sur la tablette ou le téléviseur et autoriser l’installation depuis l’application qui ouvre le fichier, ou utiliser le SDK Android :

```powershell
adb devices
adb install -r IPTV-Flow.apk
```

L’identifiant du paquet est `com.iptvflow.app`. L’application possède les entrées de lancement Android et Leanback, une icône vectorielle et une bannière TV. Elle ne modifie aucune autre application.

## Première connexion

Saisir le nom local de l’abonnement, l’adresse du serveur (HTTP ou HTTPS, avec son port éventuel), l’identifiant et le mot de passe Xtream. Exemple de **format d’adresse uniquement** : `https://votre-serveur:8443`. Ne pas coller un lien M3U contenant des identifiants. Un éventuel chemin de base du serveur est conservé.

L’application vérifie `player_api.php`, le champ `auth` et l’état de l’abonnement, puis récupère les catégories et catalogues TV, VOD et séries. Le catalogue reste consultable après redémarrage sans téléchargement systématique. Si une actualisation échoue, le catalogue précédent reste intact. Les erreurs d’une API incompatible ou d’un abonnement expiré sont affichées.

Ajouter, activer ou supprimer un abonnement dans les réglages. Les personnalisations, favoris et historiques sont isolés par abonnement. Une suppression d’abonnement efface ses données locales, jamais celles du serveur.

## Personnaliser les groupes

Dans TV, Films ou Séries, ouvrir **Gérer mes groupes**.

- Afficher / masquer individuellement, rechercher, sélectionner plusieurs groupes et appliquer une action à la sélection.
- Tout afficher, tout masquer, restaurer la visibilité définie par les règles.
- Dans Options : renommer localement, épingler, monter, descendre et restaurer le nom du fournisseur.
- Dans Filtres automatiques : saisir `FR, FRENCH, VOSTFR, MULTI`, activer « Conserver uniquement les groupes correspondants », et exclure par exemple `ADULT, XXX`.

Les mots-clés sont des **sous-chaînes**, séparées par virgules, points-virgules ou retours à la ligne, sans distinction de casse ou d’accents. Une exclusion est prioritaire sur une correspondance incluse. Sans mot-clé inclus, l’option « uniquement » ne masque pas tout le catalogue.

Une action manuelle de visibilité est prioritaire sur les règles. **Appliquer les filtres** remet les exceptions manuelles à zéro pour cette catégorie ; les noms, positions et épingles restent conservés. **Restaurer les règles** annule également les exceptions et recalcule la visibilité. Les nouveaux groupes utilisent automatiquement les règles existantes. Les préférences restent présentes même lorsqu’un groupe disparaît temporairement du catalogue.

Les groupes masqués sont exclus des listes principales, de la recherche globale, des favoris et des historiques présentés. Les réglages de chaque catégorie sont indépendants. Rien n’est modifié ou supprimé chez le fournisseur.

## Navigation et lecture

Sur TV, les boutons utilisent Compose for TV ; les cartes possèdent un focus lumineux et un léger agrandissement. Utiliser les directions, OK et Retour. Un appui long sur une carte de contenu ouvre ses options. Les positions de défilement des écrans sont sauvegardées et le focus du film sélectionné est restauré au retour de sa fiche.

En plein écran TV, lorsque les commandes du lecteur sont masquées, Haut/Bas ou les touches Chaîne +/− changent de chaîne dans le groupe courant. OK affiche les commandes natives Media3. Les boutons « Chaîne − » et « Chaîne + » restent également disponibles dans la barre du lecteur.

Sur tablette, les listes et grilles sont tactiles, les groupes passent en rangée compacte sur les fenêtres étroites. Les grandes fenêtres utilisent une navigation latérale. Le lecteur propose le plein écran et le Picture-in-Picture si le système l’autorise. Glisser verticalement sur la moitié gauche règle la luminosité ; sur la moitié droite, le volume. Le bouton Verrouiller désactive les commandes et gestes ; Déverrouiller reste accessible.

Le lecteur Media3 prend en charge les médias HLS et les conteneurs courants MPEG-TS, MP4 et MKV **dans la limite des codecs disponibles sur l’appareil**. Il propose les commandes natives de transport, le choix des pistes audio / sous-titres disponibles, un format original / 16:9 / 4:3 / zoom, un tampon réglable et la résolution reçue. Les coupures réseau déclenchent jusqu’à cinq nouvelles tentatives avec délai croissant. Un bouton Réessayer reste disponible après échec.

La progression est sauvegardée toutes les cinq secondes, à la fermeture du lecteur et à sa mise en arrière-plan. Les épisodes terminés à 95 % sont marqués comme vus. Le passage au suivant respecte l’option des réglages. L’aperçu TV active le son et n’ajoute pas d’entrée d’historique. Un lecteur externe installé peut être ouvert via le bouton Externe ; il reçoit alors l’URL du flux et ses identifiants, nécessaires à la lecture. Sa progression ne peut pas être récupérée par IPTV Flow.

## Données du fournisseur

Les fiches détaillées, affiches, images de fond, notes, synopsis, saisons, épisodes, pistes audio, sous-titres, bandes-annonces, EPG et rattrapage dépendent de ce que renvoie le fournisseur. Une information absente est omise ou signalée ; aucune donnée fictive ne la remplace.

L’EPG utilise `get_short_epg` pour l’aperçu et `get_simple_data_table` pour le guide. Les titres encodés en Base64 sont décodés. Le rattrapage utilise l’URL Xtream `timeshift`, uniquement lorsque le fournisseur annonce l’archivage du programme et sa disponibilité dans la fenêtre de rétention. Certains fournisseurs personnalisent ces routes ; leur compatibilité doit être vérifiée sur un abonnement réel.

La recherche globale utilise un index local SQLite FTS4 et un repli sur une recherche littérale pour les sous-chaînes. La navigation catalogue utilise Room Paging, des pages de 60 éléments et des composants Lazy. Les images sont chargées progressivement par Coil. Les réponses de catalogue sont parcourues par un lecteur JSON ; les insertions sont groupées dans une transaction atomique.

L’actualisation automatique utilise WorkManager, avec réseau disponible, selon une fréquence désactivée / 6 / 12 / 24 / 48 heures. Android peut différer son exécution. Les catalogues Xtream ne proposent pas tous de synchronisation différentielle : une actualisation explicite relit les listes, mais une ouverture ordinaire utilise le cache local.

## Sécurité et sauvegarde

- Identifiants chiffrés en AES-GCM avec une clé Android Keystore ; chiffrement conservé dans DataStore.
- Mot de passe absent de Room et des sauvegardes de préférences.
- Aucune journalisation de requêtes ou d’identifiants ; journalisation interne Media3 désactivée.
- Sauvegarde Android automatique désactivée pour éviter l’export des données d’authentification.
- HTTP accepté pour les fournisseurs qui l’imposent ; l’écran de connexion le signale. Préférer HTTPS : Keystore protège le stockage local, pas les échanges HTTP.
- Code parental de 4 à 8 chiffres, dérivé avec PBKDF2-HMAC-SHA256 et sel aléatoire ; temporisation après cinq erreurs. Les contenus identifiés par ADULT, XXX, PORN ou EROTIC dans leur nom ou leur groupe sont protégés, ainsi que les réglages. Ce classement dépend des noms fournis et n’est pas une classification éditoriale.

Sauvegarder / restaurer les préférences via le sélecteur Android de fichiers. Le fichier JSON contient les personnalisations de groupes de l’abonnement actif et les réglages généraux. Il exclut les identifiants, le PIN, le catalogue et l’historique. Restaurer sur l’abonnement correspondant, les groupes étant identifiés par leurs identifiants fournisseur. Certains téléviseurs nécessitent l’installation d’un gestionnaire de documents.

## Architecture

```text
app/src/main/java/com/iptvflow/app/
  MainActivity.kt       Détection TV, activité et Picture-in-Picture
  FlowViewModel.kt      MVVM, navigation et orchestration des actions
  Ui.kt / Screens.kt    Interface adaptative Compose et Compose for TV
  Player.kt             Media3, cycle de vie, pistes, gestes et reconnexion
  Models.kt             Entités et moteur de filtrage des groupes
  Database.kt           Room, Paging, FTS4 et historique
  Repository.kt         Synchronisation transactionnelle et WorkManager
  Xtream.kt             API réseau Xtream, EPG et construction des flux
  Preferences.kt        DataStore, Keystore et code parental
  Language.kt           Libellés français / principaux libellés anglais
  FlowIcons.kt          Petit jeu d’icônes vectorielles natives
```

## Vérifications

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

Les tests unitaires couvrent les filtres, exclusions, exceptions, accents, indépendance des catégories, protection parentale, caractères spéciaux de recherche et validation des adresses.

Après compilation, `powershell -File tools/check-sql.ps1` exécute aussi un contrôle SQLite sur le schéma et les requêtes effectivement générés par Room, sans émulateur. Il vérifie les déclencheurs FTS, l’exclusion des groupes masqués, le renommage, l’ordre et la requête de pagination. Il utilise le pilote SQLite JDBC déjà téléchargé par le compilateur Room.

Les tests instrumentés utilisent un serveur Xtream local **défini exclusivement dans `src/androidTest`**, exclu de l’APK distribué. Ils vérifient la connexion, les transactions Room, les nouveaux groupes, la conservation des préférences, l’exclusion des groupes masqués de la recherche, le chiffrement, la sauvegarde/restauration, les fiches, l’EPG et la progression. Les tests Compose couvrent le parcours tactile et les actions directionnelles avec les composants TV. Ils nécessitent un appareil ou un émulateur opérationnel.

Consulter `VALIDATION.md` pour les résultats effectivement obtenus sur la machine de construction et les validations restant à effectuer. Un test écrit n’est pas présenté comme un test exécuté. Aucun accès à un fournisseur réel n’a été fourni avec le cahier des charges.

Documentation de référence : [Compose for TV](https://developer.android.com/training/tv/playback/compose), [Media3 ExoPlayer](https://developer.android.com/media/media3/exoplayer), [Room](https://developer.android.com/training/data-storage/room), [WorkManager](https://developer.android.com/topic/libraries/architecture/workmanager).

## Audio et plein écran — 1.0.1

Le lecteur active le son dans l’aperçu TV et la lecture complète. « Couper le son » permet de le désactiver volontairement. Les touches de volume règlent le volume multimédia. « Pistes audio » permet de choisir la langue disponible.

Le décodeur logiciel FFmpeg est préféré pour les pistes audio, notamment AC-3, E-AC-3 et DTS, afin de prendre en charge les tablettes dépourvues de ces décodeurs. La vidéo conserve le décodage matériel disponible. Les licences sont fournies dans `third-party/audio` et conservées dans l’APK.

Sources correspondantes et instructions de reconstruction/remplacement de la bibliothèque : https://repo.maven.apache.org/maven2/io/put/media3-ffmpeg-decoder/1.11.1+2/media3-ffmpeg-decoder-1.11.1+2-ffmpeg-source.tar.xz . Le code Java/JNI est Apache-2.0 et FFmpeg LGPL-2.1-or-later ; consulter les notices complètes. L’application ne bloque pas le remplacement de libffmpegJNI.so par une version reconstruite.

Films et épisodes ouvrent le lecteur en plein écran immersif. En TV, toucher l’aperçu, choisir « Plein écran » ou valider une deuxième fois la même chaîne agrandit la lecture. Les barres Android sont masquées et restent accessibles par balayage. Retour quitte le lecteur et restaure les barres.

## Correctif 1.0.2 — commandes tactiles du lecteur

La zone des gestes ne recouvre plus les boutons natifs Media3. Pause et reprise sont vérifiées avec de véritables appuis à l’écran, sur un film et un épisode. Les gestes verticaux de luminosité et de volume démarrent sur la vidéo lorsque les commandes sont masquées ; les commandes visibles conservent leurs interactions natives.

La release 1.0.2 provient de la compilation GitHub Actions, puis reçoit localement le même certificat de développement que les anciennes versions afin de préserver la mise à jour. Aucun code, ressource ou bibliothèque de cet APK ne change lors de cette signature. Les 10 tests Android sont exécutés sur cet APK de release. Les détails et résultats se trouvent dans `VALIDATION.md`.

## Téléchargements et lecture hors connexion — 1.1.0

Sur une fiche de film, choisir **Télécharger**. Pour une série, utiliser la flèche près de chaque épisode, sélectionner plusieurs épisodes, ou choisir **Télécharger la saison**. La boîte de dialogue affiche les résolutions réellement annoncées par un flux HLS. Un fichier direct conserve sa qualité d’origine ; aucune conversion ni qualité fictive ne sont proposées. Confirmer que le fournisseur autorise la conservation hors connexion.

La rubrique **Téléchargements** est accessible depuis l’accueil et depuis l’écran de connexion, même sans abonnement actif. Elle affiche les affiches enregistrées, le synopsis, les informations des épisodes, la progression, la taille et les états. Pause, reprise, reprise après erreur, annulation et suppression utilisent le véritable DownloadManager Media3. La file et les données partielles sont conservées après un arrêt de l’application ; une reprise efficace dépend du support des requêtes Range par le serveur.

Depuis la version 1.2.1, le compteur d’octets est capturé à chaque relevé et actualisé environ chaque seconde. Chaque film ou épisode en cours affiche son **débit en Ko/s ou Mo/s**, son **pourcentage** et son **temps restant approximatif**. Le débit utilise une moyenne glissante de cinq secondes, indépendante pour chaque téléchargement. Une pause, une remise en file, une erreur ou une reprise réinitialise la mesure ; aucune ancienne vitesse n’est réutilisée. Lorsqu’un transfert cesse de recevoir des données, le débit décroît jusqu’à zéro.

Une taille totale seulement estimée est signalée par **≈** devant le pourcentage. Si aucune taille n’est connue, le pourcentage et le temps restant sont indiqués comme indisponibles ; le compteur d’octets et le débit restent utilisables. Une estimation initiale nécessite au moins deux relevés. Le temps restant varie avec le débit et les informations du fournisseur ; il ne constitue pas une heure de fin garantie.

Le workflow manuel **Android emulator validation**, dans GitHub Actions, compile l’application et les tests, puis exécute la suite instrumentée sur un émulateur tablette Android 15. Il conserve uniquement les rapports et journaux dans **IPTV-Flow-Android-validation**, sans APK. Les tests locaux restent disponibles ; aucun abonnement réel n’est nécessaire.

Les fichiers directs compatibles avec Media3 et les flux **HLS VOD terminés** sont pris en charge. Les chaînes TV en direct ne sont pas enregistrées. La lecture d’un téléchargement terminé utilise le cache Media3 avec une source réseau désactivée : aucun basculement automatique vers le serveur. Les fichiers de cache ne sont pas exportés vers VLC ; le lecteur externe reste disponible pour les contenus en ligne.

Les téléchargements tournent dans un DownloadService Android avec notification de progression, après demande de permission sur Android 13 et plus. Les restrictions système de batterie et de durée des services restent applicables ; la file est conservée si Android interrompt le service. Ouvrir l’application permet de la reprendre.

Dans **Réglages → Paramètres des téléchargements**, choisir :

- Réseau non facturé (Wi-Fi ou Ethernet compatible) ou tout réseau connecté.
- Qualité préférée et un à quatre téléchargements simultanés.
- Mémoire interne ou volumes SD / USB pour lesquels Android expose un dossier accessible à l’application. Un sélecteur SAF arbitraire ne convient pas au cache Media3. Le support ne se change que lorsque la bibliothèque est vide ; les téléchargements ne sont pas déplacés automatiquement. Reconnecter un support absent pour accéder à ses fichiers.
- Suppression après au moins 95 % de lecture, à la fermeture du lecteur.
- Téléchargement de l’épisode suivant au démarrage de la lecture, pour une série déjà autorisée au téléchargement et avec un réseau autorisé disponible.

L’espace disponible est vérifié avant chaque ajout, en tenant compte de la file. Un contrôle pendant la copie préserve une réserve de 64 Mio sur le support. Les tailles HLS annoncées avant la copie sont des estimations. Les affiches et métadonnées sont conservées séparément du catalogue et survivent à son actualisation. Les nouveaux réglages sont inclus dans la sauvegarde des préférences ; les fichiers vidéo et les chemins de stockage propres à l’appareil ne le sont pas.

Aucun mécanisme DRM ni refus du fournisseur n’est contourné. Les flux nécessitant une licence hors ligne non fournie ou non prise en charge ne sont pas rendus lisibles par cette fonction. Les téléchargements utilisent les dossiers propres à l’application : une désinstallation ou un effacement de ses données peut les supprimer. Installer les mises à jour par-dessus la version existante pour les conserver.

### Vérifications hors connexion

`OfflineTest` utilise exclusivement les fixtures de `src/androidTest` : HTTP direct, interruption TCP et reprise Range, activité en arrière-plan, HLS avec sélection de variante, mode avion et serveur arrêté, suppression des fichiers, manque d’espace, suppression automatique et épisode suivant automatique. Les fixtures et le petit serveur Node de développement ne figurent jamais dans l’APK distribué.

`OfflineRestartTest` est un test en trois phases séparées par un arrêt réel du processus. Il est ignoré dans une exécution générale sans arguments. Sur un émulateur dédié, lancer `tools/offline-fixture-server.cjs` avec Node en lui passant un chemin JSON de sortie. Lire son port, établir `adb reverse tcp:38080 tcp:PORT`, puis exécuter la méthode `processRestartProbe` avec `offlinePhase=queue` et `fixtureUrl=http://127.0.0.1:38080`. Arrêter le processus Android avec `am force-stop com.iptvflow.app`, puis exécuter `offlinePhase=resume`. Enfin arrêter le serveur de fixture, activer le mode avion et désactiver le Wi-Fi avant un nouvel arrêt du processus et `offlinePhase=offline`. Restaurer le réseau après les essais. Ces tests modifient le réseau du seul appareil de test ; utiliser un émulateur sans abonnements personnels.

Les résultats exécutés et la portée matérielle sont décrits dans `VALIDATION.md`.
