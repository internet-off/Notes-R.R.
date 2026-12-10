package io.ravenrock.notes.store;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import io.ravenrock.notes.model.Branch;
import io.ravenrock.notes.model.Message;
import io.ravenrock.notes.model.Section;
import io.ravenrock.notes.model.TrashItem;

public class NoteStore {
    private final File rootDir;
    public final List<Section> sections = new ArrayList<Section>();
    public final List<Branch> branches = new ArrayList<Branch>();
    public final List<TrashItem> trash = new ArrayList<TrashItem>();
    private Runnable onMutated;

    public void setOnMutated(Runnable r) {
        this.onMutated = r;
    }

    private void fireMutated() {
        if (onMutated != null) {
            onMutated.run();
        }
    }

    public NoteStore(File rootDir) {
        this.rootDir = rootDir;
    }

    public File branchFile(String branchId) {
        return new File(rootDir, "branch_" + branchId + ".json");
    }

    public void loadIndex() throws IOException, JSONException {
        sections.clear();
        branches.clear();
        trash.clear();
        File index = new File(rootDir, "index.json");
        if (!index.exists()) {
            return;
        }
        JSONObject root = new JSONObject(AtomicFileIo.readUtf8(index));
        JSONArray sArr = root.optJSONArray("sections");
        if (sArr != null) {
            for (int i = 0; i < sArr.length(); i++) {
                JSONObject o = sArr.optJSONObject(i);
                if (o != null) {
                    sections.add(JsonCodec.sectionFromJson(o));
                }
            }
        }
        JSONArray bArr = root.optJSONArray("branches");
        if (bArr != null) {
            for (int i = 0; i < bArr.length(); i++) {
                JSONObject o = bArr.optJSONObject(i);
                if (o != null) {
                    branches.add(JsonCodec.branchFromJson(o));
                }
            }
        }
        JSONArray tArr = root.optJSONArray("trash");
        if (tArr != null) {
            for (int i = 0; i < tArr.length(); i++) {
                JSONObject o = tArr.optJSONObject(i);
                if (o != null) {
                    trash.add(TrashCodec.fromJson(o));
                }
            }
        }
    }

    public void saveIndex() throws IOException, JSONException {
        JSONObject root = new JSONObject();
        JSONArray sArr = new JSONArray();
        for (int i = 0; i < sections.size(); i++) {
            sArr.put(JsonCodec.toJson(sections.get(i)));
        }
        JSONArray bArr = new JSONArray();
        for (int i = 0; i < branches.size(); i++) {
            bArr.put(JsonCodec.toJson(branches.get(i)));
        }
        JSONArray tArr = new JSONArray();
        for (int i = 0; i < trash.size(); i++) {
            tArr.put(TrashCodec.toJson(trash.get(i)));
        }
        root.put("sections", sArr);
        root.put("branches", bArr);
        root.put("trash", tArr);
        AtomicFileIo.writeUtf8Atomic(new File(rootDir, "index.json"), root.toString());
        fireMutated();
    }

    public List<Message> loadBranch(String branchId) throws IOException, JSONException {
        List<Message> out = new ArrayList<Message>();
        File file = branchFile(branchId);
        if (!file.exists()) {
            return out;
        }
        JSONArray arr = new JSONArray(AtomicFileIo.readUtf8(file));
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null) {
                out.add(JsonCodec.messageFromJson(o));
            }
        }
        return out;
    }

    public void saveBranch(String branchId, List<Message> messages) throws IOException, JSONException {
        JSONArray arr = new JSONArray();
        for (int i = 0; i < messages.size(); i++) {
            arr.put(JsonCodec.toJson(messages.get(i)));
        }
        AtomicFileIo.writeUtf8Atomic(branchFile(branchId), arr.toString());
        for (int i = 0; i < branches.size(); i++) {
            Branch b = branches.get(i);
            if (b.id.equals(branchId)) {
                b.messageCount = messages.size();
                break;
            }
        }
        fireMutated();
    }

    public void deleteBranchFile(String branchId) {
        File file = branchFile(branchId);
        if (file.exists()) {
            file.delete();
        }
        fireMutated();
    }
}
