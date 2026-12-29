package com.example.mychatapp;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    private ChatDbHelper db;
    private ChatAdapter adapter;
    private LinearLayout llHeaderNormal, llHeaderSearch;
    private EditText etSearch;
    private ImageButton btnClearSearch;
    private TextView tvEmpty;
    private boolean isSearchOpen = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        db = new ChatDbHelper(this);

        llHeaderNormal = findViewById(R.id.llHeaderNormal);
        llHeaderSearch = findViewById(R.id.llHeaderSearch);
        etSearch = findViewById(R.id.etSearch);
        btnClearSearch = findViewById(R.id.btnClearSearch);
        tvEmpty = findViewById(R.id.tvEmpty);

        ImageButton btnSearch = findViewById(R.id.btnSearch);
        ImageButton btnCloseSearch = findViewById(R.id.btnCloseSearch);
        RecyclerView rvChats = findViewById(R.id.rvChats);
        rvChats.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ChatAdapter(db.getAllChats(), this::openChat, this::confirmDeleteChat);
        rvChats.setAdapter(adapter);

        FloatingActionButton fab = findViewById(R.id.fabNewChat);
        fab.setOnClickListener(v -> showNewChatDialog());
        btnSearch.setOnClickListener(v -> openSearch());
        btnCloseSearch.setOnClickListener(v -> closeSearch());
        btnClearSearch.setOnClickListener(v -> etSearch.setText(""));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                btnClearSearch.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);
                refreshChats(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (isSearchOpen) closeSearch();
                else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshChats(isSearchOpen ? etSearch.getText().toString() : "");
    }

    private void refreshChats(String query) {
        List<ChatDbHelper.ChatItem> items = db.searchChats(query);
        adapter.updateData(items);
        tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void openSearch() {
        isSearchOpen = true;
        llHeaderNormal.setVisibility(View.GONE);
        llHeaderSearch.setVisibility(View.VISIBLE);
        etSearch.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(etSearch, InputMethodManager.SHOW_IMPLICIT);
    }

    private void closeSearch() {
        isSearchOpen = false;
        etSearch.setText("");
        llHeaderSearch.setVisibility(View.GONE);
        llHeaderNormal.setVisibility(View.VISIBLE);
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(etSearch.getWindowToken(), 0);
        refreshChats("");
    }

    private void openChat(ChatDbHelper.ChatItem chat) {
        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra("chat_id", chat.id);
        intent.putExtra("chat_name", chat.name);
        intent.putExtra("avatar_color", chat.avatarColor);
        startActivity(intent);
    }

    private void confirmDeleteChat(ChatDbHelper.ChatItem chat) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete chat?")
                .setMessage("Delete \"" + chat.name + "\" and all its messages?")
                .setPositiveButton("Delete", (d, w) -> {
                    db.deleteChat(chat.id);
                    refreshChats(isSearchOpen ? etSearch.getText().toString() : "");
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showNewChatDialog() {
        EditText input = new EditText(this);
        input.setHint("Contact name");
        input.setTextColor(0xFFE9EDEF);
        input.setHintTextColor(0xFF8696A0);
        input.setSingleLine(true);

        FrameLayout container = new FrameLayout(this);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(input);

        new MaterialAlertDialogBuilder(this)
                .setTitle("New Chat")
                .setView(container)
                .setPositiveButton("Start", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (!name.isEmpty()) {
                        ChatDbHelper.ChatItem created = db.createChat(name);
                        refreshChats("");
                        openChat(created);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
