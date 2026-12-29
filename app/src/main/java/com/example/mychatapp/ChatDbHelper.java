package com.example.mychatapp;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ChatDbHelper extends SQLiteOpenHelper {
    private static final String DB_NAME = "mychat.db";
    private static final int DB_VERSION = 2;
    private static final int[] AVATAR_COLORS = {
            0xFF008069, 0xFF2B5278, 0xFF6C4AB6, 0xFFB85C38, 0xFF3E6D9C
    };

    public static class ChatItem {
        public long id;
        public String name;
        public int avatarColor;
        public String lastMessage;
        public String lastTime;
    }

    public static class MessageItem {
        public long id;
        public long chatId;
        public String text;
        public boolean isSent;
        public String timeText;
        public String replyToSender;
        public String replyToText;
    }

    public ChatDbHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE chats (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, avatar_color INTEGER NOT NULL, last_message TEXT, last_time TEXT, updated_at INTEGER)");
        db.execSQL("CREATE TABLE messages (id INTEGER PRIMARY KEY AUTOINCREMENT, chat_id INTEGER NOT NULL, text TEXT NOT NULL, is_sent INTEGER NOT NULL, time_text TEXT NOT NULL, reply_to_sender TEXT, reply_to_text TEXT)");

        String now = formatTime();
        long t = System.currentTimeMillis();

        ContentValues c1 = new ContentValues();
        c1.put("name", "Saved Messages");
        c1.put("avatar_color", 0xFF2B5278);
        c1.put("last_message", "Personal notes ekhane save thakbe.");
        c1.put("last_time", now);
        c1.put("updated_at", t);
        long id1 = db.insert("chats", null, c1);
        insertSeedMsg(db, id1, "Personal notes ekhane save thakbe.", 1, now);

        ContentValues c2 = new ContentValues();
        c2.put("name", "Demo Chat");
        c2.put("avatar_color", 0xFF008069);
        c2.put("last_message", "Swipe right kore reply test kore dekho!");
        c2.put("last_time", now);
        c2.put("updated_at", t - 1000);
        long id2 = db.insert("chats", null, c2);
        insertSeedMsg(db, id2, "Hey! Nuton minimal dark UI kemon lagche?", 0, now);
        insertSeedMsg(db, id2, "Swipe right kore reply test kore dekho!", 1, now);
    }

    private void insertSeedMsg(SQLiteDatabase db, long chatId, String text, int isSent, String time) {
        ContentValues m = new ContentValues();
        m.put("chat_id", chatId);
        m.put("text", text);
        m.put("is_sent", isSent);
        m.put("time_text", time);
        db.insert("messages", null, m);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE messages ADD COLUMN reply_to_sender TEXT");
            db.execSQL("ALTER TABLE messages ADD COLUMN reply_to_text TEXT");
        }
    }

    public static String formatTime() {
        return new SimpleDateFormat("hh:mm a", Locale.getDefault()).format(new Date());
    }

    public static String getInitials(String name) {
        if (name == null || name.trim().isEmpty()) return "?";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, 1).toUpperCase(Locale.getDefault());
        return (parts[0].substring(0, 1) + parts[1].substring(0, 1)).toUpperCase(Locale.getDefault());
    }

    public List<ChatItem> getAllChats() {
        return searchChats("");
    }

    public List<ChatItem> searchChats(String query) {
        List<ChatItem> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c;
        if (query == null || query.trim().isEmpty()) {
            c = db.rawQuery("SELECT id, name, avatar_color, last_message, last_time FROM chats ORDER BY updated_at DESC", null);
        } else {
            String like = "%" + query.trim() + "%";
            c = db.rawQuery("SELECT id, name, avatar_color, last_message, last_time FROM chats WHERE name LIKE ? OR last_message LIKE ? ORDER BY updated_at DESC", new String[]{like, like});
        }
        while (c.moveToNext()) {
            ChatItem item = new ChatItem();
            item.id = c.getLong(0);
            item.name = c.getString(1);
            item.avatarColor = c.getInt(2);
            item.lastMessage = c.getString(3);
            item.lastTime = c.getString(4);
            list.add(item);
        }
        c.close();
        return list;
    }

    public ChatItem createChat(String name) {
        SQLiteDatabase db = getWritableDatabase();
        int color = AVATAR_COLORS[Math.abs(name.hashCode()) % AVATAR_COLORS.length];
        String now = formatTime();
        ContentValues cv = new ContentValues();
        cv.put("name", name);
        cv.put("avatar_color", color);
        cv.put("last_message", "Tap to start chatting");
        cv.put("last_time", now);
        cv.put("updated_at", System.currentTimeMillis());
        long id = db.insert("chats", null, cv);

        ChatItem item = new ChatItem();
        item.id = id;
        item.name = name;
        item.avatarColor = color;
        item.lastMessage = "Tap to start chatting";
        item.lastTime = now;
        return item;
    }

    public void deleteChat(long chatId) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("messages", "chat_id = ?", new String[]{String.valueOf(chatId)});
        db.delete("chats", "id = ?", new String[]{String.valueOf(chatId)});
    }

    public List<MessageItem> getMessages(long chatId) {
        List<MessageItem> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT id, chat_id, text, is_sent, time_text, reply_to_sender, reply_to_text FROM messages WHERE chat_id = ? ORDER BY id ASC", new String[]{String.valueOf(chatId)});
        while (c.moveToNext()) {
            MessageItem m = new MessageItem();
            m.id = c.getLong(0);
            m.chatId = c.getLong(1);
            m.text = c.getString(2);
            m.isSent = c.getInt(3) == 1;
            m.timeText = c.getString(4);
            m.replyToSender = c.getString(5);
            m.replyToText = c.getString(6);
            list.add(m);
        }
        c.close();
        return list;
    }

    public MessageItem insertMessage(long chatId, String text, boolean isSent, String replySender, String replyText) {
        SQLiteDatabase db = getWritableDatabase();
        String now = formatTime();
        ContentValues m = new ContentValues();
        m.put("chat_id", chatId);
        m.put("text", text);
        m.put("is_sent", isSent ? 1 : 0);
        m.put("time_text", now);
        m.put("reply_to_sender", replySender);
        m.put("reply_to_text", replyText);
        long id = db.insert("messages", null, m);

        ContentValues upd = new ContentValues();
        upd.put("last_message", text);
        upd.put("last_time", now);
        upd.put("updated_at", System.currentTimeMillis());
        db.update("chats", upd, "id = ?", new String[]{String.valueOf(chatId)});

        MessageItem item = new MessageItem();
        item.id = id;
        item.chatId = chatId;
        item.text = text;
        item.isSent = isSent;
        item.timeText = now;
        item.replyToSender = replySender;
        item.replyToText = replyText;
        return item;
    }

    public void deleteMessage(long messageId, long chatId) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("messages", "id = ?", new String[]{String.valueOf(messageId)});
        Cursor c = db.rawQuery("SELECT text, time_text FROM messages WHERE chat_id = ? ORDER BY id DESC LIMIT 1", new String[]{String.valueOf(chatId)});
        ContentValues upd = new ContentValues();
        if (c.moveToFirst()) {
            upd.put("last_message", c.getString(0));
            upd.put("last_time", c.getString(1));
        } else {
            upd.put("last_message", "No messages yet");
            upd.put("last_time", "");
        }
        c.close();
        db.update("chats", upd, "id = ?", new String[]{String.valueOf(chatId)});
    }
}
