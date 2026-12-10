package io.ravenrock.notes.store;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import io.ravenrock.notes.model.Attachment;
import io.ravenrock.notes.model.Branch;
import io.ravenrock.notes.model.Message;
import io.ravenrock.notes.model.Section;

public final class ArchiveStore {
    private static final Charset UTF8 = Charset.forName("UTF-8");

    private ArchiveStore() {
    }

    public static void exportSections(NoteStore store, AttachmentStore files,
            List<Section> sections, OutputStream out) throws IOException, JSONException {
        JSONObject root = new JSONObject();
        root.put("kind", "sections");
        JSONArray sArr = new JSONArray();
        JSONArray bArr = new JSONArray();
        JSONObject msgMap = new JSONObject();
        Set<String> attIds = new HashSet<String>();
        for (int i = 0; i < sections.size(); i++) {
            Section s = sections.get(i);
            sArr.put(JsonCodec.toJson(s));
            for (int j = 0; j < store.branches.size(); j++) {
                Branch b = store.branches.get(j);
                if (s.id.equals(b.sectionId)) {
                    bArr.put(JsonCodec.toJson(b));
                    putBranchMessages(store, b.id, msgMap, attIds);
                }
            }
        }
        root.put("sections", sArr);
        root.put("branches", bArr);
        root.put("messages", msgMap);
        writeZip(files, root, attIds, out);
    }

    public static void exportBranches(NoteStore store, AttachmentStore files,
            List<Branch> branches, OutputStream out) throws IOException, JSONException {
        JSONObject root = new JSONObject();
        root.put("kind", "branches");
        JSONArray bArr = new JSONArray();
        JSONObject msgMap = new JSONObject();
        Set<String> attIds = new HashSet<String>();
        for (int i = 0; i < branches.size(); i++) {
            Branch b = branches.get(i);
            bArr.put(JsonCodec.toJson(b));
            putBranchMessages(store, b.id, msgMap, attIds);
        }
        root.put("branches", bArr);
        root.put("messages", msgMap);
        writeZip(files, root, attIds, out);
    }

    public static void exportNative(AttachmentStore files,
            List<Message> messages, OutputStream rawOut) throws IOException {
        ZipOutputStream zos = new ZipOutputStream(rawOut);
        Set<String> usedNames = new HashSet<String>();
        byte[] buf = new byte[8192];
        try {
            int msgNum = 1;
            for (int i = 0; i < messages.size(); i++) {
                Message m = messages.get(i);
                if (m.text != null && !m.text.trim().isEmpty()) {
                    String txtName = uniqueName(usedNames, String.format("msg_%02d.txt", msgNum++));
                    zos.putNextEntry(new ZipEntry(txtName));
                    zos.write(m.text.getBytes(UTF8));
                    zos.closeEntry();
                }
                if (m.attachments != null) {
                    for (int j = 0; j < m.attachments.size(); j++) {
                        Attachment a = m.attachments.get(j);
                        if (a == null || a.id == null) {
                            continue;
                        }
                        File f = files.fileFor(a.id);
                        if (!f.exists()) {
                            continue;
                        }
                        String rawName = (a.name == null || a.name.trim().isEmpty())
                            ? ("file_" + a.id) : a.name.trim();
                        String entryName = uniqueName(usedNames, rawName);
                        zos.putNextEntry(new ZipEntry(entryName));
                        FileInputStream in = new FileInputStream(f);
                        try {
                            int n;
                            while ((n = in.read(buf)) != -1) {
                                zos.write(buf, 0, n);
                            }
                        } finally {
                            in.close();
                        }
                        zos.closeEntry();
                    }
                }
            }
        } finally {
            zos.close();
        }
    }

    private static String uniqueName(Set<String> used, String desired) {
        String clean = desired.replace('/', '_').replace('\\', '_');
        if (used.add(clean)) {
            return clean;
        }
        int dot = clean.lastIndexOf('.');
        String base = dot > 0 ? clean.substring(0, dot) : clean;
        String ext = dot > 0 ? clean.substring(dot) : "";
        int k = 2;
        while (true) {
            String candidate = base + "_" + k + ext;
            if (used.add(candidate)) {
                return candidate;
            }
            k++;
        }
    }

    public static void exportMessages(AttachmentStore files,
            List<Message> messages, OutputStream out) throws IOException, JSONException {
        JSONObject root = new JSONObject();
        root.put("kind", "messages");
        JSONArray mArr = new JSONArray();
        Set<String> attIds = new HashSet<String>();
        for (int i = 0; i < messages.size(); i++) {
            Message m = messages.get(i);
            mArr.put(JsonCodec.toJson(m));
            collectAtt(m, attIds);
        }
        root.put("items", mArr);
        writeZip(files, root, attIds, out);
    }

    private static void putBranchMessages(NoteStore store, String branchId,
            JSONObject msgMap, Set<String> attIds) throws IOException, JSONException {
        List<Message> msgs = store.loadBranch(branchId);
        JSONArray arr = new JSONArray();
        for (int i = 0; i < msgs.size(); i++) {
            Message m = msgs.get(i);
            arr.put(JsonCodec.toJson(m));
            collectAtt(m, attIds);
        }
        msgMap.put(branchId, arr);
    }

    private static void collectAtt(Message m, Set<String> out) {
        if (m.attachments == null) {
            return;
        }
        for (int i = 0; i < m.attachments.size(); i++) {
            Attachment a = m.attachments.get(i);
            if (a != null && a.id != null) {
                out.add(a.id);
            }
        }
    }

    private static void writeZip(AttachmentStore files, JSONObject manifest,
            Set<String> attIds, OutputStream rawOut) throws IOException {
        ZipOutputStream zos = new ZipOutputStream(rawOut);
        try {
            zos.putNextEntry(new ZipEntry("manifest.json"));
            zos.write(manifest.toString().getBytes(UTF8));
            zos.closeEntry();
            byte[] buf = new byte[8192];
            for (String id : attIds) {
                File f = files.fileFor(id);
                if (!f.exists()) {
                    continue;
                }
                zos.putNextEntry(new ZipEntry("files/" + id));
                FileInputStream in = new FileInputStream(f);
                try {
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        zos.write(buf, 0, n);
                    }
                } finally {
                    in.close();
                }
                zos.closeEntry();
            }
        } finally {
            zos.close();
        }
    }
}
