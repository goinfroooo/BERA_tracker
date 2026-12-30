# BERA Local

Application Android qui :
1. vous localise ;
2. identifie le massif BERA correspondant ;
3. télécharge le bulletin Météo-France et le conserve en mémoire (y compris hors ligne) ;
4. affiche la météo et la nivologie de la journée en cours, ou de demain s'il est 17h ou plus (heure de Paris) ;
5. télécharge chaque jour à 18h tous les BERA de France, même si l'application n'est pas ouverte, puis supprime ceux de plus de 7 jours ;
6. propose une carte des massifs pour ouvrir les bulletins stockés.

Hors connexion, la synchro de 18h est reportée et réessayée toutes les heures.

## Ouvrir le projet

1. Installer Android Studio.
2. Ouvrir le dossier `android_bera`.
3. Laisser Gradle synchroniser le projet.
4. Brancher un téléphone Android (ou lancer un émulateur) puis exécuter l'application `app`.

Au premier lancement, autoriser la localisation.

## Données

- Contours des massifs : GeoJSON Météo-France (data.gouv.fr).
- Bulletins BERA : flux public EAWS / avalanche.report, qui republie le XML Météo-France du jour.
- Météo locale complémentaire : Open-Meteo.

Les informations avalanche restent indicatives. Consultez toujours le bulletin officiel avant toute sortie.
