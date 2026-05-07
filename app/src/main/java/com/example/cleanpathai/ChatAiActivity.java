package com.example.cleanpathai;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import android.Manifest;
import android.content.pm.PackageManager;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Toast;

import com.google.android.material.navigation.NavigationView;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ChatAiActivity extends AppCompatActivity implements ChatAdapter.VoiceMessageListener {

    private static final int PERMISSION_REQUEST_CODE = 1001;

    NavigationView navigationView;
    RecyclerView chatRecycler;
    EditText messageInput;
    ImageButton btnSend;
    ImageButton btnVoice;

    List<ChatMessage> messageList;
    ChatAdapter chatAdapter;

    // Replaced GeminiService with OpenRouterService
    OpenRouterService openRouterService;

    // Voice recording
    private MediaRecorder mediaRecorder;
    private String audioFilePath;
    private boolean isRecording = false;
    private long recordingStartTime;
    private Handler recordingHandler = new Handler(Looper.getMainLooper());
    private Runnable recordingRunnable;

    // Voice playback
    private MediaPlayer mediaPlayer;
    private int currentPlayingPosition = -1;
    private Handler playbackHandler = new Handler(Looper.getMainLooper());
    private Map<Integer, Integer> playbackPositions = new HashMap<>();
    private Map<Integer, Integer> playbackDurations = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.chat_activity);

        DrawerLayout drawerLayout = findViewById(R.id.drawerLayout);
        ImageButton btnMenu = findViewById(R.id.btnMenu);

        navigationView = findViewById(R.id.navigationView);
        chatRecycler = findViewById(R.id.chatRecycler);
        messageInput = findViewById(R.id.messageInput);
        btnSend = findViewById(R.id.btnSend);
        btnVoice = findViewById(R.id.btnVoice);

        messageList = new ArrayList<>();
        chatAdapter = new ChatAdapter(this, messageList);
        chatAdapter.setVoiceMessageListener(this);

        chatRecycler.setLayoutManager(new LinearLayoutManager(this));
        chatRecycler.setAdapter(chatAdapter);

        // Initialize OpenRouterService (replaces GeminiService)
        openRouterService = new OpenRouterService(this);

        // Add welcome message
        messageList.add(new ChatMessage(
                "Hello! I'm your CleanPath AI assistant. I can help you with waste management questions, recycling tips, and environmental information. How can I assist you today?",
                false
        ));
        chatAdapter.notifyDataSetChanged();
        chatRecycler.scrollToPosition(0);

        btnSend.setOnClickListener(v -> sendMessage());
        setupVoiceButton();

        btnMenu.setOnClickListener(v ->
                drawerLayout.openDrawer(GravityCompat.START)
        );

        navigationView.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_new_chat) {
                Toast.makeText(this, "New Chat clicked", Toast.LENGTH_SHORT).show();
                createNewChat();
            } else if (id == R.id.nav_history) {
                Toast.makeText(this, "History clicked", Toast.LENGTH_SHORT).show();
                openHistory();
            }
            drawerLayout.closeDrawer(GravityCompat.START);
            return true;
        });
    }

    private void createNewChat() {
        messageList.clear();
        messageList.add(new ChatMessage(
                "Hello! I'm your CleanPath AI assistant. How can I assist you today?",
                false
        ));
        chatAdapter.notifyDataSetChanged();
        messageInput.setText("");
        Toast.makeText(this, "Started a new chat", Toast.LENGTH_SHORT).show();
    }

    private void loadChatHistory() {
        new Thread(() -> {
            List<ChatMessageEntity> entities =
                    ChatDatabase.getInstance(this).chatMessageDao().getAllMessages();
            runOnUiThread(() -> {
                for (ChatMessageEntity e : entities) {
                    if (e.isVoice) {
                        messageList.add(new ChatMessage(e.audioPath, e.duration, true));
                    } else {
                        messageList.add(new ChatMessage(e.content, e.isUser));
                    }
                }
                chatAdapter.notifyDataSetChanged();
                chatRecycler.scrollToPosition(messageList.size());
            });
        }).start();
    }

    private void openHistory() {
        loadChatHistory();
        Toast.makeText(this, "Opening chat history...", Toast.LENGTH_SHORT).show();
    }

    // ─── Voice recording ──────────────────────────────────────────────────────

    private void setupVoiceButton() {
        btnVoice.setOnTouchListener((v, event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    startRecording();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    stopRecording();
                    return true;
            }
            return false;
        });
    }

    private void startRecording() {
        if (checkPermission()) {
            try {
                File audioDir = new File(getFilesDir(), "voice_messages");
                if (!audioDir.exists()) audioDir.mkdirs();
                audioFilePath = new File(audioDir,
                        "voice_" + System.currentTimeMillis() + ".3gp").getAbsolutePath();

                mediaRecorder = new MediaRecorder();
                mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
                mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP);
                mediaRecorder.setOutputFile(audioFilePath);
                mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB);
                mediaRecorder.prepare();
                mediaRecorder.start();

                isRecording = true;
                recordingStartTime = System.currentTimeMillis();

                btnVoice.clearColorFilter();
                btnVoice.setColorFilter(0xFFE74C3C);
                btnVoice.setImageResource(R.drawable.ic_mic_recording);

                startRecordingTimer();
            } catch (IOException e) {
                Toast.makeText(this, "Failed to start recording: " + e.getMessage(),
                        Toast.LENGTH_SHORT).show();
                releaseRecorder();
            }
        } else {
            requestPermission();
        }
    }

    private void stopRecording() {
        if (isRecording && mediaRecorder != null) {
            try {
                mediaRecorder.stop();
                long duration = (System.currentTimeMillis() - recordingStartTime) / 1000;
                int durationSeconds = (int) duration;

                btnVoice.clearColorFilter();
                btnVoice.setColorFilter(0xFF1ABC9C);
                btnVoice.setImageResource(R.drawable.ic_mic);
                stopRecordingTimer();

                if (durationSeconds > 0 && audioFilePath != null) {
                    ChatMessage voiceMsg = new ChatMessage(audioFilePath, durationSeconds, true);
                    messageList.add(voiceMsg);
                    chatAdapter.notifyDataSetChanged();
                    chatRecycler.smoothScrollToPosition(messageList.size());

                    playbackDurations.put(messageList.size() - 1, durationSeconds * 1000);
                    sendVoiceMessageToAI(audioFilePath, durationSeconds);
                } else {
                    Toast.makeText(this, "Recording too short", Toast.LENGTH_SHORT).show();
                }
            } catch (RuntimeException e) {
                Toast.makeText(this, "Recording failed: " + e.getMessage(),
                        Toast.LENGTH_SHORT).show();
            } finally {
                releaseRecorder();
            }
        }
    }

    private void startRecordingTimer() {
        recordingRunnable = new Runnable() {
            @Override
            public void run() {
                if (isRecording) recordingHandler.postDelayed(this, 1000);
            }
        };
        recordingHandler.post(recordingRunnable);
    }

    private void stopRecordingTimer() {
        if (recordingRunnable != null) recordingHandler.removeCallbacks(recordingRunnable);
    }

    private void releaseRecorder() {
        if (mediaRecorder != null) {
            try { mediaRecorder.release(); } catch (Exception ignored) {}
            mediaRecorder = null;
        }
        isRecording = false;
    }

    // ─── AI messaging ─────────────────────────────────────────────────────────

    /**
     * Sends a voice-acknowledgement prompt to OpenRouter and shows the reply.
     */
    private void sendVoiceMessageToAI(String audioPath, int duration) {
        btnSend.setEnabled(false);

        ChatMessage typingMsg = new ChatMessage("Processing your voice message...", false);
        messageList.add(typingMsg);
        int typingIndex = messageList.size() - 1;
        chatAdapter.notifyDataSetChanged();
        chatRecycler.smoothScrollToPosition(messageList.size());

        saveMessageToDB("Voice Message", true, true, audioFilePath, duration);

        // Use OpenRouterService instead of GeminiService
        openRouterService.sendMessage(
                "The user sent a voice message. Please acknowledge it and ask them to " +
                        "describe what they said or send it as text.",
                new OpenRouterService.OpenRouterCallback() {
                    @Override
                    public void onSuccess(String response) {
                        runOnUiThread(() -> {
                            messageList.remove(typingIndex);
                            messageList.add(new ChatMessage(response, false));
                            chatAdapter.notifyDataSetChanged();
                            chatRecycler.smoothScrollToPosition(messageList.size());
                            btnSend.setEnabled(true);
                            saveMessageToDB(response, false, false, null, 0);
                        });
                    }

                    @Override
                    public void onError(String error) {
                        runOnUiThread(() -> {
                            messageList.remove(typingIndex);
                            messageList.add(new ChatMessage(
                                    "I received your voice message! Could you please type " +
                                            "what you said so I can help you better?", false));
                            chatAdapter.notifyDataSetChanged();
                            chatRecycler.smoothScrollToPosition(messageList.size());
                            btnSend.setEnabled(true);
                        });
                    }
                });
    }

    /**
     * Sends the typed user message to OpenRouter and displays the reply.
     */
    private void sendMessage() {
        String msg = messageInput.getText().toString().trim();
        if (msg.isEmpty()) {
            Toast.makeText(this, "Please enter a message", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!btnSend.isEnabled()) return;

        messageList.add(new ChatMessage(msg, true));
        chatAdapter.notifyDataSetChanged();
        chatRecycler.smoothScrollToPosition(messageList.size());

        messageInput.setText("");
        btnSend.setEnabled(false);

        // Typing indicator
        ChatMessage typingMsg = new ChatMessage("Thinking...", false);
        messageList.add(typingMsg);
        int typingIndex = messageList.size() - 1;
        chatAdapter.notifyDataSetChanged();
        chatRecycler.smoothScrollToPosition(messageList.size());

        saveMessageToDB(msg, true, false, null, 0);

        // Use OpenRouterService instead of GeminiService
        openRouterService.sendMessage(msg, new OpenRouterService.OpenRouterCallback() {
            @Override
            public void onSuccess(String response) {
                runOnUiThread(() -> {
                    messageList.remove(typingIndex);
                    messageList.add(new ChatMessage(response, false));
                    chatAdapter.notifyDataSetChanged();
                    chatRecycler.smoothScrollToPosition(messageList.size());
                    btnSend.setEnabled(true);
                    saveMessageToDB(response, false, false, null, 0);
                });
            }

            @Override
            public void onError(String error) {
                runOnUiThread(() -> {
                    messageList.remove(typingIndex);
                    boolean rateLimit = error.contains("Too many requests")
                            || error.contains("429")
                            || error.contains("Rate limit");
                    String userMessage = rateLimit
                            ? "I'm receiving too many requests right now. Please wait a " +
                            "few seconds before sending another message. Thank you for your patience!"
                            : "Sorry, I encountered an error: " + error;
                    messageList.add(new ChatMessage(userMessage, false));
                    chatAdapter.notifyDataSetChanged();
                    chatRecycler.smoothScrollToPosition(messageList.size());
                    btnSend.setEnabled(true);
                    if (!rateLimit) {
                        Toast.makeText(ChatAiActivity.this, error, Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    // ─── DB persistence ───────────────────────────────────────────────────────

    private void saveMessageToDB(String content, boolean isUser, boolean isVoice,
                                 String audioPath, int duration) {
        ChatMessageEntity entity = new ChatMessageEntity();
        entity.content = content;
        entity.isUser = isUser;
        entity.isVoice = isVoice;
        entity.audioPath = audioPath;
        entity.duration = duration;
        entity.timestamp = System.currentTimeMillis();
        new Thread(() ->
                ChatDatabase.getInstance(this).chatMessageDao().insert(entity)).start();
    }

    // ─── Permissions ──────────────────────────────────────────────────────────

    private boolean checkPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestPermission() {
        ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.RECORD_AUDIO}, PERMISSION_REQUEST_CODE);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Microphone permission granted", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this,
                        "Microphone permission is required for voice messages",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    // ─── VoiceMessageListener ─────────────────────────────────────────────────

    @Override
    public void onPlayPauseClick(String audioPath, int position) {
        if (currentPlayingPosition == position
                && mediaPlayer != null && mediaPlayer.isPlaying()) {
            pausePlayback();
        } else {
            if (currentPlayingPosition != -1) stopPlayback();
            startPlayback(audioPath, position);
        }
    }

    @Override
    public boolean isPlaying(int position) {
        return currentPlayingPosition == position
                && mediaPlayer != null && mediaPlayer.isPlaying();
    }

    @Override
    public int getCurrentPosition(int position) {
        if (currentPlayingPosition == position && mediaPlayer != null) {
            return mediaPlayer.getCurrentPosition();
        }
        return playbackPositions.getOrDefault(position, 0);
    }

    @Override
    public int getDuration(int position) {
        if (currentPlayingPosition == position && mediaPlayer != null) {
            return mediaPlayer.getDuration();
        }
        return playbackDurations.getOrDefault(position, 0);
    }

    private void startPlayback(String audioPath, int position) {
        try {
            if (mediaPlayer != null) mediaPlayer.release();

            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(audioPath);
            mediaPlayer.prepare();
            mediaPlayer.start();

            currentPlayingPosition = position;
            playbackPositions.put(position, 0);
            playbackDurations.put(position, mediaPlayer.getDuration());

            updatePlaybackProgress(position);

            mediaPlayer.setOnCompletionListener(mp -> {
                stopPlayback();
                chatAdapter.notifyItemChanged(position);
            });

            chatAdapter.notifyItemChanged(position);
        } catch (IOException e) {
            Toast.makeText(this, "Failed to play audio: " + e.getMessage(),
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void pausePlayback() {
        if (mediaPlayer != null && mediaPlayer.isPlaying()) {
            mediaPlayer.pause();
            chatAdapter.notifyItemChanged(currentPlayingPosition);
        }
    }

    private void stopPlayback() {
        if (mediaPlayer != null) {
            if (mediaPlayer.isPlaying()) mediaPlayer.stop();
            mediaPlayer.release();
            mediaPlayer = null;
        }
        if (currentPlayingPosition != -1) {
            int pos = currentPlayingPosition;
            currentPlayingPosition = -1;
            chatAdapter.notifyItemChanged(pos);
        }
    }

    private void updatePlaybackProgress(int position) {
        if (currentPlayingPosition == position
                && mediaPlayer != null && mediaPlayer.isPlaying()) {
            playbackPositions.put(position, mediaPlayer.getCurrentPosition());
            chatAdapter.notifyItemChanged(position);
            playbackHandler.postDelayed(() -> updatePlaybackProgress(position), 100);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        releaseRecorder();
        stopPlayback();
    }
}