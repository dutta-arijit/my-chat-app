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
    private static final int DB_VERSION = 5;
    public static final int[] AVATAR_COLORS = {
            0xFF00896E, 0xFF2B5278, 0xFF6C4AB6, 0xFFB85C38, 0xFF3E6D9C
    };

    public static class ChatItem {
        public long id;
        public String name, lastMessage, lastTime;
        public int avatarColor, unreadCount;
        public boolean isPinned, isOnline, lastIsSent, isMuted, isGroup, isArchived;
    }

    public static class MessageItem {
        public long id, chatId;
        public String text, timeText, senderName, replyToSender, replyToText, dateLabel, reaction, msgType;
        public boolean isSent, isEdited;
    }

    public ChatDbHelper(Context context) { super(context, DB_NAME, null, DB_VERSION); }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE chats (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, avatar_color INTEGER NOT NULL, last_message TEXT, last_time TEXT, updated_at INTEGER, is_pinned INTEGER DEFAULT 0, unread_count INTEGER DEFAULT 0, is_online INTEGER DEFAULT 0, last_is_sent INTEGER DEFAULT 0, is_muted INTEGER DEFAULT 0, is_group INTEGER DEFAULT 0, is_archived INTEGER DEFAULT 0)");
        db.execSQL("CREATE TABLE messages (id INTEGER PRIMARY KEY AUTOINCREMENT, chat_id INTEGER NOT NULL, text TEXT NOT NULL, is_sent INTEGER NOT NULL, time_text TEXT NOT NULL, sender_name TEXT, reply_to_sender TEXT, reply_to_text TEXT, date_label TEXT DEFAULT 'Today', reaction TEXT, is_edited INTEGER DEFAULT 0, msg_type TEXT DEFAULT 'text')");

        String now = formatTime();
        long t = System.currentTimeMillis();

        long id1 = seedChat(db, "Saved Messages", 0xFF2B5278, "Personal notes and saved messages", now, t, 1, 0, 0, 1, 0, 0);
        seedMsg(db, id1, "Personal notes and saved messages", 1, "You", null, null, now, null, "text");

        long id2 = seedChat(db, "Puja", 0xFF00896E, "Nuton UI-ta darun hoyeche!", now, t - 1000, 0, 1, 1, 0, 0, 0);
        seedMsg(db, id2, "Hey! App-er update-ta dekhle?", 1, "You", null, null, now, null, "text");
        seedMsg(db, id2, "Nuton UI-ta darun hoyeche!", 0, "Puja", null, null, now, "❤️", "text");

        long id3 = seedChat(db, "Weekend Group", 0xFF6C4AB6, "Ananya: Done! Ami 8pm-e pouche jabo.", now, t - 2000, 0, 2, 1, 0, 0, 1);
        seedMsg(db, id3, "Aajke 8pm-e coffee plan fixed to?", 0, "Rohan", null, null, now, null, "text");
        seedMsg(db, id3, "Location-ta group-e pathiye dichhi.", 0, "Rohan", null, null, now, null, "text");
        seedMsg(db, id3, "Ha ekdom! Ami ready achi.", 1, "You", "Rohan", "Aajke 8pm-e coffee plan fixed to?", now, "👍", "text");
        seedMsg(db, id3, "Done! Ami 8pm-e pouche jabo.", 0, "Ananya", null, null, now, null, "text");
    }

    private long seedChat(SQLiteDatabase db, String name, int color, String lastMsg, String time, long updated, int pinned, int unread, int online, int lastSent, int muted, int group) {
        ContentValues cv = new ContentValues();
        cv.put("name", name); cv.put("avatar_color", color); cv.put("last_message", lastMsg);
        cv.put("last_time", time); cv.put("updated_at", updated); cv.put("is_pinned", pinned);
        cv.put("unread_count", unread); cv.put("is_online", online); cv.put("last_is_sent", lastSent);
        cv.put("is_muted", muted); cv.put("is_group", group); cv.put("is_archived", 0);
        return db.insert("chats", null, cv);
    }

    private void seedMsg(SQLiteDatabase db, long chatId, String text, int isSent, String sender, String rSender, String rText, String time, String react, String type) {
        ContentValues m = new ContentValues();
        m.put("chat_id", chatId); m.put("text", text); m.put("is_sent", isSent);
        m.put("sender_name", sender); m.put("reply_to_sender", rSender); m.put("reply_to_text", rText);
        m.put("time_text", time); m.put("date_label", "Today"); m.put("reaction", react); m.put("msg_type", type);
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
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE chats ADD COLUMN is_muted INTEGER DEFAULT 0");
            db.execSQL("ALTER TABLE chats ADD COLUMN is_group INTEGER DEFAULT 0");
            db.execSQL("ALTER TABLE messages ADD COLUMN reaction TEXT");
            db.execSQL("ALTER TABLE messages ADD COLUMN is_edited INTEGER DEFAULT 0");
            db.execSQL("ALTER TABLE messages ADD COLUMN msg_type TEXT DEFAULT 'text'");
        }
        if (oldVersion < 5) {
            db.execSQL("ALTER TABLE chats ADD COLUMN is_archived INTEGER DEFAULT 0");
            db.execSQL("ALTER TABLE messages ADD COLUMN sender_name TEXT");
        }
    }

    public static String formatTime() { return new SimpleDateFormat("hh:mm a", Locale.getDefault()).format(new Date()); }

    public static String getInitials(String name) {
        if (name == null || name.trim().isEmpty()) return "?";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, 1).toUpperCase(Locale.getDefault());
        return (parts[0].substring(0, 1) + parts[1].substring(0, 1)).toUpperCase(Locale.getDefault());
    }

    public static int colorForName(String name) {
        if (name == null) return AVATAR_COLORS[0];
        return AVATAR_COLORS[Math.abs(name.hashCode()) % AVATAR_COLORS.length];
    }

    public List<ChatItem> searchChats(String query, String filter) {
        List<ChatItem> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT id, name, avatar_color, last_message, last_time, is_pinned, unread_count, is_online, last_is_sent, is_muted, is_group, is_archived FROM chats WHERE ");
        List<String> args = new ArrayList<>();
        if ("archived".equals(filter)) sql.append("is_archived = 1");
        else {
            sql.append("is_archived = 0");
            if ("unread".equals(filter)) sql.append(" AND unread_count > 0");
            else if ("personal".equals(filter)) sql.append(" AND is_group = 0");
            else if ("groups".equals(filter)) sql.append(" AND is_group = 1");
        }
        if (query != null && !query.trim().isEmpty()) {
            String like = "%" + query.trim() + "%";
            sql.append(" AND (name LIKE ? OR last_message LIKE ?)");
            args.add(like); args.add(like);
        }
        sql.append(" ORDER BY is_pinned DESC, updated_at DESC");
        Cursor c = getReadableDatabase().rawQuery(sql.toString(), args.toArray(new String[0]));
        while (c.moveToNext()) {
            ChatItem item = new ChatItem();
            item.id = c.getLong(0); item.name = c.getString(1); item.avatarColor = c.getInt(2);
            item.lastMessage = c.getString(3); item.lastTime = c.getString(4); item.isPinned = c.getInt(5) == 1;
            item.unreadCount = c.getInt(6); item.isOnline = c.getInt(7) == 1; item.lastIsSent = c.getInt(8) == 1;
            item.isMuted = c.getInt(9) == 1; item.isGroup = c.getInt(10) == 1; item.isArchived = c.getInt(11) == 1;
            list.add(item);
        }
        c.close();
        return list;
    }

    public ChatItem createChat(String name, boolean isGroup, int color) {
        String now = formatTime();
        long id = seedChat(getWritableDatabase(), name, color, "Tap to start chatting", now, System.currentTimeMillis(), 0, 0, 1, 0, 0, isGroup ? 1 : 0);
        ChatItem item = new ChatItem();
        item.id = id; item.name = name; item.avatarColor = color;
        item.lastMessage = "Tap to start chatting"; item.lastTime = now;
        item.isOnline = true; item.isGroup = isGroup;
        return item;
    }

    public void setPinned(long id, boolean v) { updateFlag(id, "is_pinned", v ? 1 : 0); }
    public void setMuted(long id, boolean v) { updateFlag(id, "is_muted", v ? 1 : 0); }
    public void setArchived(long id, boolean v) { updateFlag(id, "is_archived", v ? 1 : 0); }
    public void setUnreadCount(long id, int v) { updateFlag(id, "unread_count", v); }

    private void updateFlag(long id, String col, int val) {
        ContentValues cv = new ContentValues(); cv.put(col, val);
        getWritableDatabase().update("chats", cv, "id = ?", new String[]{String.valueOf(id)});
    }

    public void clearChatMessages(long chatId) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("messages", "chat_id = ?", new String[]{String.valueOf(chatId)});
        ContentValues cv = new ContentValues();
        cv.put("last_message", "No messages yet"); cv.put("last_time", ""); cv.put("last_is_sent", 0);
        db.update("chats", cv, "id = ?", new String[]{String.valueOf(chatId)});
    }

    public void deleteChat(long chatId) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("messages", "chat_id = ?", new String[]{String.valueOf(chatId)});
        db.delete("chats", "id = ?", new String[]{String.valueOf(chatId)});
    }

    public List<MessageItem> getMessages(long chatId) {
        List<MessageItem> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT id, chat_id, text, is_sent, time_text, sender_name, reply_to_sender, reply_to_text, date_label, reaction, is_edited, msg_type FROM messages WHERE chat_id = ? ORDER BY id ASC", new String[]{String.valueOf(chatId)});
        while (c.moveToNext()) {
            MessageItem m = new MessageItem();
            m.id = c.getLong(0); m.chatId = c.getLong(1); m.text = c.getString(2);
            m.isSent = c.getInt(3) == 1; m.timeText = c.getString(4); m.senderName = c.getString(5);
            m.replyToSender = c.getString(6); m.replyToText = c.getString(7);
            m.dateLabel = c.getString(8) != null ? c.getString(8) : "Today";
            m.reaction = c.getString(9); m.isEdited = c.getInt(10) == 1; m.msgType = c.getString(11);
            list.add(m);
        }
        c.close();
        return list;
    }

    public List<MessageItem> getMediaMessages(long chatId) {
        List<MessageItem> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT id, text, time_text, msg_type FROM messages WHERE chat_id = ? AND msg_type != 'text' ORDER BY id DESC", new String[]{String.valueOf(chatId)});
        while (c.moveToNext()) {
            MessageItem m = new MessageItem();
            m.id = c.getLong(0); m.text = c.getString(1); m.timeText = c.getString(2); m.msgType = c.getString(3);
            list.add(m);
        }
        c.close();
        return list;
    }

    public MessageItem insertMessage(long chatId, String text, boolean isSent, String senderName, String replySender, String replyText, String msgType) {
        SQLiteDatabase db = getWritableDatabase();
        String now = formatTime();
        ContentValues m = new ContentValues();
        m.put("chat_id", chatId); m.put("text", text); m.put("is_sent", isSent ? 1 : 0);
        m.put("time_text", now); m.put("sender_name", senderName); m.put("reply_to_sender", replySender);
        m.put("reply_to_text", replyText); m.put("date_label", "Today"); m.put("msg_type", msgType != null ? msgType : "text");
        long id = db.insert("messages", null, m);

        ContentValues upd = new ContentValues();
        upd.put("last_message", text); upd.put("last_time", now);
        upd.put("updated_at", System.currentTimeMillis()); upd.put("last_is_sent", isSent ? 1 : 0);
        db.update("chats", upd, "id = ?", new String[]{String.valueOf(chatId)});

        MessageItem item = new MessageItem();
        item.id = id; item.chatId = chatId; item.text = text; item.isSent = isSent; item.senderName = senderName;
        item.timeText = now; item.replyToSender = replySender; item.replyToText = replyText;
        item.dateLabel = "Today"; item.msgType = msgType;
        return item;
    }

    public void editMessage(long msgId, long chatId, String newText) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues m = new ContentValues();
        m.put("text", newText); m.put("is_edited", 1);
        db.update("messages", m, "id = ?", new String[]{String.valueOf(msgId)});
        syncLastMessage(db, chatId);
    }

    public void setReaction(long msgId, String emoji) {
        ContentValues m = new ContentValues(); m.put("reaction", emoji);
        getWritableDatabase().update("messages", m, "id = ?", new String[]{String.valueOf(msgId)});
    }

    public void deleteMessage(long messageId, long chatId) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("messages", "id = ?", new String[]{String.valueOf(messageId)});
        syncLastMessage(db, chatId);
    }

    private void syncLastMessage(SQLiteDatabase db, long chatId) {
        Cursor c = db.rawQuery("SELECT text, time_text, is_sent FROM messages WHERE chat_id = ? ORDER BY id DESC LIMIT 1", new String[]{String.valueOf(chatId)});
        ContentValues upd = new ContentValues();
        if (c.moveToFirst()) {
            upd.put("last_message", c.getString(0)); upd.put("last_time", c.getString(1)); upd.put("last_is_sent", c.getInt(2));
        } else {
            upd.put("last_message", "No messages yet"); upd.put("last_time", ""); upd.put("last_is_sent", 0);
        }
        c.close();
        db.update("chats", upd, "id = ?", new String[]{String.valueOf(chatId)});
    }
}
