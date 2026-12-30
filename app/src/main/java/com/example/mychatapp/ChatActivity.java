package com.example.mychatapp;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.transition.TransitionManager;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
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
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ChatActivity extends AppCompatActivity {
    private ChatDbHelper db;
    private MessageAdapter adapter;
    private RecyclerView rvMessages;
    private LinearLayout llChatRoot, llChatHeaderNormal, llChatHeaderSelection, llChatSearchBar, llPinnedBanner, llReplyBar, llRecordingBar, llComposer;
    private TextView tvMsgSelCount, tvPinnedText, tvSearchCount, tvReplySender, tvReplyText, tvRecTimer, tvTypingIndicator;
    private EditText etMessage, etChatSearch;
    private ImageButton btnSendOrMic;

    private long chatId, pinnedMsgId = -1, editingMsgId = -1;
    private int avatarColor, editingPos = -1, searchIdx = -1, recSeconds = 0;
    private String chatName, pendingReplySender = null, pendingReplyText = null;
    private boolean isPinned, isMuted, isOnline, isGroup, isArchived, hasText = false;
    private final List<Integer> searchMatches = new ArrayList<>();
    private final Set<Long> selectedMsgIds = new HashSet<>();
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
        chatName = getIntent().getStringExtra("chat_name"); if (chatName == null) chatName = "Chat";
        avatarColor = getIntent().getIntExtra("avatar_color", 0xFF2684FF);
        isPinned = getIntent().getBooleanExtra("is_pinned", false);
        isMuted = getIntent().getBooleanExtra("is_muted", false);
        isOnline = getIntent().getBooleanExtra("is_online", true);
        isGroup = getIntent().getBooleanExtra("is_group", false);
        isArchived = getIntent().getBooleanExtra("is_archived", false);

        llChatRoot = findViewById(R.id.llChatRoot);
        llChatHeaderNormal = findViewById(R.id.llChatHeaderNormal);
        llChatHeaderSelection = findViewById(R.id.llChatHeaderSelection);
        tvMsgSelCount = findViewById(R.id.tvMsgSelCount);
        llChatSearchBar = findViewById(R.id.llChatSearchBar);
        llPinnedBanner = findViewById(R.id.llPinnedBanner);
        tvPinnedText = findViewById(R.id.tvPinnedText);
        etChatSearch = findViewById(R.id.etChatSearch);
        tvSearchCount = findViewById(R.id.tvSearchCount);
        rvMessages = findViewById(R.id.rvMessages);
        ImageButton btnScrollBottom = findViewById(R.id.btnScrollBottom);
        tvTypingIndicator = findViewById(R.id.tvTypingIndicator);
        llReplyBar = findViewById(R.id.llReplyBar);
        llRecordingBar = findViewById(R.id.llRecordingBar);
        llComposer = findViewById(R.id.llComposer);
        tvReplySender = findViewById(R.id.tvReplySender);
        tvReplyText = findViewById(R.id.tvReplyText);
        tvRecTimer = findViewById(R.id.tvRecTimer);
        etMessage = findViewById(R.id.etMessage);
        btnSendOrMic = findViewById(R.id.btnSendOrMic);

        applySavedAtmosphere();
        TextView tvAvatar = findViewById(R.id.tvChatAvatar), tvName = findViewById(R.id.tvChatName), tvStatus = findViewById(R.id.tvChatStatus);
        tvName.setText(chatName); tvAvatar.setText(ChatDbHelper.getInitials(chatName));
        ((GradientDrawable) tvAvatar.getBackground().mutate()).setColor(avatarColor);
        boolean isVault = "Personal Vault".equals(chatName) || "Saved Messages".equals(chatName);
        findViewById(R.id.vHeaderOnline).setVisibility(isOnline && !isGroup && !isVault ? View.VISIBLE : View.GONE);
        findViewById(R.id.btnVoiceCall).setVisibility(isVault ? View.GONE : View.VISIBLE);
        findViewById(R.id.btnVideoCall).setVisibility(isVault ? View.GONE : View.VISIBLE);
        tvStatus.setText(isVault ? "Private local vault" : (isGroup ? "3 members · active" : (isOnline ? "Active now" : "Last seen recently")));

        float fontSp = getSharedPreferences("chat_prefs", MODE_PRIVATE).getFloat("msg_font_sp", 15f);
        LinearLayoutManager lm = new LinearLayoutManager(this); lm.setStackFromEnd(true);
        rvMessages.setLayoutManager(lm);
        adapter = new MessageAdapter(db.getMessages(chatId), isGroup, fontSp, new MessageAdapter.Listener() {
            @Override public void onLongClick(ChatDbHelper.MessageItem m, int pos) { showFloatingMessageMenu(m, pos); }
            @Override public void onDoubleTap(ChatDbHelper.MessageItem m, int pos) { String n = "❤️".equals(m.reaction) ? null : "❤️"; db.setReaction(m.id, n); m.reaction = n; adapter.notifyItemChanged(pos); }
            @Override public void onToggleSelect(ChatDbHelper.MessageItem m, int pos) { toggleMessageSelection(m.id); }
            @Override public void onQuoteClick(String qText) { jumpToPos(adapter.findIndexByText(qText)); }
            @Override public void onPhotoClick(String path) { MediaGalleryHelper.showFullPhoto(ChatActivity.this, path); }
        });
        rvMessages.setAdapter(adapter);

        String savedDraft = db.getDraft(chatId);
        if (savedDraft != null && !savedDraft.trim().isEmpty()) { etMessage.setText(savedDraft); etMessage.setSelection(savedDraft.length()); updateComposerButton(true, false); }

        pinnedMsgId = db.getPinnedMsgId(chatId);
        refreshPinnedBanner();
        setupListeners(lm, btnScrollBottom);
        setupSwipeGestures();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (!selectedMsgIds.isEmpty()) clearMessageSelection();
                else if (llChatSearchBar.getVisibility() == View.VISIBLE) { etChatSearch.setText(""); llChatSearchBar.setVisibility(View.GONE); }
                else { setEnabled(false); getOnBackPressedDispatcher().onBackPressed(); }
            }
        });

        if (isGroup) { tvTypingIndicator.setText("Rohan is typing..."); tvTypingIndicator.setVisibility(View.VISIBLE); handler.postDelayed(() -> tvTypingIndicator.setVisibility(View.GONE), 3200); }
    }

    private void toggleMessageSelection(long msgId) {
        if (selectedMsgIds.contains(msgId)) selectedMsgIds.remove(msgId); else selectedMsgIds.add(msgId);
        boolean active = !selectedMsgIds.isEmpty();
        TransitionManager.beginDelayedTransition(llChatRoot);
        llChatHeaderSelection.setVisibility(active ? View.VISIBLE : View.GONE);
        llChatHeaderNormal.setVisibility(active ? View.GONE : View.VISIBLE);
        tvMsgSelCount.setText(selectedMsgIds.size() + " selected");
        adapter.setSelectedIds(selectedMsgIds);
    }

    private void clearMessageSelection() {
        selectedMsgIds.clear();
        TransitionManager.beginDelayedTransition(llChatRoot);
        llChatHeaderSelection.setVisibility(View.GONE);
        llChatHeaderNormal.setVisibility(View.VISIBLE);
        adapter.setSelectedIds(selectedMsgIds);
    }

    private String collectSelectedText() {
        StringBuilder sb = new StringBuilder();
        for (ChatDbHelper.MessageItem m : adapter.getMessages()) {
            if (selectedMsgIds.contains(m.id)) {
                if (sb.length() > 0) sb.append("\n");
                sb.append(m.text);
            }
        }
        return sb.toString();
    }

    private void updateComposerButton(boolean textPresent, boolean animate) {
        hasText = textPresent;
        Runnable apply = () -> {
            btnSendOrMic.setBackgroundResource(hasText ? R.drawable.bg_circle_blue : android.R.color.transparent);
            btnSendOrMic.setImageResource(hasText ? R.drawable.ic_send_up : R.drawable.ic_mic_subtle);
        };
        if (!animate) { apply.run(); return; }
        btnSendOrMic.animate().scaleX(0.7f).scaleY(0.7f).setDuration(80).withEndAction(() -> { apply.run(); btnSendOrMic.animate().scaleX(1f).scaleY(1f).setDuration(100).start(); }).start();
    }

    private void setupListeners(LinearLayoutManager lm, ImageButton btnScrollBottom) {
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnCancelMsgSel).setOnClickListener(v -> clearMessageSelection());
        findViewById(R.id.btnMsgSelCopy).setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) { cm.setPrimaryClip(ClipData.newPlainText("Messages", collectSelectedText())); Toast.makeText(this, "Copied " + selectedMsgIds.size() + " messages", Toast.LENGTH_SHORT).show(); }
            clearMessageSelection();
        });
        findViewById(R.id.btnMsgSelShare).setOnClickListener(v -> {
            Intent share = new Intent(Intent.ACTION_SEND); share.setType("text/plain");
            share.putExtra(Intent.EXTRA_TEXT, collectSelectedText());
            startActivity(Intent.createChooser(share, "Share messages"));
            clearMessageSelection();
        });
        findViewById(R.id.btnMsgSelForward).setOnClickListener(v -> showBulkForwardDialog());
        findViewById(R.id.btnMsgSelDelete).setOnClickListener(v -> {
            new MaterialAlertDialogBuilder(this).setTitle("Delete " + selectedMsgIds.size() + " messages?")
                    .setPositiveButton("Delete", (d, w) -> {
                        if (selectedMsgIds.contains(pinnedMsgId)) { pinnedMsgId = -1; db.setPinnedMsgId(chatId, -1); }
                        db.deleteMessages(selectedMsgIds, chatId);
                        adapter.removeMessagesByIds(selectedMsgIds);
                        refreshPinnedBanner(); clearMessageSelection();
                    }).setNegativeButton("Cancel", null).show();
        });

        findViewById(R.id.btnCancelReply).setOnClickListener(v -> clearReplyOrEdit());
        findViewById(R.id.btnMore).setOnClickListener(this::showChatMenu);
        findViewById(R.id.llChatProfile).setOnClickListener(v -> showProfileSheet());
        findViewById(R.id.btnAttach).setOnClickListener(v -> showAttachmentSheet());
        findViewById(R.id.btnVoiceCall).setOnClickListener(v -> Toast.makeText(this, "Audio call UI ready", Toast.LENGTH_SHORT).show());
        findViewById(R.id.btnVideoCall).setOnClickListener(v -> Toast.makeText(this, "Video call UI ready", Toast.LENGTH_SHORT).show());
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

        rvMessages.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                btnScrollBottom.setVisibility(adapter.getItemCount() > 0 && lm.findLastVisibleItemPosition() < adapter.getItemCount() - 2 ? View.VISIBLE : View.GONE);
            }
        });
        btnScrollBottom.setOnClickListener(v -> { if (adapter.getItemCount() > 0) rvMessages.smoothScrollToPosition(adapter.getItemCount() - 1); });
        rvMessages.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> { if (b < ob && adapter.getItemCount() > 0) rvMessages.post(() -> rvMessages.scrollToPosition(adapter.getItemCount() - 1)); });

        etMessage.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { boolean nowHas = !s.toString().trim().isEmpty(); if (nowHas != hasText) updateComposerButton(nowHas, true); }
            @Override public void afterTextChanged(Editable s) {}
        });
        etMessage.setOnKeyListener((v, keyCode, event) -> {
            if (getSharedPreferences("chat_prefs", MODE_PRIVATE).getBoolean("enter_to_send", false) && keyCode == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN) { submitComposer(); return true; }
            return false;
        });
        btnSendOrMic.setOnClickListener(v -> { if (etMessage.getText().toString().trim().isEmpty()) startRecording(); else submitComposer(); });
        btnSendOrMic.setOnLongClickListener(v -> { if (!hasText) { v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); startRecording(); return true; } return false; });
    }

    private void showBulkForwardDialog() {
        List<ChatDbHelper.ChatItem> chats = db.searchChats("", "all"); String[] names = new String[chats.size()];
        for (int i = 0; i < chats.size(); i++) names[i] = chats.get(i).name;
        new MaterialAlertDialogBuilder(this).setTitle("Forward " + selectedMsgIds.size() + " messages to").setItems(names, (d, w) -> {
            ChatDbHelper.ChatItem target = chats.get(w);
            for (ChatDbHelper.MessageItem m : adapter.getMessages()) {
                if (selectedMsgIds.contains(m.id)) db.insertMessage(target.id, "↪ " + m.text, true, "You", null, null, m.msgType, m.mediaUri);
            }
            Toast.makeText(this, "Forwarded to " + target.name, Toast.LENGTH_SHORT).show();
            clearMessageSelection();
        }).show();
    }

    private void submitComposer() {
        String text = etMessage.getText().toString().trim(); if (text.isEmpty()) return;
        if (editingMsgId != -1) {
            db.editMessage(editingMsgId, chatId, text);
            ChatDbHelper.MessageItem item = adapter.getMessageAt(editingPos);
            item.text = text; item.isEdited = true; adapter.notifyItemChanged(editingPos);
            if (editingMsgId == pinnedMsgId) refreshPinnedBanner();
            etMessage.setText(""); clearReplyOrEdit();
        } else { sendLocalMessage(text, "text", null); etMessage.setText(""); clearReplyOrEdit(); }
        db.saveDraft(chatId, null);
    }

    @Override protected void onPause() { super.onPause(); if (editingMsgId == -1) { String d = etMessage.getText().toString().trim(); db.saveDraft(chatId, d.isEmpty() ? null : d); } }
    @Override public void finish() { super.finish(); overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out); }
    @Override protected void onDestroy() { super.onDestroy(); handler.removeCallbacksAndMessages(null); }

    private void runInChatSearch(String q) {
        searchMatches.clear(); searchIdx = -1; String needle = q.trim().toLowerCase(Locale.getDefault());
        if (needle.isEmpty()) { tvSearchCount.setText(""); return; }
        List<ChatDbHelper.MessageItem> all = adapter.getMessages();
        for (int i = 0; i < all.size(); i++) if (all.get(i).text != null && all.get(i).text.toLowerCase(Locale.getDefault()).contains(needle)) searchMatches.add(i);
        if (searchMatches.isEmpty()) tvSearchCount.setText("0/0"); else { searchIdx = searchMatches.size() - 1; jumpToSearchMatch(); }
    }

    private void moveSearch(int delta) { if (searchMatches.isEmpty()) return; searchIdx = (searchIdx + delta + searchMatches.size()) % searchMatches.size(); jumpToSearchMatch(); }
    private void jumpToSearchMatch() { tvSearchCount.setText((searchIdx + 1) + "/" + searchMatches.size()); jumpToPos(searchMatches.get(searchIdx)); }
    private void jumpToPos(int pos) { if (pos < 0 || pos >= adapter.getItemCount()) return; rvMessages.smoothScrollToPosition(pos); handler.postDelayed(() -> adapter.flashPosition(pos), 180); }
    private void refreshPinnedBanner() { int idx = adapter.findIndexById(pinnedMsgId); if (idx >= 0) { llPinnedBanner.setVisibility(View.VISIBLE); tvPinnedText.setText(adapter.getMessageAt(idx).text); } else llPinnedBanner.setVisibility(View.GONE); }

    private void handlePickedPhoto(Uri uri) {
        if (uri == null) return;
        try {
            InputStream in = getContentResolver().openInputStream(uri); Bitmap bmp = BitmapFactory.decodeStream(in); if (in != null) in.close(); if (bmp == null) return;
            float scale = Math.min(1f, 960f / Math.max(bmp.getWidth(), bmp.getHeight()));
            Bitmap scaled = scale < 1f ? Bitmap.createScaledBitmap(bmp, Math.round(bmp.getWidth() * scale), Math.round(bmp.getHeight() * scale), true) : bmp;
            File out = new File(getFilesDir(), "img_" + System.currentTimeMillis() + ".jpg");
            FileOutputStream fos = new FileOutputStream(out); scaled.compress(Bitmap.CompressFormat.JPEG, 84, fos); fos.close();
            sendLocalMessage("Photo", "photo", out.getAbsolutePath());
        } catch (Exception e) { Toast.makeText(this, "Could not load photo", Toast.LENGTH_SHORT).show(); }
    }

    private void applySavedAtmosphere() {
        int wp = getSharedPreferences("chat_prefs", MODE_PRIVATE).getInt("wp_" + chatId, 0);
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int[] dark = {0xFF0A1018, 0xFF07191B, 0xFF0B1528, 0xFF131126, 0xFF111418};
        int[] light = {0xFFF5F7FB, 0xFFEBF7F5, 0xFFEBF2FC, 0xFFF2EFFA, 0xFFF3F4F6};
        if (wp < 0 || wp >= dark.length) wp = 0;
        llChatRoot.setBackgroundColor(night ? dark[wp] : light[wp]);
    }

    private void showAtmosphereDialog() {
        String[] names = {"Midnight Ink", "Aurora Emerald", "Deep Sapphire", "Velvet Indigo", "Obsidian Glass"};
        new MaterialAlertDialogBuilder(this).setTitle("Chat Atmosphere").setItems(names, (d, w) -> {
            getSharedPreferences("chat_prefs", MODE_PRIVATE).edit().putInt("wp_" + chatId, w).apply(); applySavedAtmosphere();
        }).show();
    }

    private void sendLocalMessage(String text, String type, String mediaUri) {
        ChatDbHelper.MessageItem saved = db.insertMessage(chatId, text, true, "You", pendingReplySender, pendingReplyText, type, mediaUri);
        adapter.addMessage(saved); rvMessages.smoothScrollToPosition(adapter.getItemCount() - 1);
    }

    private void startRecording() { llComposer.setVisibility(View.GONE); llRecordingBar.setVisibility(View.VISIBLE); recSeconds = 0; tvRecTimer.setText("● Recording 0:00"); handler.postDelayed(recTicker, 1000); }
    private void stopRecording(boolean send) {
        handler.removeCallbacks(recTicker); llRecordingBar.setVisibility(View.GONE); llComposer.setVisibility(View.VISIBLE);
        if (send) { int dur = Math.max(1, recSeconds); String d = String.format(Locale.getDefault(), "%d:%02d", dur / 60, dur % 60); sendLocalMessage("🎙️ Voice (" + d + ")", "voice", d); }
    }

    private BottomSheetDialog createStyledSheet(int layoutRes) {
        BottomSheetDialog sheet = new BottomSheetDialog(this); sheet.setContentView(layoutRes);
        if (sheet.getWindow() != null) sheet.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        sheet.setOnShowListener(d -> { View bs = sheet.findViewById(com.google.android.material.R.id.design_bottom_sheet); if (bs != null) { bs.setBackgroundResource(android.R.color.transparent); BottomSheetBehavior<View> bh = BottomSheetBehavior.from(bs); bh.setDraggable(true); bh.setSkipCollapsed(true); bh.setState(BottomSheetBehavior.STATE_EXPANDED); } });
        return sheet;
    }

    private void showAttachmentSheet() {
        BottomSheetDialog sheet = createStyledSheet(R.layout.sheet_attachments);
        sheet.findViewById(R.id.attPhoto).setOnClickListener(v -> { sheet.dismiss(); photoPicker.launch("image/*"); });
        sheet.findViewById(R.id.attCamera).setOnClickListener(v -> { sheet.dismiss(); sendLocalMessage("📷 Captured Photo", "doc", null); });
        sheet.findViewById(R.id.attFile).setOnClickListener(v -> { sheet.dismiss(); sendLocalMessage("📄 Document · Notes.pdf", "doc", null); });
        sheet.findViewById(R.id.attVoice).setOnClickListener(v -> { sheet.dismiss(); startRecording(); });
        sheet.findViewById(R.id.attLocation).setOnClickListener(v -> { sheet.dismiss(); sendLocalMessage("📍 Location · Kolkata, IN", "doc", null); });
        sheet.findViewById(R.id.attContact).setOnClickListener(v -> { sheet.dismiss(); sendLocalMessage("👤 Contact · " + chatName, "doc", null); });
        sheet.show();
    }

    private void showFloatingMessageMenu(ChatDbHelper.MessageItem msg, int pos) {
        Dialog d = new Dialog(this); d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        View v = getLayoutInflater().inflate(R.layout.popup_message_menu, null); d.setContentView(v);
        if (d.getWindow() != null) { d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); d.getWindow().setDimAmount(0.55f); }
        v.setScaleX(0.9f); v.setScaleY(0.9f); v.setAlpha(0f); v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(180).start();

        int[] rIds = {R.id.r1, R.id.r2, R.id.r3, R.id.r4, R.id.r5, R.id.r6};
        for (int id : rIds) { TextView tv = v.findViewById(id); tv.setOnClickListener(x -> { String p = tv.getText().toString(); String n = p.equals(msg.reaction) ? null : p; db.setReaction(msg.id, n); msg.reaction = n; adapter.notifyItemChanged(pos); d.dismiss(); }); }
        v.findViewById(R.id.actReply).setOnClickListener(x -> { d.dismiss(); startReply(msg); });
        v.findViewById(R.id.actSelect).setOnClickListener(x -> { d.dismiss(); toggleMessageSelection(msg.id); });
        TextView tvFoc = v.findViewById(R.id.tvActFocus); tvFoc.setText(msg.isFocused ? "Remove focus" : "Focus message");
        v.findViewById(R.id.actFocus).setOnClickListener(x -> { msg.isFocused = !msg.isFocused; db.setFocused(msg.id, msg.isFocused); adapter.notifyItemChanged(pos); d.dismiss(); });
        TextView tvPin = v.findViewById(R.id.tvActPin); boolean isThisPinned = (msg.id == pinnedMsgId); tvPin.setText(isThisPinned ? "Unpin message" : "Pin message");
        v.findViewById(R.id.actPin).setOnClickListener(x -> { pinnedMsgId = isThisPinned ? -1 : msg.id; db.setPinnedMsgId(chatId, pinnedMsgId); refreshPinnedBanner(); d.dismiss(); });
        v.findViewById(R.id.actCopy).setOnClickListener(x -> { d.dismiss(); ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE); if (cm != null) { cm.setPrimaryClip(ClipData.newPlainText("Message", msg.text)); Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show(); } });
        View actEdit = v.findViewById(R.id.actEdit); actEdit.setVisibility(msg.isSent && "text".equals(msg.msgType) ? View.VISIBLE : View.GONE);
        actEdit.setOnClickListener(x -> { d.dismiss(); startEdit(msg, pos); });
        v.findViewById(R.id.actForward).setOnClickListener(x -> { d.dismiss(); showForwardDialog(msg); });
        v.findViewById(R.id.actDelete).setOnClickListener(x -> { d.dismiss(); db.deleteMessage(msg.id, chatId); adapter.removeMessageAt(pos); if (msg.id == pinnedMsgId) { pinnedMsgId = -1; db.setPinnedMsgId(chatId, -1); refreshPinnedBanner(); } });
        d.show();
    }

    private void showFocusedMessages() {
        List<ChatDbHelper.MessageItem> list = db.getFocusedMessages(chatId);
        if (list.isEmpty()) { Toast.makeText(this, "No focused messages yet.", Toast.LENGTH_SHORT).show(); return; }
        String[] labels = new String[list.size()]; for (int i = 0; i < list.size(); i++) labels[i] = "★ " + list.get(i).text + " (" + list.get(i).timeText + ")";
        new MaterialAlertDialogBuilder(this).setTitle("Focused Messages").setItems(labels, (d, w) -> jumpToPos(adapter.findIndexById(list.get(w).id))).show();
    }

    private void showProfileSheet() {
        BottomSheetDialog sheet = createStyledSheet(R.layout.sheet_profile);
        TextView tvAv = sheet.findViewById(R.id.tvProfAvatar), tvNm = sheet.findViewById(R.id.tvProfName), tvSt = sheet.findViewById(R.id.tvProfStatus);
        TextView btnPin = sheet.findViewById(R.id.btnProfPin), btnMute = sheet.findViewById(R.id.btnProfMute), btnArch = sheet.findViewById(R.id.btnProfArchive);
        tvAv.setText(ChatDbHelper.getInitials(chatName)); ((GradientDrawable) tvAv.getBackground().mutate()).setColor(avatarColor);
        tvNm.setText(chatName); tvSt.setText(isGroup ? "Group · 3 members" : (isOnline ? "Active now" : "Private local vault"));
        btnPin.setText(isPinned ? "Unpin" : "Pin"); btnMute.setText(isMuted ? "Quiet: On" : "Quiet Mode"); btnArch.setText(isArchived ? "Unarchive" : "Archive");
        btnPin.setOnClickListener(v -> { isPinned = !isPinned; db.setPinned(chatId, isPinned); sheet.dismiss(); });
        btnMute.setOnClickListener(v -> { isMuted = !isMuted; db.setMuted(chatId, isMuted); sheet.dismiss(); });
        btnArch.setOnClickListener(v -> { isArchived = !isArchived; db.setArchived(chatId, isArchived); sheet.dismiss(); finish(); });
        sheet.findViewById(R.id.btnProfMedia).setOnClickListener(v -> { sheet.dismiss(); MediaGalleryHelper.show(this, db, chatId); });
        sheet.show();
    }

    private void showForwardDialog(ChatDbHelper.MessageItem msg) {
        List<ChatDbHelper.ChatItem> chats = db.searchChats("", "all"); String[] names = new String[chats.size()];
        for (int i = 0; i < chats.size(); i++) names[i] = chats.get(i).name;
        new MaterialAlertDialogBuilder(this).setTitle("Forward to").setItems(names, (d, w) -> {
            ChatDbHelper.ChatItem t = chats.get(w); db.insertMessage(t.id, "↪ " + msg.text, true, "You", null, null, msg.msgType, msg.mediaUri);
            Toast.makeText(this, "Forwarded to " + t.name, Toast.LENGTH_SHORT).show();
        }).show();
    }

    private void showChatMenu(View anchor) {
        PopupMenu p = new PopupMenu(this, anchor);
        p.getMenu().add(0, 7, 0, "Search in chat"); p.getMenu().add(0, 8, 1, "Focused messages ★");
        p.getMenu().add(0, 1, 2, "Chat atmosphere"); p.getMenu().add(0, 2, 3, "Media & files");
        p.getMenu().add(0, 3, 4, isPinned ? "Unpin chat" : "Pin chat"); p.getMenu().add(0, 4, 5, isMuted ? "Disable Quiet Mode" : "Enable Quiet Mode");
        p.getMenu().add(0, 5, 6, isArchived ? "Unarchive chat" : "Archive chat"); p.getMenu().add(0, 6, 7, "Clear chat");
        p.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == 7) { llChatSearchBar.setVisibility(View.VISIBLE); etChatSearch.requestFocus(); return true; }
            if (id == 8) { showFocusedMessages(); return true; }
            if (id == 1) { showAtmosphereDialog(); return true; }
            if (id == 2) { MediaGalleryHelper.show(this, db, chatId); return true; }
            if (id == 3) { isPinned = !isPinned; db.setPinned(chatId, isPinned); return true; }
            if (id == 4) { isMuted = !isMuted; db.setMuted(chatId, isMuted); return true; }
            if (id == 5) { isArchived = !isArchived; db.setArchived(chatId, isArchived); finish(); return true; }
            if (id == 6) { new MaterialAlertDialogBuilder(this).setTitle("Clear chat?").setPositiveButton("Clear", (d, w) -> { db.clearChatMessages(chatId); adapter.clearAll(); pinnedMsgId = -1; refreshPinnedBanner(); }).setNegativeButton("Cancel", null).show(); return true; }
            return false;
        });
        p.show();
    }

    private void setupSwipeGestures() {
        float dens = getResources().getDisplayMetrics().density, maxRight = 70 * dens, maxLeft = 74 * dens;
        Paint cp = new Paint(Paint.ANTI_ALIAS_FLAG); cp.setColor(0xFF2684FF);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG); tp.setColor(ContextCompat.getColor(this, R.color.text_secondary)); tp.setTextSize(11.5f * dens); tp.setTextAlign(Paint.Align.RIGHT);
        Drawable icon = ContextCompat.getDrawable(this, R.drawable.ic_reply);

        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override public int getSwipeDirs(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder vh) { return selectedMsgIds.isEmpty() ? super.getSwipeDirs(r, vh) : 0; }
            @Override public boolean onMove(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder v, @NonNull RecyclerView.ViewHolder t) { return false; }
            @Override public float getSwipeThreshold(@NonNull RecyclerView.ViewHolder vh) { return 0.22f; }
            @Override public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder vh, float dX, float dY, int s, boolean a) {
                View v = vh.itemView;
                if (dX > 0) {
                    float cl = Math.min(dX, maxRight);
                    if (cl > 14 * dens && icon != null) {
                        float al = Math.min(1f, cl / maxRight); float cx = v.getLeft() + 26 * dens, cy = v.getTop() + v.getHeight() / 2f;
                        cp.setAlpha((int) (220 * al)); c.drawCircle(cx, cy, 15 * dens, cp);
                        int hf = (int) (9 * dens); icon.setTint(Color.WHITE); icon.setAlpha((int) (255 * al));
                        icon.setBounds((int) cx - hf, (int) cy - hf, (int) cx + hf, (int) cy + hf); icon.draw(c);
                    }
                    super.onChildDraw(c, r, vh, cl, dY, s, a);
                } else if (dX < 0) {
                    float cl = Math.max(dX, -maxLeft);
                    int pos = vh.getBindingAdapterPosition();
                    if (pos != RecyclerView.NO_POSITION && -cl > 10 * dens) {
                        float al = Math.min(1f, -cl / maxLeft);
                        tp.setAlpha((int) (255 * al));
                        c.drawText(adapter.getMessageAt(pos).timeText, v.getRight() - 12 * dens, v.getTop() + (v.getHeight() / 2f) + 4 * dens, tp);
                    }
                    super.onChildDraw(c, r, vh, cl, dY, s, a);
                } else super.onChildDraw(c, r, vh, 0f, dY, s, a);
            }
            @Override public void clearView(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder vh) { super.clearView(r, vh); vh.itemView.setTranslationX(0f); }
            @Override public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int dir) {
                int pos = vh.getBindingAdapterPosition(); if (pos == RecyclerView.NO_POSITION) return;
                adapter.notifyItemChanged(pos);
                if (dir == ItemTouchHelper.RIGHT) { vh.itemView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); startReply(adapter.getMessageAt(pos)); }
            }
        }).attachToRecyclerView(rvMessages);
    }

    private void startReply(ChatDbHelper.MessageItem msg) {
        editingMsgId = -1; editingPos = -1;
        pendingReplySender = msg.isSent ? "You" : (msg.senderName != null ? msg.senderName : chatName);
        pendingReplyText = "photo".equals(msg.msgType) ? "🖼️ Photo" : msg.text;
        tvReplySender.setText(pendingReplySender); tvReplyText.setText(pendingReplyText); llReplyBar.setVisibility(View.VISIBLE); etMessage.requestFocus();
    }

    private void startEdit(ChatDbHelper.MessageItem msg, int pos) {
        pendingReplySender = null; pendingReplyText = null; editingMsgId = msg.id; editingPos = pos;
        tvReplySender.setText("Editing message"); tvReplyText
.setText(msg.text);
        llReplyBar.setVisibility(View.VISIBLE); etMessage.setText(msg.text); etMessage.setSelection(msg.text.length()); etMessage.requestFocus();
    }

    private void clearReplyOrEdit() { pendingReplySender = null; pendingReplyText = null; editingMsgId = -1; editingPos = -1; llReplyBar.setVisibility(View.GONE); }
}
