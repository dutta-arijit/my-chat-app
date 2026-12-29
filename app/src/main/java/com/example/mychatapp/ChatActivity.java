package com.example.mychatapp;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.List;
import java.util.Locale;

public class ChatActivity extends AppCompatActivity {
    private ChatDbHelper db;
    private MessageAdapter adapter;
    private RecyclerView rvMessages;
    private LinearLayout llChatRoot, llReplyBar, llEmojiBar, llRecordingBar, llComposer;
    private TextView tvReplySender, tvReplyText, tvRecTimer, tvTypingIndicator;
    private EditText etMessage;
    private ImageButton btnSendOrMic;

    private long chatId;
    private String chatName;
    private int avatarColor;
    private boolean isPinned, isMuted, isOnline, isGroup, isArchived;
    private String pendingReplySender = null, pendingReplyText = null;
    private long editingMsgId = -1;
    private int editingPos = -1;
    private boolean hasText = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private int recSeconds = 0;
    private final Runnable recTicker = new Runnable() {
        @Override public void run() {
            recSeconds++;
            tvRecTimer.setText(String.format(Locale.getDefault(), "● Recording %d:%02d", recSeconds / 60, recSeconds % 60));
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);
        db = new ChatDbHelper(this);

        chatId = getIntent().getLongExtra("chat_id", -1);
        chatName = getIntent().getStringExtra("chat_name");
        if (chatName == null) chatName = "Chat";
        avatarColor = getIntent().getIntExtra("avatar_color", 0xFF00896E);
        isPinned = getIntent().getBooleanExtra("is_pinned", false);
        isMuted = getIntent().getBooleanExtra("is_muted", false);
        isOnline = getIntent().getBooleanExtra("is_online", true);
        isGroup = getIntent().getBooleanExtra("is_group", false);
        isArchived = getIntent().getBooleanExtra("is_archived", false);

        llChatRoot = findViewById(R.id.llChatRoot);
        TextView tvAvatar = findViewById(R.id.tvChatAvatar);
        TextView tvName = findViewById(R.id.tvChatName);
        TextView tvStatus = findViewById(R.id.tvChatStatus);
        View vHeaderOnline = findViewById(R.id.vHeaderOnline);
        rvMessages = findViewById(R.id.rvMessages);
        ImageButton btnScrollBottom = findViewById(R.id.btnScrollBottom);
        tvTypingIndicator = findViewById(R.id.tvTypingIndicator);
        llReplyBar = findViewById(R.id.llReplyBar);
        llEmojiBar = findViewById(R.id.llEmojiBar);
        llRecordingBar = findViewById(R.id.llRecordingBar);
        llComposer = findViewById(R.id.llComposer);
        tvReplySender = findViewById(R.id.tvReplySender);
        tvReplyText = findViewById(R.id.tvReplyText);
        tvRecTimer = findViewById(R.id.tvRecTimer);
        etMessage = findViewById(R.id.etMessage);
        btnSendOrMic = findViewById(R.id.btnSendOrMic);

        applySavedWallpaper();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnCancelReply).setOnClickListener(v -> clearReplyOrEdit());
        findViewById(R.id.btnMore).setOnClickListener(this::showChatMenu);
        findViewById(R.id.llChatProfile).setOnClickListener(v -> showProfileSheet());
        findViewById(R.id.btnAttach).setOnClickListener(v -> showAttachmentSheet());
        findViewById(R.id.btnEmoji).setOnClickListener(v -> llEmojiBar.setVisibility(llEmojiBar.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        etMessage.setOnClickListener(v -> llEmojiBar.setVisibility(View.GONE));
        findViewById(R.id.btnCancelRec).setOnClickListener(v -> stopRecording(false));
        findViewById(R.id.btnSendRec).setOnClickListener(v -> stopRecording(true));

        int[] emIds = {R.id.em1, R.id.em2, R.id.em3, R.id.em4, R.id.em5, R.id.em6, R.id.em7, R.id.em8};
        for (int id : emIds) {
            TextView tv = findViewById(id);
            tv.setOnClickListener(v -> etMessage.append(tv.getText()));
        }

        tvName.setText(chatName);
        tvAvatar.setText(ChatDbHelper.getInitials(chatName));
        ((GradientDrawable) tvAvatar.getBackground().mutate()).setColor(avatarColor);
        vHeaderOnline.setVisibility(isOnline && !isGroup ? View.VISIBLE : View.GONE);
        tvStatus.setText("Saved Messages".equals(chatName) ? "local storage" : (isGroup ? "3 members · online" : (isOnline ? "online" : "last seen recently")));

        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        rvMessages.setLayoutManager(lm);
        adapter = new MessageAdapter(db.getMessages(chatId), isGroup, this::showMessageActionSheet);
        rvMessages.setAdapter(adapter);

        rvMessages.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                btnScrollBottom.setVisibility(adapter.getItemCount() > 0 && lm.findLastVisibleItemPosition() < adapter.getItemCount() - 2 ? View.VISIBLE : View.GONE);
            }
        });
        btnScrollBottom.setOnClickListener(v -> { if (adapter.getItemCount() > 0) rvMessages.smoothScrollToPosition(adapter.getItemCount() - 1); });
        rvMessages.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (b < ob && adapter.getItemCount() > 0) rvMessages.post(() -> rvMessages.scrollToPosition(adapter.getItemCount() - 1));
        });

        setupSwipeToReply();

        if (isGroup) {
            tvTypingIndicator.setText("Rohan is typing...");
            tvTypingIndicator.setVisibility(View.VISIBLE);
            handler.postDelayed(() -> tvTypingIndicator.setVisibility(View.GONE), 3200);
        }

        etMessage.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                boolean nowHas = !s.toString().trim().isEmpty();
                if (nowHas != hasText) {
                    hasText = nowHas;
                    btnSendOrMic.animate().scaleX(0.75f).scaleY(0.75f).setDuration(85).withEndAction(() -> {
                        btnSendOrMic.setImageResource(hasText ? R.drawable.ic_send : R.drawable.ic_mic);
                        btnSendOrMic.animate().scaleX(1f).scaleY(1f).setDuration(95).start();
                    }).start();
                }
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        btnSendOrMic.setOnClickListener(v -> {
            String text = etMessage.getText().toString().trim();
            if (text.isEmpty()) { startRecording(); return; }
            llEmojiBar.setVisibility(View.GONE);
            if (editingMsgId != -1) {
                db.editMessage(editingMsgId, chatId, text);
                ChatDbHelper.MessageItem item = adapter.getMessageAt(editingPos);
                item.text = text; item.isEdited = true;
                adapter.notifyItemChanged(editingPos);
                etMessage.setText(""); clearReplyOrEdit();
            } else {
                sendLocalMessage(text, "text");
                etMessage.setText(""); clearReplyOrEdit();
            }
        });
    }

    @Override public void finish() { super.finish(); overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out); }
    @Override protected void onDestroy() { super.onDestroy(); handler.removeCallbacksAndMessages(null); }

    private void applySavedWallpaper() {
        SharedPreferences prefs = getSharedPreferences("chat_prefs", MODE_PRIVATE);
        int wp = prefs.getInt("wp_" + chatId, 0);
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int[] darkColors = {0xFF0B141A, 0xFF071B17, 0xFF101827, 0xFF0B192C, 0xFF1C1917};
        int[] lightColors = {0xFFEFF3F7, 0xFFE6F4EF, 0xFFE8EEF5, 0xFFE3EFFA, 0xFFF5EFE6};
        if (wp < 0 || wp >= darkColors.length) wp = 0;
        llChatRoot.setBackgroundColor(night ? darkColors[wp] : lightColors[wp]);
    }

    private void showWallpaperDialog() {
        String[] names = {"Default", "Emerald Tint", "Midnight Slate", "Deep Ocean", "Warm Sand"};
        new MaterialAlertDialogBuilder(this).setTitle("Chat Wallpaper")
                .setItems(names, (d, which) -> {
                    getSharedPreferences("chat_prefs", MODE_PRIVATE).edit().putInt("wp_" + chatId, which).apply();
                    applySavedWallpaper();
                }).show();
    }

    private void sendLocalMessage(String text, String type) {
        ChatDbHelper.MessageItem saved = db.insertMessage(chatId, text, true, "You", pendingReplySender, pendingReplyText, type);
        adapter.addMessage(saved);
        rvMessages.smoothScrollToPosition(adapter.getItemCount() - 1);
    }

    private void startRecording() {
        llEmojiBar.setVisibility(View.GONE); llComposer.setVisibility(View.GONE);
        llRecordingBar.setVisibility(View.VISIBLE);
        recSeconds = 0; tvRecTimer.setText("● Recording 0:00");
        handler.postDelayed(recTicker, 1000);
    }

    private void stopRecording(boolean send) {
        handler.removeCallbacks(recTicker);
        llRecordingBar.setVisibility(View.GONE); llComposer.setVisibility(View.VISIBLE);
        if (send) {
            int dur = Math.max(1, recSeconds);
            sendLocalMessage(String.format(Locale.getDefault(), "🎤 Voice message (%d:%02d)", dur / 60, dur % 60), "voice");
        }
    }

    private BottomSheetDialog createStyledSheet(int layoutRes) {
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        sheet.setContentView(layoutRes);
        if (sheet.getWindow() != null) sheet.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        sheet.setOnShowListener(d -> {
            View bs = sheet.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bs != null) {
                bs.setBackgroundResource(android.R.color.transparent);
                BottomSheetBehavior<View> bh = BottomSheetBehavior.from(bs);
                bh.setDraggable(true); bh.setSkipCollapsed(true); bh.setState(BottomSheetBehavior.STATE_EXPANDED);
            }
        });
        return sheet;
    }

    private void showAttachmentSheet() {
        BottomSheetDialog sheet = createStyledSheet(R.layout.sheet_attachments);
        sheet.findViewById(R.id.attPhoto).setOnClickListener(v -> { sheet.dismiss(); sendLocalMessage("🖼️ Photo · IMG_" + (System.currentTimeMillis() % 9999) + ".jpg", "photo"); });
        sheet.findViewById(R.id.attDoc).setOnClickListener(v -> { sheet.dismiss(); sendLocalMessage("📄 Document · Notes.pdf", "doc"); });
        sheet.findViewById(R.id.attVoice).setOnClickListener(v -> { sheet.dismiss(); startRecording(); });
        sheet.show();
    }

    private void showMediaGallery() {
        BottomSheetDialog sheet = createStyledSheet(R.layout.sheet_media_gallery);
        LinearLayout llList = sheet.findViewById(R.id.llMediaList);
        TextView tvEmpty = sheet.findViewById(R.id.tvMediaEmpty);
        List<ChatDbHelper.MessageItem> media = db.getMediaMessages(chatId);
        if (media.isEmpty()) tvEmpty.setVisibility(View.VISIBLE);
        else {
            for (ChatDbHelper.MessageItem m : media) {
                TextView row = new TextView(this);
                row.setText(m.text + "  •  " + m.timeText);
                row.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
                row.setBackgroundResource(R.drawable.bg_search_box);
                row.setTextSize(13.5f); row.setPadding(28, 22, 28, 22);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = 14; llList.addView(row, lp);
            }
        }
        sheet.show();
    }

    private void showProfileSheet() {
        BottomSheetDialog sheet = createStyledSheet(R.layout.sheet_profile);
        TextView tvAv = sheet.findViewById(R.id.tvProfAvatar);
        TextView tvNm = sheet.findViewById(R.id.tvProfName);
        TextView tvSt = sheet.findViewById(R.id.tvProfStatus);
        TextView btnPin = sheet.findViewById(R.id.btnProfPin);
        TextView btnMute = sheet.findViewById(R.id.btnProfMute);
        TextView btnArchive = sheet.findViewById(R.id.btnProfArchive);

        tvAv.setText(ChatDbHelper.getInitials(chatName));
        ((GradientDrawable) tvAv.getBackground().mutate()).setColor(avatarColor);
        tvNm.setText(chatName);
        tvSt.setText(isGroup ? "Group conversation · 3 members" : (isOnline ? "online" : "local storage"));
        btnPin.setText(isPinned ? "Unpin" : "Pin");
        btnMute.setText(isMuted ? "Unmute" : "Mute");
        btnArchive.setText(isArchived ? "Unarchive" : "Archive");

        btnPin.setOnClickListener(v -> { isPinned = !isPinned; db.setPinned(chatId, isPinned); sheet.dismiss(); });
        btnMute.setOnClickListener(v -> { isMuted = !isMuted; db.setMuted(chatId, isMuted); sheet.dismiss(); });
        btnArchive.setOnClickListener(v -> { isArchived = !isArchived; db.setArchived(chatId, isArchived); sheet.dismiss(); Toast.makeText(this, isArchived ? "Archived" : "Unarchived", Toast.LENGTH_SHORT).show(); });
        sheet.findViewById(R.id.btnProfMedia).setOnClickListener(v -> { sheet.dismiss(); showMediaGallery(); });
        sheet.show();
    }

    private void showMessageActionSheet(ChatDbHelper.MessageItem msg, int pos) {
        BottomSheetDialog sheet = createStyledSheet(R.layout.sheet_message_actions);
        int[] rIds = {R.id.r1, R.id.r2, R.id.r3, R.id.r4, R.id.r5, R.id.r6};
        for (int id : rIds) {
            TextView tv = sheet.findViewById(id);
            tv.setOnClickListener(v -> {
                String picked = tv.getText().toString();
                String next = picked.equals(msg.reaction) ? null : picked;
                db.setReaction(msg.id, next); msg.reaction = next;
                adapter.notifyItemChanged(pos); sheet.dismiss();
            });
        }
        sheet.findViewById(R.id.actReply).setOnClickListener(v -> { sheet.dismiss(); startReply(msg); });
        sheet.findViewById(R.id.actCopy).setOnClickListener(v -> {
            sheet.dismiss();
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) { cm.setPrimaryClip(ClipData.newPlainText("Message", msg.text)); Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show(); }
        });
        View actEdit = sheet.findViewById(R.id.actEdit);
        actEdit.setVisibility(msg.isSent ? View.VISIBLE : View.GONE);
        actEdit.setOnClickListener(v -> { sheet.dismiss(); startEdit(msg, pos); });
        sheet.findViewById(R.id.actForward).setOnClickListener(v -> { sheet.dismiss(); showForwardDialog(msg); });
        sheet.findViewById(R.id.actDelete).setOnClickListener(v -> { sheet.dismiss(); db.deleteMessage(msg.id, chatId); adapter.removeMessageAt(pos); });
        sheet.show();
    }

    private void showForwardDialog(ChatDbHelper.MessageItem msg) {
        List<ChatDbHelper.ChatItem> chats = db.searchChats("", "all");
        String[] names = new String[chats.size()];
        for (int i = 0; i < chats.size(); i++) names[i] = chats.get(i).name;
        new MaterialAlertDialogBuilder(this).setTitle("Forward to")
                .setItems(names, (d, which) -> {
                    ChatDbHelper.ChatItem target = chats.get(which);
                    db.insertMessage(target.id, "↪ " + msg.text, true, "You", null, null, "text");
                    Toast.makeText(this, "Forwarded to " + target.name, Toast.LENGTH_SHORT).show();
                }).show();
    }

    private void showChatMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, "Chat wallpaper");
        popup.getMenu().add(0, 2, 1, "Media & files");
        popup.getMenu().add(0, 3, 2, isPinned ? "Unpin chat" : "Pin chat");
        popup.getMenu().add(0, 4, 3, isMuted ? "Unmute notifications" : "Mute notifications");
        popup.getMenu().add(0, 5, 4, isArchived ? "Unarchive chat" : "Archive chat");
        popup.getMenu().add(0, 6, 5, "Clear chat");
        popup.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == 1) { showWallpaperDialog(); return true; }
            if (id == 2) { showMediaGallery(); return true; }
            if (id == 3) { isPinned = !isPinned; db.setPinned(chatId, isPinned); return true; }
            if (id == 4) { isMuted = !isMuted; db.setMuted(chatId, isMuted); return true; }
            if (id == 5) { isArchived = !isArchived; db.setArchived(chatId, isArchived); finish(); return true; }
            if (id == 6) {
                new MaterialAlertDialogBuilder(this).setTitle("Clear chat?").setMessage("Remove all messages?")
                        .setPositiveButton("Clear", (d, w) -> { db.clearChatMessages(chatId); adapter.clearAll(); })
                        .setNegativeButton("Cancel", null).show();
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void setupSwipeToReply() {
        float maxDx = 72 * getResources().getDisplayMetrics().density;
        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.RIGHT) {
            @Override public boolean onMove(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder v, @NonNull RecyclerView.ViewHolder t) { return false; }
            @Override public float getSwipeThreshold(@NonNull RecyclerView.ViewHolder vh) { return 0.2f; }
            @Override public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder vh, float dX, float dY, int s, boolean a) {
                super.onChildDraw(c, r, vh, Math.min(dX, maxDx), dY, s, a);
            }
            @Override public void clearView(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder vh) { super.clearView(r, vh); vh.itemView.setTranslationX(0f); }
            @Override public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int dir) {
                int pos = vh.getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    vh.itemView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    ChatDbHelper.MessageItem m = adapter.getMessageAt(pos);
                    adapter.notifyItemChanged(pos);
                    startReply(m);
                }
            }
        }).attachToRecyclerView(rvMessages);
    }

    private void startReply(ChatDbHelper.MessageItem msg) {
        editingMsgId = -1; editingPos = -1;
        pendingReplySender = msg.isSent ? "You" : (msg.senderName != null ? msg.senderName : chatName);
        pendingReplyText = msg.text;
        tvReplySender.setText(pendingReplySender); tvReplyText.setText(pendingReplyText);
        llReplyBar.setVisibility(View.VISIBLE); etMessage.requestFocus();
    }

    private void startEdit(ChatDbHelper.MessageItem msg, int pos) {
        pendingReplySender = null; pendingReplyText = null;
        editingMsgId = msg.id; editingPos = pos;
        tvReplySender.setText("Editing message"); tvReplyText.setText(msg.text);
        llReplyBar.setVisibility(View.VISIBLE); etMessage.setText(msg.text);
        etMessage.setSelection(msg.text.length()); etMessage.requestFocus();
    }

    private void clearReplyOrEdit() {
        pendingReplySender = null; pendingReplyText = null;
        editingMsgId = -1; editingPos = -1;
        llReplyBar.setVisibility(View.GONE);
    }
}
