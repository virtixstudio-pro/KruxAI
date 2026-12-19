package com.virtixstudio.kruxai.api;

import android.util.Log;

import com.virtixstudio.kruxai.BuildConfig;
import com.virtixstudio.kruxai.core.ModelCooldown;
import com.virtixstudio.kruxai.models.KruxModel;
import com.virtixstudio.kruxai.models.SearchResult;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class ApiClient {

    private static final String TAG = "KruxApiClient";
    private static volatile Thread activeRequestThread;
    private static volatile HttpURLConnection activeConnection;
    private static volatile ApiCallback activeCallback;
    private static volatile boolean cancellationNotified;
    /** Appels de fond (mémoire) : ils ne touchent jamais à la requête annulable du chat. */
    private static final ThreadLocal<Boolean> QUIET = new ThreadLocal<Boolean>() {
        @Override protected Boolean initialValue() { return Boolean.FALSE; }
    };

    /** Petit appel en arrière-plan, avec un moteur léger, sans attente ni message à l'utilisateur. null si échec. */
    public interface QuietCallback { void done(String textOrNull); }

    public static void sendQuiet(final String systemPrompt, final String userMessage, final QuietCallback cb) {
        new Thread(() -> {
            QUIET.set(Boolean.TRUE);
            String result = null;
            KruxModel[] cheap = { KruxModel.GEMINI_FLASH_LITE, KruxModel.GROQ_GPT_OSS_20B, KruxModel.MISTRAL_MINISTRAL_3B };
            long now = System.currentTimeMillis();
            for (KruxModel m : cheap) {
                if (ModelCooldown.isCooling(m.name(), now)) continue;
                try {
                    String r = sendWithModel(m, systemPrompt, userMessage, new ApiCallback() {
                        @Override public void onSuccess(String response, String modelBrand) { }
                        @Override public void onError(String friendlyMessage) { }
                    });
                    if (r != null && !r.trim().isEmpty()) { result = r; break; }
                } catch (Exception e) {
                    if (ModelCooldown.isRateLimit(e.getMessage())) {
                        ModelCooldown.markLimited(m.name(), System.currentTimeMillis(), ModelCooldown.parseRetryAfterMs(e.getMessage()));
                    }
                }
            }
            try { cb.done(result); } catch (Exception ignored) { }
        }).start();
    }

    public interface ApiCallback {
        void onSuccess(String response, String modelBrand);
        void onError(String friendlyMessage);
        default void onCancelled() {}
        default void onPartialResponse(String response, String modelBrand) {}
        /** Un moteur est saturé (quota par minute) : KRUX passe sur un autre. */
        default void onFallback() {}
        /** Tous les moteurs sont saturés : KRUX attend la fin de la limite puis reprend. */
        default void onWaiting(int seconds) {}
        default void onWebSearchStarted(String query) {}
        default void onWebSearchFinished(List<SearchResult> results) {}
    }

    /*
     * Moteur de secours KRUX.
     *
     * Krux essaie automatiquement plusieurs moteurs.
     * Les erreurs internes restent dans Logcat.
     * L'utilisateur ne reçoit qu'un message propre.
     */
    public static void sendRequest(
            String systemPrompt,
            String userMessage,
            ApiCallback callback
    ) {
        /* Fallback global utilisé lorsqu'aucun modèle précis n'est imposé. */
        KruxModel[] fallbackModels = buildFallbackModels(KruxModel.KRUX_35_FLASH);
        runChain(fallbackModels, systemPrompt, userMessage, callback);
    }

    /*
     * Appel avec un modèle sélectionné par l'utilisateur.
     *
     * Ordre :
     * 1. modèle sélectionné
     * 2. autre modèle du même fournisseur
     * 3. modèles des autres fournisseurs
     *
     * Les noms affichés restent exclusivement KRUX.
     * Les vrais IDs API restent dans KruxModel.
     */
    public static void sendRequest(
            KruxModel selectedModel,
            String systemPrompt,
            String userMessage,
            ApiCallback callback
    ) {
        runChain(buildFallbackModels(selectedModel), systemPrompt, userMessage, callback);
    }

    private static final long MAX_WAIT_MS = 75_000L;
    private static final int MAX_ROUNDS = 4;

    /*
     * Essaie les moteurs dans l'ordre. Un moteur limité (429) est mis de côté pour la durée
     * demandée par le fournisseur (par défaut une minute) et KRUX passe sur un autre.
     * Si tous les moteurs sont limités, KRUX attend la fin de la limite (au plus 75 s)
     * puis reprend, au lieu d'interrompre la création.
     */
    /** Image (JPEG en base64) à joindre à la prochaine requête de discussion ; consommée par runChain. */
    private static volatile String nextImage = null;
    private static final ThreadLocal<String> IMAGE = new ThreadLocal<>();

    public static void attachNextImage(String jpegBase64) {
        nextImage = (jpegBase64 == null || jpegBase64.isEmpty()) ? null : jpegBase64;
    }

    /** Plusieurs images : bout à bout, séparées par un saut de ligne (le base64 sans retour n'en contient jamais). */
    public static void attachNextImages(java.util.List<String> jpegsBase64) {
        StringBuilder sb = new StringBuilder();
        if (jpegsBase64 != null) {
            for (String s : jpegsBase64) {
                if (s == null || s.isEmpty()) continue;
                if (sb.length() > 0) sb.append('\n');
                sb.append(s);
            }
        }
        nextImage = sb.length() == 0 ? null : sb.toString();
    }

    private static String[] imagesOf(String joined) {
        return joined == null ? new String[0] : joined.split("\n");
    }

    /** Faux si cette version de l'app n'a pas la clé de ce moteur (le moteur est alors sauté sans masquer la vraie erreur). */
    private static boolean hasKey(KruxModel m) {
        if (com.virtixstudio.kruxai.core.AiProxy.enabled()) return true;
        String k;
        switch (m.getProvider()) {
            case "GROQ": k = BuildConfig.GROQ_API_KEY; break;
            case "CEREBRAS": k = BuildConfig.CEREBRAS_API_KEY; break;
            case "ORCA": k = BuildConfig.ORCA_API_KEY; break;
            case "MISTRAL": k = BuildConfig.MISTRAL_API_KEY; break;
            case "HUGGINGFACE": k = BuildConfig.HF_API_KEY; break;
            case "GEMINI": k = BuildConfig.GEMINI_API_KEY; break;
            default: return true;
        }
        return k != null && !k.trim().isEmpty();
    }

    private static boolean readsImages(KruxModel m) {
        String p = m.getProvider();
        return "GEMINI".equals(p) || "MISTRAL".equals(p);
    }

    /** Avec une image : seulement les moteurs qui la lisent (Gemini, Mistral), ceux du choix d'abord. */
    private static KruxModel[] visionOnly(KruxModel[] models) {
        java.util.LinkedHashSet<KruxModel> out = new java.util.LinkedHashSet<>();
        for (KruxModel m : models) if (readsImages(m)) out.add(m);
        for (KruxModel m : KruxModel.values()) if (readsImages(m)) out.add(m);
        return out.toArray(new KruxModel[0]);
    }

    private static void runChain(
            final KruxModel[] modelsIn,
            final String systemPrompt,
            final String userMessage,
            final ApiCallback callback
    ) {
        final String image = nextImage;
        nextImage = null;
        final KruxModel[] models = image == null ? modelsIn : visionOnly(modelsIn);
        new Thread(() -> {
            IMAGE.set(image);
            activeRequestThread = Thread.currentThread();
            activeCallback = callback;
            cancellationNotified = false;

            Exception lastError = null;
            String lastModelName = "";
            java.util.HashSet<KruxModel> failedHard = new java.util.HashSet<>();

            for (int round = 0; round < MAX_ROUNDS; round++) {
                long now = System.currentTimeMillis();
                java.util.ArrayList<KruxModel> candidates = new java.util.ArrayList<>();
                java.util.ArrayList<KruxModel> ready = new java.util.ArrayList<>();
                java.util.ArrayList<String> keys = new java.util.ArrayList<>();
                for (KruxModel m : models) {
                    if (failedHard.contains(m)) continue;
                    candidates.add(m);
                    keys.add(m.name());
                    if (!ModelCooldown.isCooling(m.name(), now)) ready.add(m);
                }
                if (candidates.isEmpty()) break;

                if (ready.isEmpty()) {
                    long wait = ModelCooldown.soonestReadyMs(keys, now);
                    if (wait > MAX_WAIT_MS) break;
                    Log.w(TAG, "Tous les moteurs sont limités, attente " + wait + " ms");
                    callback.onWaiting((int) ((wait + 999) / 1000));
                    try {
                        Thread.sleep(wait + 500);
                    } catch (InterruptedException e) {
                        notifyCancelled(callback);
                        return;
                    }
                    continue;
                }

                boolean limitedNow = false;
                for (KruxModel model : ready) {
                    if (!hasKey(model)) {
                        Log.w(TAG, model.getDisplayName() + " : clé absente dans cette version, moteur sauté");
                        failedHard.add(model);
                        continue;
                    }
                    try {
                        Log.d(TAG, "Tentative avec " + model.getDisplayName());

                        String response = sendWithWebLoop(model, systemPrompt, userMessage, callback);

                        if (Thread.currentThread().isInterrupted()) {
                            notifyCancelled(callback);
                            return;
                        }

                        if (response != null && !response.trim().isEmpty()) {
                            Log.d(TAG, "Réponse obtenue avec " + model.getDisplayName());
                            callback.onSuccess(response, model.getDisplayName());
                            return;
                        }

                        lastError = new Exception("Réponse vide.");
                        failedHard.add(model);

                    } catch (Exception e) {
                        if (Thread.currentThread().isInterrupted()) {
                            notifyCancelled(callback);
                            return;
                        }
                        lastError = e;
                        lastModelName = model.getDisplayName();
                        Log.w(TAG, model.getDisplayName() + " indisponible : " + e.getMessage(), e);

                        if (ModelCooldown.isRateLimit(e.getMessage())) {
                            ModelCooldown.markLimited(
                                    model.name(),
                                    System.currentTimeMillis(),
                                    ModelCooldown.parseRetryAfterMs(e.getMessage()));
                            limitedNow = true;
                            callback.onFallback();
                        } else {
                            failedHard.add(model);
                        }
                    }
                }

                /* Échec sans rapport avec le quota : inutile d'attendre. */
                if (!limitedNow) break;
            }

            if (lastError == null) {
                lastError = new Exception("Clé API absente : aucune clé IA n'est configurée dans cette version de l'app.");
            }
            String detail = "";
            if (lastError != null && lastError.getMessage() != null && !lastError.getMessage().isEmpty()) {
                String raw = lastError.getMessage().replaceAll("(?i)key=[^&\\s]+", "key=***").replace('\n', ' ').trim();
                if (raw.length() > 120) raw = raw.substring(0, 120);
                detail = "\n\n(détail : " + (lastModelName.isEmpty() ? "" : lastModelName + " : ") + raw + ")";
            }
            callback.onError(buildFriendlyError(lastError) + detail);
        }).start();
    }

    /** Prépare une demande qui démarre après l'analyse : un clic sur Stop pendant l'analyse l'annule proprement. */
    public static void beginPending(ApiCallback callback) {
        activeRequestThread = null;
        activeCallback = callback;
        cancellationNotified = false;
    }

    /** Vrai si l'utilisateur a annulé depuis beginPending(...). */
    public static boolean wasCancelled() {
        return cancellationNotified;
    }

    public static void cancelCurrentRequest() {
        Thread requestThread = activeRequestThread;
        if (requestThread != null) {
            requestThread.interrupt();
        }

        HttpURLConnection connection = activeConnection;
        if (connection != null) {
            connection.disconnect();
        }

        notifyCancelled(activeCallback);
    }

    private static synchronized void notifyCancelled(ApiCallback callback) {
        if (!cancellationNotified && callback != null) {
            cancellationNotified = true;
            callback.onCancelled();
        }
    }

    private static String retryAfterSuffix(HttpURLConnection c) {
        String v = c.getHeaderField("Retry-After");
        return v == null ? "" : " retry-after=" + v.trim();
    }

    private static KruxModel[] buildFallbackModels(
            KruxModel selectedModel
    ) {

        java.util.ArrayList<KruxModel> ordered =
                new java.util.ArrayList<>();

        if (selectedModel != null) {
            ordered.add(selectedModel);
        }

        /*
         * Secours : toujours les GRANDS modèles d'abord (le même fournisseur en premier),
         * puis seulement les petits. Un petit modèle ne répond que si tous les grands ont échoué.
         */
        KruxModel.ModelSize[] sizes = {
                KruxModel.ModelSize.GRAND,
                KruxModel.ModelSize.PETIT
        };
        for (KruxModel.ModelSize size : sizes) {
            for (int pass = 0; pass < 2; pass++) {
                for (KruxModel candidate : KruxModel.values()) {
                    if (ordered.contains(candidate) || candidate.getSize() != size) continue;
                    boolean sameProvider = selectedModel != null
                            && candidate.getProvider().equals(selectedModel.getProvider());
                    if ((pass == 0) == sameProvider) ordered.add(candidate);
                }
            }
        }

        return ordered.toArray(
                new KruxModel[0]
        );
    }

    /*
     * Transforme les erreurs techniques en messages compréhensibles
     * pour l utilisateur.
     */
    private static String buildFriendlyError(Exception e) {
        if (e == null) {
            return "Krux a rencontré un problème inattendu. Réessaie dans quelques instants.";
        }

        String message = e.getMessage();
        if (message == null) {
            message = "";
        }

        String lower = message.toLowerCase();

        if (lower.contains("clé api")
                || lower.contains("api key")
                || lower.contains("apikey")) {
            return "Ce modèle est indisponible pour le moment. Essaie-en un autre ou réessaie dans un instant.";
        }

        if (lower.contains("401") || lower.contains("403")) {
            return "Ce modèle est indisponible pour le moment. Essaie-en un autre ou réessaie dans un instant.";
        }

        if (lower.contains("404")) {
            return "Ce modèle est indisponible pour le moment. Essaie-en un autre ou réessaie dans un instant.";
        }

        if (lower.contains("429")) {
            return "Ce moteur reçoit actuellement trop de demandes. Réessaie dans quelques instants.";
        }

        if (lower.contains("500")
                || lower.contains("502")
                || lower.contains("503")
                || lower.contains("504")) {
            return "Le service rencontre actuellement un problème. Réessaie dans quelques instants.";
        }

        if (lower.contains("timeout") || lower.contains("timed out")) {
            return "La réponse prend plus de temps que prévu. Vérifie ta connexion et réessaie.";
        }

        if (lower.contains("connect")
                || lower.contains("network")
                || lower.contains("unable to resolve")
                || lower.contains("connection")) {
            return "Krux ne parvient pas à joindre le service. Vérifie ta connexion Internet.";
        }

        if (lower.contains("json") || lower.contains("parse")) {
            return "Le service a renvoyé une réponse inattendue. Réessaie dans quelques instants.";
        }

        return "Krux a rencontré un problème inattendu. Réessaie dans quelques instants.";
    }


    private static volatile String cachedSearchKey = null;
    private static volatile long cachedSearchAt = 0;
    private static volatile String cachedSearchContext = null;
    private static volatile List<SearchResult> cachedSearchResults = null;

    private static String sendWithWebLoop(
            KruxModel model,
            String systemPrompt,
            String userMessage,
            ApiCallback callback
    ) throws Exception {

        String currentPrompt = userMessage;

        for (int attempt = 0; attempt < 2; attempt++) {

            String response = sendWithModel(
                    model,
                    systemPrompt,
                    currentPrompt,
                    callback
            );

            if (response == null || response.trim().isEmpty()) {
                return response;
            }

            String query = extractWebQuery(response);

            if (query == null || query.trim().isEmpty()) {
                return response;
            }

            Log.d(TAG, "Demande Web du modèle : " + query);

            if (callback != null) {
                callback.onWebSearchStarted(query);
            }

            CountDownLatch latch = new CountDownLatch(1);
            final String[] webContext = {""};
            final List<SearchResult>[] webResults = new List[]{null};
            final String[] webError = {null};

            boolean finished;
            String cacheKey = query.trim().toLowerCase(java.util.Locale.ROOT);
            if (cacheKey.equals(cachedSearchKey)
                    && System.currentTimeMillis() - cachedSearchAt < 5 * 60 * 1000L
                    && cachedSearchContext != null) {
                webContext[0] = cachedSearchContext;
                webResults[0] = cachedSearchResults;
                finished = true;
            } else {
                WebSearchEngine engine = new WebSearchEngine();
                engine.search(query, new WebSearchEngine.SearchCallback() {
                    @Override
                    public void onSuccess(
                            List<SearchResult> results,
                            String formattedContext
                    ) {
                        webResults[0] = results;
                        webContext[0] = formattedContext;
                        latch.countDown();
                    }

                    @Override
                    public void onError(String error) {
                        webError[0] = error;
                        latch.countDown();
                    }
                });

                // Le moteur peut prendre ~30 s sur réseau lent (recherches 10 s + Wikipédia + lecture des pages 8 s) : on lui laisse 45 s.
                finished = latch.await(45, TimeUnit.SECONDS);
                if (finished && webError[0] == null && webContext[0] != null && !webContext[0].trim().isEmpty()) {
                    cachedSearchKey = cacheKey;
                    cachedSearchAt = System.currentTimeMillis();
                    cachedSearchContext = webContext[0];
                    cachedSearchResults = webResults[0];
                }
            }

            if (!finished
                    || webError[0] != null
                    || webContext[0] == null
                    || webContext[0].trim().isEmpty()) {
                Log.w(TAG, "Recherche Web expirée ou échouée.");
                // On ne renvoie jamais la balise brute et on ne laisse pas le modèle deviner.
                return sendWithModel(
                        model,
                        systemPrompt,
                        userMessage
                                + "\n\n"
                                + "RECHERCHE WEB IMPOSSIBLE : la recherche pour \"" + query + "\" n'a rien rapporté. "
                                + "Réponds seulement avec ce dont tu es certain. Pour tout le reste, dis clairement que tu n'as pas pu le vérifier "
                                + "et propose de réessayer. N'invente aucun fait, aucune source, aucun chiffre. Ne demande pas de nouvelle recherche.",
                        callback
                );
            }

            if (callback != null && webResults[0] != null) {
                callback.onWebSearchFinished(webResults[0]);
            }

            currentPrompt =
                    userMessage
                    + "\n\n"
                    + "Résultats de la recherche Web effectuée par Krux :\n"
                    + webContext[0]
                    + "\n\n"
                    + "Utilise ces résultats pour répondre à la demande initiale. "
                    + "Ne demande pas une nouvelle recherche pour cette même demande. "
                    + "Réponds directement à l'utilisateur.";
        }

        String last = sendWithModel(model, systemPrompt, currentPrompt, callback);
        if (last != null && extractWebQuery(last) != null) {
            return sendWithModel(model, systemPrompt,
                    currentPrompt + "\n\nN'utilise plus aucun outil. Réponds directement avec les informations ci-dessus.",
                    callback);
        }
        return last;
    }

    private static String extractWebQuery(String response) {
        if (response == null) {
            return null;
        }

        String startTag = "<KRUX_TOOL>";
        String endTag = "</KRUX_TOOL>";

        int start = response.indexOf(startTag);
        int end = response.indexOf(endTag);

        if (start < 0 || end <= start) {
            return null;
        }

        String block = response.substring(
                start + startTag.length(),
                end
        ).replace("\\n", "\n").trim();

        String[] lines = block.split("\\r?\\n", 3);
        String first = lines[0].trim();

        if (!first.toLowerCase(java.util.Locale.ROOT).startsWith("web_search")) {
            return null;
        }

        String query;
        if (lines.length >= 2 && !lines[1].trim().isEmpty()) {
            query = lines[1].trim();
        } else {
            query = first.substring("web_search".length()).replaceFirst("^[\\s:=\\-]+", "").trim();
        }

        return query.isEmpty() ? null : query;
    }

    private static String sendWithModel(
            KruxModel model,
            String systemPrompt,
            String userMessage,
            ApiCallback callback
    ) throws Exception {

        boolean proxy = com.virtixstudio.kruxai.core.AiProxy.enabled();
        // Avec le proxy, le "mot de passe" envoyé est le jeton Firebase ; sinon l'ancienne clé de l'APK.
        String token = proxy ? com.virtixstudio.kruxai.core.AiProxy.idToken() : null;

        switch (model.getProvider()) {

            case "GROQ":
                return callOpenAIStyle(
                        proxy ? com.virtixstudio.kruxai.core.AiProxy.url("groq/chat")
                                : "https://api.groq.com/openai/v1/chat/completions",
                        proxy ? token : BuildConfig.GROQ_API_KEY,
                        model.getModelId(),
                        systemPrompt,
                        userMessage,
                        callback,
                        model.getDisplayName()
                );

            case "ORCA":
                return callOpenAIStyle(
                        proxy ? com.virtixstudio.kruxai.core.AiProxy.url("orca/chat")
                                : "https://api.aethercomputee.com/v1/chat/completions",
                        proxy ? token : BuildConfig.ORCA_API_KEY,
                        model.getModelId(),
                        systemPrompt,
                        userMessage,
                        callback,
                        model.getDisplayName()
                );
            case "CEREBRAS":
                return callOpenAIStyle(
                        proxy ? com.virtixstudio.kruxai.core.AiProxy.url("cerebras/chat")
                                : "https://api.cerebras.ai/v1/chat/completions",
                        proxy ? token : BuildConfig.CEREBRAS_API_KEY,
                        model.getModelId(),
                        systemPrompt,
                        userMessage,
                        callback,
                        model.getDisplayName()
                );

            case "MISTRAL":
                return callOpenAIStyle(
                        proxy ? com.virtixstudio.kruxai.core.AiProxy.url("mistral/chat")
                                : "https://api.mistral.ai/v1/chat/completions",
                        proxy ? token : BuildConfig.MISTRAL_API_KEY,
                        model.getModelId(),
                        systemPrompt,
                        userMessage,
                        callback,
                        model.getDisplayName()
                );

            case "HUGGINGFACE":
                return callOpenAIStyle(
                        proxy ? com.virtixstudio.kruxai.core.AiProxy.url("huggingface/chat?model="
                                        + java.net.URLEncoder.encode(model.getModelId(), "UTF-8"))
                                : "https://api-inference.huggingface.co/models/"
                                        + model.getModelId()
                                        + "/v1/chat/completions",
                        proxy ? token : BuildConfig.HF_API_KEY,
                        model.getModelId(),
                        systemPrompt,
                        userMessage,
                        callback,
                        model.getDisplayName()
                );

            case "GEMINI":
                return callGemini(
                        proxy ? token : BuildConfig.GEMINI_API_KEY,
                        proxy,
                        model.getModelId(),
                        systemPrompt,
                        userMessage,
                        callback,
                        model.getDisplayName()
                );

            default:
                throw new Exception(
                        "Provider inconnu : " + model.getProvider()
                );
        }
    }

    private static String callOpenAIStyle(
            String endpoint,
            String apiKey,
            String model,
            String systemPrompt,
            String userMessage,
            ApiCallback callback,
            String modelBrand
    ) throws Exception {

        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new Exception("Clé API absente");
        }

        URL url = new URL(endpoint);

        HttpURLConnection conn =
                (HttpURLConnection) url.openConnection();
        if (!QUIET.get()) activeConnection = conn;

        conn.setRequestMethod("POST");

        conn.setRequestProperty(
                "Authorization",
                "Bearer " + apiKey
        );

        conn.setRequestProperty(
                "Content-Type",
                "application/json"
        );

        conn.setDoOutput(true);
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(120000);

        JSONObject json = new JSONObject();

        json.put("model", model);

        JSONArray messages = new JSONArray();

        messages.put(
                new JSONObject()
                        .put("role", "system")
                        .put("content", systemPrompt)
        );

        String img = IMAGE.get();
        if (img == null) {
            messages.put(
                    new JSONObject()
                            .put("role", "user")
                            .put("content", userMessage)
            );
        } else {
            JSONArray userParts = new JSONArray();
            userParts.put(new JSONObject().put("type", "text").put("text", userMessage));
            for (String one : imagesOf(img)) {
                userParts.put(new JSONObject().put("type", "image_url")
                        .put("image_url", new JSONObject().put("url", "data:image/jpeg;base64," + one)));
            }
            messages.put(new JSONObject().put("role", "user").put("content", userParts));
        }

        json.put("messages", messages);
        json.put("stream", true);
        // sans limite explicite, certains moteurs coupent la réponse très court (surtout un gros JSON d'application)
        json.put("max_tokens", 16384);

        try (OutputStream os = conn.getOutputStream()) {
            os.write(
                    json.toString().getBytes("UTF-8")
            );
        }

        int responseCode = conn.getResponseCode();

        if (responseCode < 200 || responseCode >= 300) {
            throw new Exception(
                    "HTTP " + responseCode + retryAfterSuffix(conn)
            );
        }

        BufferedReader reader =
                new BufferedReader(
                        new InputStreamReader(
                                conn.getInputStream(),
                                "UTF-8"
                        )
                );

        StringBuilder response = new StringBuilder();
        boolean ownThink = false;
        String line;

        while ((line = reader.readLine()) != null) {
            if (!line.startsWith("data:")) {
                continue;
            }

            String data = line.substring(5).trim();
            if (data.isEmpty() || "[DONE]".equals(data)) {
                continue;
            }

            JSONObject event = new JSONObject(data);
            JSONArray choices = event.optJSONArray("choices");
            if (choices == null || choices.length() == 0) {
                continue;
            }

            JSONObject delta = choices.getJSONObject(0).optJSONObject("delta");
            if (delta == null) {
                continue;
            }

            String rf = delta.optString("reasoning_content", "");
            if (rf.isEmpty() || "null".equals(rf)) rf = delta.optString("reasoning", "");
            if ("null".equals(rf)) rf = "";
            if (!rf.isEmpty()) {
                if (!ownThink) { response.append("<REFLEXION>"); ownThink = true; }
                response.append(rf);
                if (callback != null) callback.onPartialResponse(response.toString(), modelBrand);
            }
            String fragment = delta.optString("content", "");
            if ("null".equals(fragment)) fragment = "";
            if (!fragment.isEmpty() && ownThink) { response.append("</REFLEXION>\n"); ownThink = false; }
            if (!fragment.isEmpty()) {
                response.append(fragment);
                if (callback != null) {
                    callback.onPartialResponse(response.toString(), modelBrand);
                }
            }
        }

        if (ownThink) response.append("</REFLEXION>");
        reader.close();
        conn.disconnect();
        if (!QUIET.get()) activeConnection = null;

        return response.toString();
    }

    private static String callGemini(
            String apiKey,
            boolean viaProxy,
            String model,
            String systemPrompt,
            String userMessage,
            ApiCallback callback,
            String modelBrand
    ) throws Exception {

        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new Exception("Clé Gemini absente");
        }

        URL url = new URL(
                viaProxy
                        ? com.virtixstudio.kruxai.core.AiProxy.url("gemini/stream?model="
                                + java.net.URLEncoder.encode(model, "UTF-8"))
                        : "https://generativelanguage.googleapis.com/"
                                + "v1beta/models/"
                                + model
                                + ":streamGenerateContent?alt=sse&key="
                                + apiKey
        );

        HttpURLConnection conn =
                (HttpURLConnection) url.openConnection();
        if (!QUIET.get()) activeConnection = conn;

        conn.setRequestMethod("POST");

        if (viaProxy) {
            conn.setRequestProperty("Authorization", "Bearer " + apiKey);
        }

        conn.setRequestProperty(
                "Content-Type",
                "application/json"
        );

        conn.setDoOutput(true);
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(120000);

        JSONObject json = new JSONObject();

        JSONArray contents = new JSONArray();

        JSONObject content = new JSONObject();

        JSONArray parts = new JSONArray();

        parts.put(
                new JSONObject()
                        .put(
                                "text",
                                systemPrompt
                                        + "\n\n"
                                        + userMessage
                        )
        );

        String geminiImage = IMAGE.get();
        if (geminiImage != null) {
            for (String one : imagesOf(geminiImage)) {
                parts.put(new JSONObject().put("inlineData",
                        new JSONObject().put("mimeType", "image/jpeg").put("data", one)));
            }
        }

        content.put("parts", parts);

        contents.put(content);

        json.put("contents", contents);
        json.put("generationConfig", new JSONObject().put("maxOutputTokens", 16384));

        try (OutputStream os = conn.getOutputStream()) {
            os.write(
                    json.toString().getBytes("UTF-8")
            );
        }

        int responseCode = conn.getResponseCode();

        if (responseCode < 200 || responseCode >= 300) {
            throw new Exception(
                    "HTTP " + responseCode + retryAfterSuffix(conn)
            );
        }

        BufferedReader reader =
                new BufferedReader(
                        new InputStreamReader(
                                conn.getInputStream(),
                                "UTF-8"
                        )
                );

        StringBuilder response = new StringBuilder();
        String line;

        while ((line = reader.readLine()) != null) {
            if (!line.startsWith("data:")) {
                continue;
            }

            String data = line.substring(5).trim();
            if (data.isEmpty()) {
                continue;
            }

            JSONObject event = new JSONObject(data);
            JSONArray candidates = event.optJSONArray("candidates");
            if (candidates == null || candidates.length() == 0) {
                continue;
            }

            JSONObject candidateContent = candidates.getJSONObject(0)
                    .optJSONObject("content");
            if (candidateContent == null) {
                continue;
            }

            JSONArray candidateParts = candidateContent.optJSONArray("parts");
            if (candidateParts == null || candidateParts.length() == 0) {
                continue;
            }

            String fragment = candidateParts.getJSONObject(0)
                    .optString("text", "");
            if (!fragment.isEmpty()) {
                response.append(fragment);
                if (callback != null) {
                    callback.onPartialResponse(response.toString(), modelBrand);
                }
            }
        }

        reader.close();
        conn.disconnect();
        if (!QUIET.get()) activeConnection = null;

        return response.toString();
    }
}
