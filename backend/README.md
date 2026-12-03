# Partage facultatif — IPTV Flow 1.3.0

Le lecteur reste utilisable sans partager. Aucun abonnement n'est envoyé avant une acceptation explicite. Le dialogue indique le destinataire, les champs transmis et l'accès en clair de l'administrateur. Après accord, l'installation transmet automatiquement ses abonnements actuels et futurs, son modèle et les dates de transmission, sans appairage. La synchronisation est demandée après ajout/suppression d'un abonnement, puis toutes les six heures selon le réseau et les contraintes Android.

Dans Réglages, retirer l'accord bloque les nouveaux envois et demande la suppression distante. Sans réseau, cette demande reste en attente. Après confirmation, le jeton local est supprimé. Désinstaller ou effacer les données Android avant cette confirmation empêche cette installation de terminer la demande. Les sauvegardes de l'hébergeur suivent leur propre rétention ; une copie déjà consultée ou copiée par l'administrateur ne peut pas être rappelée.

## Architecture

- Android : consentement versionné dans DataStore ; capacité aléatoire par installation, chiffrée avec Android Keystore ; WorkManager et HTTPS ; aucune clé d'administration dans l'APK.
- Supabase : migrations dans `supabase/migrations`, fonction Edge `credential-vault`. Schéma privé `iptv_private`, RLS sans politique publique, droits RPC réservés au serveur. Les installations ne peuvent ni lister ni lire les données d'autres appareils.
- Identifiants chiffrés en base par AES-256/PGP, clé générée dans Supabase Vault. L'administrateur autorisé peut les déchiffrer ; ce chiffrement ne protège pas contre cet administrateur ou l'opérateur de la base.
- Portail Sites privé : authentification ChatGPT et accès propriétaire uniquement. Les secrets serveur sont des variables d'environnement, jamais du JavaScript client. La première identité propriétaire authentifiée est épinglée côté base ; les autres sont refusées. La rotation du jeton administrateur réinitialise cet épinglage.
- Les champs en clair apparaissent après « Afficher », puis sont masqués après une minute ou au changement d'onglet. La consultation est journalisée sans valeurs d'identifiants. Copier écrit dans le presse-papiers de l'administrateur.

Portail privé : https://iptv-flow-administration-privee.rifemint2.chatgpt.site

## Recréer sur un autre projet

1. Appliquer les deux migrations dans l'ordre sur un projet Supabase avec Vault et pgcrypto.
2. Déployer `supabase/functions/credential-vault/index.ts` et `handler.mjs`, vérification JWT désactivée car la fonction vérifie la clé publique et des capacités spécifiques. Les variables Supabase serveur fournissent les clés privées ; elles ne doivent pas être recopiées dans Android.
3. Générer un jeton via `public.iptv_vault_rotate_admin_token()` depuis un environnement administrateur sûr. Ne pas enregistrer la réponse dans un dépôt ou un journal. Configurer `VAULT_ENDPOINT`, `VAULT_PUBLIC_KEY`, `VAULT_ADMIN_TOKEN` comme secrets serveur du portail. Préserver son audience propriétaire uniquement.
4. Adapter `SHARING_ENDPOINT`, `SHARING_PUBLIC_KEY`, `SHARING_OPERATOR` et `SHARING_AVAILABLE` dans `app/build.gradle.kts`. La clé publishable est publique ; aucun secret administrateur ne doit être ajouté à ce fichier.
5. Si le destinataire ou les données changent, mettre à jour le texte et la version de consentement Android/SQL, et redemander l'accord avant les nouveaux envois.

## Vérification

`node --test backend/tests/handler.test.mjs` vérifie les frontières d'authentification, les routes, les limites et les erreurs sans secrets. `backend/tests/vault.sql` utilise une transaction annulée et vérifie consentement, chiffrement, isolement, refus d'une autre identité et retrait irréversible de l'ancienne capacité. `node backend/tests/live-device.mjs` vérifie l'API déployée avec des données fictives éphémères puis révoquées. Ne jamais y utiliser d'abonnements réels.

L'absence de politiques RLS sur les tables privées est intentionnelle : aucun accès client direct. Les notices informatives correspondantes ne doivent pas être corrigées en ouvrant ces tables. Les plafonds de requêtes ne remplacent pas le suivi des quotas d'hébergement.
