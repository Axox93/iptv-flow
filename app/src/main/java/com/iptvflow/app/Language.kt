package com.iptvflow.app

import androidx.compose.runtime.Composable

/** Provider titles and descriptions are never translated. */
@Composable fun tr(value: String): String = if(LocalLanguage.current=="en") english[value] ?: errors[value] ?: value else value
private val errors=mapOf(
    "Vérification de l’abonnement…" to "Checking subscription…",
    "Code PIN incorrect." to "Incorrect PIN.", "Trop d’essais. Réessayez dans une minute." to "Too many attempts. Try again in one minute.",
    "Le serveur met trop de temps à répondre. Réessayez." to "The server took too long to respond. Try again.",
    "Serveur introuvable. Vérifiez l’adresse et votre connexion." to "Server not found. Check the address and your connection.",
    "Connexion sécurisée impossible. Vérifiez le certificat du serveur." to "Secure connection failed. Check the server certificate.",
    "Connexion interrompue. Vérifiez votre réseau, puis réessayez." to "Connection interrupted. Check your network and try again.",
    "Saisie ou sauvegarde invalide. Vérifiez les champs et le format du fichier." to "Invalid input or backup. Check the fields and file format.",
    "Impossible de déverrouiller les identifiants. Reconnectez l’abonnement." to "Unable to unlock credentials. Reconnect the subscription.",
    "L’opération n’a pas abouti. Réessayez ou reconnectez l’abonnement." to "The operation failed. Try again or reconnect the subscription.",
    "Le serveur n’a pas renvoyé d’abonnement Xtream." to "The server did not return an Xtream subscription.",
    "Identifiants incorrects ou abonnement expiré." to "Incorrect credentials or expired subscription.",
    "La réponse du fournisseur n’est pas une API Xtream valide." to "The provider response is not a valid Xtream API.",
    "Le catalogue renvoyé par le fournisseur est invalide." to "The provider returned an invalid catalog.",
    "Accès refusé par le fournisseur. Vérifiez les identifiants et l’abonnement." to "Access denied by the provider. Check your credentials and subscription.",
    "Le serveur redirige la connexion. Utilisez son adresse finale dans l’abonnement." to "The server redirects the connection. Enter its final address in the subscription.",
    "Sélectionnez un épisode disponible." to "Select an available episode.",
    "Ce contenu appartient à un groupe masqué ou indisponible." to "This content belongs to a hidden or unavailable group.",
    "Aucune application ne permet d’ouvrir cette bande-annonce." to "No application can open this trailer.",
    "Aucun sélecteur de fichiers disponible sur cet appareil." to "No document picker is available on this device.",
    "Installez un lecteur vidéo compatible, par exemple VLC." to "Install a compatible video player, such as VLC.",
    "Le mode fenêtre flottante est indisponible." to "Picture-in-picture is unavailable.",
    "Format ou codec non pris en charge par cet appareil. Essayez un lecteur externe." to "Format or codec unsupported on this device. Try an external player.",
    "Flux refusé ou indisponible auprès du fournisseur." to "Stream denied or unavailable from the provider.",
    "Lecture interrompue. Vérifiez votre connexion." to "Playback interrupted. Check your connection.",
    "Préférences sauvegardées. Aucun identifiant n’est inclus." to "Preferences saved. No credentials are included.",
    "Préférences restaurées pour l’abonnement actif." to "Preferences restored for the active subscription.",
    "Cache des images effacé." to "Image cache cleared."
)
private val english = mapOf(
    "Activer le son" to "Unmute", "Couper le son" to "Mute", "Pistes audio" to "Audio tracks", "Afficher en plein écran" to "Open full screen",
    "Ce flux ne contient pas de piste audio." to "This stream has no audio track.",
    "Piste audio non prise en charge par cet appareil. Essayez une autre piste audio ou un lecteur externe." to "Audio track unsupported on this device. Try another audio track or an external player.",
    "Sortie audio indisponible. Essayez une autre piste audio ou un lecteur externe." to "Audio output unavailable. Try another audio track or an external player.",
    "TV" to "TV", "Films" to "Movies", "Séries" to "Series", "Tous" to "All",
    "Retour" to "Back", "Fermer" to "Close", "Annuler" to "Cancel", "Valider" to "Confirm", "Enregistrer" to "Save", "Information" to "Information",
    "Rechercher" to "Search", "Actualiser" to "Refresh", "Réglages" to "Settings", "Favoris" to "Favorites", "Reprendre" to "Continue", "Historique" to "History",
    "Votre divertissement, simplement." to "Your entertainment, made simple.",
    "Connectez votre abonnement IPTV" to "Connect your IPTV subscription", "Nom de l’abonnement" to "Subscription name", "Adresse du serveur" to "Server address", "Identifiant" to "Username", "Mot de passe" to "Password", "Afficher le mot de passe" to "Show password", "Se connecter" to "Sign in", "Connexion en cours…" to "Signing in…",
    "IPTV Flow ne fournit aucun abonnement ni contenu. Connectez uniquement vos contenus autorisés." to "IPTV Flow provides no subscriptions or content. Connect only your authorized content.",
    "Ce serveur utilise HTTP : les échanges réseau ne sont pas chiffrés." to "This server uses HTTP: network traffic is unencrypted.",
    "Gérer mes groupes" to "Manage my groups", "Dernière chaîne" to "Last channel", "Rechercher une chaîne" to "Search channels", "Rechercher un titre" to "Search titles", "Trier" to "Sort", "Ordre alphabétique" to "Alphabetical", "Date d’ajout" to "Date added", "Année" to "Year", "Note" to "Rating", "Groupes" to "Groups",
    "Aucun contenu visible" to "No visible content", "Actualisez le catalogue ou vérifiez votre abonnement." to "Refresh the catalog or check your subscription.", "Vérifiez la recherche et les groupes masqués." to "Check your search and hidden groups.", "Options du contenu" to "Content options", "Favori ±" to "Toggle favorite", "Favori" to "Favorite", "Rattrapage" to "Catch-up", "Choisissez une chaîne" to "Choose a channel", "En cours" to "Now", "Suivant" to "Next", "Guide des programmes" to "Program guide", "Guide indisponible auprès du fournisseur." to "Program guide unavailable from the provider.",
    "Rechercher un groupe" to "Search groups", "Tout afficher" to "Show all", "Tout masquer" to "Hide all", "Restaurer les règles" to "Restore rules", "Filtres automatiques" to "Automatic filters", "Mots-clés à conserver" to "Keywords to keep", "Mots-clés à exclure" to "Keywords to exclude", "Conserver uniquement les groupes correspondants" to "Keep matching groups only", "Appliquer les filtres" to "Apply filters", "Afficher la sélection" to "Show selected", "Masquer la sélection" to "Hide selected", "Désélectionner" to "Clear selection", "sélectionnés" to "selected", "affichés" to "shown", "masqués" to "hidden", "Visible" to "Visible", "Masqué" to "Hidden", "Options" to "Options", "Aucun groupe" to "No groups", "Renommer" to "Rename", "Épingler" to "Pin", "Désépingler" to "Unpin", "Monter" to "Move up", "Descendre" to "Move down", "Rétablir le nom original" to "Restore original name", "Renommer le groupe" to "Rename group", "Nom local" to "Local name",
    "Les mots-clés sont séparés par des virgules, sans distinction de casse. Appliquer remplace les exceptions de visibilité ; les noms et l’ordre sont conservés." to "Keywords are comma-separated and case-insensitive. Applying resets visibility overrides; names and order are preserved.",
    "Synopsis indisponible auprès du fournisseur." to "Synopsis unavailable from the provider.", "Regarder" to "Watch", "Reprendre la lecture" to "Resume playback", "Retirer des favoris" to "Remove favorite", "Ajouter aux favoris" to "Add favorite", "Bande-annonce" to "Trailer", "Saison" to "Season", "Aucun épisode disponible" to "No episodes available", "Regardé" to "Watched", "Regarder en rattrapage" to "Watch catch-up",
    "Recherche globale" to "Global search", "Rechercher TV, films et séries" to "Search TV, movies and series", "Les groupes masqués sont exclus des résultats." to "Hidden groups are excluded from results.", "Aucun résultat" to "No results", "Tout effacer" to "Clear all", "Aucun élément" to "No items", "Ouvrir" to "Open", "Supprimer" to "Delete", "Retirer" to "Remove", "Effacer tout l’historique ?" to "Clear all history?", "Les favoris seront conservés." to "Favorites will be preserved.", "Effacer" to "Clear",
    "Activé" to "Enabled", "Désactivé" to "Disabled", "Contrôle parental" to "Parental controls", "Code PIN (4 à 8 chiffres)" to "PIN (4–8 digits)", "Déverrouiller les réglages" to "Unlock settings", "Abonnements" to "Subscriptions", "Actif" to "Active", "Activer" to "Activate", "Actualisé le" to "Updated", "Ajouter un abonnement" to "Add subscription", "Lecteur vidéo" to "Video player", "Épisode suivant automatique" to "Automatically play next episode", "Tampon de lecture (secondes)" to "Playback buffer (seconds)", "Catalogue" to "Catalog", "Actualiser maintenant" to "Refresh now", "Actualisation automatique" to "Automatic refresh", "Désactivée" to "Disabled", "Thème sombre" to "Dark theme", "Langue" to "Language", "Modifier le code PIN" to "Change PIN", "Activer le code PIN" to "Enable PIN", "Désactiver le contrôle parental" to "Disable parental controls", "Définir un code PIN" to "Set PIN", "Données locales" to "Local data", "Effacer le cache des images" to "Clear image cache", "Sauvegarder les préférences" to "Back up preferences", "Restaurer les préférences" to "Restore preferences", "À propos" to "About", "Aucun abonnement ni flux fourni." to "No subscriptions or streams provided.", "Supprimer l’abonnement ?" to "Delete subscription?", "Ses données locales et ses identifiants seront effacés." to "Its local data and credentials will be deleted.",
    "Un code protège les contenus des groupes ADULT, XXX, PORN et EROTIC ainsi que les réglages." to "A PIN protects content in ADULT, XXX, PORN and EROTIC groups, and settings.",
    "La sauvegarde contient les réglages et les groupes de l’abonnement actif. Elle ne contient ni identifiants, ni PIN, ni catalogue." to "The backup contains settings and groups for the active subscription, without credentials, PIN or catalog.",
    "Plein écran" to "Full screen", "Verrouiller" to "Lock", "Déverrouiller" to "Unlock", "Externe" to "External", "Fenêtre" to "Picture-in-picture", "Chaîne −" to "Channel −", "Chaîne +" to "Channel +", "Réessayer" to "Retry"
)
