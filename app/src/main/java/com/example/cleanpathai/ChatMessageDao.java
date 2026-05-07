package com.example.cleanpathai;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.example.cleanpathai.ChatMessageEntity;

import java.util.List;

@Dao
public interface ChatMessageDao {

    @Insert
    void insert(ChatMessageEntity message);

    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    List<ChatMessageEntity> getAllMessages();

    @Query("DELETE FROM chat_messages")
    void deleteAll();
}