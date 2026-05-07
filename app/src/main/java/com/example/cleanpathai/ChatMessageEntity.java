package com.example.cleanpathai;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "chat_messages")
public class ChatMessageEntity {
    @PrimaryKey(autoGenerate = true)
    public int id;

    public String content;
    public boolean isUser;       // true if user message, false if AI
    public boolean isVoice;      // true if voice message
    public String audioPath;     // path for voice messages
    public int duration;         // duration in seconds for voice messages

    public long timestamp;       // for sorting messages
}