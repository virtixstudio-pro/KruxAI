# KRUX AI

Application Android native (Java) de Virtix Studio : discussion avec plusieurs modèles d'IA, création d'applications Android, recherche web, voix, mémoire.
Dépôt : `virtixstudio-pro/KruxAI`, branche `main`. Mise à jour du 29 novembre 2026.

## Règles de travail (à respecter)

- Pas de fichier .patch : le code et les commandes sont donnés à coller dans Termux, par petites étapes pour économiser le quota.
- Le README se met à jour par commandes `sed` ou `printf`, pas par patch (le README local diverge).
- Le README.md doit toujours être mis à jour à chaque modification (fait, reste à faire, à tester), sans exception.
- Ne recloner GitHub que si l'utilisateur dit « mise à jour ».
- Ne jamais déplacer ni supprimer de fichiers ou de fonctionnalités sans son accord.
- Rien n'est compilé en local (pas de SDK Android) : toujours le dire. Vérifications : `git apply --check` et `javac` (syntaxe seule). La vraie compilation se fait sur GitHub Actions (artefact `KruxAI-debug-apk`).
- Pas de carte bancaire : uniquement des services gratuits sans carte.
- Interface compacte, réponses courtes, commandes prêtes à copier, honnêteté sur ce qui est testé ou non.
- Économie de quota : jamais de gros `cat` ni de longues sorties, seulement les lignes utiles.
- Graphiques : le modèle écrit un bloc ```visuel (aperçu seul, jamais de carte de code) ; un bloc ```html reste du code demandé (aperçu + carte de code). Consigne dans `SystemPromptBuilder`, rendu dans `ChatAdapter`. Non testé sur téléphone.
- Krux Code : `GITHUB: clone` accepte « proprietaire/depot.git » et les URL github.com (le suffixe .git donnait « dépôt inexistant »). Connexion Device Flow : à tester.
- Reprise : cloner le dépôt, lire le README par extraits (sed -n, grep, jamais en entier) et seulement les lignes utiles du code.
- Avant de fournir du code : lancer javac -proc:none sur chaque fichier Java modifié et ne livrer que sans erreur de syntaxe (les « cannot find symbol » sont normaux sans SDK Android). Un &-isolé ou un sed mal échappé a déjà cassé le build (MainActivity ligne 1032).
- Ne jamais enregistrer qu'un utilisateur est mineur. Ne pas publier l'APK tant que des clés API sont dedans.

## Déjà poussé sur GitHub

- Voix vivante, menu d'appui long, boutons de lien, navigateur intégré, export (txt, PDF, CSV, ZIP), blocs de code, thème blanc/noir.
- Analyse de photos, pièces jointes en cartes, réflexion discrète sur une ligne, étapes de réflexion réelles.
- Modèles à jour : Prime, Core, Flow, Max, Nova (catalogue vérifié le 17/11).
- Création d'apps : quota de 5 par semaine, plafonds relevés, permissions utiles autorisées, aperçu interactif, secours automatique entre modèles.
- **Fichiers livrés** : bloc compact « N fichiers » avec **Tout enregistrer (ZIP)**, Partager, liste de 5 lignes (`DeliveredFileCards`).
- **Apps générées uniques** : identifiant d'installation différent par app (`com.krux.<nom><6 hex>`, `BuildTemplates.uniqueAppId`) et direction visuelle tirée au hasard (`DesignDirection` : palette, formes, typographie, structure, navigation).

## Mode web (React + TypeScript), en cours

- **Pourquoi** : la création d'apps en Java coûte 4 à 5 fois plus de tokens et de requêtes (code verbeux, erreurs de compilation, chaque essai passe par GitHub Actions). Les autres générateurs d'apps utilisent TSX, TS ou React.
- **Principe** : l'IA n'écrit que `src/*.tsx`, `src/*.ts`, `src/*.css`. KRUX fournit le reste : coque Android fixe avec WebView (pont `window.Krux` : `toast`, `share`, `copy`, `vibrate`), `package.json` (React 19.3.1, esbuild 0.28.2, TypeScript 5.9.3), `tsconfig.json`, `src/krux.d.ts` et le workflow `npm install`, `tsc --noEmit`, esbuild, puis Gradle. Aucun autre paquet que `react` et `react-dom`.
- **Code** : `builder/WebTemplates.java` (coque, workflow, app d'exemple), `builder/WebBuilder.java` (prompts, chemins, politique de sécurité, vérification locale gratuite), `AppBuilder` (paramètre `web`).
- **Activation** : `"web": true` dans `build` de `assets/krux_config.json` (défaut `false`). Une modification ou une reprise suit le mode de l'app d'origine (présence de `src/main.tsx`). Les apps Java existantes ne changent pas.
- **État au 18/11** : activé par `activer-mode-web.patch` (`"web": true`) pour un premier test réel ; jamais lancé sur téléphone ni sur une vraie CI. Si le build échoue : coller les lignes `error:` ou `error TS`.
- **Testé** (hors téléphone) : `npm install`, `tsc` et esbuild sur l'app d'exemple, rendu dans jsdom, 26 vérifications de la logique avec un faux générateur d'IA, compilation d'`AppBuilder` avec des stubs `org.json` et Android.
- **Non testé** : le `MainActivity` de la coque (non compilé), la CSP de `index.html`, l'envoi GitHub et le build Actions réels, tout ce qui se passe sur téléphone.


- **Apps modifiables et réflexion** : bouton **Modifier** dans « Mes apps », palette imposée vérifiée, étape « Vérification de la réponse » (et « Correction de la réponse ») dans la ligne de réflexion, seulement quand la relecture a lieu (`AnswerCheck.Hook`).

## Patchs prêts, à appliquer dans cet ordre


1. `inscription-fluide.patch` : inscription sans faux « trop de temps » ; si l'e-mail existe déjà, reconnexion automatique avec le même mot de passe, sinon bascule vers la connexion (`LoginActivity`).
2. `theme-blanc-lisible.patch` : sélecteur de modèle, boîte « Compte créé » et en-tête des tableaux suivent la palette (thème Blanc lisible).
3. `tts-pause-reprise.patch` : pause puis Play reprend à la phrase en cours (`VoiceStyler.speakFrom`, `MainActivity.toggleTtsPlayback`).
4. `activer-mode-web.patch` : `"web": true` dans `assets/krux_config.json` pour tester la création d'apps React/TypeScript (remettre `false` pour revenir au Java).
5. `reprise-generation.patch` : création d'app : les fichiers déjà reçus sont gardés entre les essais et enregistrés dans `partial` ; la même demande relancée dans les 24 h reprend (`AppBuilder.generateParsed`, `BuildCheckpoint`).
6. `code-exploitable.patch` : repli sur des blocs `=== chemin ===` quand le JSON est inutilisable (`builder/BlockFiles.java`, test `BlockFilesTests`), et raison de chaque essai dans le message d'erreur. À poser après le 5.
7. `splash-pro.patch` : splash de 4,5 s coupé en pleine animation, remplacé par 2,3 s, un toucher pour passer, plus de double lancement (`SplashActivity`).
8. `splash-noir.patch` : splash toujours noir quel que soit le thème (étiquettes de thème retirées du layout, barres système noires, plus de `KruxTheme.apply` donc plus de recréation de l'écran). À poser après `splash-pro`.
9. `cartes-images.patch` : jusqu'à 2 photos en cartes au-dessus du champ de saisie (miniature, croix, bouton Modifier : remplacer, pivoter, rogner au carré), envoyées à Mistral et Gemini (`AttachmentStrip`, `ApiClient.attachNextImages`, `MainActivity`).

Vérifiés avec `git apply --check` et `javac` (syntaxe seule). Rien n'est compilé ni testé sur téléphone.

## Reste à faire, dans l'ordre

Légende : [ ] à faire, [~] en cours, [x] fait. Un patch à la fois, README mis à jour à chaque patch.

### 0. En attente de push
- [x] `zip-code-source.patch` : zip du projet complet (`krux-source.zip`, classe `SourceZip`) rangé à côté de l'APK après chaque build réussi, et bouton **Code** dans « Mes apps » pour le partager. À tester sur un vrai build.
- [x] `reflexion-verification-etape.patch` : étape « Vérification de la réponse » (et « Correction de la réponse ») dans la ligne de réflexion.

### 1. Petits correctifs qui se voient tout de suite
1. [~] **Reprise là où Krux s'est arrêté** (chat : bouton Continuer ; apps : patch `reprise-generation`, à tester) : si une réponse ou une création d'app est coupée ou stoppée, il continue au point d'arrêt au lieu de recommencer (s'appuyer sur `BuildCheckpoint` et `completeTruncated`).
4. [x] **Date et heure** : Krux lit l'heure et la date de l'appareil (ajout dans `SystemPromptBuilder`), pour répondre à « quelle heure est-il ? » et ne plus se tromper sur « aujourd'hui ».
5. [x] **Vrai raisonnement, moins de questions** : fini les « peux-tu préciser… » à répétition. Krux répond d'abord avec une hypothèse annoncée en une ligne ; au plus une question, et seulement s'il est vraiment bloqué. Prompt système plus court, étape de plan réelle, grands modèles en premier.
6. [x] **Réflexion en haut du message**, comme chez Claude : la ligne grise est au-dessus de la réponse (vérifier `ChatAdapter.setupReasoning`), étapes réelles seulement.
7. [~] **Cartes d'images en haut du chat** : miniature de l'image, bouton **Modifier** (recadrer ou remplacer), croix pour la retirer, **2 images au maximum par message**. Patch cartes-images (2 photos, Modifier : remplacer, pivoter, rogner au carré), à tester.
- [ ] **Recadrage libre des photos** : cadre à déplacer (vue dédiée) ; aujourd'hui « Modifier » ne fait que rogner au carré et pivoter.
8. [ ] **Sélecteur de modèles plus agréable** : petite fenêtre compacte qui se déroule comme un parchemin, au lieu d'un grand carré plein écran ; liste qui défile car il y a plus de modèles à afficher ; couleurs du thème, badge PETIT/GRAND, description courte (`showKruxModelSelector`). Couleurs du thème suivies (patch `theme-blanc-lisible`) ; reste le format parchemin.
- [ ] **Thème Blanc, fin de couverture** : blancs et fonds sombres encore codés en dur dans `activity_privacy`, `activity_studio`, `activity_signup`, `activity_auth_welcome` (layouts) et dans le bloc d'aperçu des bulles de `MainActivity` (vers la ligne 3570, à vérifier s'il sert encore). Demander une capture d'un écran resté cassé.
- [x] **Splash** : supprimé le 29/11, démarrage direct vers l'accueil ou la connexion.
- [~] **Actions masquées pendant une création d'app** : ni le message qui lance la création ni la bulle de progression n'affichent copier, partager, télécharger, lecture, avis (patch `actions-creation-app`, à tester). Le drapeau n'est pas enregistré : en rouvrant la conversation, le message d'introduction retrouve ses actions.
- [ ] **TTS : Live et bulle flottante** : `LiveActivity` et `FloatingKruxService` ont leur propre `TextToSpeech` (arrêt seulement, pas de reprise). Vérifier si le même défaut de pause existe.

### 2. Création d'apps
9. [~] **Erreur « L'IA n'a pas produit de code exploitable »** (revient tout le temps) : à confirmer avec la phrase complète après les deux-points. Cause probable : un seul gros JSON avec tous les fichiers, fragile. Remède : blocs `=== chemin ===` suivis du code, en plusieurs passes (plan et écrans, fichiers par lots, relecture) dans `AppBuilder.generateParsed`. Patch `code-exploitable` : repli en blocs et raison de chaque essai dans le message ; si ça revient, coller la phrase complète.
10. [ ] **Pauses anti-saturation** : espacer les appels par fournisseur (erreurs 429) et remplacer « Ce moteur est saturé, je passe sur un autre… » par « Je prends une courte pause… ».
10. [ ] **Clé de signature stable par app** : sans elle, une app modifiée ne peut pas remplacer l'ancienne, et pas d'AAB pour Google Play.
10. [x] **Reprise d'apps** : bouton **Modifier** et zip du code source à côté de l'APK (bouton **Code**, patch `zip-code-source`). Reste à tester sur un vrai build.
11. [ ] **Nouveau mode « Web / React Native »** (inspiré de Snapp AI) : projets en TypeScript, TSX, JS ; aperçu en direct dans l'app (compilateur TSX embarqué + react-native-web dans une WebView, proche du rendu final mais pas identique à Android) ; éditeur de code ; modification par chat. Livraison : **APK** et **AAB** par GitHub Actions. **iOS** : export du code source seulement, car l'installation sur iPhone demande un compte Apple Developer payant avec carte.

### 3. Intelligence et services
12. [ ] **Mémoire** : Krux décide de ce qu'il retient, dès l'inscription (questions d'accueil). Base : `MemoryBook`, `MemoryExtractor`, `MemorySelector`.
13. [ ] **Recherche web, partie 2** : deuxième moteur, recherches enchaînées, plus de pages lues, vérification croisée, sources citées.
14. [ ] **Patch d'économie de quotas** ; vérifier la bannière hors ligne « Réessayer ».

### 3b. Fichiers et Krux Code
- [~] **Onglet Fichiers et barre latérale compacte** (import de fichiers, tuiles Mes apps / Fichiers) : `fichiers-onglet.patch`.
- [~] **Krux Code** (fichiers-krux-code, 22/11, à tester) : écran réservé au code, sans bavardage, qui édite les fichiers importés comme dans un terminal ; style sombre original, diff rouge et vert, bouton Annuler.

### 4. Sécurité et publication
15. [ ] **Proxy IA** : déployer `worker/ai-proxy`, mettre son URL dans `krux_config.json`, retirer les clés de l'APK (`build.gradle`, workflow), puis **révoquer et renouveler toutes les clés**. Pas d'APK public avant.
16. [ ] Backlog : mode Live ; images (filigrane, partage en fichier) ; préparation Google Play ; test de la connexion Google du site.

## Sécurité des clés (priorité)

Le Worker `worker/ai-proxy` est prêt mais **pas déployé** : variable `FIREBASE_PROJECT_ID`, secrets GROQ, CEREBRAS, MISTRAL, HF, GEMINI, liaison D1 `DB`. Ensuite : mettre son URL dans `assets/krux_config.json` (`ai_proxy.url`), retirer les clés de `build.gradle` et du workflow, puis **révoquer et renouveler toutes les anciennes clés** (elles sont dans les APK déjà distribués).

## Infrastructure

- Firebase : projet `krux-9fd33` (Auth e-mail, Google, téléphone, anonyme ; Firestore `users/{uid}`).
- Cloudflare : Worker de stockage (D1 `krux-db`, KV `krux_storage`), site `https://virtix-studio.kruxvirtix.workers.dev` (dossier `docs/`, redéployé à chaque push sur `main`).
- Contact public : `virtixstudio@gmail.com`.
- Documentation détaillée : `PASSATION-KRUX.md`, `ANALYSE-PROJET.md`, `OBJECTIFS-MEMOIRE.md`.

## État actuel et limites connues

- Aucune compilation locale : seule la CI GitHub compile. Quand elle échoue, coller les lignes `error:`.
- Les apps générées n'ont pas été testées sur téléphone par Krux : l'aperçu et la compilation donnent un APK, pas une garantie de qualité.
- Mistral (offre gratuite « Experiment ») peut entraîner sur les données : vérifier avant d'affirmer le contraire dans la page de confidentialité.
- Hugging Face non testé (inférence gratuite capricieuse).
- Le mode web (React/TSX) n'a jamais été lancé sur téléphone ni sur un vrai build GitHub (voir « Mode web »). En mode web, coller aussi les lignes `error TS` quand la CI échoue.
- Tests sans Android : `JAVA_TOOL_OPTIONS="-Dfile.encoding=UTF-8" sh tools/builder-tests/run.sh`. `BuildProgressTests` échoue (14/21) depuis avant les patchs (à examiner) et `run.sh` s'arrête à la première série en échec : `BlockFilesTests`, en fin de fichier, peut ne pas se lancer ; le lancer seul si besoin.

## Poussé le 18/11 (soir)
- `cle-signature-stable.patch` : clé debug fixe (secret GitHub `KRUX_DEBUG_KEYSTORE_B64`, étape « Restore stable debug keystore » de `build.yml`). Une mise à jour remplace l'ancienne version. Concerne l'APK de KRUX, pas encore les apps générées. Garder une copie de `~/krux-debug.keystore` hors du dépôt.

## Studio de création d'apps (priorité n°1, la raison d'être de KRUX) - noté le 18/11/2026
Objectif : qualité de pointe. L'utilisateur doit se dire « j'abandonne ChatGPT et Android Studio ».
- [ ] **Écran de personnalisation** soigné avant la création : nom, palette, style, et **carte « Importe l'icône de l'application »** (l'image devient l'icône de l'app générée).
- [ ] **Aperçu dans un faux téléphone** (style émulateur) : beau fond d'écran, seulement 2 apps (VX Browser et l'app demandée), comportement de vrai téléphone ; glisser du haut vers le bas ouvre les réglages rapides (mode avion, Wi-Fi, point d'accès mobile…).
- [ ] **Agent Krux à côté du téléphone** (visage du mode Live, allure d'agent), à préciser.
- [ ] **Édition manuelle sans IA** dans l'aperçu : ajouter des éléments, coller des blocs, agrandir, déplacer.
- [ ] **« Modifier avec KRUX » = petite carte de conversation** dans le Studio (pas de retour aux messages), modification visible en direct.
- [ ] **Tous les fichiers créés visibles dans « Mes fichiers »** (voir `fichiers-onglet.patch`).
- [~] **Krux Code** (fichiers-krux-code, 22/11, à tester) : l'onglet n'existe pas encore (voir 3b), à créer.

- **Aperçu : Demander à Krux** (19/11) : champ « Demander à Krux » dans l aperçu web (AppBuilder.Refiner, WebPreviewDialog), correction automatique des erreurs de l aperçu (2 essais), relance automatique d un build annulé ou expiré (2 fois). Jamais testé sur téléphone ni sur une vraie CI.

## Journal du 22/11/2026

### Fait (patchs à appliquer : zip-code-source puis fichiers-krux-code)
- [x] `zip-code-source` : après chaque build réussi, `krux-source.zip` (projet complet, classe `SourceZip`) est rangé à côté de l'APK ; bouton **Code** dans « Mes apps » pour le partager. Les apps déjà créées n'ont pas de zip.
- [x] `fichiers-krux-code` : **Krux Code** (`KruxCodeActivity`) : écran réservé au code, ouvre un fichier de Fichiers, répond seulement par du code, diff rouge/vert, « Appliquer » puis « Annuler la modification ».
- [x] Barre latérale modernisée : trois tuiles égales (Mes apps, Fichiers, Krux Code), tuiles de 64 dp, bouton « Nouveau chat » plus haut.
- [x] Tout fichier généré par Krux est rangé à plat dans l'onglet **Fichiers** (`WorkspaceStore.saveGenerated`, appelé par `MainActivity.deliverToWorkspace`). Avant, ils allaient dans des sous-dossiers `workspace/<date>/` que l'onglet ne montrait pas, et un chemin à sous-dossiers faisait échouer l'écriture.
- [x] Anciens fichiers des sous-dossiers : COPIÉS dans Fichiers au premier passage (`adoptSubfolders`, marqueur `.adopted`), originaux intacts.

### À tester sur téléphone (rien n'est compilé en local)
- [ ] Compilation GitHub Actions des deux patchs.
- [ ] Krux Code : ouvrir un fichier, demander une modif, Appliquer, Annuler ; créer un nouveau fichier.
- [ ] Demander un fichier à Krux : il apparaît dans Fichiers (pas en double au redémarrage).
- [ ] Bouton Code de « Mes apps » sur un nouveau build.

### Reste à faire, dans l'ordre
1. [ ] Mémoire : Krux décide de ce qu'il retient dès l'inscription (`MemoryBook`, `MemoryExtractor`, `MemorySelector`).
2. [ ] Recherche web partie 2 (2e moteur, recherches enchaînées, plus de pages lues, sources citées).
3. [ ] Patch d'économie de quotas ; bannière hors ligne « Réessayer ».
4. [ ] Sélecteur de modèles en parchemin ; recadrage libre des photos ; fin du thème Blanc ; TTS Live et bulle.
5. [ ] Création d'apps : erreur « code exploitable », pauses anti-saturation, clé de signature stable, mode Web / React Native.
6. [ ] Proxy IA à déployer, retirer les clés de l'APK, puis révoquer et renouveler toutes les clés (pas d'APK public avant).

## Connexion Google - noté le 22/11/2026
- [x] `google-connexion` : `GoogleSignInHelper` (Credential Manager + Firebase `GoogleAuthProvider`) branché sur les boutons de `AuthWelcomeActivity` et `LoginActivity`. Avant, les deux boutons étaient des bouchons. Nouveau compte Google : profil enregistré (`saveProfile`).
- [ ] Côté Firebase (projet `krux-9fd33`) : activer le fournisseur Google ; la SHA-1 de la clé stable doit être dans l'app Android (étape « Print Debug Certificate Fingerprints » du workflow) ; retélécharger `google-services.json` après ajout.
- [ ] À tester sur téléphone : connexion Google nouveau compte et compte existant ; erreur « SHA-1 » si l'empreinte manque.

## À faire, noté le 22/11/2026 (demandes du propriétaire, dans l'ordre)
1. [~] **Faux téléphone de l’aperçu** (agrandi, avatar déplaçable et navigateur faits, à tester sur téléphone) : grand (presque tout l'écran, un peu moins en haut comme une fenêtre Windows) ; 3e app factice **Navigateur** qui fonctionne ; avatar Krux sorti du téléphone, posé à côté (centre gauche), déplaçable, seulement pour personnaliser l'app avec lui.
2. [ ] **Éditeur intégré à l'aperçu** : personnaliser l'app sans passer par Krux (ajouter une icône, rognage automatique...) pour économiser les quotas.
3. [ ] **Bug photos** : envoi d'image = « API absent » (ex. Krux Flow) alors que le texte marche en choisissant Flow ; l'analyse de photo ne marche pas. Vérifier le choix du modèle vision et la clé.
4. [ ] **Krux Code = vrai agent** (pas factice) : style terminal, sessions (bouton + en haut), conversations et fichiers conservés, coloration syntaxique, ouvre le navigateur de Krux, lit/extrait le texte des pages, parle peu et code plus.
5. [ ] **Aperçu web** (HTML/CSS/JS) : mêmes systèmes que le faux téléphone.
Méthode : le téléphone d'abord, puis un ou deux points à la fois. Économie de quota : peu de lecture, pas de gros cat.
- [~] **Bug photos (22/11)** : avec une image, seuls Gemini et Mistral sont utilisés (`visionOnly`). KRUX Flow = Mistral. Hypothèse : Mistral refusait `image_url` en objet `{url}` (il documente une chaîne) ; la chaîne est maintenant envoyée pour Mistral. Le message « Clé Gemini absente » vu ensuite vient du repli sur Gemini (secret `GEMINI_API_KEY` vide ?) et masque la vraie erreur de Flow. À tester ; si ça échoue encore, coller l'erreur.
- [~] **Mini chat Krux (22/11)** : avatar à droite, déplaçable ; panneau avec bulles (dictée ou texte) et éditeur intégré (nom, couleur, icône rognée en carré) sans appeler Krux. À tester.
- [~] **Krux Code, partie 1 (22/11)** : sessions conservées (bouton ＋, menu sur le titre, suppression), conversations et fichier de chaque session gardés dans `SharedPreferences` (`krux_code`), les 5 dernières demandes sont renvoyées à Krux pour garder le fil, coloration syntaxique légère dans le diff (`CodeHighlighter`). À tester.
- [ ] **Krux Code, partie 2 (agent)** : Krux ouvre le navigateur intégré, lit/extrait le texte des pages, enchaîne plusieurs actions (lire, modifier, créer) avec peu de texte ; coloration aussi dans la vue du fichier ouvert.
- [~] **Krux Code, partie 2 (22/11)** : agent à actions. Krux répond par une ligne `OUVRIR: https://...` ou `CLIQUER: texte` ; l'app ouvre la page dans un navigateur visible en haut de l'écran (WebView, `NavigateurK`), extrait le texte (`document.body.innerText`, 6000 caractères max) et le renvoie à Krux, jusqu'à 5 actions par demande, puis la réponse habituelle (diff à appliquer). Seulement http/https. À tester sur téléphone : sites qui refusent le WebView, pages très longues, quotas.
- [ ] Reste : coloration dans la vue du fichier ouvert, bouton Stop pendant l'agent, choix du modèle de Krux Code.
- [~] **Aperçu web HTML/CSS/JS dans le faux téléphone (22/11)** : menu « Paramètres de l'aperçu » > **Aperçu téléphone Krux** ouvre l'app HTML dans le même téléphone que les apps React (barre d'état, réglages rapides, Bloc-notes, Navigateur, avatar, éditeur d'icône). `chrome.js` affiche tel quel un `index.html` sans TSX/TS/JSX. Limites : le mini chat/dictée n'est pas branché pour les pages HTML (pas de `Refiner`) ; l'iframe est isolée (`allow-scripts` seul) donc `localStorage` peut être refusé dans la page. À tester. Reste : brancher la dictée sur « Modifier avec Krux », et décider si ce téléphone devient l'aperçu par défaut.
- [x] **Bouton Stop de l'agent Krux Code (22/11)** : pendant que Krux travaille, le bouton ▶ devient ■ ; un appui coupe la requête (`ApiClient.cancelCurrentRequest`), le chargement du navigateur et la suite des actions (compteur `runId` qui ignore les réponses tardives). À tester.
- [~] **Menu + modernisé (22/11)** : grandes icônes (appareil photo, photos, fichiers), vrais interrupteurs (web, Réflexion avec mention ×4 de quota, Apprentissage qui agit sur les réponses). À tester sur téléphone (menu-plus.patch).

## Mise à jour du 22/11/2026 (soir)

### Fait (rien n'est compilé en local : à vérifier par la CI puis sur téléphone)
- [~] **Navigateur de Krux Code par session** (navigateur-session.patch) : réduit par défaut, pages visitées rangées dans la session (6 au plus, en pastilles), rechargées seulement à l'agrandissement. Texte de page envoyé à l'IA : 6000 → 2000 caractères (total 3500 par demande). Lecture d'écran : 6000 → 2500.
- [~] **Panneau de questions avant la création d'une app** (panneau-creation.patch) : style, fonctions en plus, nom, icône importée (devient l'icône de l'APK, apps web), base de données (Supabase : pour l'instant seulement la couche `src/data.ts`). Les choix s'ajoutent à la demande, sans appel IA.
- [~] **Krux Code agent** (krux-code-agent.patch) : pilote les sites à rythme humain (OUVRIR, CLIQUER, TAPER, DEFILER ; pause de 0,5 à 1,3 s avant chaque action, frappe de 35 à 95 ms par caractère, 8 actions au plus). Seules limites : jamais de mot de passe, confirmation avant un clic « payer / acheter / supprimer le compte ». Une demande « crée une application… » ouvre le créateur d'apps.
- [~] **« Clé API absente » en reconnaissance d'images** (même patch) : un moteur sans clé dans l'APK est sauté au lieu d'écraser la vraie erreur ; si aucun moteur n'a de clé, le message le dit. Si ça revient, vérifier les secrets GitHub (surtout MISTRAL_API_KEY) et lire la ligne « (détail : … ) ».

### À faire, dans l'ordre
1. [ ] Guide Supabase pas à pas dans le navigateur intégré (carte « clique ici »), collage de l'URL et de la clé, branchement dans l'app.
2. [ ] Icône importée aussi pour les apps natives (aujourd'hui : apps web seulement).
3. [ ] Compteur de 20 messages par jour (code de ChatGPT, non poussé, bloque l'envoi si le réseau est lent) : décider, puis version non bloquante.
4. [ ] Lecture d'écran : autoriser « paramètres restreints » sur le téléphone (le patch est déjà poussé).
5. [ ] Écran de création façon Snapp AI : attendre une capture d'écran du propriétaire.

## Mise à jour du 22/11/2026 (documentation)

- Fait (patch krux-lit-la-doc) : Krux lit docs.txt du site Virtix quand la question le concerne (utils/VirtixDocs.java). Patch site : site-pages-pro.
- À tester sur téléphone. Rien n'est compilé ici (pas de SDK Android).
- Mis de côté : patch de la barre latérale, à refaire en plus sobre.

## Mise à jour du 22/11/2026 (site)

- Fait (patch site-virtix-docs) : pages Applications, Documentation et Créateurs dans docs/, menu étendu sur toutes les pages, docs/docs.txt pour Krux.
- À faire : compléter createurs.html (nom, liens) ; vérifier que docs.txt répond une fois le site redéployé.
- Mis de côté : barre latérale, à refaire plus sobre.

- [~] **Guide d'activation de la lecture d'écran (22/11)** : écran pas à pas (Accessibilité, puis « paramètres restreints » si grisé), détecte l'activation et se ferme tout seul ; ouvert par le visage de Krux et par Réglages > Lecture de l'écran. À tester sur téléphone.

## Journal du 24/11/2026

### Fait
- Mode web : Krux ne refuse plus les demandes Java ou natif, il les réalise en React + TypeScript.
- API : délai de lecture porté à 120 s pour les longues générations.
- Appui long sur une réponse : feuille de sélection presque plein écran, sans « tout sélectionner » d'office.
- « Réessayer » : efface la réponse puis régénère au même endroit.
- Clés IA : les 5 secrets GitHub sont créés (GROQ, CEREBRAS, MISTRAL, HF, GEMINI). `gh` est connecté dans Termux.

### Reste à faire
- Tester l'APK une seule fois, après toutes les modifications (photos, appui long, réessayer, longues générations).
- Plantage pendant l'écriture des réponses (mises à jour trop fréquentes de la liste).
- Boutons d'action : plus modernes, visibles seulement une fois la réponse terminée.
- Tableaux à refaire.
- Écran mémoire : liste par sections, comme dans l'app Claude.
- Krux Code : import d'un zip, de fichiers ou d'un projet Android, compilation sans appeler l'IA ; pilotage de sites ; clonage de dépôts et commandes.
- Sites générés trop sobres : ajouter des consignes de design dans le prompt.
- Panneau de questions avant la création d'une app, réflexion, envoi de photos, menu « + ».
- Cloudflare : token (bouton « Continuer » bloqué), proxy, puis révocation des clés.

- [~] **Editeur photo (24/11)** : menu Modifier la photo > Dessiner / entourer (PhotoEditorDialog : trait, cercle, flèche, couleurs, annuler, pivoter). A tester.

- [~] **Capacités (24/11)** : Paramètres > Capacités (CapacitesActivity, AgentPrefs) : mode agent, navigateur en direct, actions par demande (3/5/8/12). A tester.

- [~] **Ecran memoire (24/11)** : refait façon "Fichiers mémoire" (MemoryActivity) : sections, cartes avec date de mise à jour, vue d'un fichier à puces avec corbeille, barre "Indiquez à Krux ce qu'il faut modifier" (micro + IA). A tester, surtout les suppressions par IA.

- [~] **Sources en haut (24/11)** : le bloc des sources web passe en haut de la réponse (item_chat_ai.xml). A tester.

- [~] **Krux Code, édition ciblée (24/11)** : modifications par blocs CHERCHER/REMPLACER (seules les lignes concernées changent), fichier ouvert coloré avec numéros, menu Fichier > Ajouter des fichiers. A tester.

- [~] **Aperçu libre et grand (24/11)** : fenêtre plein écran sans cadre (WebPreviewDialog), Retoucher/Couleurs en pastilles, aperçu HTML dans le même téléphone (réglage krux_capacites/html_telephone, défaut vrai). Correction : le menu "Aperçu téléphone Krux" bloquait le thread principal. A tester.

## Notes du 24/11/2026 (patchs de la session, dans l'ordre)
Ordre d'application : editeur-photo, capacites-agent, krux-code-edition-ciblee, ecran-memoire, sources-en-haut, apercu-libre-grand. Appliquer avec `git apply --exclude=README.md` (le README se met à jour à la main).
- [~] **Éditeur photo** : menu Modifier la photo > Dessiner / entourer (`PhotoEditorDialog` : trait, cercle, flèche, couleurs, annuler, pivoter). Le bug des photos Mistral n'a pas eu besoin de correctif (les images passent).
- [~] **Capacités** : Paramètres > Capacités (`CapacitesActivity`, `AgentPrefs`) : mode agent, navigateur en direct, actions par demande (3/5/8/12). Réglages dans `krux_capacites`.
- [~] **Krux Code, édition ciblée** : blocs CHERCHER/REMPLACER (seules les lignes concernées changent), fichier ouvert coloré avec numéros, menu Fichier > Ajouter des fichiers. Surveiller les modèles qui respectent mal le format.
- [~] **Écran mémoire** : refait façon « Fichiers mémoire » (sections, cartes avec date, vue à puces avec corbeille, barre « Indiquez à Krux ce qu'il faut modifier » avec micro). Tester les suppressions par IA.
- [~] **Sources en haut** : le bloc des sources web est en haut de la réponse (`item_chat_ai.xml`).
- [~] **Aperçu libre et grand** : fenêtre plein écran sans cadre (`WebPreviewDialog`), Retoucher/Couleurs en pastilles, aperçu HTML dans le même téléphone (`krux_capacites/html_telephone`, défaut vrai). Corrige un blocage : le menu « Aperçu téléphone Krux » appelait la fenêtre sur le thread principal.
### À faire ensuite
- [ ] Outil no-code dans le téléphone : choisir un élément pour changer texte, couleur, taille ; ajouter bouton ou image ; sauvegarder.
- [ ] Interrupteur `html_telephone` dans Capacités.
- [ ] Krux Code : import d'un zip ou d'un projet Android, compilation sans IA, clonage de dépôts et commandes.
- [ ] Brancher la dictée du mini chat sur les pages HTML.
- [ ] Plantage pendant l'écriture des réponses ; boutons d'action plus modernes ; tableaux ; design des sites générés ; panneau de questions avant création d'app.
- [ ] Cloudflare : token, proxy IA, puis révocation et renouvellement des clés.

## Journal du 24/11/2026 (soir)

### Fait
- [x] `anti-plantage-streaming` : mises à jour de la bulle regroupées (120 ms) pendant l'écriture. Poussé (7f32532). À tester.

### Patchs prêts, à appliquer dans cet ordre (pas confirmés poussés)
1. `recherche-longue` : attente du moteur de recherche web 25 s → 45 s (`ApiClient`). Hypothèse : si la coupure continue, coller l'erreur.
2. `verif-cles-ci` : étape du build GitHub qui signale les clés IA vides (noms seulement). Si « clé API absente » revient, regarder ce journal.
3. `boutons-actions` : boutons d'action 36 dp (`item_chat_ai.xml`).
4. `boutons-pastille` : barre d'actions en pastille (`bg_actions_pill.xml`), après `boutons-actions`.
5. `krux-code-import-zip` : « Importer un projet (zip) » dans Krux Code (`core/ProjectStore.java`, testé hors téléphone).
6. `krux-code-import-dossier` : « Importer un dossier / projet Android » (après le 5).
7. `projets-fichiers-krux-code` : projets visibles dans Fichiers, navigateur et édition dans Krux Code, nouveaux fichiers créés dans le projet (après le 6).

### Reste à faire, dans l'ordre
1. [ ] Écran de stockage dans les quotas : « Stockage X / 10 Mo » et bouton **Libérer de l'espace** (liste des projets par taille, suppression). Où se trouve l'écran des quotas : à préciser.
2. [ ] Sauvegarde en ligne liée au compte (les projets reviennent après reconnexion) : D1 (5 Go gratuits), un projet compressé en morceaux d'environ 1 Mo, seuls les fichiers modifiés renvoyés. 10 Mo par compte, compté sur la taille compressée. Dépend du Worker Cloudflare déployé (token bloqué). Pas KV (1000 écritures par jour pour tout le compte).
3. [ ] Krux Code : compiler un projet importé sans IA (circuit `GithubClient` : createRepo, putFile base64, dispatch, waitRun, downloadApk ; workflow `build.yml` Gradle à fournir si le zip n'en a pas). Puis clonage de dépôts et commandes.
4. [ ] Bouton « Réessayer » dans la barre d'actions ; tableaux à refaire ; consignes de design dans le prompt des sites générés.
5. [ ] Proxy Cloudflare, retrait des clés de l'APK, puis révocation des clés.
- Tester l'APK une seule fois, après toutes les modifications.

### Nettoyage du README à faire
- [x] Doublons supprimés le 29/11 (bloc « À faire du 22/11 » et journal du 29/11).
- `README.m` est vide : à supprimer seulement avec ton accord.

## Journal du 24/11/2026 (nuit)

### Fait
- [x] Emoji remplacés par des icônes SVG dans l'app, en 3 patchs poussés (afd4b80, 7a7a244, c8b8cf3).
  - Nouvelles icônes au trait : ic_line_agent, globe, package, file, mic, trash, check, pin, play, chat. Helper ui/UiIcons (teinte et taille par le code).
  - Écrans touchés : Capacités, fichiers livrés, Mémoire (micro, corbeille), Live (micro), liste des modèles (coche), Krux Code (barre de page, liste de fichiers), historique (épingle), boutons de code (codebar.js, SVG intégrés), écran Studio.
  - Emoji simplement retirés du texte : photo jointe, remerciement du retour, minuteur de BuildProgress (tests mis à jour, 21/21), vidéo WebScraper, commentaires de KruxModel.
- [x] Patchs du soir (recherche 45 s, vérif des clés CI, boutons d'action et pastille, import zip et dossier, projets dans Fichiers) : présents dans l'historique git, donc poussés.

### À tester sur téléphone (rien n'est compilé en local)
- Micro de LiveActivity : icône centrée dans le rond ? (sinon passer à un ImageView).
- Écran Studio : icônes des deux boutons (teinte fixe, ne suit pas le thème par tags).
- Barre Copier / Partager / Télécharger sous les blocs de code.

### Laissé volontairement
- Périmètre : l'app seulement. Les emoji des .md ne sont pas touchés.
- ChatAdapter : les caractères de coche dans la regex de nettoyage restent (ce n'est pas de l'affichage).
- Symboles typographiques (flèches, coches, ▶ ■) : 38 occurrences gardées comme icônes d'interface.
- clav/arrays.xml : emoji gardés (clavier d'emoji).

## Journal du 27/11/2026

### Fait
- [x] Menu latéral refait (896ffbf) : Nouveau chat = seul bouton plein, liste de navigation sans cadres avec une icône au trait par entrée (apps, dossier, code, studio, réglages, loupe, croix), quota inchangé placé sous la liste, loupe à côté du titre Discussions, Se déconnecter retiré du menu (il reste dans Paramètres).
- [x] Historique (fa5e84c) : groupes Épinglées / Aujourd'hui / Hier / 7 derniers jours / Plus ancien ; emoji retirés des anciens titres à l'affichage ; repli sur la date de l'identifiant session_ quand la date du message est invalide.
- [x] Accueil : tracé du globe adouci (facteur 0.6 sur k dans WelcomeGlobeView) pour que le titre et les suggestions restent lisibles.
- [x] Correctif CI (be08a19) : this remplacé par KruxCodeActivity.this dans le callback agent de Krux Code.

### À tester sur téléphone (rien n'est compilé en local)
- Menu latéral : couleur du bouton Nouveau chat selon le thème, icônes teintées, loupe qui ouvre la recherche.
- Historique : titres de groupes lisibles dans tous les thèmes ; anciennes discussions rangées dans Plus ancien si leur date est invalide.
- Accueil : globe encore visible mais sans gêner le texte (ajuster le 0.6 de WelcomeGlobeView si besoin).

### Reste à faire
- Paramètres : même logique de hiérarchie ; la ligne Mes apps y double l'entrée du menu.
- README.m (fichier vide) : à supprimer sur accord.
- Écran de stockage dans les quotas, sauvegarde en ligne (D1), proxy Cloudflare pour retirer les clés de l'APK.

## 27/11/2026 (suite)
- [x] Thème Blanc : icônes d'action du chat, bouton + et fenêtre Précise ton application suivent maintenant le thème (theme-blanc-1).
- [ ] À tester : thème Blanc, plus de rose ni de noir sur noir. Reste : autres icônes violettes fixes (recherche, mémoire, réflexion, pièce jointe), Paramètres + accessibilité, consignes de Krux (sarcasme, pas d'imitation d'apps ou de sites, pas de pilotage de sites comme un humain).

## Reste à faire (27/11/2026)
- [ ] Paramètres : hiérarchie claire comme le menu, supprimer la ligne Mes apps en double, accessibilité (taille du texte, contraste, descriptions des boutons).
- [ ] Thème Blanc : icônes violettes fixes restantes (recherche, mémoire, réflexion, pièce jointe, apprentissage, flèche) ; adoucir les boutons blanc sur noir si confirmé.
- [ ] Consignes de Krux : ton sarcastique (tout le temps ou seulement au refus, à trancher), ne pas imiter d'apps ou de sites existants, ne pas piloter un site comme un humain.
- [ ] Accueil : ajuster le 0.6 du globe (WelcomeGlobeView) après test.
- [ ] Écran de stockage dans les quotas, sauvegarde en ligne (D1), Krux Code : compiler un projet importé sans IA, bouton Réessayer, tableaux, consignes de design des sites.
- [ ] Proxy Cloudflare pour retirer les clés de l'APK.
- [ ] README.m (fichier vide) : à supprimer sur accord ; clav/arrays.xml : à confirmer.

- [~] **Studio v1 (28/11)** : `studio-equipe.patch` : onglets Équipe / Lancer / Résultats, équipes prêtes, cartes d agents (ordre, suppression), équipe sauvegardée, Stop, Copier et Partager. À tester sur téléphone.

- [~] **Studio v2 (28/11)** : `studio-chat.patch` : liste des studios, création en 3 étapes (sans choix de modèle), chat avec agents, test réel des apps HTML dans un WebView caché (erreurs JS, clics, correction auto x2), Ouvrir l app. À tester sur téléphone.

- [~] **Studio v2 (28/11)** : liste des studios, création en 3 étapes, chat avec agents, test réel des apps HTML (WebView caché), correction auto x2, Ouvrir l app. À tester.

## Journal du 28/11/2026

### Patchs prêts, à appliquer dans cet ordre (pas confirmés poussés)
1. `globe-continents` : globe sans carte pleine derrière, continents verts tracés en vecteur qui tournent (`WelcomeGlobeView`). Idée du père du propriétaire. À tester : lisibilité du titre par-dessus le vert, vitesse 0.35 rad/s.
2. `apercu-blanc` : l'aperçu des maquettes ne rejette plus les pages rendues par JS sans texte (`PreviewHtml.prepare`).
3. `ecran-blanc-validateur` : le validateur exige un `setContentView` dans les activités natives (`BuildValidator`).
4. `ecran-blanc-csp` : cause réelle de l'écran blanc des APK web : les apostrophes de la CSP du gabarit `index.html` devenaient des guillemets (`q()` dans `WebTemplates`), ce qui bloquait `app.js`. Corrigé avec `&#39;`. Les APK déjà construits restent blancs : à régénérer.
5. `quota-compact` : quota des apps 5 → 3 (`build.yml`, `weekly_quota`), carte du menu remontée sous Nouveau chat et réduite à une ligne.

### Reste à faire, dans l'ordre
1. [ ] Recherche des messages : à moderniser (forme à choisir : champ en haut du menu avec résultats en direct, extrait surligné, ou écran plein écran).
2. [ ] Paramètres : hiérarchie claire, supprimer la ligne Mes apps en double, accessibilité.
3. [ ] Thème Blanc : icônes violettes fixes restantes.
4. [ ] Consignes de Krux : sarcasme, pas d'imitation d'apps ou de sites, pas de pilotage de sites comme un humain.
5. [ ] Aperçu : un script placé dans le head qui cherche un élément du body peut planter (à décaler après le chargement si besoin) ; l'aperçu bloque tout réseau (CDN, polices).
6. [ ] Écran de stockage dans les quotas, sauvegarde en ligne (D1), Krux Code (compiler un projet importé, Réessayer, tableaux), proxy Cloudflare.
- Rien n'est compilé en local : à vérifier par la CI puis sur téléphone.

## Journal du 28/11/2026 (suite)

### Patchs prêts, à appliquer dans cet ordre (pas confirmés poussés)
6. `studio-messages` : messages du Studio modernisés (pastille agent, bulles asymétriques, blocs de code, pastille de test réel, indicateur d'écriture).
7. `studio-pro` (après 6) : consignes professionnelles pour le développeur et le designer du Studio.
8. `pro-chat-code` : exigence d'interface pro dans le prompt du chat (point 6) et de Krux Code (nouveaux fichiers).
9. `fonctionnel` (après 6, 7, 8) : apps « fonctionnelles à fond » (Studio, chat point 5b, brief des apps Android).

### Krux Code : devenir un vrai agent de code (demande du propriétaire, dans l'ordre)
1. [x] (patch agent-outils, à tester sur téléphone) Boucle d'agent avec outils, une action par tour, résultat renvoyé à l'IA : LIRE chemin (extraits par lignes), LISTER dossier, CHERCHER motif (dans tout le projet), puis les outils existants (blocs CHERCHER/REMPLACER, FICHIER, OUVRIR/CLIQUER/TAPER/DEFILER).
2. [ ] Plan visible : liste de tâches cochées au fil du travail, étape en cours affichée.
3. [ ] Multi-fichiers : modifier plusieurs fichiers dans une même demande, avec diff par fichier, Accepter / Refuser par fichier, annulation de toute la demande.
4. [ ] Compiler sans IA : circuit GithubClient (createRepo, putFile base64, dispatch, waitRun, downloadApk), lecture du log d'échec, correction automatique limitée à 2 essais.
5. [ ] Mémoire de projet : fichier KRUX.md par projet (conventions, décisions, à faire), relu au début de chaque session.
6. [ ] Git : cloner un dépôt, voir l'état, committer et pousser (jeton GitHub, jamais en clair dans l'APK).
7. [ ] Économie de quota : jamais de gros fichiers envoyés en entier, extraits utiles seulement, résumé des anciens tours.
- Principes : parle peu, code plus ; rien n'est supprimé ni déplacé sans accord ; honnêteté sur ce qui est testé ou non.

## Journal du 28/11/2026 (agent)

### Krux Code : boucle d'agent avec outils (patch `agent-outils`, pas compilé en local)
- **Boucle** : dans un projet ouvert (ou cloné), Krux enchaîne jusqu'à 20 actions, une par tour, le résultat revient à l'IA (`KruxCodeActivity.agentStep`, `runCodeTool`). Réponse finale en texte : jamais écrite comme fichier.
- **Outils** (`core/CodeTools.java`, Java pur, enfermé dans le dossier du projet) : `LIRE chemin[:début-fin]`, `LISTER`, `CHERCHER motif[ | dossier]`, `ECRIRE` (contenu puis ligne `FIN`), `PATCH` (blocs CHERCHER / REMPLACER, tout ou rien), `SUPPRIMER`.
- **Terminal** (sans vrai shell, donc sans danger) : `pwd ls cat head tail grep find wc tree mkdir touch mv cp rm echo` (`>` et `>>` pour echo). Autre commande : refusée.
- **GitHub** (`core/GithubTools.java`) : `GITHUB: repos | clone proprietaire/depot | create nom | status | push message | deconnecter`. Push = un seul commit via l'API Git Data (60 fichiers maximum par envoi). État distant dans `.krux-remote.json` (masqué pour l'agent). Jeton personnel saisi une fois, gardé dans `noBackupFilesDir/gh_token` (hors sauvegarde Google, jamais envoyé à l'IA). Le jeton du builder (`krux_builder.json`) n'est PAS utilisé.
- **Sécurité** : confirmation avant `SUPPRIMER`, `rm`, `GITHUB push` et `GITHUB create`. Bouton « Annuler toute la demande » (`core/ProjectSnapshot.java`, photo du projet avant la première écriture, 12 Mo maximum).
- **Testé hors téléphone** : `CodeTools` 23 vérifications, `GithubTools` 19 (faux GitHub : clone, statut, push, zip-slip), `ProjectSnapshot` 8, compilés avec javac. **Non testé** : l'écran (`KruxCodeActivity`, syntaxe seule vérifiée), le vrai GitHub, tout ce qui se passe sur téléphone.
- **Limites connues** : un fichier contenant une ligne `FIN` seule coupe un `ECRIRE` ; le push repart du dernier commit distant (pas de fusion) ; les droits d'exécution des fichiers ne sont pas conservés ; pas de plan visible ni de diff par fichier pour les écritures de l'agent (annulation globale seulement).

### Reste à faire pour Krux Code (dans l'ordre)
1. [ ] Plan visible : liste de tâches cochées au fil du travail.
2. [ ] Diff par fichier avec Accepter / Refuser pour les écritures de l'agent.
3. [ ] Compiler sans IA (GithubClient + Actions) et lecture du log d'échec, 2 essais de correction.
4. [ ] Mémoire de projet `KRUX.md`, résumé des anciens tours (quota).
5. [ ] Création de comptes sur des sites par le navigateur de Krux (règles à définir : jamais de mot de passe saisi par l'IA).

## Journal du 29/11/2026

### Fait (poussé, à tester sur téléphone)
- [~] Splash animé supprimé : `SplashActivity` n'a plus d'écran et aiguille tout de suite vers l'accueil ou la connexion (`krux_splash_head.xml` et `activity_splash.xml` retirés).
- [~] Ton de Krux : sarcastique mais efficace, sans sarcasme si la personne est stressée ou parle d'un vrai problème (`SystemPromptBuilder`).
- [~] Inspiration d'apps existantes permise (organisation, écrans, fonctions). Interdits : nom ou logo d'une marque, faux écran de connexion ou fausse banque, espionnage (`SystemPromptBuilder`, `WebBuilder`).
- [~] Voix de Krux : Paramètres > Voix de Krux (`VoiceSettings`, `VoiceStyler.load/save`), vitesse, hauteur, bouton Tester.
- [~] Stockage : Paramètres > Mes données > Stockage (`StorageSettings`), « X / 10 Mo », suppression par projet ou fichier.
- [~] Connexion GitHub sans jeton : Device Flow (`GithubDeviceFlow`), OAuth App « Krux by Virtix Studio », Client ID public dans `krux_config.json` (`github_client_id`), sans secret. Repli sur le dialogue de jeton si absent. Scope `repo`.
- [~] Krux Code : bouton « Refuser ce fichier » sous chaque ECRIRE ou PATCH (`addUndoFile`), l'agent n'est pas mis en pause. Règles COMPTES ET FORMULAIRES dans le prompt : jamais de mot de passe ni de code saisi par Krux, arrêt devant un captcha, accord avant l'envoi d'une inscription.
- [~] Questions avant la création d'une app : posées par Krux, une par écran, cases ou réponse libre (`QuestionFlow`), repli sur l'ancien panneau (`showAppQuestions`), lien « Icône et base de données… ».
- [~] Correctif : l'accueil ne se cachait pas quand des messages hors ligne étaient restaurés (`queueForNet` appelle `updateWelcomePanel`).
- Méthode : plus de fichiers .patch, code et commandes directement dans Termux, par petites étapes (quota).

### Reste à faire, dans l'ordre
1. [ ] Proxy Cloudflare : retirer les clés de l'APK, puis révoquer et renouveler toutes les clés. Pas d'APK public avant.
2. [ ] Krux Code : Accepter/Refuser avant écriture (agent en pause, diff affiché), plan visible, compiler sans IA, `KRUX.md` par projet, confirmation à l'écran avant l'envoi d'un formulaire.
3. [ ] Sauvegarde en ligne liée au compte (D1, 10 Mo).
4. [ ] Interface : recherche des messages, Paramètres (hiérarchie, ligne Mes apps en double, accessibilité), icônes violettes du thème Blanc, bouton Réessayer, tableaux, extrait de la demande dans les bulles « Hors connexion ».
5. [ ] Apps générées : consignes de design des sites, aperçu (script du head, CDN et polices).
6. [ ] Idées retenues : app par lien sans APK (Cloudflare), capture d'écran vers app, test automatique par Krux, remix en un tap, historique des versions.
7. [ ] Nettoyage : `README.m` vide à supprimer sur accord ; `clav/arrays.xml` à confirmer.

### À tester sur téléphone (un seul test, artefact KruxAI-debug-apk)
Voix et test, ton sarcastique et son exception, demande « style WhatsApp », stockage, connexion GitHub (code à saisir) dans Krux Code, Refuser ce fichier, questions de création, accueil hors ligne.

- [~] Krux Code : Accepter/Refuser avec diff avant écriture et plan visible (poussé, à tester sur téléphone).
- [~] Sauvegarde en ligne : `CloudProjects` et `ProjectBackup` ajoutées dans `core/`, pas encore branchées (rien n appelle ces classes).

- [~] Studio : blocs de code repliés à 6 lignes avec Voir/Réduire (`StudioActivity.fillBody`, pas compilé en local).
- [~] Studio : messages de l'équipe en Markdown léger (Markwon : gras, listes, titres, code en ligne) et blocs de code aux couleurs du thème avec coloration (`KruxTheme.codeBg/codeText/codePalette`, `SyntaxHighlighter`), patch `studio-affichage-pro`, à tester. Restent en dur : couleurs de statut vert/rouge des pastilles et des bulles de test.

- [~] Studio : modèle choisi par rôle (développeur Codestral, testeur Flash), code envoyé en correction jusqu a 60000 caractères, relecture du code après un test réussi (`reviewBuild`). Pas compilé en local.

- [~] Globe d accueil refait en points fixes (voir le journal du 01/12/2026) : Lune, étoiles et satellite retirés. Pas encore vu sur téléphone.

- [~] Visuels dans le chat : bloc html du modèle affiché via un bouton « Voir le visuel » (`VisualViewer`, WebView sans réseau ni fichiers), consigne VISUELS dans `SystemPromptBuilder`. Pas compilé en local.

- [~] Visuels dans la bulle : bloc html fermé affiché en direct (`VisualViewer.inline`, WebView sans réseau, hauteur auto 120-520 dp), liens Copier le code et Plein écran, « Visuel en préparation » pendant l écriture (`ChatAdapter.addVisual`). Pas compilé en local.

- [~] Visuels dans la bulle : la carte de code reste affichée sous le visuel (Copier et Partager gardés). Pas compilé en local.

## Journal du 01/12/2026

### Fait (poussé, à tester sur téléphone)
- [~] Globe d accueil refait (`WelcomeGlobeView`) : points précalculés, continents verts fixes, rotation lente. Corrige les continents instables (les points de la face cachée étaient ramenés sur le bord). Le premier build a échoué à cause de méthodes en double dans le fichier, réparé par « Fix globe: doublons ».
- [~] Écran Stockage (`StorageSettings`) : jauge d utilisation, une ligne par projet avec corbeille, couleurs du thème. Le quota de 10 Mo est écrit en dur.
- [~] Voix de Krux (`VoiceSettings`) : carte aux couleurs du thème, valeur de la vitesse et de la hauteur affichée en direct.
- [~] Patch « GitHub partout » commité : `GithubAccess`, `GithubLoop`, `GithubConnect`.
- Mode Live (`LiveActivity`) inchangé : un essai de refonte a été annulé, la demande portait sur les réglages de voix.

### Reste à faire, dans l'ordre
1. Vérifier le build CI du dernier push, puis voir les trois écrans sur téléphone et ajuster d après les captures.
2. Boucle automatique dans Krux : pousser, lire les lignes `error:` du build, corriger, relancer (3 essais maximum). À brancher sur `GithubLoop`, dont le fonctionnement n a pas encore été relu.
3. Rendre Krux plus économe : lire avant d écrire (chercher puis lire quelques lignes), petites modifications plutôt que des fichiers entiers, compiler avant de livrer, résumé du projet.

### Méthode de travail
- Pas de fichiers `.patch` : commandes courtes à coller dans Termux, sans gros `cat`, pour économiser le quota.
- Les commandes à coller ne doivent pas se relancer deux fois : celle du globe avait dupliqué du code.

## Journal du 01/12/2026 (Paramètres)

### Fait (pas encore compilé ni testé sur téléphone)
- [~] Écran Paramètres (`SettingsActivity`) : chevron « › » (caractère texte) remplacé par l'icône vectorielle `ic_chevron_right`.

### Reste à faire, dans l'ordre
1. [~] Icône vectorielle à gauche de chaque ligne de `row()` (fait le 10/12, à tester sur téléphone).
2. Section Accessibilité : contraste élevé, taille du texte, réduire les animations.
3. Contrastes noir/blanc et blanc/noir sur tout l'écran.

- 02/12/2026 : visuel teaser Facebook v2 (krux-teaser-2.png) avec capture réelle, aucun code modifié.

- 02/12/2026 : visuel teaser Facebook (krux-teaser.png) créé pour la pub avant lancement, aucun code modifié.
11. KruxAI : remplacer tous les emoji par des SVG « pro », hiérarchie visuelle claire, contrastes noir/blanc et blanc/noir vérifiés.
12. KruxAI, reste à faire : écran Paramètres, accessibilité, contrastes.

## Règles de travail
1. Économe en quota : jamais de gros `cat`. On lit avec `grep -n`, `sed -n 'A,Bp'`, `wc -l`, toujours suivis de `| cut -c1-120 | head`.
2. Modifications : `sed -i` ciblé ou petits fichiers créés avec `cat > fichier <<'EOF'`. Jamais de patch. Avant chaque `sed`, vérifier l'ancre avec `grep -c` (doit afficher 1).
3. Un seul bloc de commandes à la fois. On attend « ok » avant le suivant.
4. Après chaque modification : mettre à jour le README.md, puis `git add -A && git commit -qm "..." && git push origin main`.
5. Travail à deux : toujours `git pull --rebase origin main` avant de commencer et avant de pousser.
6. Build uniquement par GitHub Actions. `gh run list -L 1` une seule fois (pas de `gh run watch`). Si rouge : `gh run view $(gh run list -L 1 --json databaseId -q '.[0].databaseId') --log-failed | grep "error:" | cut -c1-140 | head -6`.
7. Test local : `javac` dans ~/jt (pas de /tmp sous Termux). Les erreurs « package R does not exist » sont normales hors build Android.
8. Design : un seul style, palette et dimensions dans un seul endroit (colors.xml et Ui.java). Pas de couleurs vives en dur. Pas d'emoji : des icônes vectorielles (SVG) cohérentes. On copie les idées des autres apps, jamais leurs icônes ni leur code.
9. Fiabilité : on ne déclare pas « c'est fini » avant que le build soit vert. Claude lit le code, pas l'écran : le rendu se vérifie sur le téléphone.
10. Data : clones, APK, images et mises à jour uniquement en Wi-Fi.


## Système d'outils unifié (patch outils-service)
- [x] Paquet `tools` : `Tool` (un outil), `ToolRegistry` (la liste unique), `ToolPrefs` (actif par défaut ou par conversation), `ToolRouter` (appel, confirmation, résultat, 5 étapes max). GitHub, Krux Code, Fichiers et Navigateur y sont décrits une seule fois ; l'écran Outils et le menu @ lisent le registre.
- [x] Un outil cité une fois (ou choisi dans @) reste actif pour toute la conversation ; l'interrupteur « Toujours actif » de l'écran Outils l'active partout.
- [ ] À tester sur téléphone : connexion GitHub depuis Outils, @GitHub puis « vas-y », confirmation avant push, interrupteur « Toujours actif ».
- [ ] À faire : outil Navigateur, service en arrière-plan avec notification pour les actions longues (clone, push), `GithubLoop` à supprimer quand plus rien ne l'appelle.

- [~] **Mode éco data du navigateur Krux Code (05/12)** : `KruxCodeActivity` bloque images, vidéos, polices et pubs/trackers via `shouldInterceptRequest` (champ `ecoData`, vrai par défaut), texte de page intact pour l agent. Non compilé en local : à vérifier par la CI puis sur téléphone. Reste : bouton « Charger les images », réglage dans Capacités, route `/lite` du Worker (niveau 2).

- [~] **Lecture de page de Krux Code (05/12)** : la page renvoyee a lIA contient maintenant titre, texte (1300 car.) et 10 liens (JS_PAGE), delai apres chargement 900 -> 1800 ms pour les sites dynamiques (GitHub). Non compile en local : a verifier par la CI puis sur telephone. Reste : bouton GitHub qui ouvre github.com dans le panneau navigateur.

- [~] **Outil Navigateur / @navigateur (05/12)** : nouvel ecran `BrowserActivity` (barre dadresse, bouton GitHub, mode eco data, session et cookies conserves) branche sur loutil `browser` de `ToolRegistry` (avant : simple message Bientot) + declaration au manifeste. Non compile en local : a verifier par la CI puis sur telephone. Reste : compte de Krux (stockage chiffre + connexion auto, jamais le mot de passe dans le prompt), brancher lagent Krux Code sur ce navigateur.

- [~] **Compte de Krux + page ouverte (05/12)** : `KruxAccount` (identifiant et mot de passe chiffres AES-GCM par le Keystore, jamais dans le prompt), bouton Compte et connexion auto sur github.com/login dans `BrowserActivity` (un essai par ouverture, stop si captcha ou double authentification). Nouvel outil `BrowserTool` (`NAVIGATEUR: voir` / `NAVIGATEUR: ouvrir URL`) qui lit en direct la page ouverte via `BrowserState`. Non compile en local : a verifier par la CI puis sur telephone. Reste : brancher Krux Code (son propre panneau), garde-fou TAPER sur les champs mot de passe.
- [~] **Outil Facebook (10/12)** : `FacebookTool` (id `facebook`, appel `FACEBOOK:`), API Meta Graph pour tes pages (pages, page, publier, photo, commentaires, repondre, stats ; confirmation avant publier/photo/repondre) et `lire https://facebook.com/...` via le navigateur intégré. Jeton collé dans l'écran Outils (fichier `fb_token`, hors sauvegardes). Non compilé en local, jamais testé avec un vrai jeton Meta. Reste : stats d'insights détaillées, planification de posts, vidéo.

- [~] **Video des visuels (05/12)** : bouton Video dans le viewer des visuels (`VideoExport`) : enregistre le premier canvas en .webm (MediaRecorder, duree window.KRUX_DURATION, 6 s par defaut, 15 max), filigrane Krux mobile, ecran de generation (etapes, pourcentage, temps restant), enregistrement dans Films/Krux et bouton Partager. Consigne canvas ajoutee dans `SystemPromptBuilder`. Non compile en local : a verifier par la CI puis sur telephone (MediaRecorder dans le WebView non teste). Reste : moderniser lAffichage des resultats de recherche web (cartes + sources) et la recherche dans les messages.

- [~] **Recherche modernisee (05/12)** : `SourcesSheet` refait aux couleurs du theme (cartes numerotees, pastille de nombre, extrait 3 lignes, bouton Lire en eco data qui ouvre `BrowserActivity`). Nouvelle `MessageSearch` (feuille de recherche dans la table messages, mots surlignes, groupes par date, ouverture de la conversation) avec une loupe ajoutee en code dans lentete de la barre laterale (`addSearchButton`, `openSessionById` dans `MainActivity`). Non compile en local : a verifier par la CI puis sur telephone. Reste : numeros [1][2] cliquables dans le texte des reponses, filtres Chat/Krux Code/Studio dans la recherche, icone de loupe aux couleurs du theme (icone systeme pour linstant).

## A faire, note le 05/12/2026 (quota presque atteint)
- [ ] Verifier la CI (artefact KruxAI-debug-apk) apres le push : BrowserActivity, KruxAccount, BrowserTool, VideoExport, MessageSearch, SourcesSheet
- [ ] Tester sur telephone : @navigateur, connexion auto GitHub, NAVIGATEUR: voir, export video .webm (MediaRecorder), loupe de recherche dans la barre laterale
- [x] Numeros [1][2] cliquables : deja fait (replaceCitationMarkers dans ChatAdapter, titre de la source en lien, verifie le 10/12)
- [x] Filtres de la recherche de messages (Chat / Krux Code / Studio), faits le 10/12
- [ ] Icone de loupe aux couleurs du theme (icone systeme pour linstant)
- [ ] Brancher Krux Code sur le navigateur (BrowserState) et garde-fou TAPER sur les champs mot de passe
- [ ] Mode reflexion dans Capacites (bloc METHODE dans SystemPromptBuilder, modele plus fort pour les demandes complexes)
- [ ] Route /lite du Worker (niveau 2 eco data)

- [~] **Interpreteur JavaScript (10/12)** : outil `JsTool` (id `js`, appel `JS:`), WebView invisible sans reseau (0 Mo ajoute), console.log + derniere valeur, await accepte, 8 s max, sortie coupee a 4000 car. `ToolRouter.blockArg` : un appel d outil peut maintenant etre suivi d un bloc ``` sur plusieurs lignes. Non compile en local : a verifier par la CI puis sur telephone (@JavaScript puis « calcule 2**64 »). Reste : bouton Executer sur les blocs de code JS du chat.

- [~] **Design Outils + Capacites (10/12)** : nouveau `ui/SettingsList` (style unique des ecrans de reglages : listes groupees, separateurs fins, titres medium, bouton contour, chevron, choix segmente). `ToolsActivity` : sections Services / Ecrans, interrupteur « Toujours actif » range dans le bloc de l outil, plus de faux « Deconnecter » pour les outils sans connexion (JavaScript). `CapacitesActivity` : vraie fleche retour, barres systeme, rayon du theme, choix 3/5/8/12 au lieu de « touche pour changer ». Non compile en local : a verifier par la CI puis sur telephone.

- [~] **Krux Code facon Claude Code (10/12)** : `core/AgentPrompt` (agent sur Gemini 3.6 Flash, methode comprendre > explorer > planifier > modifier > verifier > resumer, une ligne a changer pour le modele), `core/AgentContext` (remplace la coupe des 9000 derniers caracteres : derniers resultats entiers + resume d une ligne par etape ancienne), jusqu a 5 lectures par reponse (`CodeTools.batch`), outil `JS:` dans Krux Code, `GITHUB: ci` (dernier build, etapes en echec, erreurs fichier:ligne via les annotations), `ui/KruxCodeModes` (Demander / Auto / Plan lecture seule), commandes `/aide /mode /plan /auto /demander /clear /annuler /review /test /ci`. Non compile en local : a verifier par la CI puis sur telephone. Reste : bouton de mode visible dans la barre de saisie, memoire de projet KRUX.md (plus tard).

- [~] **Paramètres, icônes (10/12)** : `SettingsActivity.row()` prend maintenant une icône vectorielle (`ic_palette`, `ic_globe`, `ic_speaker`, `ic_memory`, etc.) à gauche de chaque ligne ; rouge pour Se déconnecter. Vérifié avec `javac` (syntaxe seule), non compilé en local : à vérifier par la CI puis sur téléphone. Reste : Accessibilité (contraste élevé, taille du texte, réduire les animations), contrastes noir/blanc, mémoire de Krux façon KRUX.md.

- [~] **Accessibilité (10/12)** : `ui/AccessibilityPrefs` (taille du texte 100/115/130 %, contraste élevé, animations réduites) et section Accessibilité dans Paramètres. Seule la taille du texte agit, et seulement sur Paramètres (`attachBaseContext`). Reste : `attachBaseContext(AccessibilityPrefs.wrap(b))` sur les 20 autres écrans, contraste élevé dans `KruxTheme`, animations réduites. Vérifié avec `javac` (syntaxe seule), non compilé en local.

- [~] **Mémoire dans le chat, passe IA (10/12)** : `utils/MemoryAi` + appel dans `MainActivity.handleMemoryCommands`. Si les motifs fixes (`MemoryExtractor`) ne trouvent rien, un petit modèle (`ApiClient.sendQuiet`) extrait au plus 3 faits durables. Porte d entrée : message de 25 à 600 caractères, à la première personne, 1 appel max toutes les 20 s. Écarte santé, argent, âge, école et tout indice de minorité. Non compilé en local (syntaxe vérifiée avec `javac`) : à tester sur téléphone (écrire « je construis un jeu de course en C++ pour mes amis », le badge mémoire doit apparaître). KRUX.md n existe pas encore dans le code.

- [~] **Historique du chat étendu (10/12)** : `MainActivity.executeAiQuery` n envoyait que les 10 derniers messages ; il envoie maintenant autant de messages récents que `HISTORY_BUDGET` (20000 caractères, environ 5000 jetons) le permet. Les 2 derniers messages sont coupés à 4000 caractères, les plus anciens à 1200 (pour ne pas noyer le fil sous du code). Même risque que la grosse mémoire : quota par minute des moteurs gratuits ; si saturation, baisser `HISTORY_BUDGET`. Non compilé en local, à tester sur téléphone (discussion de plus de 10 messages : Krux doit se rappeler le début).

- [~] **Feuille « Résumé » (10/12)** : toucher la ligne grise de réflexion ouvre `ui/ReasoningSheet` (feuille en bas : croix, titre « Résumé », une puce par étape) au lieu de déplier le texte sur place (`ChatAdapter.setupReasoning`). Non compilé en local (syntaxe vérifiée avec `javac`), à tester sur téléphone. Reste : animation d ouverture, respect de « réduire les animations », recherche de messages à moderniser.

## Journal du 10/12/2026
- Feuille « Résumé » (ReasoningSheet) : toucher la ligne grise ouvre une feuille en bas d'écran ; les étapes d'outil ont Requête/Réponse (StepDetails, Host.onToolStep). Rien compilé en local : à vérifier par la CI puis sur téléphone.

- 10/12 : Krux distingue « fais » de « cherche » (image/vidéo) : dessin ou canvas animé au lieu de image_search/video_search ; création d'app sans recherche média (SystemPromptBuilder). Non testé : à vérifier sur téléphone après la CI.

- 10/12 : outil FETCH (FetchTool) : Krux lit une page web ou une API publique (http/https, adresses locales refusées, 6000 caractères). À activer dans l'écran Outils si besoin. Non compilé : à vérifier par la CI puis sur téléphone.

- 10/12 : FETCH lit sans demander seulement les adresses vues dans la conversation (message, recherche) ; les autres demandent confirmation (FetchTool.remember, hook dans MainActivity). Non compilé : à vérifier par la CI puis sur téléphone.

- 10/12 : réseau sortant de Krux (FetchTool) : case activer/couper et liste de domaines autorisés (sous-domaines inclus, * = tous), réglage dans Outils > Lire une page > Réseau ; refus avec raison. Remplace la confirmation par adresse. Non compilé : à vérifier par la CI puis sur téléphone.

- 10/12 : FETCH actif par défaut (ToolPrefs.defaultOn) et consigne renforcée : Krux sait que l'outil existe et s'en sert dès qu'une adresse est donnée. Désactivable dans Outils. Non compilé : à vérifier par la CI puis sur téléphone.

- 10/12 : réglage Réseau déplacé dans Paramètres > Capacités (interrupteur réseau sortant + domaines autorisés, FetchTool.netOn/netDomains). Le bouton Réseau de l'écran Outils écrit les mêmes réglages. Non compilé : à vérifier par la CI puis sur téléphone.

- 10/12 : recherche de messages : puces Tout/Chat/Studio (MessageSearch). Un résultat Studio ouvre l'écran Studio (pas le studio précis). Krux Code : aucune conversation enregistrée, pas de puce. Non compilé : à vérifier par la CI puis sur téléphone.

- [~] **Recherche de messages refaite (10/12)** : `MessageSearch` regroupe par conversation (1 ligne + « N autres messages »), liste sobre sans cartes, icônes de source, date à droite, extraits « Toi / Krux » avec le mot en accent, filtres segmentés Tout/Chat/Code/Studio avec compteurs, Krux Code inclus (ouvre la bonne session via `cur`), recherches récentes (prefs `krux_search`), bouton effacer. Syntaxe vérifiée par javac, non compilé en local : à vérifier par la CI puis sur téléphone. Reste : sauter au message exact dans la conversation, ouvrir le bon Studio.

## Journal du 10/12/2026

### Fait (à pousser et tester sur téléphone, rien n'est compilé en local)
- Images du chat : l'image envoyée s'affiche en haut de la bulle, cliquable en plein écran, et reste après redémarrage (`utils/ChatImages.java`).
- Mémoire : les messages arrivés pendant la fenêtre de 20 s d'extraction sont mis en file au lieu d'être perdus.
- Pastilles de mode au-dessus de la saisie : Web, Jeux, Serveur, Application (ouvre le Studio). Icônes aux couleurs du thème, masquées après l'envoi du premier message, remises à zéro en nouvelle discussion.
- Outil GitHub : nouvelle commande `search` (dépôts open source avec licence, par popularité). En mode actif, Krux cherche d'abord une base existante, la clone et l'adapte au lieu de partir de zéro.

### Règles des modes
- Préférer un petit dépôt (moins de 100 Ko, sans étape de compilation) sous licence permissive (MIT, Apache-2.0, BSD, MPL) ; éviter GPL/AGPL sans accord.
- Garder la licence et l'avis de droit d'auteur dans le code, sans les citer dans la réponse.
- Contexte du chat : budget d'historique de 20 000 caractères (`HISTORY_BUDGET`), réglable.

### À tester
- Affichage des pastilles sur chaque thème, et bande des pièces jointes toujours correcte.
- Un mode complet de bout en bout : recherche GitHub, clonage, adaptation, résultat jouable.
- Limite de requêtes de la recherche GitHub quand Krux enchaîne plusieurs recherches.

### Ensuite
- Qualité des apps générées dès le premier jet (référence : Snapp AI).
- Écran Stockage et réglage Voix de Krux modernisés.

## 19/12/2026 - Orca Router
- Fournisseur ORCA ajoute (ApiClient, build.gradle, build.yml, worker/ai-proxy) ; secret GitHub ORCA_API_KEY cree.
- Modele KRUX Taila 5 (DeepSeek V4.1 Flash 1214 via Orca, contexte 1M) en tete de liste, positionne fort en raisonnement.
- Correctif : ajout Orca etait en double (ne compilait pas), remis a un seul exemplaire.

- Reflexion native (reasoning/reasoning_content) encadree par <REFLEXION> et refermee au debut de la reponse (ApiClient, flux OpenAI-style).

- Graphiques/visuels : plus de rangee « Copier le code / Plein ecran » sous le visuel (ChatAdapter.addVisual).

- Taila bascule sur AetherComputee (gratuit, 5 req/min, quota 5M/jour a reclamer) : URL api.aethercomputee.com, modele deepseek-v4.1-flash, contexte 200k. Le secret garde le nom ORCA_API_KEY.

- Correctif de compilation ApiClient : saut de ligne parasite dans la chaine REFLEXION.
