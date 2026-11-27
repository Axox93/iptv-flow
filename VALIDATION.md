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
