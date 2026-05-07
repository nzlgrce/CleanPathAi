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

public class GeminiService {
    private static final String TAG = "GeminiService";
    private static final String GEMINI_API_URL = "https://generativelanguage.googleapis.com/v1/models/";

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    // Rate limiting constants - less aggressive
    private static final long MIN_REQUEST_INTERVAL_MS = 1000; // 1 second between requests
    private static final int MAX_RETRIES = 3;
    private static final long INITIAL_RETRY_DELAY_MS = 2000; // 2 second initial delay

    private OkHttpClient httpClient;
    private Executor executor;
    private Handler mainHandler;
    private String apiKey;
    private AtomicLong lastRequestTime = new AtomicLong(0);

    public GeminiService(Context context) {
        this.apiKey = context.getString(R.string.gemini_api_key);
        this.executor = Executors.newSingleThreadExecutor();
        this.mainHandler = new Handler(Looper.getMainLooper());
        // Add timeout to prevent hanging requests
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .build();
    }

    /**
     * Send a text message to Gemini and get a response with rate limiting and retry logic
     */
    public void sendMessage(String userMessage, GeminiCallback callback) {
        if (apiKey == null || apiKey.equals("YOUR_GEMINI_API_KEY_HERE") || apiKey.isEmpty()) {
            mainHandler.post(() -> callback.onError("Please set your Gemini API key in strings.xml"));
            return;
        }

        executor.execute(() -> {
            // Rate limiting: ensure minimum time between requests
            long currentTime = System.currentTimeMillis();
            long lastRequest = lastRequestTime.get();
            long timeSinceLastRequest = currentTime - lastRequest;

            if (timeSinceLastRequest < MIN_REQUEST_INTERVAL_MS) {
                long delay = MIN_REQUEST_INTERVAL_MS - timeSinceLastRequest;
                try {
                    Thread.sleep(delay);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    mainHandler.post(() -> callback.onError("Request interrupted"));
                    return;
                }
            }

            lastRequestTime.set(System.currentTimeMillis());

            // Send request with retry logic
            sendMessageWithRetry(userMessage, callback, 0);
        });
    }

    /**
     * Send message with exponential backoff retry for rate limit errors
     */
    private void sendMessageWithRetry(String userMessage, GeminiCallback callback, int retryCount) {
        try {
            // Create JSON request body
            JSONObject requestBody = new JSONObject();
            JSONArray contents = new JSONArray();
            JSONObject content = new JSONObject();
            JSONArray parts = new JSONArray();
            JSONObject part = new JSONObject();
            part.put("text", userMessage);
            parts.put(part);
            content.put("parts", parts);
            contents.put(content);
            requestBody.put("contents", contents);

            // Use gemini-pro for text (faster and more stable)
            String url = "https://generativelanguage.googleapis.com/v1/models/gemini-2.5-pro:generateContent?key=" + apiKey;
            RequestBody body = RequestBody.create(requestBody.toString(), JSON);
            Request request = new Request.Builder()
                    .url(url)
                    .post(body)
                    .build();

            // Execute request
            httpClient.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    Log.e(TAG, "Error getting response", e);
                    mainHandler.post(() -> callback.onError("Connection error. Please check your internet connection and try again."));
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    int statusCode = response.code();

                    // Handle rate limiting (429) with retry
                    if (statusCode == 429) {
                        if (retryCount < MAX_RETRIES) {
                            long retryDelay = INITIAL_RETRY_DELAY_MS * (long) Math.pow(2, retryCount);
                            Log.w(TAG, "Rate limit hit (429). Retrying in " + retryDelay + "ms (attempt " + (retryCount + 1) + "/" + MAX_RETRIES + ")");

                            executor.execute(() -> {
                                try {
                                    Thread.sleep(retryDelay);
                                    sendMessageWithRetry(userMessage, callback, retryCount + 1);
                                } catch (InterruptedException e) {
                                    Thread.currentThread().interrupt();
                                    mainHandler.post(() -> callback.onError("Request interrupted"));
                                }
                            });
                            return;
                        } else {
                            String errorMsg = "Too many requests. Please wait a moment before sending another message.";
                            Log.e(TAG, "Rate limit exceeded after " + MAX_RETRIES + " retries");
                            mainHandler.post(() -> callback.onError(errorMsg));
                            return;
                        }
                    }

                    if (!response.isSuccessful()) {
                        String errorBody = response.body() != null ? response.body().string() : "No error body";
                        Log.e(TAG, "API Error " + statusCode + ": " + errorBody);

                        String userFriendlyError = getErrorMessage(statusCode, errorBody);
                        mainHandler.post(() -> callback.onError(userFriendlyError));
                        return;
                    }

                    try {
                        String responseBody = response.body().string();
                        Log.d(TAG, "API Response: " + responseBody);

                        JSONObject jsonResponse = new JSONObject(responseBody);
                        JSONArray candidates = jsonResponse.getJSONArray("candidates");
                        if (candidates.length() > 0) {
                            JSONObject candidate = candidates.getJSONObject(0);
                            JSONObject content = candidate.getJSONObject("content");
                            JSONArray parts = content.getJSONArray("parts");
                            if (parts.length() > 0) {
                                String text = parts.getJSONObject(0).getString("text");
                                mainHandler.post(() -> callback.onSuccess(text));
                                return;
                            }
                        }
                        mainHandler.post(() -> callback.onError("No response from AI. Please try again."));
                    } catch (Exception e) {
                        Log.e(TAG, "Error parsing response", e);
                        mainHandler.post(() -> callback.onError("Error parsing response. Please try again."));
                    }
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "Error sending message", e);
            mainHandler.post(() -> callback.onError("Error: " + e.getMessage()));
        }
    }

    /**
     * Get user-friendly error message based on status code
     */
    private String getErrorMessage(int statusCode, String errorBody) {
        switch (statusCode) {
            case 400:
                if (errorBody.contains("API key")) {
                    return "Invalid API key. Please check your configuration.";
                }
                return "Invalid request. Please check your message and try again.";
            case 401:
                return "Authentication failed. Please check your API key.";
            case 403:
                return "Access denied. Please check your API key permissions.";
            case 429:
                return "Too many requests. Please wait a moment before trying again.";
            case 500:
            case 502:
            case 503:
                return "Service temporarily unavailable. Please try again in a moment.";
            default:
                return "Error " + statusCode + ". Please try again later.";
        }
    }

    /**
     * Analyze an image with Gemini Vision
     */
    public void analyzeImage(Bitmap bitmap, GeminiCallback callback) {
        if (apiKey == null || apiKey.equals("YOUR_GEMINI_API_KEY_HERE") || apiKey.isEmpty()) {
            mainHandler.post(() -> callback.onError("Please set your Gemini API key in strings.xml"));
            return;
        }

        executor.execute(() -> {
            // Rate limiting: ensure minimum time between requests
            long currentTime = System.currentTimeMillis();
            long lastRequest = lastRequestTime.get();
            long timeSinceLastRequest = currentTime - lastRequest;

            if (timeSinceLastRequest < MIN_REQUEST_INTERVAL_MS) {
                long delay = MIN_REQUEST_INTERVAL_MS - timeSinceLastRequest;
                try {
                    Thread.sleep(delay);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    mainHandler.post(() -> callback.onError("Request interrupted"));
                    return;
                }
            }

            lastRequestTime.set(System.currentTimeMillis());

            // Send request with retry logic
            analyzeImageWithRetry(bitmap, callback, 0);
        });
    }

    /**
     * Analyze image with exponential backoff retry for rate limit errors
     */
    private void analyzeImageWithRetry(Bitmap bitmap, GeminiCallback callback, int retryCount) {
        try {
            // Resize bitmap if too large to avoid payload issues
            Bitmap processedBitmap = bitmap;
            int maxDimension = 1024;
            if (bitmap.getWidth() > maxDimension || bitmap.getHeight() > maxDimension) {
                float scale = Math.min((float) maxDimension / bitmap.getWidth(),
                        (float) maxDimension / bitmap.getHeight());
                int newWidth = Math.round(bitmap.getWidth() * scale);
                int newHeight = Math.round(bitmap.getHeight() * scale);
                processedBitmap = Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true);
            }

            // Convert bitmap to base64
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            processedBitmap.compress(Bitmap.CompressFormat.JPEG, 80, baos);
            byte[] imageBytes = baos.toByteArray();
            String base64Image = Base64.encodeToString(imageBytes, Base64.NO_WRAP);

            // Create prompt for waste analysis
            String prompt = "Analyze this waste image and provide a structured response.\n\n" +
                    "You must respond in EXACTLY this format:\n" +
                    "Category: [choose ONE from: Plastic Waste, Glass Waste, Metal Waste, Paper/Cardboard, Biodegradable Waste, Hazardous Waste, General Waste, Electronic Waste]\n" +
                    "Risk: [choose ONE from: High Risk, Moderate Risk, Low Risk]\n" +
                    "Description: [brief description of what you see in the image]\n\n" +
                    "Example response:\n" +
                    "Category: Plastic Waste\n" +
                    "Risk: Moderate Risk\n" +
                    "Description: The image shows plastic bottles and containers that need proper recycling.\n\n" +
                    "Now analyze the waste in this image:";

            // Create JSON request body
            JSONObject requestBody = new JSONObject();
            JSONArray contents = new JSONArray();
            JSONObject content = new JSONObject();
            JSONArray parts = new JSONArray();

            // Add text part
            JSONObject textPart = new JSONObject();
            textPart.put("text", prompt);
            parts.put(textPart);

            // Add image part
            JSONObject imagePart = new JSONObject();
            JSONObject inlineData = new JSONObject();
            inlineData.put("mime_type", "image/jpeg");
            inlineData.put("data", base64Image);
            imagePart.put("inline_data", inlineData);
            parts.put(imagePart);

            content.put("parts", parts);
            contents.put(content);
            requestBody.put("contents", contents);

            // Use gemini-pro-vision for vision (v1beta supports this model)
            String url = GEMINI_API_URL + "gemini-2.5-pro:generateContent?key=" + apiKey;
            RequestBody body = RequestBody.create(requestBody.toString(), JSON);
            Request request = new Request.Builder()
                    .url(url)
                    .post(body)
                    .build();

            Log.d(TAG, "Sending image analysis request to: " + url);

            // Execute request
            httpClient.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    Log.e(TAG, "Error analyzing image", e);
                    mainHandler.post(() -> callback.onError("Connection error. Please check your internet connection and try again."));
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    int statusCode = response.code();

                    // Handle rate limiting (429) with retry
                    if (statusCode == 429) {
                        if (retryCount < MAX_RETRIES) {
                            long retryDelay = INITIAL_RETRY_DELAY_MS * (long) Math.pow(2, retryCount);
                            Log.w(TAG, "Rate limit hit (429) for image analysis. Retrying in " + retryDelay + "ms (attempt " + (retryCount + 1) + "/" + MAX_RETRIES + ")");

                            executor.execute(() -> {
                                try {
                                    Thread.sleep(retryDelay);
                                    analyzeImageWithRetry(bitmap, callback, retryCount + 1);
                                } catch (InterruptedException e) {
                                    Thread.currentThread().interrupt();
                                    mainHandler.post(() -> callback.onError("Request interrupted"));
                                }
                            });
                            return;
                        } else {
                            String errorMsg = "Too many requests. Please wait a moment before analyzing another image.";
                            Log.e(TAG, "Rate limit exceeded after " + MAX_RETRIES + " retries");
                            mainHandler.post(() -> callback.onError(errorMsg));
                            return;
                        }
                    }

                    if (!response.isSuccessful()) {
                        String errorBody = response.body() != null ? response.body().string() : "No error body";
                        Log.e(TAG, "API Error " + statusCode + ": " + errorBody);

                        String userFriendlyError = getErrorMessage(statusCode, errorBody);
                        mainHandler.post(() -> callback.onError(userFriendlyError));
                        return;
                    }

                    try {
                        String responseBody = response.body().string();
                        Log.d(TAG, "Image analysis response: " + responseBody);

                        JSONObject jsonResponse = new JSONObject(responseBody);
                        JSONArray candidates = jsonResponse.getJSONArray("candidates");
                        if (candidates.length() > 0) {
                            JSONObject candidate = candidates.getJSONObject(0);
                            JSONObject content = candidate.getJSONObject("content");
                            JSONArray parts = content.getJSONArray("parts");
                            if (parts.length() > 0) {
                                String text = parts.getJSONObject(0).getString("text");
                                Log.d(TAG, "Extracted analysis text: " + text);
                                mainHandler.post(() -> callback.onSuccess(text));
                                return;
                            }
                        }
                        mainHandler.post(() -> callback.onError("No response from AI. Please try again."));
                    } catch (Exception e) {
                        Log.e(TAG, "Error parsing response", e);
                        mainHandler.post(() -> callback.onError("Error parsing response. Please try again."));
                    }
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "Error processing image", e);
            mainHandler.post(() -> callback.onError("Error processing image: " + e.getMessage()));
        }
    }

    /**
     * Parse Gemini response for waste analysis
     * Handles multiple response formats
     */
    public WasteAnalysisResult parseWasteAnalysis(String response) {
        WasteAnalysisResult result = new WasteAnalysisResult();

        // Default values
        result.category = "Unknown";
        result.risk = "Unknown";
        result.description = response != null ? response : "No description available";

        if (response == null || response.trim().isEmpty()) {
            Log.e(TAG, "Empty response from Gemini");
            return result;
        }

        Log.d(TAG, "Parsing response: " + response);

        // Normalize response - remove markdown, extra whitespace
        String normalized = response.trim()
                .replaceAll("\\*\\*([^*]+)\\*\\*", "$1") // Remove bold markdown
                .replaceAll("\\*([^*]+)\\*", "$1") // Remove italic markdown
                .replaceAll("```[\\s\\S]*?```", "") // Remove code blocks
                .replaceAll("`([^`]+)`", "$1"); // Remove inline code

        // Try to parse structured response (line-by-line format)
        String[] lines = normalized.split("\n");
        boolean foundStructured = false;
        StringBuilder descriptionBuilder = new StringBuilder();
        boolean inDescription = false;

        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) continue;

            String lowerLine = line.toLowerCase();

            // Check for "Category:" format
            if (lowerLine.startsWith("category:")) {
                result.category = extractValue(line, "category:");
                foundStructured = true;
                inDescription = false;
                Log.d(TAG, "Found category: " + result.category);
            }
            // Check for "Risk:" or "Risk Level:" format
            else if (lowerLine.startsWith("risk:") || lowerLine.startsWith("risk level:")) {
                String prefix = lowerLine.startsWith("risk level:") ? "risk level:" : "risk:";
                result.risk = extractValue(line, prefix);
                foundStructured = true;
                inDescription = false;
                Log.d(TAG, "Found risk: " + result.risk);
            }
            // Check for "Description:" format
            else if (lowerLine.startsWith("description:")) {
                String desc = extractValue(line, "description:");
                descriptionBuilder.append(desc);
                foundStructured = true;
                inDescription = true;
                Log.d(TAG, "Found description start: " + desc);
            }
            // Continue building description if we're in description section
            else if (inDescription) {
                descriptionBuilder.append(" ").append(line);
            }
        }

        if (descriptionBuilder.length() > 0) {
            result.description = descriptionBuilder.toString().trim();
        }

        // If structured format not found, try to extract from free-form text
        if (!foundStructured) {
            Log.d(TAG, "Structured format not found, trying free-form extraction");
            extractFromFreeForm(normalized, result);
        }

        // Validate and normalize category
        result.category = normalizeCategory(result.category);

        // Validate and normalize risk
        result.risk = normalizeRisk(result.risk);

        Log.d(TAG, "Final parsed result - Category: " + result.category + ", Risk: " + result.risk);

        return result;
    }

    /**
     * Extract value after a prefix (handles colons, dashes, etc.)
     */
    private String extractValue(String line, String prefix) {
        int prefixIndex = line.toLowerCase().indexOf(prefix.toLowerCase());
        if (prefixIndex == -1) return "";

        String value = line.substring(prefixIndex + prefix.length()).trim();
        // Remove leading colon, dash, or other separators
        value = value.replaceFirst("^[:\\-\\s]+", "").trim();
        return value;
    }

    /**
     * Extract category and risk from free-form text using keyword matching
     */
    private void extractFromFreeForm(String text, WasteAnalysisResult result) {
        String lowerText = text.toLowerCase();

        // Category keywords
        if (lowerText.contains("plastic") || lowerText.contains("bottle")) {
            result.category = "Plastic Waste";
        } else if (lowerText.contains("glass")) {
            result.category = "Glass Waste";
        } else if (lowerText.contains("metal") || lowerText.contains("can") || lowerText.contains("aluminum")) {
            result.category = "Metal Waste";
        } else if (lowerText.contains("paper") || lowerText.contains("cardboard")) {
            result.category = "Paper/Cardboard";
        } else if (lowerText.contains("food") || lowerText.contains("organic") || lowerText.contains("biodegradable")) {
            result.category = "Biodegradable Waste";
        } else if (lowerText.contains("hazard") || lowerText.contains("battery") || lowerText.contains("chemical")) {
            result.category = "Hazardous Waste";
        } else if (lowerText.contains("garbage") || lowerText.contains("trash") || lowerText.contains("rubbish")) {
            result.category = "General Waste";
        } else if (lowerText.contains("electronic") || lowerText.contains("hardware") || lowerText.contains("electrical") || lowerText.contains("e-waste")) {
            result.category = "Electronic Waste";
        }

        // Risk keywords
        if (lowerText.contains("high risk") || lowerText.contains("high-risk") || lowerText.contains("dangerous")) {
            result.risk = "High Risk";
        } else if (lowerText.contains("moderate risk") || lowerText.contains("moderate-risk") || lowerText.contains("medium risk")) {
            result.risk = "Moderate Risk";
        } else if (lowerText.contains("low risk") || lowerText.contains("low-risk") || lowerText.contains("minimal")) {
            result.risk = "Low Risk";
        }
    }

    /**
     * Normalize category to match expected values
     */
    private String normalizeCategory(String category) {
        if (category == null || category.trim().isEmpty() || category.equalsIgnoreCase("unknown")) {
            return "Unknown";
        }

        String lower = category.toLowerCase();

        // Map variations to standard categories
        if (lower.contains("plastic")) return "Plastic Waste";
        if (lower.contains("glass")) return "Glass Waste";
        if (lower.contains("metal") || lower.contains("aluminum") || lower.contains("tin")) return "Metal Waste";
        if (lower.contains("paper") || lower.contains("cardboard")) return "Paper/Cardboard";
        if (lower.contains("biodegradable") || lower.contains("organic") || lower.contains("food")) return "Biodegradable Waste";
        if (lower.contains("hazard")) return "Hazardous Waste";
        if (lower.contains("general") || lower.contains("garbage") || lower.contains("trash")) return "General Waste";
        if (lower.contains("electronic") || lower.contains("hardware") || lower.contains("electrical") || lower.contains("e-waste")) return "Electronic Waste";

        return category; // Return as-is if no match
    }

    /**
     * Normalize risk to match expected values
     */
    private String normalizeRisk(String risk) {
        if (risk == null || risk.trim().isEmpty() || risk.equalsIgnoreCase("unknown")) {
            return "Unknown";
        }

        String lower = risk.toLowerCase();

        if (lower.contains("high")) return "High Risk";
        if (lower.contains("moderate") || lower.contains("medium")) return "Moderate Risk";
        if (lower.contains("low") || lower.contains("minimal")) return "Low Risk";

        return risk; // Return as-is if no match
    }

    /**
     * Callback interface for Gemini responses
     */
    public interface GeminiCallback {
        void onSuccess(String response);
        void onError(String error);
    }

    /**
     * Result class for waste analysis
     */
    public static class WasteAnalysisResult {
        public String category;
        public String risk;
        public String description;
    }
}