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
import android.view.MotionEvent;
import android.view.ViewConfiguration;

import io.ravenrock.notes.store.AudioTrack;
import io.ravenrock.notes.ui.AppHost;
import io.ravenrock.notes.ui.AudioDrawerOverlay;
import io.ravenrock.notes.ui.ArchiveCallback;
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
import io.ravenrock.notes.ui.TextEditorOverlay;
import io.ravenrock.notes.ui.ViewerOverlay;

public class MainActivity extends Activity implements AppHost {
    private static final int REQ_PICK_FILE = 101;
    private static final int REQ_EXPORT_ZIP = 102;
    private static final int REQ_IMPORT_ZIP = 103;
    private NoteStore noteStore;
    private AttachmentStore attachmentStore;
    private ImageCache imageCache;
    private ContextPopup contextPopup;
    private SelectionBar selectionBar;
    private FrameLayout container;
    private EditText searchInput;
    private TextView errorBanner;
    private ImageOverlay imageOverlay;
    private ViewerOverlay viewerOverlay;
    private TextEditorOverlay textEditorOverlay;
    private AudioDrawerOverlay audioDrawer;
    private float edgeDownX;
    private float edgeDownY;
    private boolean edgeArmed;
    private Screen current;
    private Screen beforeSettings;
    private String activeSectionId;
    private ArchiveCallback.ExportWriter pendingExport;
    private ArchiveCallback.ImportReader pendingImport;
    private String pendingExportName;
    private boolean dialogOpening;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        noteStore = new NoteStore(getFilesDir());
        attachmentStore = new AttachmentStore(getFilesDir());
        io.ravenrock.notes.store.AudioPlayerService.bindStores(noteStore, attachmentStore);
        noteStore.setOnMutated(new Runnable() {
            @Override
            public void run() {
                io.ravenrock.notes.store.AudioPlayerService.refreshQueue(MainActivity.this);
            }
        });
        imageCache = new ImageCache();
        contextPopup = new ContextPopup();
        selectionBar = new SelectionBar(this);
        ((android.widget.LinearLayout) findViewById(R.id.header_bar).getParent()).addView(selectionBar);
        container = (FrameLayout) findViewById(R.id.screen_container);
        searchInput = (EditText) findViewById(R.id.header_search);
        SearchCapsule.apply(findViewById(R.id.search_capsule), searchInput);
        findViewById(R.id.btn_search_media).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                io.ravenrock.notes.ui.Motion.spring(v);
                openSearch(searchInput.getText().toString());
            }
        });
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
        viewerOverlay = new ViewerOverlay(this, this);
        viewerOverlay.setOnJumpListener(new ViewerOverlay.OnJumpListener() {
            @Override
            public void onJump(io.ravenrock.notes.store.SearchEngine.Hit hit) {
                openBranch(hit.sectionId, hit.branchId, hit.messageId);
            }
        });
        root.addView(viewerOverlay);
        textEditorOverlay = new TextEditorOverlay(this);
        textEditorOverlay.setOnSavedListener(new TextEditorOverlay.OnSavedListener() {
            @Override
            public void onAttachmentSaved(io.ravenrock.notes.model.Attachment a) {
                if (current instanceof MessagesScreen) ((MessagesScreen) current).onAttachmentUpdated();
            }
        });
        root.addView(textEditorOverlay);
        audioDrawer = new AudioDrawerOverlay(this);
        audioDrawer.setOnJumpListener(new AudioDrawerOverlay.OnJumpListener() {
            @Override
            public void onJump(AudioTrack track) {
                openBranch(track.sectionId, track.branchId, track.messageId);
            }
        });
        root.addView(audioDrawer);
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
        searchInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (current instanceof SearchScreen) {
                    ((SearchScreen) current).runSearch(s.toString());
                }
            }
            @Override
            public void afterTextChanged(android.text.Editable s) {}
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
    public void openViewerOverlay(List<io.ravenrock.notes.store.SearchEngine.Hit> hits, int startIndex) {
        viewerOverlay.show(hits, startIndex);
    }

    @Override
    public void openTextEditor(io.ravenrock.notes.model.Attachment a) {
        if (a != null) textEditorOverlay.open(a, attachmentStore.fileFor(a.id));
    }

    @Override
    public void pickFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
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
    public void exportArchive(String suggestedName, ArchiveCallback.ExportWriter writer) {
        if (dialogOpening || io.ravenrock.notes.store.TransferService.isBusy()) {
            showError("Дождитесь завершения текущего экспорта");
            return;
        }
        dialogOpening = true;
        pendingExport = writer;
        pendingExportName = suggestedName;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/octet-stream");
        intent.putExtra(Intent.EXTRA_TITLE, suggestedName);
        startActivityForResult(intent, REQ_EXPORT_ZIP);
    }

    @Override
    public void importArchive(ArchiveCallback.ImportReader reader) {
        if (dialogOpening || io.ravenrock.notes.store.TransferService.isBusy()) {
            showError("Дождитесь завершения текущего импорта");
            return;
        }
        dialogOpening = true;
        pendingImport = reader;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, REQ_IMPORT_ZIP);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_EXPORT_ZIP || requestCode == REQ_IMPORT_ZIP) {
            dialogOpening = false;
        }
        if (resultCode != RESULT_OK || data == null) {
            if (requestCode == REQ_EXPORT_ZIP) pendingExport = null;
            if (requestCode == REQ_IMPORT_ZIP) pendingImport = null;
            return;
        }
        if (requestCode == REQ_PICK_FILE && current != null) {
            java.util.List<android.net.Uri> uris = new java.util.ArrayList<android.net.Uri>();
            android.content.ClipData clip = data.getClipData();
            if (clip != null) {
                for (int i = 0; i < clip.getItemCount(); i++) {
                    android.net.Uri u = clip.getItemAt(i).getUri();
                    if (u != null) {
                        uris.add(u);
                    }
                }
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            if (!uris.isEmpty()) {
                current.onFilesPicked(uris);
            }
        } else if (requestCode == REQ_EXPORT_ZIP && pendingExport != null) {
            final ArchiveCallback.ExportWriter w = pendingExport;
            final String title = "Экспорт: " + (pendingExportName != null ? pendingExportName : "архив");
            pendingExport = null;
            io.ravenrock.notes.store.TransferService.startExport(this, title, data.getData(),
                new io.ravenrock.notes.store.TransferService.ExportTask() {
                    @Override
                    public void run(java.io.OutputStream out) throws Exception { w.writeTo(out); }
                }, transferCallback());
        } else if (requestCode == REQ_IMPORT_ZIP && pendingImport != null) {
            final ArchiveCallback.ImportReader r = pendingImport;
            pendingImport = null;
            io.ravenrock.notes.store.TransferService.startImport(this, "Импорт архива", data.getData(),
                new io.ravenrock.notes.store.TransferService.ImportTask() {
                    @Override
                    public void run(java.io.InputStream in) throws Exception { r.readFrom(in); }
                }, transferCallback());
        }
    }
    private io.ravenrock.notes.store.TransferService.Callback transferCallback() {
        return new io.ravenrock.notes.store.TransferService.Callback() {
            @Override
            public void onDone(boolean isImport) {
                if (isImport) {
                    refreshTrashCount();
                    if (current instanceof SectionsScreen) openHome();
                }
            }
            @Override
            public void onError(String msg) {
                showError("Ошибка передачи: " + msg);
            }
        };
    }

    private boolean stepBack() {
        if (imageOverlay.isOpen()) {
            imageOverlay.hide();
            return true;
        }
        if (audioDrawer.isOpen()) {
            audioDrawer.close();
            return true;
        }
        if (textEditorOverlay.isOpen()) {
            textEditorOverlay.hide();
            return true;
        }
        if (viewerOverlay.isOpen()) {
            viewerOverlay.hide();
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
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (!audioDrawer.isOpen() && !imageOverlay.isOpen() && !viewerOverlay.isOpen() && !textEditorOverlay.isOpen()) {
            int edgePx = (int) (28 * getResources().getDisplayMetrics().density);
            int slop = ViewConfiguration.get(this).getScaledTouchSlop() * 2;
            int act = ev.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) {
                edgeDownX = ev.getX();
                edgeDownY = ev.getY();
                edgeArmed = edgeDownX <= edgePx;
            } else if (act == MotionEvent.ACTION_MOVE && edgeArmed) {
                float dx = ev.getX() - edgeDownX;
                float dy = Math.abs(ev.getY() - edgeDownY);
                if (dx > slop && dx > dy * 1.4f) {
                    edgeArmed = false;
                    audioDrawer.open();
                    return true;
                }
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                edgeArmed = false;
            }
        }
        return super.dispatchTouchEvent(ev);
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
            if (viewerOverlay.isOpen()) {
                if (code == KeyEvent.KEYCODE_ESCAPE) {
                    viewerOverlay.hide();
                    return true;
                }
                if (code == KeyEvent.KEYCODE_DPAD_LEFT) {
                    viewerOverlay.step(-1);
                    return true;
                }
                if (code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    viewerOverlay.step(1);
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
