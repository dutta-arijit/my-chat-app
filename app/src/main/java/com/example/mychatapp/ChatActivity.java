package com.example.mychatapp;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ChatActivity extends AppCompatActivity {
    private ChatDbHelper db;
    private MessageAdapter adapter;
    private RecyclerView rvMessages;
    private LinearLayout llChatRoot, llChatSearchBar, llPinnedBanner, llReplyBar, llEmojiBar, llRecordingBar, llComposer;
    private TextView tvPinnedText, tvSearchCount, tvReplySender, tvReplyText, tvRecTimer, tvTypingIndicator;
    private EditText etMessage, etChatSearch;
    private ImageButton btnSendOrMic;

    private long chatId, pinnedMsgId = -1, editingMsgId = -1;
    private int avatarColor, editingPos = -1, searchIdx = -1, recSeconds = 0;
    private String chatName, pendingReplySender = null, pendingReplyText = null;
    private boolean isPinned, isMuted, isOnline, isGroup, isArchived, hasText = false;
    private final List<Integer> searchMatches = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable recTicker = new Runnable() {
        @Override public void run() {
            recSeconds++;
            tvRecTimer.setText(String.format(Locale.getDefault(), "● Recording %d:%02d", recSeconds / 60, recSeconds % 60));
            handler.postDelayed(this, 1000);
        }
    };

    private final ActivityResultLauncher<String> photoPicker = registerForActivityResult(
            new ActivityResultContracts.GetContent(), this::handlePickedPhoto);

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
        llChatSearchBar = findViewById(R.id.llChatSearchBar);
        llPinnedBanner = findViewById(R.id.llPinnedBanner);
        tvPinnedText = findViewById(R.id.tvPinnedText);
        etChatSearch = findViewById(R.id.etChatSearch);
        tvSearchCount = findViewById(R.id.tvSearchCount);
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
        TextView tvAvatar = findViewById(R.id.tvChatAvatar);
        TextView tvName = findViewById(R.id.tvChatName);
        TextView tvStatus = findViewById(R.id.tvChatStatus);
        tvName.setText(chatName);
        tvAvatar.setText(ChatDbHelper.getInitials(chatName));
        ((GradientDrawable) tvAvatar.getBackground().mutate()).setColor(avatarColor);
        findViewById(R.id.vHeaderOnline).setVisibility(isOnline && !isGroup ? View.VISIBLE : View.GONE);
        tvStatus.setText("Saved Messages".equals(chatName) ? "local storage" : (isGroup ? "3 members · online" : (isOnline ? "online" : "last seen recently")));

        float fontSp = getSharedPreferences("chat_prefs", MODE_PRIVATE).getFloat("msg_font_sp", 15f);
        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        rvMessages.setLayoutManager(lm);
        adapter = new MessageAdapter(db.getMessages(chatId), isGroup, fontSp, new MessageAdapter.Listener() {
            @Override public void onLongClick(ChatDbHelper.MessageItem m, int pos) { showMessageActionSheet(m, pos); }
            @Override public void onDoubleTap(ChatDbHelper.MessageItem m, int pos) {
                String next = "❤️".equals(m.reaction) ? null : "❤️";
                db.setReaction(m.id, next); m.reaction = next; adapter.notifyItemChanged(pos);
            }
            @Override public void onQuoteClick(String qText) { jumpToPos(adapter.findIndexByText(qText)); }
            @Override public void onPhotoClick(String path) { showFullPhoto(path); }
        });
        rvMessages.setAdapter(adapter);

        String savedDraft = db.getDraft(chatId);
        if (savedDraft != null && !savedDraft.trim().isEmpty()) {
            etMessage.setText(savedDraft); etMessage.setSelection(savedDraft.length());
            hasText = true; btnSendOrMic.setImageResource(R.drawable.ic_send);
        }

        pinnedMsgId = db.getPinnedMsgId(chatId);
        refreshPinnedBanner();
        setupListeners(lm, btnScrollBottom);
        setupSwipeToReply();

        if (isGroup) {
            tvTypingIndicator.setText("Rohan is typing...");
            tvTypingIndicator.setVisibility(View.VISIBLE);
            handler.postDelayed(() -> tvTypingIndicator.setVisibility(View.GONE), 3200);
        }
    }

    private void setupListeners(LinearLayoutManager lm, ImageButton btnScrollBottom) {
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnCancelReply).setOnClickListener(v -> clearReplyOrEdit());
        findViewById(R.id.btnMore).setOnClickListener(this::showChatMenu);
        findViewById(R.id.llChatProfile).setOnClickListener(v -> showProfileSheet());
        findViewById(R.id.btnAttach).setOnClickListener(v -> showAttachmentSheet());
        findViewById(R.id.btnEmoji).setOnClickListener(v -> llEmojiBar.setVisibility(llEmojiBar.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        etMessage.setOnClickListener(v -> llEmojiBar.setVisibility(View.GONE));
        findViewById(R.id.btnCancelRec).setOnClickListener(v -> stopRecording(false));
        findViewById(R.id.btnSendRec).setOnClickListener(v -> stopRecording(true));

        llPinnedBanner.setOnClickListener(v -> jumpToPos(adapter.findIndexById(pinnedMsgId)));
        findViewById(R.id.btnUnpinBanner).setOnClickListener(v -> { pinnedMsgId = -1; db.setPinnedMsgId(chatId, -1); refreshPinnedBanner(); });

        findViewById(R.id.btnCloseChatSearch).setOnClickListener(v -> { etChatSearch.setText(""); llChatSearchBar.setVisibility(View.GONE); });
        findViewById(R.id.btnSearchPrev).setOnClickListener(v -> moveSearch(-1));
        findViewById(R.id.btnSearchNext).setOnClickListener(v -> moveSearch(1));
        etChatSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { runInChatSearch(s.toString()); }
            @Override public void afterTextChanged(Editable s) {}
        });

        int[] emIds = {R.id.em1, R.id.em2, R.id.em3, R.id.em4, R.id.em5, R.id.em6, R.id.em7, R.id.em8};
        for (int id : emIds) { TextView tv = findViewById(id); tv.setOnClickListener(v -> etMessage.append(tv.getText())); }

        rvMessages.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                btnScrollBottom.setVisibility(adapter.getItemCount() > 0 && lm.findLastVisibleItemPosition() < adapter.getItemCount() - 2 ? View.VISIBLE : View.GONE);
            }
        });
        btnScrollBottom.setOnClickListener(v -> { if (adapter.getItemCount() > 0) rvMessages.smoothScrollToPosition(adapter.getItemCount() - 1); });
        rvMessages.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (b < ob && adapter.getItemCount() > 0) rvMessages.post(() -> rvMessages.scrollToPosition(adapter.getItemCount() - 1));
        });

        etMessage.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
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

        etMessage.setOnKeyListener((v, keyCode, event) -> {
            boolean enterSends = getSharedPreferences("chat_prefs", MODE_PRIVATE).getBoolean("enter_to_send", false);
            if (enterSends && keyCode == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN) {
                submitComposer(); return true;
            }
            return false;
        });

        btnSendOrMic.setOnClickListener(v -> {
            if (etMessage.getText().toString().trim().isEmpty()) startRecording();
            else submitComposer();
        });
    }

    private void submitComposer() {
        String text = etMessage.getText().toString().trim();
        if (text.isEmpty()) return;
        llEmojiBar.setVisibility(View.GONE);
        if (editingMsgId != -1) {
            db.editMessage(editingMsgId, chatId, text);
            ChatDbHelper.MessageItem item = adapter.getMessageAt(editingPos);
            item.text = text; item.isEdited = true; adapter.notifyItemChanged(editingPos);
            if (editingMsgId == pinnedMsgId) refreshPinnedBanner();
            etMessage.setText(""); clearReplyOrEdit();
        } else {
            sendLocalMessage(text, "text", null);
            etMessage.setText(""); clearReplyOrEdit();
        }
        db.saveDraft(chatId, null);
    }

    @Override protected void onPause() {
        super.onPause();
        if (editingMsgId == -1) {
            String d = etMessage.getText().toString().trim();
            db.saveDraft(chatId, d.isEmpty() ? null : d);
        }
    }

    @Override public void finish() { super.finish(); overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out); }
    @Override protected void onDestroy() { super.onDestroy(); handler.removeCallbacksAndMessages(null); }

    private void runInChatSearch(String q) {
        searchMatches.clear(); searchIdx = -1;
        String needle = q.trim().toLowerCase(Locale.getDefault());
        if (needle.isEmpty()) { tvSearchCount.setText(""); return; }
        List<ChatDbHelper.MessageItem> all = adapter.getMessages();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).text != null && all.get(i).text.toLowerCase(Locale.getDefault()).contains(needle)) searchMatches.add(i);
        }
        if (searchMatches.isEmpty()) tvSearchCount.setText("0/0");
        else { searchIdx = searchMatches.size() - 1; jumpToSearchMatch(); }
    }

    private void moveSearch(int delta) {
        if (searchMatches.isEmpty()) return;
        searchIdx = (searchIdx + delta + searchMatches.size()) % searchMatches.size();
        jumpToSearchMatch();
    }

    private void jumpToSearchMatch() {
        tvSearchCount.setText((searchIdx + 1) + "/" + searchMatches.size());
        jumpToPos(searchMatches.get(searchIdx));
    }

    private void jumpToPos(int pos) {
        if (pos < 0 || pos >= adapter.getItemCount()) return;
        rvMessages.smoothScrollToPosition(pos);
        handler.postDelayed(() -> adapter.flashPosition(pos), 180);
    }

    private void refreshPinnedBanner() {
        int idx = adapter.findIndexById(pinnedMsgId);
        if (idx >= 0) {
            llPinnedBanner.setVisibility(View.VISIBLE);
            tvPinnedText.setText(adapter.getMessageAt(idx).text);
        } else llPinnedBanner.setVisibility(View.GONE);
    }

    private void handlePickedPhoto(Uri uri) {
        if (uri == null) return;
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            Bitmap bmp = BitmapFactory.decodeStream(in);
            if (in != null) in.close();
            if (bmp == null) return;
            float scale = Math.min(1f, 960f / Math.max(bmp.getWidth(), bmp.getHeight()));
            Bitmap scaled = scale < 1f ? Bitmap.createScaledBitmap(bmp, Math.round(bmp.getWidth() * scale), Math.round(bmp.getHeight() * scale), true) : bmp;
            File out = new File(getFilesDir(), "img_" + System.currentTimeMillis() + ".jpg");
            FileOutputStream fos = new FileOutputStream(out);
            scaled.compress(Bitmap.CompressFormat.JPEG, 84, fos);
            fos.close();
            sendLocalMessage("Photo", "photo", out.getAbsolutePath());
        } catch (Exception e) {
            Toast.makeText(this, "Could not load photo", Toast.LENGTH_SHORT).show();
        }
    }

    private void showFullPhoto(String path) {
        Bitmap bmp = BitmapFactory.decodeFile(path);
        if (bmp == null) return;
        Dialog d = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        ImageView iv = new ImageView(this);
        iv.setBackgroundColor(Color.BLACK);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setImageBitmap(bmp);
        iv.setOnClickListener(v -> d.dismiss());
        d.setContentView(iv);
        d.show();
    }

    private void applySavedWallpaper() {
        int wp = getSharedPreferences("chat_prefs", MODE_PRIVATE).getInt("wp_" + chatId, 0);
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int[] dark = {0xFF0B141A, 0xFF071B17, 0xFF101827, 0xFF0B192C, 0xFF1C1917};
        int[] light = {0xFFEFF3F7, 0xFFE6F4EF, 0xFFE8EEF5, 0xFFE3EFFA, 0xFFF5EFE6};
        if (wp < 0 || wp >= dark.length) wp = 0;
        llChatRoot.setBackgroundColor(night ? dark[wp] : light[wp]);
    }

    private void showWallpaperDialog() {
        String[] names = {"Default", "Emerald Tint", "Midnight Slate", "Deep Ocean", "Warm Sand"};
        new MaterialAlertDialogBuilder(this).setTitle("Chat Wallpaper").setItems(names, (d, which) -> {
            getSharedPreferences("chat_prefs", MODE_PRIVATE).edit().putInt("wp_" + chatId, which).apply();
            applySavedWallpaper();
        }).show();
    }

    private void sendLocalMessage(String text, String type, String mediaUri) {
        ChatDbHelper.MessageItem saved = db.insertMessage(chatId, text, true, "You", pendingReplySender, pendingReplyText, type, mediaUri);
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
            String dStr = String.format(Locale.getDefault(), "%d:%02d", dur / 60, dur % 60);
            sendLocalMessage("🎤 Voice message (" + dStr + ")", "voice", dStr);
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
        sheet.findViewById(R.id.attPhoto).setOnClickListener(v -> { sheet.dismiss(); photoPicker.launch("image/*"); });
        sheet.findViewById(R.id.attDoc).setOnClickListener(v -> { sheet.dismiss(); sendLocalMessage("📄 Document · Notes.pdf", "doc", null); });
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
                row.setText(("photo".equals(m.msgType) ? "🖼️ Photo" : m.text) + "  •  " + m.timeText);
                row.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
                row.setBackgroundResource(R.drawable.bg_search_box);
                row.setTextSize(13.5f); row.setPadding(28, 22, 28, 22);
                if ("photo".equals(m.msgType) && m.mediaUri != null) row.setOnClickListener(v -> { sheet.dismiss(); showFullPhoto(m.mediaUri); });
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
        btnPin.setText(isPinned ? "Unpin" : "Pin"); btnMute.setText(isMuted ? "Unmute" : "Mute");
        btnArchive.setText(isArchived ? "Unarchive" : "Archive");

        btnPin.setOnClickListener(v -> { isPinned = !isPinned; db.setPinned(chatId, isPinned); sheet.dismiss(); });
        btnMute.setOnClickListener(v -> { isMuted = !isMuted; db.setMuted(chatId, isMuted); sheet.dismiss(); });
        btnArchive.setOnClickListener(v -> { isArchived = !isArchived; db.setArchived(chatId, isArchived); sheet.dismiss(); finish(); });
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
        TextView tvActPin = sheet.findViewById(R.id.tvActPin);
        boolean isThisPinned = (msg.id == pinnedMsgId);
        tvActPin.setText(isThisPinned ? "Unpin message" : "Pin message");
        sheet.findViewById(R.id.actPin).setOnClickListener(v -> {
            pinnedMsgId = isThisPinned ? -1 : msg.id;
            db.setPinnedMsgId(chatId, pinnedMsgId);
            refreshPinnedBanner(); sheet.dismiss();
        });
        sheet.findViewById(R.id.actCopy).setOnClickListener(v -> {
            sheet.dismiss();
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) { cm.setPrimaryClip(ClipData.newPlainText("Message", msg.text)); Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show(); }
        });
        View actEdit = sheet.findViewById(R.id.actEdit);
        actEdit.setVisibility(msg.isSent && "text".equals(msg.msgType) ? View.VISIBLE : View.GONE);
        actEdit.setOnClickListener(v -> { sheet.dismiss(); startEdit(msg, pos); });
        sheet.findViewById(R.id.actForward).setOnClickListener(v -> { sheet.dismiss(); showForwardDialog(msg); });
        sheet.findViewById(R.id.actDelete).setOnClickListener(v -> {
            sheet.dismiss(); db.deleteMessage(msg.id, chatId); adapter.removeMessageAt(pos);
            if (msg.id == pinnedMsgId) { pinnedMsgId = -1; db.setPinnedMsgId(chatId, -1); refreshPinnedBanner(); }
        });
        sheet.show();
    }

    private void showForwardDialog(ChatDbHelper.MessageItem msg) {
        List<ChatDbHelper.ChatItem> chats = db.searchChats("", "all");
        String[] names = new String[chats.size()];
        for (int i = 0; i < chats.size(); i++) names[i] = chats.get(i).name;
        new MaterialAlertDialogBuilder(this).setTitle("Forward to").setItems(names, (d, which) -> {
            ChatDbHelper.ChatItem target = chats.get(which);
            db.insertMessage(target.id, "↪ " + msg.text, true, "You", null, null, msg.msgType, msg.mediaUri);
            Toast.makeText(this, "Forwarded to " + target.name, Toast.LENGTH_SHORT).show();
        }).show();
    }

    private void showChatMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 7, 0, "Search in chat");
        popup.getMenu().add(0, 1, 1, "Chat wallpaper");
        popup.getMenu().add(0, 2, 2, "Media & files");
        popup.getMenu().add(0, 3, 3, isPinned ? "Unpin chat" : "Pin chat");
        popup.getMenu().add(0, 4, 4, isMuted ? "Unmute notifications" : "Mute notifications");
        popup.getMenu().add(0, 5, 5, isArchived ? "Unarchive chat" : "Archive chat");
        popup.getMenu().add(0, 6, 6, "Clear chat");
        popup.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == 7) { llChatSearchBar.setVisibility(View.VISIBLE); etChatSearch.requestFocus(); return true; }
            if (id == 1) { showWallpaperDialog(); return true; }
            if (id == 2) { showMediaGallery(); return true; }
            if (id == 3) { isPinned = !isPinned; db.setPinned(chatId, isPinned); return true; }
            if (id == 4) { isMuted = !isMuted; db.setMuted(chatId, isMuted); return true; }
            if (id == 5) { isArchived = !isArchived; db.setArchived(chatId, isArchived); finish(); return true; }
            if (id == 6) {
                new MaterialAlertDialogBuilder(this).setTitle("Clear chat?").setMessage("Remove all messages?")
                        .setPositiveButton("Clear", (d, w) -> { db.clearChatMessages(chatId); adapter.clearAll(); pinnedMsgId = -1; refreshPinnedBanner(); })
                        .setNegativeButton("Cancel", null).show();
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void setupSwipeToReply() {
        float dens = getResources().getDisplayMetrics().density;
        float maxDx = 70 * dens;
        Paint circlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        circlePaint.setColor(0xFF00B894);
        Drawable replyIcon = ContextCompat.getDrawable(this, R.drawable.ic_reply);

        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.RIGHT) {
            @Override public boolean onMove(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder v, @NonNull RecyclerView.ViewHolder t) { return false; }
            @Override public float getSwipeThreshold(@NonNull RecyclerView.ViewHolder vh) { return 0.2f; }
            @Override public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder vh, float dX, float dY, int s, boolean a) {
                float clamped = Math.min(dX, maxDx);
                if (clamped > 14 * dens && replyIcon != null) {
                    float alpha = Math.min(1f, clamped / maxDx);
                    View v = vh.itemView;
                    float cx = v.getLeft() + 26 * dens;
                    float cy = v.getTop() + v.getHeight() / 2f;
                    circlePaint.setAlpha((int) (220 * alpha));
                    c.drawCircle(cx, cy, 15 * dens, circlePaint);
                    int half = (int) (9 * dens);
                    replyIcon.setTint(Color.WHITE);
                    replyIcon.setAlpha((int) (255 * alpha));
                    replyIcon.setBounds((int) cx - half, (int) cy - half, (int) cx + half, (int) cy + half);
                    replyIcon.draw(c);
                }
                super.onChildDraw(c, r, vh, clamped, dY, s, a);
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
        pendingReplyText = "photo".equals(msg.msgType) ? "🖼️ Photo" : msg.text;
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
