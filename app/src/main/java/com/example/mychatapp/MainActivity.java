package com.example.mychatapp;

import android.content.Context;
import android.content.Intent;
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
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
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
    private LinearLayout llMainRoot, llHeaderNormal, llHeaderSelection, llSearchWrap, llFilterRow, llArchivedBar, llEmpty;
    private EditText etSearch;
    private TextView tvSelectCount, tvArchivedLabel, tvArchivedCount, tvEmptyIcon, tvEmptyTitle, tvEmptySub, chipAll, chipUnread, chipGroups;
    private String activeFilter = "all";
    private boolean isSearchOpen = false;
    private final Set<Long> selectedIds = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        db = new ChatDbHelper(this);

        llMainRoot = findViewById(R.id.llMainRoot);
        llHeaderNormal = findViewById(R.id.llHeaderNormal);
        llHeaderSelection = findViewById(R.id.llHeaderSelection);
        llSearchWrap = findViewById(R.id.llSearchWrap);
        llFilterRow = findViewById(R.id.llFilterRow);
        llArchivedBar = findViewById(R.id.llArchivedBar);
        llEmpty = findViewById(R.id.llEmpty);
        etSearch = findViewById(R.id.etSearch);
        tvSelectCount = findViewById(R.id.tvSelectCount);
        tvArchivedLabel = findViewById(R.id.tvArchivedLabel);
        tvArchivedCount = findViewById(R.id.tvArchivedCount);
        tvEmptyIcon = findViewById(R.id.tvEmptyIcon);
        tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        tvEmptySub = findViewById(R.id.tvEmptySub);
        chipAll = findViewById(R.id.chipAll);
        chipUnread = findViewById(R.id.chipUnread);
        chipGroups = findViewById(R.id.chipGroups);

        RecyclerView rvChats = findViewById(R.id.rvChats);
        rvChats.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ChatAdapter(db.searchChats("", activeFilter), new ChatAdapter.Listener() {
            @Override public void onChatClick(ChatDbHelper.ChatItem c) { if (!selectedIds.isEmpty()) toggleSelect(c.id); else openChat(c); }
            @Override public void onChatLongClick(ChatDbHelper.ChatItem c) { toggleSelect(c.id); }
            @Override public void onAvatarClick(ChatDbHelper.ChatItem c) { showProfileSheet(c); }
        });
        rvChats.setAdapter(adapter);
        setupChatSwipes(rvChats);

        findViewById(R.id.btnSearch).setOnClickListener(v -> toggleSearch(!isSearchOpen));
        findViewById(R.id.btnCloseSearch).setOnClickListener(v -> toggleSearch(false));
        findViewById(R.id.btnSettings).setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        findViewById(R.id.fabNewChat).setOnClickListener(v -> showNewChatSheet());
        findViewById(R.id.btnCancelSelect).setOnClickListener(v -> clearSelection());
        findViewById(R.id.btnSelPin).setOnClickListener(v -> bulkPin());
        findViewById(R.id.btnSelMute).setOnClickListener(v -> bulkMute());
        findViewById(R.id.btnSelArchive).setOnClickListener(v -> bulkArchive());
        findViewById(R.id.btnSelDelete).setOnClickListener(v -> bulkDelete());

        chipAll.setOnClickListener(v -> setFilter("all"));
        chipUnread.setOnClickListener(v -> setFilter("unread"));
        chipGroups.setOnClickListener(v -> setFilter("groups"));
        llArchivedBar.setOnClickListener(v -> setFilter("archived".equals(activeFilter) ? "all" : "archived"));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { refreshChats(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (!selectedIds.isEmpty()) clearSelection();
                else if (isSearchOpen) toggleSearch(false);
                else if ("archived".equals(activeFilter)) setFilter("all");
                else { setEnabled(false); getOnBackPressedDispatcher().onBackPressed(); }
            }
        });
    }

    @Override protected void onResume() { super.onResume(); refreshChats(); }

    private void toggleSearch(boolean open) {
        isSearchOpen = open;
        TransitionManager.beginDelayedTransition(llMainRoot);
        llSearchWrap.setVisibility(open ? View.VISIBLE : View.GONE);
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (open) { etSearch.requestFocus(); if (imm != null) imm.showSoftInput(etSearch, InputMethodManager.SHOW_IMPLICIT); }
        else { etSearch.setText(""); if (imm != null) imm.hideSoftInputFromWindow(etSearch.getWindowToken(), 0); }
    }

    private void setupChatSwipes(RecyclerView rv) {
        Paint paint = new Paint();
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG); tp.setColor(Color.WHITE); tp.setTextSize(34f); tp.setFakeBoldText(true);
        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override public int getSwipeDirs(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder vh) { return selectedIds.isEmpty() ? super.getSwipeDirs(r, vh) : 0; }
            @Override public boolean onMove(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder v, @NonNull RecyclerView.ViewHolder t) { return false; }
            @Override public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder vh, float dX, float dY, int s, boolean a) {
                View v = vh.itemView;
                if (dX > 0) { paint.setColor(0xFF00B894); c.drawRect(v.getLeft(), v.getTop(), v.getLeft() + dX, v.getBottom(), paint); if (dX > 90) c.drawText("Pin", v.getLeft() + 44, v.getTop() + (v.getHeight() / 2f) + 12, tp); }
                else if (dX < 0) { boolean arch = "archived".equals(activeFilter); paint.setColor(arch ? 0xFFEF4444 : 0xFF2684FF); c.drawRect(v.getRight() + dX, v.getTop(), v.getRight(), v.getBottom(), paint); if (-dX > 120) c.drawText(arch ? "Delete" : "Archive", v.getRight() - 175, v.getTop() + (v.getHeight() / 2f) + 12, tp); }
                super.onChildDraw(c, r, vh, dX, dY, s, a);
            }
            @Override public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int dir) {
                int pos = vh.getBindingAdapterPosition(); if (pos == RecyclerView.NO_POSITION) return;
                ChatDbHelper.ChatItem chat = adapter.getItem(pos); adapter.notifyItemChanged(pos);
                if (dir == ItemTouchHelper.RIGHT) { db.setPinned(chat.id, !chat.isPinned); refreshChats(); }
                else if ("archived".equals(activeFilter)) {
                    new MaterialAlertDialogBuilder(MainActivity.this).setTitle("Delete chat?").setMessage("Delete \"" + chat.name + "\" permanently?")
                            .setPositiveButton("Delete", (d, w) -> { db.deleteChat(chat.id); refreshChats(); }).setNegativeButton("Cancel", null).show();
                } else {
                    db.setArchived(chat.id, true); refreshChats();
                    Snackbar.make(findViewById(android.R.id.content), chat.name + " archived", Snackbar.LENGTH_LONG).setAction("Undo", v -> { db.setArchived(chat.id, false); refreshChats(); }).show();
                }
            }
        }).attachToRecyclerView(rv);
    }

    private void toggleSelect(long id) {
        if (selectedIds.contains(id)) selectedIds.remove(id); else selectedIds.add(id);
        boolean active = !selectedIds.isEmpty();
        TransitionManager.beginDelayedTransition(llMainRoot);
        llHeaderSelection.setVisibility(active ? View.VISIBLE : View.GONE);
        llHeaderNormal.setVisibility(active ? View.GONE : View.VISIBLE);
        llFilterRow.setVisibility(active ? View.GONE : View.VISIBLE);
        if (active) llSearchWrap.setVisibility(View.GONE);
        tvSelectCount.setText(selectedIds.size() + " selected");
        adapter.setSelectedIds(selectedIds);
    }

    private void clearSelection() {
        selectedIds.clear();
        TransitionManager.beginDelayedTransition(llMainRoot);
        llHeaderSelection.setVisibility(View.GONE); llHeaderNormal.setVisibility(View.VISIBLE); llFilterRow.setVisibility(View.VISIBLE);
        adapter.setSelectedIds(selectedIds);
    }

    private void bulkPin() {
        List<ChatDbHelper.ChatItem> cur = db.searchChats("", activeFilter); boolean allP = true;
        for (ChatDbHelper.ChatItem c : cur) if (selectedIds.contains(c.id) && !c.isPinned) allP = false;
        for (long id : selectedIds) db.setPinned(id, !allP);
        clearSelection(); refreshChats();
    }

    private void bulkMute() {
        List<ChatDbHelper.ChatItem> cur = db.searchChats("", activeFilter); boolean allM = true;
        for (ChatDbHelper.ChatItem c : cur) if (selectedIds.contains(c.id) && !c.isMuted) allM = false;
        for (long id : selectedIds) db.setMuted(id, !allM);
        Toast.makeText(this, allM ? "Quiet Mode off" : "Quiet Mode on", Toast.LENGTH_SHORT).show();
        clearSelection(); refreshChats();
    }

    private void bulkArchive() {
        boolean unarch = "archived".equals(activeFilter);
        for (long id : selectedIds) db.setArchived(id, !unarch);
        clearSelection(); if (unarch) setFilter("all"); else refreshChats();
    }

    private void bulkDelete() {
        new MaterialAlertDialogBuilder(this).setTitle("Delete " + selectedIds.size() + " chats?")
                .setPositiveButton("Delete", (d, w) -> { for (long id : selectedIds) db.deleteChat(id); clearSelection(); refreshChats(); })
                .setNegativeButton("Cancel", null).show();
    }

    private void setFilter(String filter) {
        activeFilter = filter;
        styleChip(chipAll, "all".equals(filter)); styleChip(chipUnread, "unread".equals(filter)); styleChip(chipGroups, "groups".equals(filter));
        refreshChats();
    }

    private void styleChip(TextView chip, boolean active) {
        chip.setBackgroundResource(active ? R.drawable.bg_chip_active : R.drawable.bg_chip);
        chip.setTextColor(ContextCompat.getColor(this, active ? R.color.chip_text_active : R.color.text_secondary));
    }

    private void refreshChats() {
        int archCnt = db.getArchivedCount();
        boolean inArch = "archived".equals(activeFilter);
        if (archCnt > 0 || inArch) {
            llArchivedBar.setVisibility(View.VISIBLE);
            tvArchivedLabel.setText(inArch ? "← Back to Chats" : "Archived");
            tvArchivedCount.setText(inArch ? "" : String.valueOf(archCnt));
        } else llArchivedBar.setVisibility(View.GONE);

        String q = isSearchOpen ? etSearch.getText().toString() : "";
        List<ChatDbHelper.ChatItem> items = db.searchChats(q, activeFilter);
        adapter.updateData(items);
        if (items.isEmpty()) {
            llEmpty.setVisibility(View.VISIBLE);
            if (!q.trim().isEmpty()) { tvEmptyIcon.setText("🔍"); tvEmptyTitle.setText("No matches"); tvEmptySub.setText("Try another name or keyword"); }
            else if ("unread".equals(activeFilter)) { tvEmptyIcon.setText("✓"); tvEmptyTitle.setText("All caught up"); tvEmptySub.setText("No unread conversations"); }
            else if ("groups".equals(activeFilter)) { tvEmptyIcon.setText("👥"); tvEmptyTitle.setText("No groups yet"); tvEmptySub.setText("Tap + and choose Group"); }
            else { tvEmptyIcon.setText("💬"); tvEmptyTitle.setText("No conversations"); tvEmptySub.setText("Tap + to start a new chat"); }
        } else llEmpty.setVisibility(View.GONE);
    }

    private void openChat(ChatDbHelper.ChatItem chat) {
        if (chat.unreadCount > 0) db.setUnreadCount(chat.id, 0);
        Intent i = new Intent(this, ChatActivity.class);
        i.putExtra("chat_id", chat.id); i.putExtra("chat_name", chat.name); i.putExtra("avatar_color", chat.avatarColor);
        i.putExtra("is_pinned", chat.isPinned); i.putExtra("is_muted", chat.isMuted);
        i.putExtra("is_online", chat.isOnline); i.putExtra("is_group", chat.isGroup); i.putExtra("is_archived", chat.isArchived);
        startActivity(i); overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    private BottomSheetDialog createStyledSheet(int layoutRes) {
        BottomSheetDialog sheet = new BottomSheetDialog(this); sheet.setContentView(layoutRes);
        if (sheet.getWindow() != null) sheet.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        sheet.setOnShowListener(d -> { View bs = sheet.findViewById(com.google.android.material.R.id.design_bottom_sheet); if (bs != null) { bs.setBackgroundResource(android.R.color.transparent); BottomSheetBehavior<View> bh = BottomSheetBehavior.from(bs); bh.setDraggable(true); bh.setSkipCollapsed(true); bh.setState(BottomSheetBehavior.STATE_EXPANDED); } });
        return sheet;
    }

    private void showNewChatSheet() {
        BottomSheetDialog sheet = createStyledSheet(R.layout.sheet_new_chat);
        TextView tvAv = sheet.findViewById(R.id.tvNewAvatar), tvSub = sheet.findViewById(R.id.tvNewSubtitle);
        TextView btnP = sheet.findViewById(R.id.btnTypePersonal), btnG = sheet.findViewById(R.id.btnTypeGroup), btnC = sheet.findViewById(R.id.btnCreateChat), tvSH = sheet.findViewById(R.id.tvSuggestHeader);
        EditText etName = sheet.findViewById(R.id.etNewChatName); LinearLayout llSug = sheet.findViewById(R.id.llSuggestions);
        final boolean[] isGroup = {false}; final int[] col = {ChatDbHelper.AVATAR_COLORS[0]};
        ((GradientDrawable) tvAv.getBackground().mutate()).setColor(col[0]);
        int[] cIds = {R.id.col1, R.id.col2, R.id.col3, R.id.col4, R.id.col5};
        for (int i = 0; i < cIds.length; i++) { int clr = ChatDbHelper.AVATAR_COLORS[i]; View dot = sheet.findViewById(cIds[i]); ((GradientDrawable) dot.getBackground().mutate()).setColor(clr); dot.setOnClickListener(v -> { col[0] = clr; ((GradientDrawable) tvAv.getBackground().mutate()).setColor(clr); }); }

        List<ChatDbHelper.ChatItem> ex = db.searchChats("", "all");
        Runnable renderSug = () -> {
            llSug.removeAllViews(); String q = etName.getText().toString().trim().toLowerCase(Locale.getDefault()); int cnt = 0;
            for (ChatDbHelper.ChatItem c : ex) {
                if (c.isGroup != isGroup[0] || (!q.isEmpty() && !c.name.toLowerCase(Locale.getDefault()).contains(q))) continue;
                if (cnt >= 3) break;
                TextView row = new TextView(this); row.setText("  •  " + c.name); row.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
                row.setTextSize(14f); row.setPadding(8, 15, 8, 15); row.setOnClickListener(v -> { sheet.dismiss(); openChat(c); });
                llSug.addView(row); cnt++;
            }
            tvSH.setVisibility(cnt > 0 ? View.VISIBLE : View.GONE);
        };
        renderSug.run();
        btnP.setOnClickListener(v -> { isGroup[0] = false; styleChip(btnP, true); styleChip(btnG, false); etName.setHint("Contact name..."); tvSub.setText("Pick a contact or start a new chat"); btnC.setText("Start Chat"); renderSug.run(); });
        btnG.setOnClickListener(v -> { isGroup[0] = true; styleChip(btnP, false); styleChip(btnG, true); etName.setHint("Group name..."); tvSub.setText("Create a group conversation"); btnC.setText("Create Group"); renderSug.run(); });
        etName.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { String t = s.toString().trim(); boolean ok = !t.isEmpty(); btnC.setEnabled(ok); btnC.setAlpha(ok ? 1f : 0.4f); tvAv.setText(ok ? ChatDbHelper.getInitials(t) : "?"); renderSug.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        btnC.setOnClickListener(v -> { String n = etName.getText().toString().trim(); if (!n.isEmpty()) { sheet.dismiss(); ChatDbHelper.ChatItem cr = db.createChat(n, isGroup[0], col[0]); refreshChats(); openChat(cr); } });
        sheet.show();
    }

    private void showProfileSheet(ChatDbHelper.ChatItem chat) {
        BottomSheetDialog sheet = createStyledSheet(R.layout.sheet_profile);
        TextView tvAv = sheet.findViewById(R.id.tvProfAvatar), tvNm = sheet.findViewById(R.id.tvProfName), tvSt = sheet.findViewById(R.id.tvProfStatus);
        TextView btnPin = sheet.findViewById(R.id.btnProfPin), btnMute = sheet.findViewById(R.id.btnProfMute), btnArch = sheet.findViewById(R.id.btnProfArchive);
        tvAv.setText(ChatDbHelper.getInitials(chat.name)); ((GradientDrawable) tvAv.getBackground().mutate()).setColor(chat.avatarColor);
        tvNm.setText(chat.name); tvSt.setText(chat.isGroup ? "Group conversation" : (chat.isOnline ? "Active now" : "Personal Vault"));
        btnPin.setText(chat.isPinned ? "Unpin" : "Pin"); btnMute.setText(chat.isMuted ? "Quiet: On" : "Quiet Mode"); btnArch.setText(chat.isArchived ? "Unarchive" : "Archive");
        btnPin.setOnClickListener(v -> { db.setPinned(chat.id, !chat.isPinned); sheet.dismiss(); refreshChats(); });
        btnMute.setOnClickListener(v -> { db.setMuted(chat.id, !chat.isMuted); sheet.dismiss(); refreshChats(); });
        btnArch.setOnClickListener(v -> { db.setArchived(chat.id, !chat.isArchived); sheet.dismiss(); refreshChats(); });
        sheet.findViewById(R.id.btnProfMedia).setOnClickListener(v -> { sheet.dismiss(); MediaGalleryHelper.show(this, db, chat.id); });
        sheet.show();
    }

    private void showMediaGallery(long chatId) {
        BottomSheetDialog sheet = createStyledSheet(R.layout.sheet_media_gallery);
        LinearLayout llList = sheet.findViewById(R.id.llMediaList); TextView tvEmpty = sheet.findViewById(R.id.tvMediaEmpty);
        List<ChatDbHelper.MessageItem> media = db.getMediaMessages(chatId);
        if (media.isEmpty()) tvEmpty.setVisibility(View.VISIBLE);
        else for (ChatDbHelper.MessageItem m : media) {
            TextView row = new TextView(this); row.setText(m.text + "  •  " + m.timeText); row.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            row.setBackgroundResource(R.drawable.bg_glass_tile); row.setTextSize(13.5f); row.setPadding(28, 22, 28, 22);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); lp.bottomMargin = 14; llList.addView(row, lp);
        }
        sheet.show();
    }
}
