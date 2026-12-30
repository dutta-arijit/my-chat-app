package com.example.mychatapp;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.transition.TransitionManager;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends AppCompatActivity {
    private ChatDbHelper db;
    private ChatAdapter adapter;
    private LinearLayout llMainRoot, llHeaderNormal, llHeaderSelection, llSearchAndFilters, llSearchWrap, llEmpty;
    private EditText etSearch;
    private ImageButton btnClearSearch;
    private TextView tvSelectCount, tvEmptyIcon, tvEmptyTitle, tvEmptySub;
    private TextView chipAll, chipUnread, chipPersonal, chipGroups, chipArchived;
    private String activeFilter = "all";
    private boolean isSearchBarVisible = true;
    private final Set<Long> selectedIds = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        db = new ChatDbHelper(this);

        llMainRoot = findViewById(R.id.llMainRoot);
        llHeaderNormal = findViewById(R.id.llHeaderNormal);
        llHeaderSelection = findViewById(R.id.llHeaderSelection);
        llSearchAndFilters = findViewById(R.id.llSearchAndFilters);
        llSearchWrap = findViewById(R.id.llSearchWrap);
        llEmpty = findViewById(R.id.llEmpty);
        etSearch = findViewById(R.id.etSearch);
        btnClearSearch = findViewById(R.id.btnClearSearch);
        tvSelectCount = findViewById(R.id.tvSelectCount);
        tvEmptyIcon = findViewById(R.id.tvEmptyIcon);
        tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        tvEmptySub = findViewById(R.id.tvEmptySub);
        chipAll = findViewById(R.id.chipAll);
        chipUnread = findViewById(R.id.chipUnread);
        chipPersonal = findViewById(R.id.chipPersonal);
        chipGroups = findViewById(R.id.chipGroups);
        chipArchived = findViewById(R.id.chipArchived);

        RecyclerView rvChats = findViewById(R.id.rvChats);
        rvChats.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ChatAdapter(db.searchChats("", activeFilter), new ChatAdapter.Listener() {
            @Override public void onChatClick(ChatDbHelper.ChatItem chat) {
                if (!selectedIds.isEmpty()) toggleSelect(chat.id);
                else openChat(chat);
            }
            @Override public void onChatLongClick(ChatDbHelper.ChatItem chat) { toggleSelect(chat.id); }
            @Override public void onAvatarClick(ChatDbHelper.ChatItem chat) { showProfileSheet(chat); }
        });
        rvChats.setAdapter(adapter);
        setupChatSwipes(rvChats);

        rvChats.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                if (!selectedIds.isEmpty() || etSearch.hasFocus() || etSearch.length() > 0) return;
                if (dy > 14 && isSearchBarVisible && rv.canScrollVertically(-1)) setSearchBarVisible(false);
                else if ((dy < -14 || !rv.canScrollVertically(-1)) && !isSearchBarVisible) setSearchBarVisible(true);
            }
        });

        findViewById(R.id.btnSettings).setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        findViewById(R.id.fabNewChat).setOnClickListener(v -> showNewChatSheet());
        btnClearSearch.setOnClickListener(v -> etSearch.setText(""));
        findViewById(R.id.btnCancelSelect).setOnClickListener(v -> clearSelection());
        findViewById(R.id.btnSelPin).setOnClickListener(v -> bulkPin());
        findViewById(R.id.btnSelMute).setOnClickListener(v -> bulkMute());
        findViewById(R.id.btnSelArchive).setOnClickListener(v -> bulkArchive());
        findViewById(R.id.btnSelDelete).setOnClickListener(v -> bulkDelete());

        chipAll.setOnClickListener(v -> setFilter("all"));
        chipUnread.setOnClickListener(v -> setFilter("unread"));
        chipPersonal.setOnClickListener(v -> setFilter("personal"));
        chipGroups.setOnClickListener(v -> setFilter("groups"));
        chipArchived.setOnClickListener(v -> setFilter("archived"));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                btnClearSearch.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);
                refreshChats();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (!selectedIds.isEmpty()) clearSelection();
                else if (etSearch.getText().length() > 0) etSearch.setText("");
                else { setEnabled(false); getOnBackPressedDispatcher().onBackPressed(); }
            }
        });
    }

    @Override protected void onResume() { super.onResume(); refreshChats(); }

    private void setSearchBarVisible(boolean show) {
        isSearchBarVisible = show;
        TransitionManager.beginDelayedTransition(llMainRoot);
        llSearchWrap.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void setupChatSwipes(RecyclerView rv) {
        Paint paint = new Paint();
        Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(34f);
        textPaint.setFakeBoldText(true);

        ItemTouchHelper.SimpleCallback cb = new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override public int getSwipeDirs(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder vh) {
                return selectedIds.isEmpty() ? super.getSwipeDirs(r, vh) : 0;
            }
            @Override public boolean onMove(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder v, @NonNull RecyclerView.ViewHolder t) { return false; }
            @Override public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder vh, float dX, float dY, int state, boolean active) {
                View v = vh.itemView;
                if (dX > 0) {
                    paint.setColor(0xFF00B894);
                    c.drawRect(v.getLeft(), v.getTop(), v.getLeft() + dX, v.getBottom(), paint);
                    if (dX > 90) c.drawText("Pin", v.getLeft() + 44, v.getTop() + (v.getHeight() / 2f) + 12, textPaint);
                } else if (dX < 0) {
                    boolean inArch = "archived".equals(activeFilter);
                    paint.setColor(inArch ? 0xFFEF4444 : 0xFF475569);
                    c.drawRect(v.getRight() + dX, v.getTop(), v.getRight(), v.getBottom(), paint);
                    if (-dX > 120) c.drawText(inArch ? "Delete" : "Archive", v.getRight() - 175, v.getTop() + (v.getHeight() / 2f) + 12, textPaint);
                }
                super.onChildDraw(c, r, vh, dX, dY, state, active);
            }
            @Override public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int dir) {
                int pos = vh.getBindingAdapterPosition();
                if (pos == RecyclerView.NO_POSITION) return;
                ChatDbHelper.ChatItem chat = adapter.getItem(pos);
                adapter.notifyItemChanged(pos);
                if (dir == ItemTouchHelper.RIGHT) {
                    db.setPinned(chat.id, !chat.isPinned);
                    refreshChats();
                } else if ("archived".equals(activeFilter)) {
                    new MaterialAlertDialogBuilder(MainActivity.this)
                            .setTitle("Delete chat?").setMessage("Delete \"" + chat.name + "\" permanently?")
                            .setPositiveButton("Delete", (d, w) -> { db.deleteChat(chat.id); refreshChats(); })
                            .setNegativeButton("Cancel", null).show();
                } else {
                    db.setArchived(chat.id, true);
                    refreshChats();
                    Snackbar.make(findViewById(android.R.id.content), chat.name + " archived", Snackbar.LENGTH_LONG)
                            .setAction("Undo", v -> { db.setArchived(chat.id, false); refreshChats(); }).show();
                }
            }
        };
        new ItemTouchHelper(cb).attachToRecyclerView(rv);
    }

    private void toggleSelect(long id) {
        if (selectedIds.contains(id)) selectedIds.remove(id); else selectedIds.add(id);
        boolean active = !selectedIds.isEmpty();
        TransitionManager.beginDelayedTransition(llMainRoot);
        llHeaderSelection.setVisibility(active ? View.VISIBLE : View.GONE);
        llHeaderNormal.setVisibility(active ? View.GONE : View.VISIBLE);
        llSearchAndFilters.setVisibility(active ? View.GONE : View.VISIBLE);
        tvSelectCount.setText(selectedIds.size() + " selected");
        adapter.setSelectedIds(selectedIds);
    }

    private void clearSelection() {
        selectedIds.clear();
        TransitionManager.beginDelayedTransition(llMainRoot);
        llHeaderSelection.setVisibility(View.GONE);
        llHeaderNormal.setVisibility(View.VISIBLE);
        llSearchAndFilters.setVisibility(View.VISIBLE);
        adapter.setSelectedIds(selectedIds);
    }

    private void bulkPin() {
        List<ChatDbHelper.ChatItem> current = db.searchChats("", activeFilter);
        boolean allPinned = true;
        for (ChatDbHelper.ChatItem c : current) if (selectedIds.contains(c.id) && !c.isPinned) allPinned = false;
        for (long id : selectedIds) db.setPinned(id, !allPinned);
        Toast.makeText(this, allPinned ? "Unpinned" : "Pinned", Toast.LENGTH_SHORT).show();
        clearSelection(); refreshChats();
    }

    private void bulkMute() {
        List<ChatDbHelper.ChatItem> current = db.searchChats("", activeFilter);
        boolean allMuted = true;
        for (ChatDbHelper.ChatItem c : current) if (selectedIds.contains(c.id) && !c.isMuted) allMuted = false;
        for (long id : selectedIds) db.setMuted(id, !allMuted);
        Toast.makeText(this, allMuted ? "Unmuted" : "Muted", Toast.LENGTH_SHORT).show();
        clearSelection(); refreshChats();
    }

    private void bulkArchive() {
        boolean unarchive = "archived".equals(activeFilter);
        for (long id : selectedIds) db.setArchived(id, !unarchive);
        Toast.makeText(this, unarchive ? "Moved to Chats" : "Archived", Toast.LENGTH_SHORT).show();
        clearSelection(); refreshChats();
    }

    private void bulkDelete() {
        new MaterialAlertDialogBuilder(this).setTitle("Delete " + selectedIds.size() + " chats?")
                .setPositiveButton("Delete", (d, w) -> { for (long id : selectedIds) db.deleteChat(id); clearSelection(); refreshChats(); })
                .setNegativeButton("Cancel", null).show();
    }

    private void toggleTheme() {
        SharedPreferences prefs = getSharedPreferences("chat_prefs", MODE_PRIVATE);
        boolean nextDark = !prefs.getBoolean("is_dark", true);
        prefs.edit().putBoolean("is_dark", nextDark).apply();
        AppCompatDelegate.setDefaultNightMode(nextDark ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
    }

    private void setFilter(String filter) {
        activeFilter = filter;
        styleChip(chipAll, "all".equals(filter));
        styleChip(chipUnread, "unread".equals(filter));
        styleChip(chipPersonal, "personal".equals(filter));
        styleChip(chipGroups, "groups".equals(filter));
        styleChip(chipArchived, "archived".equals(filter));
        refreshChats();
    }

    private void styleChip(TextView chip, boolean active) {
        chip.setBackgroundResource(active ? R.drawable.bg_chip_active : R.drawable.bg_chip);
        chip.setTextColor(ContextCompat.getColor(this, active ? R.color.chip_text_active : R.color.text_secondary));
    }

    private void refreshChats() {
        String q = etSearch.getText().toString();
        List<ChatDbHelper.ChatItem> items = db.searchChats(q, activeFilter);
        adapter.updateData(items);
        if (items.isEmpty()) {
            llEmpty.setVisibility(View.VISIBLE);
            if (!q.trim().isEmpty()) {
                tvEmptyIcon.setText("🔍"); tvEmptyTitle.setText("No matches"); tvEmptySub.setText("Try another name or keyword");
            } else if ("unread".equals(activeFilter)) {
                tvEmptyIcon.setText("✓"); tvEmptyTitle.setText("All caught up"); tvEmptySub.setText("No unread conversations right now");
            } else if ("groups".equals(activeFilter)) {
                tvEmptyIcon.setText("👥"); tvEmptyTitle.setText("No groups yet"); tvEmptySub.setText("Tap + and choose Group to create one");
            } else if ("archived".equals(activeFilter)) {
                tvEmptyIcon.setText("📦"); tvEmptyTitle.setText("No archived chats"); tvEmptySub.setText("Swipe left on any chat to archive it");
            } else {
                tvEmptyIcon.setText("💬"); tvEmptyTitle.setText("No conversations"); tvEmptySub.setText("Tap + to start a new chat");
            }
        } else {
            llEmpty.setVisibility(View.GONE);
        }
    }

    private void openChat(ChatDbHelper.ChatItem chat) {
        if (chat.unreadCount > 0) db.setUnreadCount(chat.id, 0);
        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra("chat_id", chat.id); intent.putExtra("chat_name", chat.name);
        intent.putExtra("avatar_color", chat.avatarColor); intent.putExtra("is_pinned", chat.isPinned);
        intent.putExtra("is_muted", chat.isMuted); intent.putExtra("is_online", chat.isOnline);
        intent.putExtra("is_group", chat.isGroup); intent.putExtra("is_archived", chat.isArchived);
        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    private BottomSheetDialog createStyledSheet(int layoutRes) {
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        sheet.setContentView(layoutRes);
        if (sheet.getWindow() != null) {
            sheet.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        sheet.setOnShowListener(d -> {
            View bs = sheet.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bs != null) {
                bs.setBackgroundResource(android.R.color.transparent);
                BottomSheetBehavior<View> bh = BottomSheetBehavior.from(bs);
                bh.setDraggable(true);
                bh.setSkipCollapsed(true);
                bh.setState(BottomSheetBehavior.STATE_EXPANDED);
            }
        });
        return sheet;
    }

    private void showNewChatSheet() {
        BottomSheetDialog sheet = createStyledSheet(R.layout.sheet_new_chat);
        TextView tvAvatar = sheet.findViewById(R.id.tvNewAvatar);
        TextView tvSub = sheet.findViewById(R.id.tvNewSubtitle);
        TextView btnPersonal = sheet.findViewById(R.id.btnTypePersonal);
        TextView btnGroup = sheet.findViewById(R.id.btnTypeGroup);
        EditText etName = sheet.findViewById(R.id.etNewChatName);
        LinearLayout llSuggestions = sheet.findViewById(R.id.llSuggestions);
        TextView tvSuggestHeader = sheet.findViewById(R.id.tvSuggestHeader);
        TextView btnCreate = sheet.findViewById(R.id.btnCreateChat);

        final boolean[] isGroup = {false};
        final int[] pickedColor = {ChatDbHelper.AVATAR_COLORS[0]};
        ((GradientDrawable) tvAvatar.getBackground().mutate()).setColor(pickedColor[0]);

        int[] colIds = {R.id.col1, R.id.col2, R.id.col3, R.id.col4, R.id.col5};
        for (int i = 0; i < colIds.length; i++) {
            int color = ChatDbHelper.AVATAR_COLORS[i];
            View dot = sheet.findViewById(colIds[i]);
            ((GradientDrawable) dot.getBackground().mutate()).setColor(color);
            dot.setOnClickListener(v -> {
                pickedColor[0] = color;
                ((GradientDrawable) tvAvatar.getBackground().mutate()).setColor(color);
            });
        }

        List<ChatDbHelper.ChatItem> existing = db.searchChats("", "all");
        Runnable renderSuggestions = () -> {
            llSuggestions.removeAllViews();
            String q = etName.getText().toString().trim().toLowerCase(Locale.getDefault());
            int count = 0;
            for (ChatDbHelper.ChatItem c : existing) {
                if (c.isGroup != isGroup[0]) continue;
                if (!q.isEmpty() && !c.name.toLowerCase(Locale.getDefault()).contains(q)) continue;
                if (count >= 3) break;
                TextView row = new TextView(this);
                row.setText("  •  " + c.name);
                row.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
                row.setTextSize(14f);
                row.setPadding(8, 16, 8, 16);
                row.setOnClickListener(v -> { sheet.dismiss(); openChat(c); });
                llSuggestions.addView(row);
                count++;
            }
            tvSuggestHeader.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
        };
        renderSuggestions.run();

        btnPersonal.setOnClickListener(v -> {
            isGroup[0] = false; styleChip(btnPersonal, true); styleChip(btnGroup, false);
            etName.setHint("Search or enter contact name..."); tvSub.setText("Pick a contact or start a new chat");
            btnCreate.setText("Start Chat"); renderSuggestions.run();
        });
        btnGroup.setOnClickListener(v -> {
            isGroup[0] = true; styleChip(btnPersonal, false); styleChip(btnGroup, true);
            etName.setHint("Enter group name..."); tvSub.setText("Create a group conversation");
            btnCreate.setText("Create Group"); renderSuggestions.run();
        });

        etName.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                String t = s.toString().trim();
                boolean valid = t.length() >= 1;
                btnCreate.setEnabled(valid);
                btnCreate.setAlpha(valid ? 1.0f : 0.4f);
                tvAvatar.setText(valid ? ChatDbHelper.getInitials(t) : "?");
                renderSuggestions.run();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        btnCreate.setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            if (!name.isEmpty()) {
                sheet.dismiss();
                ChatDbHelper.ChatItem created = db.createChat(name, isGroup[0], pickedColor[0]);
                refreshChats();
                openChat(created);
            }
        });
        sheet.show();
    }

    private void showProfileSheet(ChatDbHelper.ChatItem chat) {
        BottomSheetDialog sheet = createStyledSheet(R.layout.sheet_profile);
        TextView tvAv = sheet.findViewById(R.id.tvProfAvatar);
        TextView tvNm = sheet.findViewById(R.id.tvProfName);
        TextView tvSt = sheet.findViewById(R.id.tvProfStatus);
        TextView btnPin = sheet.findViewById(R.id.btnProfPin);
        TextView btnMute = sheet.findViewById(R.id.btnProfMute);
        TextView btnArchive = sheet.findViewById(R.id.btnProfArchive);

        tvAv.setText(ChatDbHelper.getInitials(chat.name));
        ((GradientDrawable) tvAv.getBackground().mutate()).setColor(chat.avatarColor);
        tvNm.setText(chat.name);
        tvSt.setText(chat.isGroup ? "Group conversation" : (chat.isOnline ? "online" : "local storage"));
        btnPin.setText(chat.isPinned ? "Unpin" : "Pin");
        btnMute.setText(chat.isMuted ? "Unmute" : "Mute");
        btnArchive.setText(chat.isArchived ? "Unarchive" : "Archive");

        btnPin.setOnClickListener(v -> { db.setPinned(chat.id, !chat.isPinned); sheet.dismiss(); refreshChats(); });
        btnMute.setOnClickListener(v -> { db.setMuted(chat.id, !chat.isMuted); sheet.dismiss(); refreshChats(); });
        btnArchive.setOnClickListener(v -> { db.setArchived(chat.id, !chat.isArchived); sheet.dismiss(); refreshChats(); });
        sheet.findViewById(R.id.btnProfMedia).setOnClickListener(v -> { sheet.dismiss(); showMediaGallery(chat.id); });
        sheet.show();
    }

    private void showMediaGallery(long chatId) {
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
                row.setTextSize(13.5f);
                row.setPadding(28, 22, 28, 22);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = 14;
                llList.addView(row, lp);
            }
        }
        sheet.show();
    }
}
