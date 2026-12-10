package io.ravenrock.notes;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.List;

import io.ravenrock.notes.store.AttachmentStore;
import io.ravenrock.notes.store.ImageCache;
import io.ravenrock.notes.store.NoteStore;
import io.ravenrock.notes.ui.AppHost;
import io.ravenrock.notes.ui.BranchImage;
import io.ravenrock.notes.ui.BranchesScreen;
import io.ravenrock.notes.ui.ContextPopup;
import io.ravenrock.notes.ui.ImageOverlay;
import io.ravenrock.notes.ui.MessagesScreen;
import io.ravenrock.notes.ui.Screen;
import io.ravenrock.notes.ui.SearchCapsule;
import io.ravenrock.notes.ui.SearchScreen;
import io.ravenrock.notes.ui.SectionsScreen;
import io.ravenrock.notes.ui.SelectionBar;
import io.ravenrock.notes.ui.SettingsScreen;
import io.ravenrock.notes.ui.TrashScreen;

public class MainActivity extends Activity implements AppHost {
    private static final int REQ_PICK_FILE = 101;
    private NoteStore noteStore;
    private AttachmentStore attachmentStore;
    private ImageCache imageCache;
    private ContextPopup contextPopup;
    private SelectionBar selectionBar;
    private FrameLayout container;
    private EditText searchInput;
    private TextView errorBanner;
    private ImageOverlay imageOverlay;
    private Screen current;
    private Screen beforeSettings;
    private String activeSectionId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        noteStore = new NoteStore(getFilesDir());
        attachmentStore = new AttachmentStore(getFilesDir());
        imageCache = new ImageCache();
        contextPopup = new ContextPopup();
        selectionBar = new SelectionBar(this);
        ((android.widget.LinearLayout) findViewById(R.id.header_bar).getParent()).addView(selectionBar, 1);
        container = (FrameLayout) findViewById(R.id.screen_container);
        searchInput = (EditText) findViewById(R.id.header_search);
        SearchCapsule.apply(searchInput);
        errorBanner = (TextView) findViewById(R.id.error_banner);
        FrameLayout root = (FrameLayout) findViewById(R.id.root_frame);
        imageOverlay = new ImageOverlay(this, attachmentStore);
        imageOverlay.setOnJumpListener(new ImageOverlay.OnJumpListener() {
            @Override
            public void onJumpToMessage(String messageId) {
                if (current instanceof MessagesScreen) {
                    ((MessagesScreen) current).jumpToMessage(messageId);
                }
            }
        });
        root.addView(imageOverlay);
        errorBanner.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                errorBanner.setVisibility(View.GONE);
            }
        });
        findViewById(R.id.btn_home).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                searchInput.setText("");
                openHome();
            }
        });
        findViewById(R.id.btn_trash).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSettings();
            }
        });
        searchInput.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH
                        || actionId == EditorInfo.IME_ACTION_DONE) {
                    openSearch(searchInput.getText().toString());
                    return true;
                }
                return false;
            }
        });
        try {
            noteStore.loadIndex();
        } catch (Exception e) {
            showError("Ошибка чтения index.json: " + e.getMessage());
        }
        refreshTrashCount();
        openHome();
    }
    private void showScreen(Screen next) {
        contextPopup.dismiss();
        selectionBar.hide();
        View focused = getCurrentFocus();
        if (focused != null) {
            focused.clearFocus();
        }
        findViewById(R.id.root_frame).requestFocus();
        current = next;
        container.removeAllViews();
        container.addView(next.getView());
    }

    private void openHome() {
        activeSectionId = null;
        showScreen(new SectionsScreen(this, this));
    }

    private void openSettings() {
        if (current instanceof SettingsScreen || current instanceof TrashScreen) {
            if (beforeSettings != null) {
                Screen back = beforeSettings;
                beforeSettings = null;
                showScreen(back);
            } else {
                openHome();
            }
        } else {
            beforeSettings = current;
            showScreen(new SettingsScreen(this, this));
        }
    }

    @Override
    public void openTrash() {
        showScreen(new TrashScreen(this, this));
    }

    private void openSearch(String query) {
        if (current instanceof SearchScreen) {
            ((SearchScreen) current).runSearch(query);
        } else {
            showScreen(new SearchScreen(this, this, query));
        }
    }

    @Override
    public NoteStore store() {
        return noteStore;
    }

    @Override
    public AttachmentStore files() {
        return attachmentStore;
    }

    @Override
    public ImageCache images() {
        return imageCache;
    }

    @Override
    public ContextPopup popup() {
        return contextPopup;
    }

    @Override
    public SelectionBar selectionBar() {
        return selectionBar;
    }

    @Override
    public void showError(String msg) {
        errorBanner.setText(msg == null ? "Ошибка" : msg);
        errorBanner.setVisibility(View.VISIBLE);
    }

    @Override
    public void refreshTrashCount() {
    }

    @Override
    public void openSection(String sectionId) {
        activeSectionId = sectionId;
        showScreen(new BranchesScreen(this, this, sectionId));
    }

    @Override
    public void openBranch(String sectionId, String branchId, String focusMessageId) {
        activeSectionId = sectionId;
        showScreen(new MessagesScreen(this, this, sectionId, branchId, focusMessageId));
    }

    @Override
    public void openImageOverlay(List<BranchImage> images, int startIndex) {
        imageOverlay.show(images, startIndex);
    }

    @Override
    public void pickFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, REQ_PICK_FILE);
    }

    @Override
    public void copyText(String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("notes", text));
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_FILE && resultCode == RESULT_OK
                && data != null && current != null) {
            current.onFilePicked(data.getData());
        }
    }
    private boolean stepBack() {
        if (imageOverlay.isOpen()) {
            imageOverlay.hide();
            return true;
        }
        if (current != null && current.onEscapeOrBack()) {
            return true;
        }
        if (current instanceof SettingsScreen && beforeSettings != null) {
            Screen back = beforeSettings;
            beforeSettings = null;
            showScreen(back);
            return true;
        }
        if (current instanceof MessagesScreen && activeSectionId != null) {
            openSection(activeSectionId);
            return true;
        }
        if (!(current instanceof SectionsScreen)) {
            openHome();
            return true;
        }
        return false;
    }

    @Override
    public void onBackPressed() {
        stepBack();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent ev) {
        if (ev.getAction() == KeyEvent.ACTION_DOWN) {
            int code = ev.getKeyCode();
            if (code == KeyEvent.KEYCODE_ENTER && ev.isCtrlPressed() && current != null) {
                current.onSubmitActiveForm();
                return true;
            }
            if (imageOverlay.isOpen()) {
                if (code == KeyEvent.KEYCODE_ESCAPE) {
                    imageOverlay.hide();
                    return true;
                }
                if (code == KeyEvent.KEYCODE_DPAD_LEFT) {
                    imageOverlay.step(-1);
                    return true;
                }
                if (code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    imageOverlay.step(1);
                    return true;
                }
            }
            if (code == KeyEvent.KEYCODE_ESCAPE) {
                if (stepBack()) {
                    return true;
                }
            }
            if (!(getCurrentFocus() instanceof EditText) && current != null) {
                if (code == KeyEvent.KEYCODE_SLASH) {
                    searchInput.requestFocus();
                    return true;
                }
                if (code == KeyEvent.KEYCODE_A && ev.isCtrlPressed()) {
                    current.onSelectAll();
                    return true;
                }
                if (code == KeyEvent.KEYCODE_C && ev.isCtrlPressed()) {
                    current.onCopy();
                    return true;
                }
                if (code == KeyEvent.KEYCODE_DPAD_UP && ev.isAltPressed()) {
                    current.onMoveStep(-1);
                    return true;
                }
                if (code == KeyEvent.KEYCODE_DPAD_DOWN && ev.isAltPressed()) {
                    current.onMoveStep(1);
                    return true;
                }
                if (code == KeyEvent.KEYCODE_F2) {
                    current.onEditSelected();
                    return true;
                }
                if (code == KeyEvent.KEYCODE_FORWARD_DEL) {
                    current.onTrashSelected();
                    return true;
                }
            }
        }
        return super.dispatchKeyEvent(ev);
    }
}
