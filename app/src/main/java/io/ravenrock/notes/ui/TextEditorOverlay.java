package io.ravenrock.notes.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import io.ravenrock.notes.model.Attachment;
import io.ravenrock.notes.store.PagedTextFile;

public class TextEditorOverlay extends FrameLayout {
    public interface OnSavedListener {
        void onAttachmentSaved(Attachment attachment);
    }

    private final TextView titleView;
    private final TextView undoBtn;
    private final TextView redoBtn;
    private final TextView saveBtn;
    private final EditText editor;
    private final LinearLayout pagerBar;
    private final TextView pageLabel;
    private final List<String> undoStack = new ArrayList<String>();
    private final List<String> redoStack = new ArrayList<String>();
    private boolean ignoreTextEvents;
    private boolean dirty;
    private Attachment currentAtt;
    private File currentFile;
    private PagedTextFile.Page currentPage;
    private OnSavedListener savedListener;

    public TextEditorOverlay(Context ctx) {
        super(ctx);
        setBackgroundColor(0xFF000000);
        setVisibility(GONE);
        setClickable(true);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(0xFF0A0A0A);
        top.setMinimumHeight(UiStyles.dp(ctx, 52));

        TextView close = UiStyles.makeActionText(ctx, "✕", 0xFFECEEF2);
        close.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                hide();
            }
        });
        top.addView(close);

        titleView = new TextView(ctx);
        titleView.setTextColor(0xFFECEEF2);
        titleView.setTextSize(14f);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        top.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        undoBtn = UiStyles.makeActionText(ctx, "↶", 0xFF555555);
        undoBtn.setTextSize(19f);
        undoBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                undo();
            }
        });
        top.addView(undoBtn);

        redoBtn = UiStyles.makeActionText(ctx, "↷", 0xFF555555);
        redoBtn.setTextSize(19f);
        redoBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                redo();
            }
        });
        top.addView(redoBtn);

        saveBtn = UiStyles.makeActionText(ctx, "Сохранить", 0xFFFF7A1A);
        saveBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                savePage();
            }
        });
        top.addView(saveBtn);
        root.addView(top);

        ScrollView scroll = new ScrollView(ctx);
        scroll.setFillViewport(true);
        editor = new EditText(ctx);
        editor.setBackground(null);
        editor.setTextColor(0xFFECEEF2);
        editor.setTextSize(15f);
        editor.setTypeface(Typeface.MONOSPACE);
        editor.setGravity(Gravity.TOP | Gravity.START);
        int ep = UiStyles.dp(ctx, 14);
        editor.setPadding(ep, ep, ep, ep);
        editor.addTextChangedListener(new TextWatcher() {
            private String beforeStr = "";
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                if (!ignoreTextEvents) beforeStr = s.toString();
            }
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (ignoreTextEvents) return;
                String now = s.toString();
                if (!now.equals(beforeStr)) {
                    if (undoStack.size() >= 60) undoStack.remove(0);
                    undoStack.add(beforeStr);
                    redoStack.clear();
                    dirty = true;
                    updateButtons();
                }
            }
        });
        scroll.addView(editor, new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        pagerBar = new LinearLayout(ctx);
        pagerBar.setOrientation(LinearLayout.HORIZONTAL);
        pagerBar.setGravity(Gravity.CENTER);
        pagerBar.setBackgroundColor(0xFF0A0A0A);
        pagerBar.setVisibility(GONE);
        TextView prevPg = UiStyles.makeActionText(ctx, "‹", 0xFFECEEF2);
        prevPg.setTextSize(18f);
        prevPg.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (currentPage != null && currentPage.index > 0) loadPage(currentPage.index - 1);
            }
        });
        pageLabel = new TextView(ctx);
        pageLabel.setTextColor(0xFF8F96A3);
        pageLabel.setTextSize(13f);
        pageLabel.setPadding(UiStyles.dp(ctx, 12), 0, UiStyles.dp(ctx, 12), 0);
        TextView nextPg = UiStyles.makeActionText(ctx, "›", 0xFFECEEF2);
        nextPg.setTextSize(18f);
        nextPg.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (currentPage != null && currentPage.index + 1 < currentPage.totalPages) {
                    loadPage(currentPage.index + 1);
                }
            }
        });
        pagerBar.addView(prevPg);
        pagerBar.addView(pageLabel);
        pagerBar.addView(nextPg);
        root.addView(pagerBar);
        addView(root, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    public void setOnSavedListener(OnSavedListener l) { savedListener = l; }
    public boolean isOpen() { return getVisibility() == VISIBLE; }
    public void hide() { setVisibility(GONE); }

    public void open(Attachment att, File file) {
        currentAtt = att;
        currentFile = file;
        titleView.setText(att != null ? att.name : "Текст");
        setVisibility(VISIBLE);
        loadPage(0);
    }

    private void loadPage(int index) {
        try {
            currentPage = PagedTextFile.readPage(currentFile, index);
            undoStack.clear();
            redoStack.clear();
            dirty = false;
            ignoreTextEvents = true;
            editor.setText(currentPage.text);
            ignoreTextEvents = false;
            pagerBar.setVisibility(currentPage.totalPages > 1 ? VISIBLE : GONE);
            pageLabel.setText("Стр. " + (currentPage.index + 1) + " / " + currentPage.totalPages);
            updateButtons();
        } catch (Exception e) {
            ignoreTextEvents = false;
        }
    }

    private void undo() {
        if (undoStack.isEmpty()) return;
        String prev = undoStack.remove(undoStack.size() - 1);
        redoStack.add(editor.getText().toString());
        ignoreTextEvents = true;
        editor.setText(prev);
        editor.setSelection(prev.length());
        ignoreTextEvents = false;
        dirty = true;
        updateButtons();
    }

    private void redo() {
        if (redoStack.isEmpty()) return;
        String next = redoStack.remove(redoStack.size() - 1);
        undoStack.add(editor.getText().toString());
        ignoreTextEvents = true;
        editor.setText(next);
        editor.setSelection(next.length());
        ignoreTextEvents = false;
        dirty = true;
        updateButtons();
    }

    private void savePage() {
        if (currentFile == null || currentPage == null) return;
        try {
            String txt = editor.getText().toString();
            PagedTextFile.replaceRange(currentFile, currentPage.startByte, currentPage.endByte, txt);
            if (currentAtt != null) currentAtt.size = currentFile.length();
            int curIdx = currentPage.index;
            loadPage(curIdx);
            if (savedListener != null && currentAtt != null) savedListener.onAttachmentSaved(currentAtt);
        } catch (Exception ignored) {}
    }

    private void updateButtons() {
        undoBtn.setTextColor(undoStack.isEmpty() ? 0xFF444444 : 0xFFECEEF2);
        redoBtn.setTextColor(redoStack.isEmpty() ? 0xFF444444 : 0xFFECEEF2);
        saveBtn.setTextColor(dirty ? 0xFFFF7A1A : 0xFF777777);
    }
}
