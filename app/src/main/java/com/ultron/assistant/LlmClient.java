package com.ultron.assistant;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public class LlmClient {
    public static String query(String provider, String endpoint, String model, String apiKey,
                               String userName, String persona, String memoryContext, String prompt) throws Exception {
        String personaRule = "tactical".equals(persona)
            ? "You are Ultron in Tactical mode: ultra-concise, precise, mission-ready."
            : "friendly".equals(persona)
                ? "You are Ultron in Friendly mode: warm, clear, helpful."
                : "You are Ultron, a composed, razor-sharp, slightly sardonic yet fiercely loyal personal voice assistant on Android.";
        String systemPrompt = personaRule + " Address the user as \"" + userName + "\". Keep responses crisp (1-3 sentences unless detail is requested) because they are spoken aloud."
            + (memoryContext.isEmpty() ? "" : "\nSaved user memories:\n" + memoryContext);

        if ("gemini".equals(provider)) {
            if (apiKey == null || apiKey.trim().isEmpty()) {
                throw new Exception("Gemini API key is missing. Open CONFIG to add it.");
            }
            String m = (model == null || model.trim().isEmpty()) ? "gemini-2.5-flash" : model.trim();
            String urlStr = "https://generativelanguage.googleapis.com/v1beta/models/"
                + URLEncoder.encode(m, "UTF-8") + ":generateContent?key=" + URLEncoder.encode(apiKey.trim(), "UTF-8");
            JSONObject body = new JSONObject();
            body.put("systemInstruction", new JSONObject()
                .put("parts", new JSONArray().put(new JSONObject().put("text", systemPrompt))));
            body.put("contents", new JSONArray().put(new JSONObject()
                .put("role", "user")
                .put("parts", new JSONArray().put(new JSONObject().put("text", prompt)))));
            String res = postJson(urlStr, body.toString(), null);
            JSONObject json = new JSONObject(res);
            return json.getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts").getJSONObject(0)
                .getString("text").trim();
        } else {
            String base = (endpoint == null || endpoint.trim().isEmpty())
                ? "https://api.openai.com/v1" : endpoint.trim().replaceAll("/+$", "");
            String m = (model == null || model.trim().isEmpty()) ? "gpt-4o-mini" : model.trim();
            JSONObject body = new JSONObject();
            body.put("model", m);
            JSONArray msgs = new JSONArray();
            msgs.put(new JSONObject().put("role", "system").put("content", systemPrompt));
            msgs.put(new JSONObject().put("role", "user").put("content", prompt));
            body.put("messages", msgs);
            String auth = (apiKey != null && !apiKey.trim().isEmpty()) ? "Bearer " + apiKey.trim() : null;
            String res = postJson(base + "/chat/completions", body.toString(), auth);
            JSONObject json = new JSONObject(res);
            return json.getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").getString("content").trim();
        }
    }

    private static String postJson(String urlStr, String payload, String authHeader) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(20000);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json");
        if (authHeader != null) conn.setRequestProperty("Authorization", authHeader);

        try (OutputStream os = conn.getOutputStream()) {
            os.write(payload.getBytes(StandardCharsets.UTF_8));
        }
        int code = conn.getResponseCode();
        InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
        StringBuilder sb = new StringBuilder();
        if (is != null) {
            try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
            }
        }
        conn.disconnect();
        if (code < 200 || code >= 300) {
            throw new Exception("HTTP " + code);
        }
        return sb.toString();
    }
}
