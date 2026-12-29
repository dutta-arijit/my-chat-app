package com.example.mychatapp;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.List;

public class ChatActivity extends AppCompatActivity {
    private ChatDbHelper db;
    private MessageAdapter adapter;
    private long chatId;
    private String chatName;
    private boolean isPinned;
    private LinearLayout llReplyBar;
    private TextView tvReplySender, tvReplyText;
    private EditText etMessage;
    private String pendingReplySender = null;
    private String pendingReplyText = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        db = new ChatDbHelper(this);
        chatId = getIntent().getLongExtra("chat_id", -1);
        chatName = getIntent().getStringExtra("chat_name");
        if (chatName == null) chatName = "Chat";
        int avatarColor = getIntent().getIntExtra("avatar_color", 0xFF008069);
        isPinned = getIntent().getBooleanExtra("is_pinned", false);
        boolean isOnline = getIntent().getBooleanExtra("is_online", true);

        TextView tvAvatar = findViewById(R.id.tvChatAvatar);
        TextView tvName = findViewById(R.id.tvChatName);
        TextView tvStatus = findViewById(R.id.tvChatStatus);
        RecyclerView rvMessages = findViewById(R.id.rvMessages);
        ImageButton btnScrollBottom = findViewById(R.id.btnScrollBottom);
        llReplyBar = findViewById(R.id.llReplyBar);
        tvReplySender = findViewById(R.id.tvReplySender);
        tvReplyText = findViewById(R.id.tvReplyText);
        etMessage = findViewById(R.id.etMessage);
        ImageButton btnSend = findViewById(R.id.btnSend);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnCancelReply).setOnClickListener(v -> clearReply());
        findViewById(R.id.btnMore).setOnClickListener(this::showChatMenu);

        tvName.setText(chatName);
        tvAvatar.setText(ChatDbHelper.getInitials(chatName));
        ((GradientDrawable) tvAvatar.getBackground().mutate()).setColor(avatarColor);
        tvStatus.setText("Saved Messages".equals(chatName) ? "local storage" : (isOnline ? "online" : "last seen recently"));

        List<ChatDbHelper.MessageItem> messages = db.getMessages(chatId);
        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        rvMessages.setLayoutManager(lm);
        adapter = new MessageAdapter(messages, this::showMessageOptions);
        rvMessages.setAdapter(adapter);

        rvMessages.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                int lastVisible = lm.findLastVisibleItemPosition();
                boolean showBtn = adapter.getItemCount() > 0 && lastVisible < adapter.getItemCount() - 2;
                btnScrollBottom.setVisibility(showBtn ? View.VISIBLE : View.GONE);
            }
        });

        btnScrollBottom.setOnClickListener(v -> {
            if (adapter.getItemCount() > 0) rvMessages.smoothScrollToPosition(adapter.getItemCount() - 1);
        });

        rvMessages.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (b < ob && adapter.getItemCount() > 0) {
                rvMessages.post(() -> rvMessages.scrollToPosition(adapter.getItemCount() - 1));
            }
        });

        setupSwipeToReply(rvMessages);

        btnSend.setAlpha(0.45f);
        etMessage.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                btnSend.setAlpha(s.toString().trim().isEmpty() ? 0.45f : 1.0f);
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        btnSend.setOnClickListener(v -> {
            String text = etMessage.getText().toString().trim();
            if (!text.isEmpty()) {
                ChatDbHelper.MessageItem saved = db.insertMessage(chatId, text, true, pendingReplySender, pendingReplyText);
                adapter.addMessage(saved);
                rvMessages.smoothScrollToPosition(adapter.getItemCount() - 1);
                etMessage.setText("");
                clearReply();
            }
        });
    }

    private void showChatMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, isPinned ? "Unpin chat" : "Pin chat");
        popup.getMenu().add(0, 2, 1, "Clear chat");
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) {
                isPinned = !isPinned;
                db.setPinned(chatId, isPinned);
                Toast.makeText(this, isPinned ? "Pinned" : "Unpinned", Toast.LENGTH_SHORT).show();
                return true;
            } else if (item.getItemId() == 2) {
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Clear chat?")
                        .setMessage("Remove all messages in this chat?")
                        .setPositiveButton("Clear", (d, w) -> {
                            db.clearChatMessages(chatId);
                            adapter.clearAll();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void setupSwipeToReply(RecyclerView rvMessages) {
        float maxDx = 72 * getResources().getDisplayMetrics().density;
        ItemTouchHelper.SimpleCallback callback = new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.RIGHT) {
            @Override public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh, @NonNull RecyclerView.ViewHolder target) { return false; }
            @Override public float getSwipeThreshold(@NonNull RecyclerView.ViewHolder viewHolder) { return 0.2f; }
            @Override public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh, float dX, float dY, int actionState, boolean isCurrentlyActive) {
                super.onChildDraw(c, rv, vh, Math.min(dX, maxDx), dY, actionState, isCurrentlyActive);
            }
            @Override public void clearView(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
                super.clearView(rv, vh);
                vh.itemView.setTranslationX(0f);
            }
            @Override public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) {
                int pos = vh.getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    vh.itemView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    ChatDbHelper.MessageItem msg = adapter.getMessageAt(pos);
                    adapter.notifyItemChanged(pos);
                    startReply(msg);
                }
            }
        };
        new ItemTouchHelper(callback).attachToRecyclerView(rvMessages);
    }

    private void startReply(ChatDbHelper.MessageItem msg) {
        pendingReplySender = msg.isSent ? "You" : chatName;
        pendingReplyText = msg.text;
        tvReplySender.setText(pendingReplySender);
        tvReplyText.setText(pendingReplyText);
        llReplyBar.setVisibility(View.VISIBLE);
        etMessage.requestFocus();
    }

    private void clearReply() {
        pendingReplySender = null;
        pendingReplyText = null;
        llReplyBar.setVisibility(View.GONE);
    }

    private void showMessageOptions(ChatDbHelper.MessageItem msg, int position) {
        String[] options = {"Reply", "Copy", "Delete"};
        new MaterialAlertDialogBuilder(this)
                .setItems(options, (dialog, which) -> {
                    if (which == 0) startReply(msg);
                    else if (which == 1) {
                        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setPrimaryClip(ClipData.newPlainText("Message", msg.text));
                            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
                        }
                    } else if (which == 2) {
                        db.deleteMessage(msg.id, chatId);
                        adapter.removeMessageAt(position);
                    }
                })
                .show();
    }
}
