package ai;

import exception.AIServiceException;
import manager.ApiKeyManager;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import util.Config;
import util.JsonUtil;

/**
 * The ONLY class that talks to the AI service. Every AI feature calls ask(prompt).
 *
 * - Uses java.net.HttpURLConnection (no external library).
 * - Builds the JSON request and reads the JSON reply with String methods (JsonUtil).
 * - The API key comes from the user (ApiKeyManager) or config.txt, never from the code.
 * - Supports two providers, chosen with AI_PROVIDER in config.txt: "gemini" or "claude".
 * - Any problem (no key, no internet, server error) becomes an AIServiceException,
 *   so the caller can show a fallback and the program keeps working.
 */
public class AIHelper {
    private final String provider;
    private final String apiKey;
    private final String model;
    private final String baseUrl;
    private final ApiKeyManager userKeys;

    /** Used with a key that a user typed in on the website: always ILMU with GLM 5.3. */
    public static final String USER_BASE_URL = "https://api.ilmu.ai/v1";
    public static final String USER_MODEL = "ilmu-glm-5.3-flash";

    /**
     * AI_PROVIDER in config.txt:
     *   ilmu   - ILMU (YTL AI Labs, Malaysia), OpenAI format, default model ilmu-mini-v3.3
     *   openai - any other OpenAI-compatible service (set AI_BASE_URL)
     *   claude / gemini - kept as options
     */
    public AIHelper(Config config, ApiKeyManager userKeys) {
        this.userKeys = userKeys;
        provider = config.get("AI_PROVIDER", "ilmu").toLowerCase();
        apiKey = config.get("API_KEY", "");
        if (provider.equals("claude")) {
            model = config.get("AI_MODEL", "claude-haiku-5-5");
            baseUrl = "";
        } else if (provider.equals("gemini")) {
            model = config.get("AI_MODEL", "gemini-2.5-flash");
            baseUrl = "";
        } else {
            model = config.get("AI_MODEL", "ilmu-mini-v3.3");
            baseUrl = config.get("AI_BASE_URL", "https://api.ilmu.ai/v1");
        }
    }

    /** true when the request uses the OpenAI chat format (ILMU and compatible services). */
    private static boolean openAiFormat(String provider) {
        return !provider.equals("claude") && !provider.equals("gemini");
    }

    /** True if this user's own key or the key in config.txt can be used. */
    public boolean isConfiguredFor(String userId) {
        return userKeys.get(userId) != null || isConfigured();
    }

    /** Asks the AI with the user's own ILMU key if there is one, otherwise with the key in config.txt. */
    public String ask(String prompt, String userId) throws AIServiceException {
        String key = userKeys.get(userId);
        return key == null ? ask(prompt) : send("ilmu", key, USER_MODEL, USER_BASE_URL, prompt);
    }

    /** Sends a tiny request to find out whether a key works, before it is saved. */
    public void testKey(String key) throws AIServiceException {
        send("ilmu", key, USER_MODEL, USER_BASE_URL, "Reply with the word OK.");
    }

    /** False when config.txt has no real key (the placeholder counts as no key). */
    public boolean isConfigured() {
        return !apiKey.isEmpty() && !apiKey.startsWith("PUT_");
    }

    public String getProvider() {
        return provider;
    }

    /** Sends one prompt and returns the AI's text reply. */
    public String ask(String prompt) throws AIServiceException {
        if (!isConfigured()) {
            throw new AIServiceException("No API key yet. Press \"Enter API key\" at the top.");
        }
        return send(provider, apiKey, model, baseUrl, prompt);
    }

    /** Builds the JSON request, sends it with HttpURLConnection and reads the reply text. Every problem becomes an AIServiceException. */
    private String send(String provider, String apiKey, String model, String baseUrl, String prompt)
            throws AIServiceException {
        boolean openAi = openAiFormat(provider);
        String url;
        String body;
        if (openAi) {
            url = baseUrl + "/chat/completions";
            body = "{\"model\":" + JsonUtil.quote(model) + ",\"max_tokens\":4000,"
                + "\"messages\":[{\"role\":\"user\",\"content\":" + JsonUtil.quote(prompt) + "}]}";
        } else if (provider.equals("claude")) {
            url = "https://api.anthropic.com/v1/messages";
            body = "{\"model\":" + JsonUtil.quote(model) + ",\"max_tokens\":1500,"
                + "\"messages\":[{\"role\":\"user\",\"content\":" + JsonUtil.quote(prompt) + "}]}";
        } else {
            url = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent";
            body = "{\"contents\":[{\"role\":\"user\",\"parts\":[{\"text\":" + JsonUtil.quote(prompt) + "}]}]}";
        }

        try {
            HttpURLConnection con = (HttpURLConnection) URI.create(url).toURL().openConnection();
            con.setRequestMethod("POST");
            con.setDoOutput(true);
            con.setConnectTimeout(10000);           // 10 s to connect
            con.setReadTimeout(60000);              // 60 s to answer
            con.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            if (openAi) {
                con.setRequestProperty("Authorization", "Bearer " + apiKey);
            } else if (provider.equals("claude")) {
                con.setRequestProperty("x-api-key", apiKey);
                con.setRequestProperty("anthropic-version", "2023-06-01");
            } else {
                con.setRequestProperty("x-goog-api-key", apiKey);
            }

            try (OutputStream out = con.getOutputStream()) {
                out.write(body.getBytes(StandardCharsets.UTF_8));
            }

            int code = con.getResponseCode();
            InputStream stream = (code >= 200 && code < 300) ? con.getInputStream() : con.getErrorStream();
            String response = readAll(stream);
            if (code != 200) {
                String msg = JsonUtil.extractString(response, "message");
                String why;
                if (code == 401 || code == 403) {
                    why = "the API key was not accepted";
                } else if (code == 402) {
                    why = "the AI account has no credit left";
                } else if (code == 429) {
                    why = "too many AI requests right now, or the plan quota is used up";
                } else {
                    why = "AI service error (HTTP " + code + ")";
                }
                throw new AIServiceException(why + (msg == null ? "" : " \u2013 " + msg));
            }
            // OpenAI format: choices[0].message.content ; Claude / Gemini: the first "text" field
            String text = openAi ? JsonUtil.extractString(response, "content")
                                         : JsonUtil.extractString(response, "text");
            if (text == null || text.trim().isEmpty()) {
                throw new AIServiceException("The AI reply was empty.");
            }
            return text.trim();
        } catch (IOException e) {
            throw new AIServiceException("Cannot reach the AI service (check the internet): " + e.getMessage());
        }
    }

    /** Reads the whole reply as text. */
    private String readAll(InputStream stream) throws IOException {
        if (stream == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }
}
