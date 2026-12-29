package com.example.mychatapp;

import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class ChatActivity extends AppCompatActivity {
    private ChatDbHelper db;
    private MessageAdapter adapter;
    private long chatId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        db = new ChatDbHelper(this);
        chatId = getIntent().getLongExtra("chat_id", -1);
        String chatName = getIntent().getStringExtra("chat_name");
        int avatarColor = getIntent().getIntExtra("avatar_color", 0xFF008069);

        ImageButton btnBack = findViewById(R.id.btnBack);
        TextView tvAvatar = findViewById(R.id.tvChatAvatar);
        TextView tvName = findViewById(R.id.tvChatName);
        TextView tvStatus = findViewById(R.id.tvChatStatus);
        RecyclerView rvMessages = findViewById(R.id.rvMessages);
        EditText etMessage = findViewById(R.id.etMessage);
        ImageButton btnSend = findViewById(R.id.btnSend);

        btnBack.setOnClickListener(v -> finish());
        tvName.setText(chatName);
        tvAvatar.setText(ChatDbHelper.getInitials(chatName));
        GradientDrawable bg = (GradientDrawable) tvAvatar.getBackground().mutate();
        bg.setColor(avatarColor);

        if ("Saved Messages".equals(chatName)) {
            tvStatus.setText("local storage");
        } else {
            tvStatus.setText("online");
        }

        List<ChatDbHelper.MessageItem> messages = db.getMessages(chatId);
        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        rvMessages.setLayoutManager(lm);
        adapter = new MessageAdapter(messages);
        rvMessages.setAdapter(adapter);

        btnSend.setOnClickListener(v -> {
            String text = etMessage.getText().toString().trim();
            if (!text.isEmpty()) {
                ChatDbHelper.MessageItem saved = db.insertMessage(chatId, text, true);
                adapter.addMessage(saved);
                rvMessages.smoothScrollToPosition(adapter.getItemCount() - 1);
                etMessage.setText("");
            }
        });
    }
}
