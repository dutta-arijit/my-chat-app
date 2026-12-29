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
    private static final int DB_VERSION = 3;
    private static final int[] AVATAR_COLORS = {
            0xFF008069, 0xFF2B5278, 0xFF6C4AB6, 0xFFB85C38, 0xFF3E6D9C
    };

    public static class ChatItem {
        public long id;
        public String name;
        public int avatarColor;
        public String lastMessage;
        public String lastTime;
        public boolean isPinned;
        public int unreadCount;
        public boolean isOnline;
        public boolean lastIsSent;
    }

    public static class MessageItem {
        public long id;
        public long chatId;
        public String text;
        public boolean isSent;
        public String timeText;
        public String replyToSender;
        public String replyToText;
        public String dateLabel;
    }

    public ChatDbHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE chats (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, avatar_color INTEGER NOT NULL, last_message TEXT, last_time TEXT, updated_at INTEGER, is_pinned INTEGER DEFAULT 0, unread_count INTEGER DEFAULT 0, is_online INTEGER DEFAULT 0, last_is_sent INTEGER DEFAULT 0)");
        db.execSQL("CREATE TABLE messages (id INTEGER PRIMARY KEY AUTOINCREMENT, chat_id INTEGER NOT NULL, text TEXT NOT NULL, is_sent INTEGER NOT NULL, time_text TEXT NOT NULL, reply_to_sender TEXT, reply_to_text TEXT, date_label TEXT DEFAULT 'Today')");

        String now = formatTime();
        long t = System.currentTimeMillis();

        long id1 = seedChat(db, "Saved Messages", 0xFF2B5278, "Personal notes ekhane save thakbe.", now, t, 1, 0, 0, 1);
        seedMsg(db, id1, "Personal notes ekhane save thakbe.", 1, now, "Today");

        long id2 = seedChat(db, "Demo Chat", 0xFF008069, "Swipe right kore reply test kore dekho!", now, t - 1000, 0, 2, 1, 0);
        seedMsg(db, id2, "Hey! Nuton minimal UI kemon lagche?", 0, now, "Today");
        seedMsg(db, id2, "Swipe right kore reply test kore dekho!", 0, now, "Today");
    }

    private long seedChat(SQLiteDatabase db, String name, int color, String lastMsg, String time, long updated, int pinned, int unread, int online, int lastSent) {
        ContentValues cv = new ContentValues();
        cv.put("name", name);
        cv.put("avatar_color", color);
        cv.put("last_message", lastMsg);
        cv.put("last_time", time);
        cv.put("updated_at", updated);
        cv.put("is_pinned", pinned);
        cv.put("unread_count", unread);
        cv.put("is_online", online);
        cv.put("last_is_sent", lastSent);
        return db.insert("chats", null, cv);
    }

    private void seedMsg(SQLiteDatabase db, long chatId, String text, int isSent, String time, String date) {
        ContentValues m = new ContentValues();
        m.put("chat_id", chatId);
        m.put("text", text);
        m.put("is_sent", isSent);
        m.put("time_text", time);
        m.put("date_label", date);
        db.insert("messages", null, m);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE messages ADD COLUMN reply_to_sender TEXT");
            db.execSQL("ALTER TABLE messages ADD COLUMN reply_to_text TEXT");
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE chats ADD COLUMN is_pinned INTEGER DEFAULT 0");
            db.execSQL("ALTER TABLE chats ADD COLUMN unread_count INTEGER DEFAULT 0");
            db.execSQL("ALTER TABLE chats ADD COLUMN is_online INTEGER DEFAULT 0");
            db.execSQL("ALTER TABLE chats ADD COLUMN last_is_sent INTEGER DEFAULT 0");
            db.execSQL("ALTER TABLE messages ADD COLUMN date_label TEXT DEFAULT 'Today'");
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

    public List<ChatItem> searchChats(String query, String filter) {
        List<ChatItem> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        StringBuilder sql = new StringBuilder("SELECT id, name, avatar_color, last_message, last_time, is_pinned, unread_count, is_online, last_is_sent FROM chats WHERE 1=1");
        List<String> args = new ArrayList<>();
        if ("unread".equals(filter)) sql.append(" AND unread_count > 0");
        else if ("pinned".equals(filter)) sql.append(" AND is_pinned = 1");
        if (query != null && !query.trim().isEmpty()) {
            String like = "%" + query.trim() + "%";
            sql.append(" AND (name LIKE ? OR last_message LIKE ?)");
            args.add(like);
            args.add(like);
        }
        sql.append(" ORDER BY is_pinned DESC, updated_at DESC");
        Cursor c = db.rawQuery(sql.toString(), args.toArray(new String[0]));
        while (c.moveToNext()) {
            ChatItem item = new ChatItem();
            item.id = c.getLong(0);
            item.name = c.getString(1);
            item.avatarColor = c.getInt(2);
            item.lastMessage = c.getString(3);
            item.lastTime = c.getString(4);
            item.isPinned = c.getInt(5) == 1;
            item.unreadCount = c.getInt(6);
            item.isOnline = c.getInt(7) == 1;
            item.lastIsSent = c.getInt(8) == 1;
            list.add(item);
        }
        c.close();
        return list;
    }

    public ChatItem createChat(String name) {
        SQLiteDatabase db = getWritableDatabase();
        int color = AVATAR_COLORS[Math.abs(name.hashCode()) % AVATAR_COLORS.length];
        String now = formatTime();
        long id = seedChat(db, name, color, "Tap to start chatting", now, System.currentTimeMillis(), 0, 0, 1, 0);
        ChatItem item = new ChatItem();
        item.id = id;
        item.name = name;
        item.avatarColor = color;
        item.lastMessage = "Tap to start chatting";
        item.lastTime = now;
        item.isOnline = true;
        return item;
    }

    public void setPinned(long chatId, boolean pinned) {
        ContentValues cv = new ContentValues();
        cv.put("is_pinned", pinned ? 1 : 0);
        getWritableDatabase().update("chats", cv, "id = ?", new String[]{String.valueOf(chatId)});
    }

    public void setUnreadCount(long chatId, int count) {
        ContentValues cv = new ContentValues();
        cv.put("unread_count", count);
        getWritableDatabase().update("chats", cv, "id = ?", new String[]{String.valueOf(chatId)});
    }

    public void clearChatMessages(long chatId) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("messages", "chat_id = ?", new String[]{String.valueOf(chatId)});
        ContentValues cv = new ContentValues();
        cv.put("last_message", "No messages yet");
        cv.put("last_time", "");
        cv.put("last_is_sent", 0);
        db.update("chats", cv, "id = ?", new String[]{String.valueOf(chatId)});
    }

    public void deleteChat(long chatId) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("messages", "chat_id = ?", new String[]{String.valueOf(chatId)});
        db.delete("chats", "id = ?", new String[]{String.valueOf(chatId)});
    }

    public List<MessageItem> getMessages(long chatId) {
        List<MessageItem> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT id, chat_id, text, is_sent, time_text, reply_to_sender, reply_to_text, date_label FROM messages WHERE chat_id = ? ORDER BY id ASC", new String[]{String.valueOf(chatId)});
        while (c.moveToNext()) {
            MessageItem m = new MessageItem();
            m.id = c.getLong(0);
            m.chatId = c.getLong(1);
            m.text = c.getString(2);
            m.isSent = c.getInt(3) == 1;
            m.timeText = c.getString(4);
            m.replyToSender = c.getString(5);
            m.replyToText = c.getString(6);
            m.dateLabel = c.getString(7) != null ? c.getString(7) : "Today";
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
        m.put("date_label", "Today");
        long id = db.insert("messages", null, m);

        ContentValues upd = new ContentValues();
        upd.put("last_message", text);
        upd.put("last_time", now);
        upd.put("updated_at", System.currentTimeMillis());
        upd.put("last_is_sent", isSent ? 1 : 0);
        db.update("chats", upd, "id = ?", new String[]{String.valueOf(chatId)});

        MessageItem item = new MessageItem();
        item.id = id;
        item.chatId = chatId;
        item.text = text;
        item.isSent = isSent;
        item.timeText = now;
        item.replyToSender = replySender;
        item.replyToText = replyText;
        item.dateLabel = "Today";
        return item;
    }

    public void deleteMessage(long messageId, long chatId) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("messages", "id = ?", new String[]{String.valueOf(messageId)});
        Cursor c = db.rawQuery("SELECT text, time_text, is_sent FROM messages WHERE chat_id = ? ORDER BY id DESC LIMIT 1", new String[]{String.valueOf(chatId)});
        ContentValues upd = new ContentValues();
        if (c.moveToFirst()) {
            upd.put("last_message", c.getString(0));
            upd.put("last_time", c.getString(1));
            upd.put("last_is_sent", c.getInt(2));
        } else {
            upd.put("last_message", "No messages yet");
            upd.put("last_time", "");
            upd.put("last_is_sent", 0);
        }
        c.close();
        db.update("chats", upd, "id = ?", new String[]{String.valueOf(chatId)});
    }
}
