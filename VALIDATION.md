# Vérification — IPTV Flow 1.3.1

Date : 3 décembre 2026.

- [Compilation et tests GitHub](https://github.com/Axox93/iptv-flow/actions/runs/47098858917), commit applicatif `b8b353276a353c2092434d34b2542a843c4089ad` : succès. 18 tests unitaires ; lint : 0 erreur, 22 avertissements.
- 24 tests Android réussis en 82,384 secondes sur le binaire release du runner, émulateur tablette Android 15/API 35 x86_64. Le test du refus ouvre et referme les détails du nouveau message puis vérifie que le lecteur reste accessible, sans transmission. Les tests existants de lecture, navigation et téléchargements passent.
- Message compact ; aucune modification du lecteur, du protocole de partage, des droits Supabase ou du consentement enregistré.
- APK version 1.3.1/code 9, SHA-256 `04ae666c2149d467ce5fca1d0899ad78f38b939574accb9efdf2ade80857ad46`. Même certificat que 1.3.0 : `0572a2b0ca6da71ca8703ccaaf21149aa3bc7db479ae7768962a80b0646b53f8`.
- Après signature locale : 315 entrées hors signatures identiques au candidat GitHub, commit embarqué vérifié, aucune vidéo de fixture, signature et alignement 16 Ko valides. Rapports : `verification/android-1.3.1.log` et `verification/lint-1.3.1.txt`.

Pas de test sur téléviseur physique ou tablette Honor ; le test directionnel utilise les composants TV sur émulateur.

---

# Vérification — IPTV Flow 1.3.0

Date : 3 décembre 2026.

- [Compilation et tests GitHub](https://github.com/Axox93/iptv-flow/actions/runs/47092057894), commit applicatif `b5c5f4e88b59437abe2673024636b514faf413a8` : succès. 18 tests unitaires ; lint : 0 erreur, 22 avertissements.
- 24 tests Android sur le binaire release du runner : succès en 83,06 secondes. Émulateur tablette Android 15/API 35, x86_64. Trois nouveaux tests vérifient refus sans transmission, synchronisation après accord, retrait avec suppression et retrait hors connexion conservé en attente. Le contrôleur de test n'envoie aucune fixture vers le service réel.
- Les régressions TV/tactile, clavier, lecteur/pause, catalogue, groupes et téléchargements hors connexion passent. Aucun appareil Honor ou téléviseur physique connecté.
- Backend : 4 tests Node réussis ; tests SQL transactionnels annulés et essais HTTP sur l'API déployée réussis, avec données fictives révoquées. Chiffrement, capacités isolées, consentement et retrait contrôlés. L'analyse Supabase sécurité/performance/santé est complète, sans avertissement ou erreur ; notices RLS sans politique intentionnelles et index neuf inutilisé.
- Portail : compilation de production et TypeScript réussis ; accès API anonyme refusé (401), écran de connexion inspecté. L'accès propriétaire de bout en bout avec un abonnement réel reste à vérifier par l'administrateur.

APK 1.3.0, code 8 : SHA-256 `807871691ea0f3889a79c583975c25990265f47fb2f99846898673ba1cba0cb7`.
Certificat SHA-256 `0572a2b0ca6da71ca8703ccaaf21149aa3bc7db479ae7768962a80b0646b53f8`.
Le candidat GitHub a été resigné localement : 315 entrées hors signatures identiques, commit embarqué vérifié, absence de vidéos de fixture, signature et alignement 16 Ko valides. Rapports dans `verification/`, sans APK d'artefact publié.

---

# Vérification — IPTV Flow 1.2.1

Date : 2 décembre 2026.

- Compilation et émulateur GitHub réussis : https://github.com/Axox93/iptv-flow/actions/runs/46917611981 ; commit `bc312b03680b86c7db28df66782d61a7d6fbe14b`.
- 17 tests unitaires réussis : 13 existants et 4 nouveaux sur le débit, les transferts simultanés, les pauses/reprises, les interruptions, les unités et les estimations. Lint : 0 erreur, 22 avertissements.
- 21 tests Android instrumentés réussis en 84,555 secondes sur le binaire release du runner, avant application locale du certificat existant. Journal : `verification/android-1.2.1.log`.

Le nouveau test `liveDownloadCountersSpeedPercentageAndEtaRefreshWithoutManualPolling` utilise un fichier HTTP de plus de 8 Mo, ralenti côté serveur. Il ouvre Téléchargements avec les composants Compose for TV puis observe le flux de l’interface, sans lire manuellement les snapshots pour provoquer son actualisation. Les octets augmentent, le pourcentage visible change, le débit en Ko/s et le temps restant approximatif apparaissent. L’ancien relevé d’octets reste immuable, ce qui vérifie la correction du problème de compteur Media3 partagé. Après pause réelle via DownloadService, le débit redevient absent et l’interface affiche En pause sans ancienne estimation.

Le débit est mesuré avec une horloge monotone et une moyenne glissante de cinq secondes, indépendante pour chaque téléchargement. Une mesure arrêtée, des octets remis à zéro ou une longue interruption réinitialisent la fenêtre. Une taille estimée est signalée par ≈ ; une taille inconnue, un débit nul ou un calcul initial ne produisent pas de fausse estimation de fin.

Les 20 tests de régression précédents passent : navigation TV/tactile et clavier, lecteur et pause, catalogue de 6 000 films, filtres, téléchargements directs/HLS, reprise, mode avion, suppression et automatismes.

Essais sur émulateur tablette Android 15 / API 35, x86_64, Google APIs, hébergé par GitHub Ubuntu 24.04. Aucun téléviseur, Honor Pad ou fournisseur réel connecté. Le workflow manuel `Android emulator validation` conserve son APK et ses résultats dans un artefact ; le workflow APK habituel reste disponible. Les moteurs de lecture et les schémas de stockage n’ont pas été modifiés.

Version 1.2.1, code 7, release non débogable signée pour le développement. L’APK testé est resigné localement avec le certificat des versions précédentes ; son contenu hors signatures est identique. Aucun média de fixture embarqué ; signature et alignement 16 Ko vérifiés.

APK du runner avant signature locale : SHA-256 `f9a7e112b636aa594015c6b7965f955e5ef900c14d0292a9cf561545dea01bbc`.
APK final : SHA-256 `63dbccaeab245e92e8205f08bee5e878f57844f1c7ee8cad1671457257a46a8d`.
Certificat : SHA-256 `0572a2b0ca6da71ca8703ccaaf21149aa3bc7db479ae7768962a80b0646b53f8`.

---

# Vérification — IPTV Flow 1.2.0

Date : 1er décembre 2026.

- Compilation GitHub réussie : https://github.com/Axox93/iptv-flow/actions/runs/46665392538 ; commit applicatif `b707a5d32e5df86a95bfe8a6ad7f9f0eb589fe76`.
- 13 tests unitaires ; Lint : 0 erreur, 22 avertissements. Rapports : `verification/unit-1.2.0.xml`, `verification/lint-1.2.0.txt`.
- 20 tests Android instrumentés réussis en 105,764 secondes sur l’APK final GitHub signé. Journal : `verification/android-1.2.0.log`.

Un catalogue de 6 000 films, plus les chaînes et la série de fixture, est importé puis actualisé sans changement. Des triggers SQLite auditent INSERT, UPDATE et DELETE sur Content, Group et content_search : **zéro écriture** dans ces trois tables à la seconde actualisation. La recherche fonctionne toujours sur le dernier film.

Sur cet émulateur : stockage du premier import **2 043 ms** ; traitement/stockage de l’actualisation inchangée **37 ms** ; récupération de cette seconde actualisation **147 ms**. Journal : `verification/catalog-benchmark-1.2.0.log`. Serveur HTTP local de test, comparaison premier import/actualisation inchangée : aucune mesure comparative avec l’ancienne version ni promesse de vitesse sur fournisseur ou TV physique.

L’actualisation Films seule effectue uniquement l’authentification, get_vod_categories et get_vod_streams. Ajout, renommage, suppression et catégorie vide valide sont vérifiés, ainsi que l’absence des vieux titres dans l’index. TV, Séries, favoris, progression et noms locaux des groupes restent intacts. La date de dernière actualisation complète ne change pas pour une opération partielle.

À la télécommande, le test choisit Séries uniquement avec OK et bloque volontairement le serveur. Pendant cette attente, Films s’ouvre et affiche le catalogue en cache. Après déblocage, le bilan apparaît. Les autres catégories n’ont reçu aucun appel réseau. Les tests existants de panne fournisseur, filtrage, navigation TV/tactile, lecture/pause, plein écran et téléchargements MP4/HLS hors connexion passent aussi.

Toutes les catégories sélectionnées sont récupérées avant une transaction atomique. Seules les lignes ajoutées/modifiées/retirées sont écrites. L’index FTS ne change que pour les ajouts, suppressions et titres modifiés. Le modèle Room et la version de schéma restent inchangés. Le premier import et les transferts réseau des catégories choisies restent complets avec les endpoints Xtream utilisés.

Version 1.2.0, code 6, release non débogable signée pour le développement. Les 312 entrées hors signatures sont identiques au binaire GitHub. Aucun média de fixture embarqué ; signature et alignement 16 Ko vérifiés.

APK GitHub avant signature : SHA-256 `b57da5cbe711c680eec3c4f06b83f4a3b6e2794aba96abd91d972cc430db59ca`.
APK final : SHA-256 `6c842481338349dfc0b2f3eda7326a4a4a895e5f24da3fd1699326781a9be570`.
Certificat : SHA-256 `0572a2b0ca6da71ca8703ccaaf21149aa3bc7db479ae7768962a80b0646b53f8`.

Tests sur émulateur tablette Android 15 / API 35, 1280 × 800, avec les composants Compose for TV. Aucun téléviseur, Honor Pad ou fournisseur réel connecté. Les tests séparés d’arrêt complet du processus restent ceux de la version 1.1.0 ; le moteur de téléchargement est inchangé.

---

# Vérification — IPTV Flow 1.1.1

Date : 29 novembre 2026.

- Compilation GitHub Actions réussie : https://github.com/Axox93/iptv-flow/actions/runs/46261505887 ; commit applicatif `2399c80ab632390d77fa35da079e22224121aaa1`.
- 13 tests unitaires réussis ; Lint : 0 erreur, 22 avertissements. Rapports dans `verification/unit-1.1.1.xml` et `verification/lint-1.1.1.txt`.
- 17 tests Android instrumentés réussis en 66,409 secondes sur le dernier APK GitHub signé et installé. Journal : `verification/android-1.1.1.log`.
- Navigation TV : traversée des champs sans clavier, ouverture par OK, saisie, fermeture avec Retour et navigation dès la première flèche. Le contrôle d’affichage du mot de passe vérifie le texte réellement rendu et le bouton Afficher/Masquer.
- Films et séries : focus initial sur Regarder, OK lance le film ou le premier épisode, synopsis long pris en charge, aucune reprise de focus après modification des favoris. Navigation D-pad, Retour et parcours tactile/portrait existants conservés.
- Régression : pause/reprise par appuis tactiles, lecteur plein écran, zapping, décodage, téléchargements MP4 et HLS hors connexion en mode avion, reprise après interruption, suppression des fichiers, automatismes et persistance locale du catalogue.

L’APK distribué conserve le certificat précédent. Les 312 entrées de contenu hors signatures sont identiques à la compilation GitHub ; aucun média de fixture n’est embarqué. Signature et alignement 16 Ko vérifiés. Version 1.1.1, code 5, release non débogable signée pour le développement.

APK GitHub avant signature : SHA-256 `69737f7aeb410cbac7115c5b0a410db6080e9805554b8e0083f3e170e70fa1d9`.
APK final : SHA-256 `b7b56e361ece2f4057ffb7eaf24dcb7e0b965dfb1055f532cf1cc4c60035e132`.
Certificat : SHA-256 `0572a2b0ca6da71ca8703ccaaf21149aa3bc7db479ae7768962a80b0646b53f8`.

Portée : émulateur tablette Android 15 / API 35, 1280 × 800, avec les composants Compose for TV pour les tests D-pad. Aucun téléviseur, Honor Pad, fournisseur ou stockage externe physique connecté. Les essais distincts avec arrêt complet du processus restent ceux de la version 1.1.0 ci-dessous ; le moteur de téléchargement est inchangé. Aucune transmission d’identifiants vers une page web n’a été ajoutée.

---

# Vérification — IPTV Flow 1.1.0

Date : 28 novembre 2026.

## Résultat livré

- Compilation GitHub Actions réussie : https://github.com/Axox93/iptv-flow/actions/runs/46177716398 , commit applicatif `54a45f6d66daa5a408705357fae326c460a92ffd`.
- 13 tests unitaires réussis ; Lint : 0 erreur, 22 avertissements.
- 15 tests Android instrumentés réussis sur le dernier APK de release, en 67,716 secondes. Résultat complet dans `verification/android-1.1.0.log`.
- Cinq nouveaux scénarios : interruption TCP et reprise Range, téléchargement pendant la mise en arrière-plan de l’activité, MP4 en mode avion sans serveur puis suppression des fichiers et de l’affiche ; HLS VOD avec sélection de variante et lecture sans serveur, tactile et D-pad ; manque d’espace et suppression automatique après visionnage ; téléchargement automatique du prochain épisode autorisé ; relance d’un téléchargement en état FAILED, sans recréer ses métadonnées.
- Les dix scénarios existants continuent de passer : connexion, catalogue, groupes, chiffrement, sauvegarde/restauration, lecture, pause/reprise par vrais appuis tactiles, zapping et plein écran.

## Persistance contrôlée en processus séparés

Le test `OfflineRestartTest` est exécuté à part : mise en file et pause, arrêt complet du processus, reprise dans un nouveau processus, puis nouveau démarrage à froid en mode avion après arrêt du serveur HTTP de fixture. Les trois phases passent. Le serveur a reçu une reprise à l’octet **155 648**, et non une nouvelle copie depuis zéro. La dernière phase relit la vidéo depuis le cache et supprime l’entrée et ses fichiers. Les journaux et les requêtes Range sont conservés dans `verification/offline-*-1.1.0.*`.

## APK et installation

L’APK distribué provient réellement de GitHub Actions. Il est resigné localement avec le certificat existant ; les 312 entrées de contenu, hors signatures, sont identiques au binaire du runner. Les médias de test sont absents de la release. Signature et alignement 16 Ko vérifiés. Profil release non débogable, certificat de développement.

APK GitHub avant signature : SHA-256 `95b99509caa2082b8cf6addfd63617af689c777dcdb8d936e1e7b0417d516cfc`.
APK final : SHA-256 `69fd2dcaddfebaeedd05fb0d9d7ed864e25ebebe1a630ea9e621025425bc715c`.
Certificat : SHA-256 `0572a2b0ca6da71ca8703ccaaf21149aa3bc7db479ae7768962a80b0646b53f8`.

Les mises à jour sans effacement des données ont été installées pendant les tests, y compris avec un téléchargement déjà conservé dans le cache. L’écran Téléchargements s’ouvre sans abonnement enregistré : démarrage à froid en 2 079 ms après nettoyage des seules données de fixture. La capture `IPTV-Flow-telechargements.png` montre cette interface réelle, vide de tout faux catalogue.

## Portée et limites

Émulateur tablette Android 15 / API 35, x86_64, 1280 × 800. Le D-pad emploie les composants Compose for TV sur cet émulateur ; aucun téléviseur ou Honor Pad physique n’a été connecté. Aucun fournisseur réel, licence DRM hors ligne ni support USB / microSD physique n’a été fourni. Leur compatibilité reste à confirmer. Les volumes proposés sont ceux exposant un dossier Android accessible à l’application ; changement de support uniquement avec bibliothèque vide. Aucun déplacement automatique ni téléchargement de chaînes TV en direct. Les contenus nécessitant une licence DRM non prise en charge ne sont pas déprotégés.

Les phases de persistance ont été réalisées sur le même moteur de téléchargement et de cache avant le dernier ajustement qui masque l’action de lecture externe dans le lecteur hors connexion. Le dernier APK complet a ensuite passé la suite des 15 tests.

L’accès web privé demandé pour consulter les identifiants reste une fonction future distincte ; aucune transmission de données à Supabase n’est implémentée dans cette version.

---

Résultats historiques des versions précédentes :

# Vérification — IPTV Flow 1.0.2

Date : 28 novembre 2026.

- Problème reproduit sur la version 1.0.1 par injection de vrais événements tactiles au centre du bouton natif Pause : la vidéo continuait à jouer. Journal : `verification/pause-before-1.0.2.log`.
- Correction : suppression de la couche Compose transparente qui absorbait les appuis au-dessus du lecteur. Les gestes verticaux sont traités par PlayerView uniquement quand les commandes sont masquées. Les appuis restent transmis aux boutons natifs.
- Compilation locale debug / release, 13 tests unitaires et Lint réussis : 0 erreur, 17 avertissements.
- Compilation GitHub Actions réussie sur le commit applicatif `fa21478169b430771c83caead84795f512621800` : https://github.com/Axox93/iptv-flow/actions/runs/46079385631 . 13 tests unitaires réussis, Lint : 0 erreur, 18 avertissements. Artefacts APK et rapports récupérés.
- APK distribué : véritable APK compilé sur GitHub, resigné localement avec le certificat existant pour permettre une mise à jour sans désinstallation. Les 312 entrées de contenu, hors fichiers de signature, sont identiques avant et après signature.
- 10 tests Android instrumentés réussis sur cet APK release en 26,222 secondes : tablette émulée Android 15 / API 35, x86_64, 1280 × 800.
- Nouveau test : appuis tactiles sur Pause puis Lecture, vidéo arrêtée et reprise effective, pour un film et un épisode de série. Vérification du geste de luminosité après masquage des commandes. Le clip de test dure 1,024 seconde et est lu en boucle ; le test accepte le retour du curseur au début lors de la reprise.
- Autres contrôles réussis : plein écran, zapping D-pad, audio AAC / E-AC-3, parcours tactile / télécommande, Room, Keystore et conservation des préférences.
- Signature APK et alignement 16 Ko validés. Certificat SHA-256 : `0572a2b0ca6da71ca8703ccaaf21149aa3bc7db479ae7768962a80b0646b53f8`.
- Installation en mise à jour réussie ; démarrage à froid de la release en 1 644 ms après effacement des seules données de test de l’émulateur.

APK GitHub avant signature : SHA-256 `642ef39d88112fe232ffa26bf27921b805399eab513823c40448f3af9fc259f3`.
APK final distribué : SHA-256 `e07b43def541dda8f7abb0402c19f018c46afe6a8980025e7bd0d6b00b153ea0`.

Les tests ne constituent pas une validation matérielle sur Honor Pad ni une validation sur un fournisseur réel. Aucun abonnement ni flux de démonstration ne figure dans la release.

Résultats historiques des versions précédentes :

---

# Vérification — IPTV Flow 1.0.1

Date : 27 novembre 2026.

- Compilation debug, release, tests Android et Lint réussie avec JDK 21 / SDK 36.
- 13 tests unitaires réussis ; Lint : 0 erreur, 17 avertissements.
- 9 tests Android instrumentés réussis en 55,396 secondes sur tablette émulée API 35, x86_64, 1280 × 800.
- Audio : chargement de FFmpeg, décodage réel des échantillons AAC et Dolby E-AC-3, piste audio sélectionnée, buffers rendus, volume initial à 1, boutons couper/activer vérifiés.
- Plein écran : barres système masquées pour TV, films et séries ; restauration à la fermeture. Deuxième validation de la chaîne ouvrant le plein écran et zapping D-pad vérifiés.
- Parcours tactile, navigation à la télécommande, stockage chiffré, catalogue et personnalisation des groupes : réussis.
- Installation 1.0.0 puis mise à jour 1.0.1 sans désinstallation : réussie. Même certificat de signature.
- APK release installé et démarrage à froid réussi en 1 603 ms après effacement des seules données de test de l’émulateur.
- APK universel, bibliothèques FFmpeg présentes pour arm64-v8a, armeabi-v7a, x86 et x86_64. Signature et alignement 16 Ko vérifiés. Notices conservées. Échantillons de tests absents de l’APK distribué.

Les journaux sont dans `verification/*1.0.1*`. Le test audio vérifie le décodage et le rendu par Android ; la sortie haut-parleur hôte de l’émulateur est désactivée. Aucun test matériel Honor Pad ou abonnement réel n’a été disponible. Le codec exact des flux signalés reste inconnu. La validation finale sur la tablette de l’utilisateur est donc nécessaire.

Résultats historiques de la version précédente :

---

# Vérification — IPTV Flow 1.0.0

Date : 27 novembre 2026.

## Environnement de construction

- Projet indépendant `com.iptvflow.app`.
- JDK 21, Gradle 8.14.3, Android Gradle Plugin 8.13.2, Kotlin 2.3.20.
- Android SDK de compilation et cible : 36. Android minimum : API 26.
- APK universel : arm64-v8a, armeabi-v7a, x86 et x86_64.
- Profil release non débogable, signé avec le certificat de développement local pour l’installation directe.

## Contrôles

| Contrôle | Résultat |
|---|---|
| Compilation debug et release | Réussie |
| Compilation de l’APK de tests instrumentés | Réussie |
| Tests unitaires du filtrage et de validation des entrées | 13 réussis, 0 échec |
| Exécution SQLite des requêtes et du schéma générés par Room | Réussie : FTS, groupes masqués, personnalisation, classement et requête du catalogue |
| Installation de l’APK release et écran de connexion | Réussie sur l’émulateur API 35 |
| Signature APK et entrées de lancement tablette / Leanback | Vérifiées |
| Analyse Lint finale | Réussie : 0 erreur, 17 avertissements non bloquants |
| Suite Android corrigée | 7 tests réussis, 0 échec, exécution de 23,635 secondes |

Les avertissements Lint concernent surtout les versions de dépendances plus récentes disponibles, l’usage de kapt, des suggestions KTX, la taille de la bannière vectorielle et les animations de transition Picture-in-Picture. Aucun avertissement de sauvegarde des identifiants ou d’utilisation d’API sans opt-in ne subsiste.

Les sept tests Android validés sont :

1. Connexion et parcours tactile : catalogue, fiche, favoris, filtres de groupes et passage portrait/paysage.
2. Focus des cartes, navigation D-pad, actions sur les groupes et retour.
3. Décodage MP4 dans le véritable lecteur de l’application, déplacement dans la vidéo, fin de lecture et changement de source.
4. Changement de chaîne par Haut/Bas avant traitement des touches par les commandes Media3.
5. Chiffrement Keystore et sauvegarde/restauration des préférences.
6. Fiches, EPG, URL de lecture, favoris et progression par épisode.
7. Conservation des groupes personnalisés, filtrage des nouveaux groupes, recherche indexée et maintien du cache après erreur fournisseur.

Les journaux définitifs sont conservés dans `verification/`. Les premiers essais ayant servi à corriger l’application ne sont pas comptés comme des validations réussies.

Après effacement des données de test, l’APK release a été réinstallé puis relancé. Android a indiqué `Status: ok`, `LaunchState: COLD`, `TotalTime: 1706 ms`. Cette mesure est indicative et propre à cet émulateur. La capture `IPTV-Flow-connexion.png` des livrables montre l’écran réel sans abonnement ni catalogue enregistré.

## Portée des tests Android

L’appareil de test est un **émulateur de tablette Android 15 / API 35, x86_64, 1280 × 800, densité 160**. Le parcours télécommande utilise les composants Compose for TV et des événements D-pad sur cet émulateur. Ce n’est pas un test matériel sur un téléviseur Google TV.

La suite instrumentée vérifie la connexion à un serveur Xtream local de test, l’accès Room / DataStore / Keystore, les groupes et les filtres lors de nouvelles synchronisations, les recherches, la sauvegarde/restauration, les fiches, l’EPG et la progression. Elle couvre aussi le parcours tactile, le focus et la navigation directionnelle, ainsi que le lecteur réel Media3 avec décodage MP4, déplacement dans la vidéo et changement de source.

Le serveur de test et le petit fichier vidéo officiel AndroidX Media3 résident dans `src/androidTest` et sont **exclus de l’APK de l’application**. Ils ne constituent pas un catalogue de démonstration.

## Points nécessitant un abonnement ou du matériel réel

- Aucun identifiant fournisseur réel n’a été communiqué : les variantes Xtream, le rattrapage et les EPG d’un fournisseur précis restent à confirmer avec cet abonnement.
- La lecture réelle testée utilise un MP4 de test. HLS, MPEG-TS et MKV sont pris en charge par les composants Media3 intégrés, sous réserve des codecs et flux du fournisseur ; leur matrice complète n’a pas été exécutée ici.
- Les décodeurs matériels, les particularités des télécommandes, le Picture-in-Picture et les comportements des différents appareils Android TV / Google TV nécessitent une vérification sur ces appareils.
- La pagination, l’index FTS et les composants Lazy sont implémentés ; aucune mesure de fluidité sur un catalogue fournisseur de plusieurs dizaines de milliers de contenus n’est annoncée.

Le README décrit la compilation, l’installation, la signature, les fonctions et les dépendances au fournisseur. Ce livrable n’est pas présenté comme une certification de compatibilité avec tous les fournisseurs ou tous les appareils.
