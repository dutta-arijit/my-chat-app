package com.example.mychatapp;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ChatDbHelper extends SQLiteOpenHelper {
    private static final String DB_NAME = "mychat.db";
    private static final int DB_VERSION = 8;
    public static final int[] AVATAR_COLORS = {0xFF2684FF, 0xFF00B894, 0xFF6366F1, 0xFFEC4899, 0xFF0EA5E9};

    public static class ChatItem {
        public long id, pinnedMsgId = -1;
        public String name, lastMessage, lastTime, draftText;
        public int avatarColor, unreadCount;
        public boolean isPinned, isOnline, lastIsSent, isMuted, isGroup, isArchived;
    }

    public static class MessageItem {
        public long id, chatId, createdAt;
        public String text, timeText, senderName, replyToSender, replyToText, dateLabel, reaction, msgType, mediaUri;
        public boolean isSent, isEdited, isFocused;
    }

    public ChatDbHelper(Context context) { super(context, DB_NAME, null, DB_VERSION); }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE chats (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, avatar_color INTEGER NOT NULL, last_message TEXT, last_time TEXT, updated_at INTEGER, is_pinned INTEGER DEFAULT 0, unread_count INTEGER DEFAULT 0, is_online INTEGER DEFAULT 0, last_is_sent INTEGER DEFAULT 0, is_muted INTEGER DEFAULT 0, is_group INTEGER DEFAULT 0, is_archived INTEGER DEFAULT 0, draft_text TEXT, pinned_msg_id INTEGER DEFAULT -1)");
        db.execSQL("CREATE TABLE messages (id INTEGER PRIMARY KEY AUTOINCREMENT, chat_id INTEGER NOT NULL, text TEXT NOT NULL, is_sent INTEGER NOT NULL, time_text TEXT NOT NULL, sender_name TEXT, reply_to_sender TEXT, reply_to_text TEXT, date_label TEXT DEFAULT 'Today', reaction TEXT, is_edited INTEGER DEFAULT 0, msg_type TEXT DEFAULT 'text', media_uri TEXT, is_focused INTEGER DEFAULT 0, created_at INTEGER DEFAULT 0)");
        createIndexes(db);

        long nowMs = System.currentTimeMillis();
        long yestMs = nowMs - 86400000L;
        String now = formatTime(nowMs);

        long id1 = seedChat(db, "Personal Vault", 0xFF00B894, "Private notes, links & focused items", now, nowMs, 1, 0, 0, 1, 0, 0);
        seedMsg(db, id1, "Private notes, links & focused items", 1, "You", null, null, now, null, "text", null, 1, nowMs);

        long id2 = seedChat(db, "Puja", 0xFF2684FF, "Midnight Blue আর Aurora Glass দারুণ লাগছে!", now, nowMs - 1000, 0, 1, 1, 0, 0, 0);
        seedMsg(db, id2, "নতুন iMessage-inspired লুকটা দেখলে?", 1, "You", null, null, "09:15 pm", null, "text", null, 0, yestMs);
        seedMsg(db, id2, "Midnight Blue আর Aurora Glass দারুণ লাগছে!", 0, "Puja", null, null, now, "❤️", "text", null, 0, nowMs);

        long id3 = seedChat(db, "Weekend Group", 0xFF6366F1, "Ananya: Done! 8pm-e dekha hochhe.", now, nowMs - 2000, 0, 2, 1, 0, 0, 1);
        long pinId = seedMsg(db, id3, "Aajke 8pm-e coffee plan fixed to?", 0, "Rohan", null, null, "08:40 pm", null, "text", null, 1, yestMs);
        seedMsg(db, id3, "🎙️ Voice (0:06)", 0, "Rohan", null, null, "08:42 pm", null, "voice", "0:06", 0, yestMs);
        seedMsg(db, id3, "Ha ekdom! Ami ready achi.", 1, "You", "Rohan", "Aajke 8pm-e coffee plan fixed to?", now, "👍", "text", null, 0, nowMs - 5000);
        seedMsg(db, id3, "Done! 8pm-e dekha hochhe.", 0, "Ananya", null, null, now, null, "text", null, 0, nowMs);
        ContentValues p = new ContentValues(); p.put("pinned_msg_id", pinId);
        db.update("chats", p, "id = ?", new String[]{String.valueOf(id3)});
    }

    private void createIndexes(SQLiteDatabase db) {
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_messages_chat ON messages(chat_id, id)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_chats_sort ON chats(is_archived, is_pinned, updated_at)");
    }

    private long seedChat(SQLiteDatabase db, String name, int color, String lastMsg, String time, long updated, int pinned, int unread, int online, int lastSent, int muted, int group) {
        ContentValues cv = new ContentValues();
        cv.put("name", name); cv.put("avatar_color", color); cv.put("last_message", lastMsg);
        cv.put("last_time", time); cv.put("updated_at", updated); cv.put("is_pinned", pinned);
        cv.put("unread_count", unread); cv.put("is_online", online); cv.put("last_is_sent", lastSent);
        cv.put("is_muted", muted); cv.put("is_group", group); cv.put("is_archived", 0); cv.put("pinned_msg_id", -1);
        return db.insert("chats", null, cv);
    }

    private long seedMsg(SQLiteDatabase db, long chatId, String text, int isSent, String sender, String rSender, String rText, String time, String react, String type, String mediaUri, int focused, long createdAt) {
        ContentValues m = new ContentValues();
        m.put("chat_id", chatId); m.put("text", text); m.put("is_sent", isSent);
        m.put("sender_name", sender); m.put("reply_to_sender", rSender); m.put("reply_to_text", rText);
        m.put("time_text", time); m.put("date_label", formatDateLabel(createdAt)); m.put("reaction", react);
        m.put("msg_type", type); m.put("media_uri", mediaUri); m.put("is_focused", focused); m.put("created_at", createdAt);
        return db.insert("messages", null, m);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) { db.execSQL("ALTER TABLE messages ADD COLUMN reply_to_sender TEXT"); db.execSQL("ALTER TABLE messages ADD COLUMN reply_to_text TEXT"); }
        if (oldVersion < 3) { db.execSQL("ALTER TABLE chats ADD COLUMN is_pinned INTEGER DEFAULT 0"); db.execSQL("ALTER TABLE chats ADD COLUMN unread_count INTEGER DEFAULT 0"); db.execSQL("ALTER TABLE chats ADD COLUMN is_online INTEGER DEFAULT 0"); db.execSQL("ALTER TABLE chats ADD COLUMN last_is_sent INTEGER DEFAULT 0"); db.execSQL("ALTER TABLE messages ADD COLUMN date_label TEXT DEFAULT 'Today'"); }
        if (oldVersion < 4) { db.execSQL("ALTER TABLE chats ADD COLUMN is_muted INTEGER DEFAULT 0"); db.execSQL("ALTER TABLE chats ADD COLUMN is_group INTEGER DEFAULT 0"); db.execSQL("ALTER TABLE messages ADD COLUMN reaction TEXT"); db.execSQL("ALTER TABLE messages ADD COLUMN is_edited INTEGER DEFAULT 0"); db.execSQL("ALTER TABLE messages ADD COLUMN msg_type TEXT DEFAULT 'text'"); }
        if (oldVersion < 5) { db.execSQL("ALTER TABLE chats ADD COLUMN is_archived INTEGER DEFAULT 0"); db.execSQL("ALTER TABLE messages ADD COLUMN sender_name TEXT"); }
        if (oldVersion < 6) { db.execSQL("ALTER TABLE chats ADD COLUMN draft_text TEXT"); db.execSQL("ALTER TABLE chats ADD COLUMN pinned_msg_id INTEGER DEFAULT -1"); db.execSQL("ALTER TABLE messages ADD COLUMN media_uri TEXT"); }
        if (oldVersion < 7) { db.execSQL("ALTER TABLE messages ADD COLUMN is_focused INTEGER DEFAULT 0"); }
        if (oldVersion < 8) { db.execSQL("ALTER TABLE messages ADD COLUMN created_at INTEGER DEFAULT 0"); createIndexes(db); }
    }

    public static String formatTime() { return formatTime(System.currentTimeMillis()); }
    public static String formatTime(long ms) { return new SimpleDateFormat("hh:mm a", Locale.getDefault()).format(new Date(ms)); }

    public static String formatDateLabel(long ts) {
        if (ts <= 0) return "Today";
        Calendar now = Calendar.getInstance(), target = Calendar.getInstance();
        target.setTimeInMillis(ts);
        if (now.get(Calendar.YEAR) == target.get(Calendar.YEAR)) {
            int diff = now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR);
            if (diff == 0) return "Today";
            if (diff == 1) return "Yesterday";
            return new SimpleDateFormat("EEE, dd MMM", Locale.getDefault()).format(new Date(ts));
        }
        return new SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(new Date(ts));
    }

    public static String getInitials(String name) {
        if (name == null || name.trim().isEmpty()) return "?";
        String[] p = name.trim().split("\\s+");
        if (p.length == 1) return p[0].substring(0, 1).toUpperCase(Locale.getDefault());
        return (p[0].substring(0, 1) + p[1].substring(0, 1)).toUpperCase(Locale.getDefault());
    }
    public static int colorForName(String name) { return name == null ? AVATAR_COLORS[0] : AVATAR_COLORS[Math.abs(name.hashCode()) % AVATAR_COLORS.length]; }

    public int getArchivedCount() {
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM chats WHERE is_archived = 1", null);
        int cnt = c.moveToFirst() ? c.getInt(0) : 0; c.close(); return cnt;
    }

    public List<ChatItem> searchChats(String query, String filter) {
        List<ChatItem> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT id, name, avatar_color, last_message, last_time, is_pinned, unread_count, is_online, last_is_sent, is_muted, is_group, is_archived, draft_text, pinned_msg_id FROM chats WHERE ");
        List<String> args = new ArrayList<>();
        if ("archived".equals(filter)) sql.append("is_archived = 1");
        else {
            sql.append("is_archived = 0");
            if ("unread".equals(filter)) sql.append(" AND unread_count > 0");
            else if ("groups".equals(filter)) sql.append(" AND is_group = 1");
        }
        if (query != null && !query.trim().isEmpty()) {
            String like = "%" + query.trim() + "%";
            sql.append(" AND (name LIKE ? OR last_message LIKE ?)"); args.add(like); args.add(like);
        }
        sql.append(" ORDER BY is_pinned DESC, updated_at DESC");
        Cursor c = getReadableDatabase().rawQuery(sql.toString(), args.toArray(new String[0]));
        while (c.moveToNext()) {
            ChatItem i = new ChatItem();
            i.id = c.getLong(0); i.name = c.getString(1); i.avatarColor = c.getInt(2);
            i.lastMessage = c.getString(3); i.lastTime = c.getString(4); i.isPinned = c.getInt(5) == 1;
            i.unreadCount = c.getInt(6); i.isOnline = c.getInt(7) == 1; i.lastIsSent = c.getInt(8) == 1;
            i.isMuted = c.getInt(9) == 1; i.isGroup = c.getInt(10) == 1; i.isArchived = c.getInt(11) == 1;
            i.draftText = c.getString(12); i.pinnedMsgId = c.getLong(13);
            list.add(i);
        }
        c.close(); return list;
    }

    public ChatItem createChat(String name, boolean isGroup, int color) {
        String now = formatTime();
        long id = seedChat(getWritableDatabase(), name, color, "Tap to start chatting", now, System.currentTimeMillis(), 0, 0, 1, 0, 0, isGroup ? 1 : 0);
        ChatItem item = new ChatItem(); item.id = id; item.name = name; item.avatarColor = color;
        item.lastMessage = "Tap to start chatting"; item.lastTime = now; item.isOnline = true; item.isGroup = isGroup;
        return item;
    }

    public void setPinned(long id, boolean v) { updateFlag(id, "is_pinned", v ? 1 : 0); }
    public void setMuted(long id, boolean v) { updateFlag(id, "is_muted", v ? 1 : 0); }
    public void setArchived(long id, boolean v) { updateFlag(id, "is_archived", v ? 1 : 0); }
    public void setUnreadCount(long id, int v) { updateFlag(id, "unread_count", v); }
    private void updateFlag(long id, String col, int val) { ContentValues cv = new ContentValues(); cv.put(col, val); getWritableDatabase().update("chats", cv, "id = ?", new String[]{String.valueOf(id)}); }
    public void saveDraft(long chatId, String draft) { ContentValues cv = new ContentValues(); cv.put("draft_text", draft); getWritableDatabase().update("chats", cv, "id = ?", new String[]{String.valueOf(chatId)}); }
    public String getDraft(long chatId) { Cursor c = getReadableDatabase().rawQuery("SELECT draft_text FROM chats WHERE id = ?", new String[]{String.valueOf(chatId)}); String d = c.moveToFirst() ? c.getString(0) : null; c.close(); return d; }
    public void setPinnedMsgId(long chatId, long msgId) { ContentValues cv = new ContentValues(); cv.put("pinned_msg_id", msgId); getWritableDatabase().update("chats", cv, "id = ?", new String[]{String.valueOf(chatId)}); }
    public long getPinnedMsgId(long chatId) { Cursor c = getReadableDatabase().rawQuery("SELECT pinned_msg_id FROM chats WHERE id = ?", new String[]{String.valueOf(chatId)}); long id = c.moveToFirst() ? c.getLong(0) : -1; c.close(); return id; }

    private void cleanupMediaFile(String path) {
        if (path != null && path.startsWith("/")) { try { File f = new File(path); if (f.exists()) f.delete(); } catch (Exception ignored) {} }
    }

    private void cleanupChatMedia(SQLiteDatabase db, long chatId) {
        Cursor c = db.rawQuery("SELECT media_uri FROM messages WHERE chat_id = ? AND msg_type = 'photo'", new String[]{String.valueOf(chatId)});
        while (c.moveToNext()) cleanupMediaFile(c.getString(0));
        c.close();
    }

    public void clearChatMessages(long chatId) {
        SQLiteDatabase db = getWritableDatabase(); db.beginTransaction();
        try {
            cleanupChatMedia(db, chatId);
            db.delete("messages", "chat_id = ?", new String[]{String.valueOf(chatId)});
            ContentValues cv = new ContentValues(); cv.put("last_message", "No messages yet"); cv.put("last_time", ""); cv.put("last_is_sent", 0); cv.put("pinned_msg_id", -1);
            db.update("chats", cv, "id = ?", new String[]{String.valueOf(chatId)});
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    public void deleteChat(long chatId) {
        SQLiteDatabase db = getWritableDatabase(); db.beginTransaction();
        try {
            cleanupChatMedia(db, chatId);
            db.delete("messages", "chat_id = ?", new String[]{String.valueOf(chatId)});
            db.delete("chats", "id = ?", new String[]{String.valueOf(chatId)});
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    public List<MessageItem> getMessages(long chatId) {
        List<MessageItem> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT id, chat_id, text, is_sent, time_text, sender_name, reply_to_sender, reply_to_text, date_label, reaction, is_edited, msg_type, media_uri, is_focused, created_at FROM messages WHERE chat_id = ? ORDER BY id ASC", new String[]{String.valueOf(chatId)});
        while (c.moveToNext()) {
            MessageItem m = new MessageItem();
            m.id = c.getLong(0); m.chatId = c.getLong(1); m.text = c.getString(2); m.isSent = c.getInt(3) == 1;
            m.timeText = c.getString(4); m.senderName = c.getString(5); m.replyToSender = c.getString(6);
            m.replyToText = c.getString(7); String storedDate = c.getString(8);
            m.reaction = c.getString(9); m.isEdited = c.getInt(10) == 1; m.msgType = c.getString(11);
            m.mediaUri = c.getString(12); m.isFocused = c.getInt(13) == 1; m.createdAt = c.getLong(14);
            m.dateLabel = m.createdAt > 0 ? formatDateLabel(m.createdAt) : (storedDate != null ? storedDate : "Today");
            list.add(m);
        }
        c.close(); return list;
    }

    public List<MessageItem> getMediaMessages(long chatId) {
        List<MessageItem> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT id, text, time_text, msg_type, media_uri, date_label, created_at FROM messages WHERE chat_id = ? AND msg_type != 'text' ORDER BY id DESC", new String[]{String.valueOf(chatId)});
        while (c.moveToNext()) {
            MessageItem m = new MessageItem();
            m.id = c.getLong(0); m.text = c.getString(1); m.timeText = c.getString(2);
            m.msgType = c.getString(3); m.mediaUri = c.getString(4); m.createdAt = c.getLong(6);
            m.dateLabel = m.createdAt > 0 ? formatDateLabel(m.createdAt) : (c.getString(5) != null ? c.getString(5) : "Today");
            list.add(m);
        }
        c.close(); return list;
    }

    public List<MessageItem> getFocusedMessages(long chatId) {
        List<MessageItem> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT id, text, time_text, sender_name FROM messages WHERE chat_id = ? AND is_focused = 1 ORDER BY id DESC", new String[]{String.valueOf(chatId)});
        while (c.moveToNext()) { MessageItem m = new MessageItem(); m.id = c.getLong(0); m.text = c.getString(1); m.timeText = c.getString(2); m.senderName = c.getString(3); list.add(m); }
        c.close(); return list;
    }

    public MessageItem insertMessage(long chatId, String text, boolean isSent, String senderName, String replySender, String replyText, String msgType, String mediaUri) {
        SQLiteDatabase db = getWritableDatabase(); long nowMs = System.currentTimeMillis(); String now = formatTime(nowMs);
        long id = seedMsg(db, chatId, text, isSent ? 1 : 0, senderName, replySender, replyText, now, null, msgType != null ? msgType : "text", mediaUri, 0, nowMs);
        ContentValues upd = new ContentValues(); upd.put("last_message", "photo".equals(msgType) ? "🖼️ Photo" : text);
        upd.put("last_time", now); upd.put("updated_at", nowMs); upd.put("last_is_sent", isSent ? 1 : 0);
        db.update("chats", upd, "id = ?", new String[]{String.valueOf(chatId)});
        MessageItem item = new MessageItem();
        item.id = id; item.chatId = chatId; item.text = text; item.isSent = isSent; item.senderName = senderName;
        item.timeText = now; item.replyToSender = replySender; item.replyToText = replyText;
        item.createdAt = nowMs; item.dateLabel = formatDateLabel(nowMs); item.msgType = msgType; item.mediaUri = mediaUri;
        return item;
    }

    public void editMessage(long msgId, long chatId, String newText) { SQLiteDatabase db = getWritableDatabase(); ContentValues m = new ContentValues(); m.put("text", newText); m.put("is_edited", 1); db.update("messages", m, "id = ?", new String[]{String.valueOf(msgId)}); syncLastMessage(db, chatId); }
    public void setReaction(long msgId, String emoji) { ContentValues m = new ContentValues(); m.put("reaction", emoji); getWritableDatabase().update("messages", m, "id = ?", new String[]{String.valueOf(msgId)}); }
    public void setFocused(long msgId, boolean focused) { ContentValues m = new ContentValues(); m.put("is_focused", focused ? 1 : 0); getWritableDatabase().update("messages", m, "id = ?", new String[]{String.valueOf(msgId)}); }

    public void deleteMessage(long messageId, long chatId) {
        SQLiteDatabase db = getWritableDatabase(); db.beginTransaction();
        try {
            Cursor c = db.rawQuery("SELECT media_uri FROM messages WHERE id = ? AND msg_type = 'photo'", new String[]{String.valueOf(messageId)});
            if (c.moveToFirst()) cleanupMediaFile(c.getString(0));
            c.close();
            db.delete("messages", "id = ?", new String[]{String.valueOf(messageId)});
            syncLastMessage(db, chatId);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    public void deleteMessages(Set<Long> ids, long chatId) {
        SQLiteDatabase db = getWritableDatabase(); db.beginTransaction();
        try {
            for (long id : ids) {
                Cursor c = db.rawQuery("SELECT media_uri FROM messages WHERE id = ? AND msg_type = 'photo'", new String[]{String.valueOf(id)});
                if (c.moveToFirst()) cleanupMediaFile(c.getString(0));
                c.close();
                db.delete("messages", "id = ?", new String[]{String.valueOf(id)});
            }
            syncLastMessage(db, chatId);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    private void syncLastMessage(SQLiteDatabase db, long chatId) {
        Cursor c = db.rawQuery("SELECT text, time_text, is_sent, msg_type FROM messages WHERE chat_id = ? ORDER BY id DESC LIMIT 1", new String[]{String.valueOf(chatId)});
        ContentValues upd = new ContentValues();
        if (c.moveToFirst()) { upd.put("last_message", "photo".equals(c.getString(3)) ? "🖼️ Photo" : c.getString(0)); upd.put("last_time", c.getString(1)); upd.put("last_is_sent", c.getInt(2)); }
        else { upd.put("last_message", "No messages yet"); upd.put("last_time", ""); upd.put("last_is_sent", 0); }
        c.close(); db.update("chats", upd, "id = ?", new String[]{String.valueOf(chatId)});
    }
}

    private void cleanupMediaFile(String path) {
        if (path != null && path.startsWith("/")) { try { File f = new File(path); if (f.exists()) f.delete(); } catch (Exception ignored) {} }
    }

    private void cleanupChatMedia(SQLiteDatabase db, long chatId) {
        Cursor c = db.rawQuery("SELECT media_uri FROM messages WHERE chat_id = ? AND msg_type = 'photo'", new String[]{String.valueOf(chatId)});
        while (c.moveToNext()) cleanupMediaFile(c.getString(0));
        c.close();
    }

    public void clearChatMessages(long chatId) {
        SQLiteDatabase db = getWritableDatabase(); db.beginTransaction();
        try {
            cleanupChatMedia(db, chatId);
            db.delete("messages", "chat_id = ?", new String[]{String.valueOf(chatId)});
            ContentValues cv = new ContentValues(); cv.put("last_message", "No messages yet"); cv.put("last_time", ""); cv.put("last_is_sent", 0); cv.put("pinned_msg_id", -1);
            db.update("chats", cv, "id = ?", new String[]{String.valueOf(chatId)});
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    public void deleteChat(long chatId) {
        SQLiteDatabase db = getWritableDatabase(); db.beginTransaction();
        try {
            cleanupChatMedia(db, chatId);
            db.delete("messages", "chat_id = ?", new String[]{String.valueOf(chatId)});
            db.delete("chats", "id = ?", new String[]{String.valueOf(chatId)});
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    public List<MessageItem> getMessages(long chatId) {
        List<MessageItem> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT id, chat_id, text, is_sent, time_text, sender_name, reply_to_sender, reply_to_text, date_label, reaction, is_edited, msg_type, media_uri, is_focused, created_at FROM messages WHERE chat_id = ? ORDER BY id ASC", new String[]{String.valueOf(chatId)});
        while (c.moveToNext()) {
            MessageItem m = new MessageItem();
            m.id = c.getLong(0); m.chatId = c.getLong(1); m.text = c.getString(2); m.isSent = c.getInt(3) == 1;
            m.timeText = c.getString(4); m.senderName = c.getString(5); m.replyToSender = c.getString(6);
            m.replyToText = c.getString(7); String storedDate = c.getString(8);
            m.reaction = c.getString(9); m.isEdited = c.getInt(10) == 1; m.msgType = c.getString(11);
            m.mediaUri = c.getString(12); m.isFocused = c.getInt(13) == 1; m.createdAt = c.getLong(14);
            m.dateLabel = m.createdAt > 0 ? formatDateLabel(m.createdAt) : (storedDate != null ? storedDate : "Today");
            list.add(m);
        }
        c.close(); return list;
    }

    public List<MessageItem> getMediaMessages(long chatId) {
        List<MessageItem> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT id, text, time_text, msg_type, media_uri, date_label, created_at FROM messages WHERE chat_id = ? AND msg_type != 'text' ORDER BY id DESC", new String[]{String.valueOf(chatId)});
        while (c.moveToNext()) {
            MessageItem m = new MessageItem();
            m.id = c.getLong(0); m.text = c.getString(1); m.timeText = c.getString(2);
            m.msgType = c.getString(3); m.mediaUri = c.getString(4); m.createdAt = c.getLong(6);
            m.dateLabel = m.createdAt > 0 ? formatDateLabel(m.createdAt) : (c.getString(5) != null ? c.getString(5) : "Today");
            list.add(m);
        }
        c.close(); return list;
    }

    public List<MessageItem> getFocusedMessages(long chatId) {
        List<MessageItem> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT id, text, time_text, sender_name FROM messages WHERE chat_id = ? AND is_focused = 1 ORDER BY id DESC", new String[]{String.valueOf(chatId)});
        while (c.moveToNext()) { MessageItem m = new MessageItem(); m.id = c.getLong(0); m.text = c.getString(1); m.timeText = c.getString(2); m.senderName = c.getString(3); list.add(m); }
        c.close(); return list;
    }

    public MessageItem insertMessage(long chatId, String text, boolean isSent, String senderName, String replySender, String replyText, String msgType, String mediaUri) {
        SQLiteDatabase db = getWritableDatabase(); long nowMs = System.currentTimeMillis(); String now = formatTime(nowMs);
        long id = seedMsg(db, chatId, text, isSent ? 1 : 0, senderName, replySender, replyText, now, null, msgType != null ? msgType : "text", mediaUri, 0, nowMs);
        ContentValues upd = new ContentValues(); upd.put("last_message", "photo".equals(msgType) ? "🖼️ Photo" : text);
        upd.put("last_time", now); upd.put("updated_at", nowMs); upd.put("last_is_sent", isSent ? 1 : 0);
        db.update("chats", upd, "id = ?", new String[]{String.valueOf(chatId)});
        MessageItem item = new MessageItem();
        item.id = id; item.chatId = chatId; item.text = text; item.isSent = isSent; item.senderName = senderName;
        item.timeText = now; item.replyToSender = replySender; item.replyToText = replyText;
        item.createdAt = nowMs; item.dateLabel = formatDateLabel(nowMs); item.msgType = msgType; item.mediaUri = mediaUri;
        return item;
    }

    public void editMessage(long msgId, long chatId, String newText) { SQLiteDatabase db = getWritableDatabase(); ContentValues m = new ContentValues(); m.put("text", newText); m.put("is_edited", 1); db.update("messages", m, "id = ?", new String[]{String.valueOf(msgId)}); syncLastMessage(db, chatId); }
    public void setReaction(long msgId, String emoji) { ContentValues m = new ContentValues(); m.put("reaction", emoji); getWritableDatabase().update("messages", m, "id = ?", new String[]{String.valueOf(msgId)}); }
    public void setFocused(long msgId, boolean focused) { ContentValues m = new ContentValues(); m.put("is_focused", focused ? 1 : 0); getWritableDatabase().update("messages", m, "id = ?", new String[]{String.valueOf(msgId)}); }

    public void deleteMessage(long messageId, long chatId) {
        SQLiteDatabase db = getWritableDatabase(); db.beginTransaction();
        try {
            Cursor c = db.rawQuery("SELECT media_uri FROM messages WHERE id = ? AND msg_type = 'photo'", new String[]{String.valueOf(messageId)});
            if (c.moveToFirst()) cleanupMediaFile(c.getString(0));
            c.close();
            db.delete("messages", "id = ?", new String[]{String.valueOf(messageId)});
            syncLastMessage(db, chatId);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    public void deleteMessages(Set<Long> ids, long chatId) {
        SQLiteDatabase db = getWritableDatabase(); db.beginTransaction();
        try {
            for (long id : ids) {
                Cursor c = db.rawQuery("SELECT media_uri FROM messages WHERE id = ? AND msg_type = 'photo'", new String[]{String.valueOf(id)});
                if (c.moveToFirst()) cleanupMediaFile(c.getString(0));
                c.close();
                db.delete("messages", "id = ?", new String[]{String.valueOf(id)});
            }
            syncLastMessage(db, chatId);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    private void syncLastMessage(SQLiteDatabase db, long chatId) {
        Cursor c = db.rawQuery("SELECT text, time_text, is_sent, msg_type FROM messages WHERE chat_id = ? ORDER BY id DESC LIMIT 1", new String[]{String.valueOf(chatId)});
        ContentValues upd = new ContentValues();
        if (c.moveToFirst()) { upd.put("last_message", "photo".equals(c.getString(3)) ? "🖼️ Photo" : c.getString(0)); upd.put("last_time", c.getString(1)); upd.put("last_is_sent", c.getInt(2)); }
        else { upd.put("last_message", "No messages yet"); upd.put("last_time", ""); upd.put("last_is_sent", 0); }
        c.close(); db.update("chats", upd, "id = ?", new String[]{String.valueOf(chatId)});
    }
}
