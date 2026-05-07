package com.example.cleanpathai;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import android.content.Context;

import com.example.cleanpathai.ChatMessageDao;
import com.example.cleanpathai.ChatMessageEntity;

@Database(entities = {ChatMessageEntity.class}, version = 1)
public abstract class ChatDatabase extends RoomDatabase {

    public abstract ChatMessageDao chatMessageDao();

    private static ChatDatabase INSTANCE;

    public static synchronized ChatDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            INSTANCE = Room.databaseBuilder(context.getApplicationContext(),
                            ChatDatabase.class, "chat_db")
                    .fallbackToDestructiveMigration()
                    .build();
        }
        return INSTANCE;
    }
}