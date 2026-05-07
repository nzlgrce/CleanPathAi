package com.example.cleanpathai;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class OpenRouterService {

    private static final String TAG = "OpenRouterService";
    private static final String API_URL = "https://openrouter.ai/api/v1/chat/completions";
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private static final long MIN_REQUEST_INTERVAL_MS = 5000;
    private static final int MAX_RETRIES = 5;
    private static final long INITIAL_RETRY_DELAY_MS = 5000;

    // ── Models ────────────────────────────────────────────────────────────────
    private static final String PRIMARY_TEXT_MODEL   = "nvidia/nemotron-3-super-120b-a12b:free";
    private static final String FALLBACK_TEXT_MODEL  = "google/gemma-4-31b-it:free";
    private static final String PRIMARY_VISION_MODEL = "google/gemma-4-31b-it:free";
    private static final String FALLBACK_VISION_MODEL = "bytedance-seed/seedream-4.5";

    private static final String CHAT_SYSTEM_PROMPT =
            "You are CleanPath AI, a helpful assistant specialising in waste management, " +
                    "recycling, and environmental information. Provide clear, concise, and helpful " +
                    "responses. Keep replies friendly and practical.";

    private final OkHttpClient httpClient;
    private final Executor executor;
    private final Handler mainHandler;
    private final String apiKey;
    private final AtomicLong lastRequestTime = new AtomicLong(0);

    public OpenRouterService(Context context) {
        this.apiKey = context.getString(R.string.openrouter_api_key);
        this.executor = Executors.newSingleThreadExecutor();
        this.mainHandler = new Handler(Looper.getMainLooper());
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(45, TimeUnit.SECONDS)
                .readTimeout(90, TimeUnit.SECONDS)
                .writeTimeout(90, TimeUnit.SECONDS)
                .build();
    }

    // ─── Public API ───────────────────────────────────────────────────────────

    /**
     * Chat entry-point used by {@link ChatAiActivity}.
     * Uses the built-in CleanPath AI system prompt.
     */
    public void sendMessage(String userMessage, OpenRouterCallback callback) {
        sendMessage(userMessage, CHAT_SYSTEM_PROMPT, callback);
    }

    /**
     * Chat entry-point with a custom system prompt (useful for specialised screens).
     */
    public void sendMessage(String userMessage, String systemPrompt,
                            OpenRouterCallback callback) {
        if (apiKey == null || apiKey.isEmpty()) {
            mainHandler.post(() -> callback.onError(
                    "OpenRouter API key not set – add it to strings.xml"));
            return;
        }
        executor.execute(() -> {
            applyRateLimit();
            sendMessageWithRetry(userMessage, systemPrompt, callback, 0, PRIMARY_TEXT_MODEL);
        });
    }

    /**
     * Image analysis entry-point used by {@link ReportWasteActivity}.
     */
    public void analyzeImage(Bitmap bitmap, OpenRouterCallback callback) {
        if (apiKey == null || apiKey.isEmpty()) {
            mainHandler.post(() -> callback.onError("OpenRouter API key not set"));
            return;
        }
        executor.execute(() -> {
            applyRateLimit();
            analyzeWithRetry(bitmap, callback, 0, PRIMARY_VISION_MODEL);
        });
    }

    // ─── Text messaging internals ─────────────────────────────────────────────

    private void sendMessageWithRetry(String userMessage, String systemPrompt,
                                      OpenRouterCallback callback,
                                      int retry, String model) {
        try {
            JSONObject body = new JSONObject();
            body.put("model", model);

            JSONArray messages = new JSONArray();

            // System message
            JSONObject systemMsg = new JSONObject();
            systemMsg.put("role", "system");
            systemMsg.put("content", systemPrompt);
            messages.put(systemMsg);

            // User message
            JSONObject userMsg = new JSONObject();
            userMsg.put("role", "user");
            userMsg.put("content", userMessage);
            messages.put(userMsg);

            body.put("messages", messages);
            body.put("temperature", 0.7);
            body.put("max_tokens", 500);

            Request request = buildRequest(body);

            httpClient.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    Log.e(TAG, "Network failure: " + e.getMessage(), e);
                    mainHandler.post(() -> callback.onError(
                            "Connection error. Please check your internet connection."));
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    int code = response.code();
                    String body = response.body().string();
                    Log.d(TAG, "Text response code: " + code + ", model: " + model);

                    // Rate-limit retry
                    if (handleRetry(code, retry,
                            () -> sendMessageWithRetry(userMessage, systemPrompt,
                                    callback, retry + 1, model), callback)) return;

                    // Model fallback
                    if (!response.isSuccessful()
                            && model.equals(PRIMARY_TEXT_MODEL) && retry == 0) {
                        Log.d(TAG, "Trying fallback text model");
                        executor.execute(() -> sendMessageWithRetry(
                                userMessage, systemPrompt, callback, 0, FALLBACK_TEXT_MODEL));
                        return;
                    }

                    if (!response.isSuccessful()) {
                        String err = parseErrorMessage(body, code);
                        mainHandler.post(() -> callback.onError(err));
                        return;
                    }

                    try {
                        JSONObject json = new JSONObject(body);
                        String text = json.getJSONArray("choices")
                                .getJSONObject(0)
                                .getJSONObject("message")
                                .getString("content");
                        mainHandler.post(() -> callback.onSuccess(text));
                    } catch (Exception e) {
                        Log.e(TAG, "Parse error: " + e.getMessage(), e);
                        mainHandler.post(() -> callback.onError("Failed to parse AI response"));
                    }
                }
            });

        } catch (Exception e) {
            Log.e(TAG, "Request error: " + e.getMessage(), e);
            mainHandler.post(() -> callback.onError(e.getMessage()));
        }
    }

    // ─── Image analysis internals ─────────────────────────────────────────────

    private void analyzeWithRetry(Bitmap bitmap, OpenRouterCallback callback,
                                  int retry, String model) {
        try {
            Bitmap processed = resizeBitmap(bitmap);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            processed.compress(Bitmap.CompressFormat.JPEG, 85, baos);
            String base64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);

            String prompt =
                    "Analyze this waste image and provide the following information:\n\n" +
                            "Category: [Identify the waste type: Plastic Waste, Glass Waste, Metal Waste, " +
                            "Paper/Cardboard, Biodegradable Waste, Hazardous Waste, Electronic Waste, " +
                            "or General Waste]\n\n" +
                            "Risk: [Specify risk level: Low Risk, Moderate Risk, or High Risk]\n\n" +
                            "Description: [Provide a brief description of what you see and why it's " +
                            "categorized as such]\n\n" +
                            "Please format your response EXACTLY as shown above with these three sections.";

            JSONObject body = new JSONObject();
            body.put("model", model);

            JSONArray messages = new JSONArray();
            JSONObject msg = new JSONObject();
            msg.put("role", "user");

            JSONArray content = new JSONArray();

            JSONObject textPart = new JSONObject();
            textPart.put("type", "text");
            textPart.put("text", prompt);

            JSONObject imagePart = new JSONObject();
            imagePart.put("type", "image_url");
            JSONObject imageUrl = new JSONObject();
            imageUrl.put("url", "data:image/jpeg;base64," + base64);
            imagePart.put("image_url", imageUrl);

            content.put(textPart);
            content.put(imagePart);
            msg.put("content", content);
            messages.put(msg);

            body.put("messages", messages);
            body.put("max_tokens", 300);

            Request request = buildRequest(body);

            httpClient.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    Log.e(TAG, "Network failure: " + e.getMessage(), e);
                    mainHandler.post(() -> callback.onError(
                            "Connection error. Please check your internet connection."));
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    int code = response.code();
                    String responseBody = response.body().string();
                    Log.d(TAG, "Vision response code: " + code + ", model: " + model);

                    if (handleRetry(code, retry,
                            () -> analyzeWithRetry(bitmap, callback, retry + 1, model),
                            callback)) return;

                    if (!response.isSuccessful()
                            && model.equals(PRIMARY_VISION_MODEL) && retry == 0) {
                        Log.d(TAG, "Trying fallback vision model");
                        executor.execute(() ->
                                analyzeWithRetry(bitmap, callback, 0, FALLBACK_VISION_MODEL));
                        return;
                    }

                    if (!response.isSuccessful()) {
                        String err = parseErrorMessage(responseBody, code);
                        mainHandler.post(() -> callback.onError(err));
                        return;
                    }

                    try {
                        JSONObject json = new JSONObject(responseBody);
                        String text = json.getJSONArray("choices")
                                .getJSONObject(0)
                                .getJSONObject("message")
                                .getString("content");
                        mainHandler.post(() -> callback.onSuccess(text));
                    } catch (Exception e) {
                        Log.e(TAG, "Parse error: " + e.getMessage(), e);
                        mainHandler.post(() -> callback.onError("Failed to parse AI response"));
                    }
                }
            });

        } catch (Exception e) {
            Log.e(TAG, "Request error: " + e.getMessage(), e);
            mainHandler.post(() -> callback.onError(e.getMessage()));
        }
    }

    // ─── Shared helpers ───────────────────────────────────────────────────────

    private Request buildRequest(JSONObject body) {
        return new Request.Builder()
                .url(API_URL)
                .addHeader("Authorization", "Bearer " + apiKey)
                .addHeader("Content-Type", "application/json")
                .addHeader("HTTP-Referer", "https://cleanpathai.app")
                .addHeader("X-Title", "CleanPath AI")
                .post(RequestBody.create(body.toString(), JSON))
                .build();
    }

    private void applyRateLimit() {
        long now  = System.currentTimeMillis();
        long last = lastRequestTime.get();
        if (now - last < MIN_REQUEST_INTERVAL_MS) {
            try { Thread.sleep(MIN_REQUEST_INTERVAL_MS - (now - last)); }
            catch (InterruptedException ignored) {}
        }
        lastRequestTime.set(System.currentTimeMillis());
    }

    private boolean handleRetry(int code, int retry, Runnable retryAction,
                                OpenRouterCallback callback) {
        if (code == 429 && retry < MAX_RETRIES) {
            long delay = INITIAL_RETRY_DELAY_MS * (long) Math.pow(2, retry);
            Log.d(TAG, "Rate limited – retrying in " + delay + "ms (attempt "
                    + (retry + 1) + "/" + MAX_RETRIES + ")");
            executor.execute(() -> {
                try { Thread.sleep(delay); } catch (InterruptedException ignored) {}
                retryAction.run();
            });
            return true;
        }
        if (code == 429) {
            mainHandler.post(() -> callback.onError(
                    "Rate limit exceeded. Please wait a moment before trying again."));
            return true;
        }
        return false;
    }

    private String parseErrorMessage(String responseBody, int code) {
        try {
            JSONObject errorJson = new JSONObject(responseBody);
            if (errorJson.has("error")) {
                JSONObject error = errorJson.getJSONObject("error");
                String message = error.optString("message", "Unknown error");
                if (message.contains("insufficient_quota") || message.contains("quota")) {
                    return "API quota exceeded. Please check your OpenRouter account.";
                } else if (message.contains("invalid_api_key")) {
                    return "Invalid API key. Please check your configuration.";
                } else if (code == 503) {
                    return "AI service temporarily unavailable. Please try again.";
                }
                return message;
            }
        } catch (Exception e) {
            Log.e(TAG, "Error parsing error message", e);
        }
        return "Error " + code + ". Please try again.";
    }

    private Bitmap resizeBitmap(Bitmap bitmap) {
        int max = 1024;
        if (bitmap.getWidth() <= max && bitmap.getHeight() <= max) return bitmap;
        float scale = Math.min(
                (float) max / bitmap.getWidth(),
                (float) max / bitmap.getHeight());
        return Bitmap.createScaledBitmap(
                bitmap,
                Math.round(bitmap.getWidth()  * scale),
                Math.round(bitmap.getHeight() * scale),
                true);
    }

    // ─── Response parsing ─────────────────────────────────────────────────────

    public WasteAnalysisResult parseWasteAnalysis(String response) {
        WasteAnalysisResult result = new WasteAnalysisResult();
        try {
            String[] lines = response.split("\n");
            for (String line : lines) {
                String trimmed = line.trim();
                String lower   = trimmed.toLowerCase();

                if (lower.startsWith("category:")) {
                    result.category = trimmed.substring("category:".length()).trim();
                } else if (lower.startsWith("risk:")) {
                    result.risk = trimmed.substring("risk:".length()).trim();
                } else if (lower.startsWith("description:")) {
                    result.description = trimmed.substring("description:".length()).trim();
                } else if (result.description != null && !result.description.isEmpty()
                        && !trimmed.isEmpty()
                        && !lower.startsWith("category")
                        && !lower.startsWith("risk")) {
                    result.description += " " + trimmed;
                }
            }

            if (result.category    == null || result.category.isEmpty())    result.category    = "General Waste";
            if (result.risk        == null || result.risk.isEmpty())        result.risk        = "Unknown";
            if (result.description == null || result.description.isEmpty()) result.description = response;

        } catch (Exception e) {
            Log.e(TAG, "Error parsing AI response", e);
            result.category    = "General Waste";
            result.risk        = "Unknown";
            result.description = response;
        }
        return result;
    }

    // ─── Inner types ──────────────────────────────────────────────────────────

    public static class WasteAnalysisResult {
        public String category;
        public String risk;
        public String description;
    }

    public interface OpenRouterCallback {
        void onSuccess(String response);
        void onError(String error);
    }
}