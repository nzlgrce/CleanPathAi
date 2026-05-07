package com.example.cleanpathai;

public class ChatMessage {

    private String message;
    private boolean isUser;
    private boolean isVoiceMessage;
    private String audioPath;
    private int duration; // in seconds

    public ChatMessage(String message, boolean isUser) {
        this.message = message;
        this.isUser = isUser;
        this.isVoiceMessage = false;
    }

    public ChatMessage(String audioPath, int duration, boolean isUser) {
        this.audioPath = audioPath;
        this.duration = duration;
        this.isUser = isUser;
        this.isVoiceMessage = true;
        this.message = "Voice message";
    }

    public String getMessage() {
        return message;
    }

    public boolean isUser() {
        return isUser;
    }

    public boolean isVoiceMessage() {
        return isVoiceMessage;
    }

    public String getAudioPath() {
        return audioPath;
    }

    public int getDuration() {
        return duration;
    }
}
