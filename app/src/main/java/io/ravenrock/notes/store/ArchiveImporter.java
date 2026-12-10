package io.ravenrock.notes.store;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import io.ravenrock.notes.model.Attachment;
import io.ravenrock.notes.model.Branch;
import io.ravenrock.notes.model.Message;
import io.ravenrock.notes.model.Section;

public final class ArchiveImporter {
    private static final Charset UTF8 = Charset.forName("UTF-8");

    private ArchiveImporter() {
    }

    public static String importZip(NoteStore store, AttachmentStore files,
            InputStream rawIn, String targetSectionId, String targetBranchId)
            throws IOException, JSONException {
        Map<String, String> fileIdMap = new HashMap<String, String>();
        String manifestRaw = null;
        ZipInputStream zis = new ZipInputStream(rawIn);
        try {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }
                String name = entry.getName();
                if ("manifest.json".equals(name)) {
                    manifestRaw = readUtf8(zis);
                } else if (name.startsWith("files/")) {
                    String oldId = name.substring("files/".length());
                    if (!oldId.isEmpty() && oldId.indexOf('/') < 0 && oldId.indexOf('.') < 0) {
                        String newId = AtomicFileIo.newId();
                        fileIdMap.put(oldId, newId);
                        saveAttachment(files.fileFor(newId), zis);
                    }
                }
                zis.closeEntry();
            }
        } catch (Exception e) {
            for (String newId : fileIdMap.values()) {
                File f = files.fileFor(newId);
                if (f.exists()) f.delete();
            }
            if (e instanceof IOException) throw (IOException) e;
            throw new IOException(e);
        } finally {
            try { zis.close(); } catch (Exception ignored) {}
        }
        if (manifestRaw == null) {
            throw new IOException("Invalid archive: manifest.json missing");
        }
        JSONObject root = new JSONObject(manifestRaw);
        String kind = root.optString("kind", "");
        if ("sections".equals(kind)) {
            importSections(store, root, fileIdMap);
        } else if ("branches".equals(kind)) {
            importBranches(store, root, fileIdMap, targetSectionId);
        } else if ("messages".equals(kind)) {
            importMessages(store, root, fileIdMap, targetSectionId, targetBranchId);
        } else {
            throw new IOException("Unknown archive kind: " + kind);
        }
        store.saveIndex();
        return kind;
    }

    private static void importSections(NoteStore store, JSONObject root,
            Map<String, String> fileIdMap) throws IOException, JSONException {
        JSONArray sArr = root.optJSONArray("sections");
        JSONArray bArr = root.optJSONArray("branches");
        JSONObject msgMap = root.optJSONObject("messages");
        Map<String, String> secMap = new HashMap<String, String>();
        if (sArr != null) {
            for (int i = 0; i < sArr.length(); i++) {
                JSONObject o = sArr.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                Section s = JsonCodec.sectionFromJson(o);
                String newId = AtomicFileIo.newId();
                secMap.put(s.id, newId);
                s.id = newId;
                store.sections.add(s);
            }
        }
        if (bArr != null) {
            for (int i = 0; i < bArr.length(); i++) {
                JSONObject o = bArr.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                Branch b = JsonCodec.branchFromJson(o);
                String mappedSec = secMap.get(b.sectionId);
                if (mappedSec == null) {
                    mappedSec = ensureSection(store, null);
                }
                addBranchWithMessages(store, b, mappedSec, msgMap, fileIdMap);
            }
        }
    }

    private static void importBranches(NoteStore store, JSONObject root,
            Map<String, String> fileIdMap, String targetSectionId)
            throws IOException, JSONException {
        String secId = ensureSection(store, targetSectionId);
        JSONArray bArr = root.optJSONArray("branches");
        JSONObject msgMap = root.optJSONObject("messages");
        if (bArr == null) {
            return;
        }
        for (int i = 0; i < bArr.length(); i++) {
            JSONObject o = bArr.optJSONObject(i);
            if (o != null) {
                addBranchWithMessages(store, JsonCodec.branchFromJson(o), secId, msgMap, fileIdMap);
            }
        }
    }

    private static void importMessages(NoteStore store, JSONObject root,
            Map<String, String> fileIdMap, String targetSectionId, String targetBranchId)
            throws IOException, JSONException {
        String brId = ensureBranch(store, targetSectionId, targetBranchId);
        List<Message> existing = store.loadBranch(brId);
        JSONArray items = root.optJSONArray("items");
        if (items != null) {
            for (int i = 0; i < items.length(); i++) {
                JSONObject o = items.optJSONObject(i);
                if (o != null) {
                    existing.add(remapMessage(JsonCodec.messageFromJson(o), fileIdMap));
                }
            }
        }
        store.saveBranch(brId, existing);
    }

    private static void addBranchWithMessages(NoteStore store, Branch b, String secId,
            JSONObject msgMap, Map<String, String> fileIdMap) throws IOException, JSONException {
        String oldBrId = b.id;
        b.id = AtomicFileIo.newId();
        b.sectionId = secId;
        List<Message> msgs = new ArrayList<Message>();
        JSONArray arr = msgMap == null ? null : msgMap.optJSONArray(oldBrId);
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) {
                    msgs.add(remapMessage(JsonCodec.messageFromJson(o), fileIdMap));
                }
            }
        }
        b.messageCount = msgs.size();
        store.branches.add(b);
        store.saveBranch(b.id, msgs);
    }

    private static Message remapMessage(Message m, Map<String, String> fileIdMap) {
        m.id = AtomicFileIo.newId();
        if (m.attachments != null) {
            for (int i = 0; i < m.attachments.size(); i++) {
                Attachment a = m.attachments.get(i);
                if (a != null && fileIdMap.containsKey(a.id)) {
                    a.id = fileIdMap.get(a.id);
                }
            }
        }
        return m;
    }

    private static String ensureSection(NoteStore store, String targetId) {
        if (TrashRestore.findSection(store, targetId) != null) {
            return targetId;
        }
        String id = AtomicFileIo.newId();
        store.sections.add(new Section(id, "Импортированный раздел", ""));
        return id;
    }

    private static String ensureBranch(NoteStore store, String secId, String targetBranchId) {
        if (TrashRestore.findBranch(store, targetBranchId) != null) {
            return targetBranchId;
        }
        String sId = ensureSection(store, secId);
        String bId = AtomicFileIo.newId();
        store.branches.add(new Branch(bId, sId, "Импортированная ветка", false, 0));
        return bId;
    }

    private static String readUtf8(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) != -1) {
            out.write(buf, 0, n);
        }
        return new String(out.toByteArray(), UTF8);
    }

    private static void saveAttachment(File target, InputStream in) throws IOException {
        File parent = target.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Cannot create attachments dir");
        }
        File tmp = new File(parent, target.getName() + ".tmp");
        FileOutputStream out = new FileOutputStream(tmp);
        boolean ok = false;
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            out.flush();
            out.getFD().sync();
            ok = true;
        } finally {
            out.close();
            if (!ok && tmp.exists()) {
                tmp.delete();
            }
        }
        if (!tmp.renameTo(target)) {
            tmp.delete();
            throw new IOException("Cannot save imported attachment");
        }
    }
}
