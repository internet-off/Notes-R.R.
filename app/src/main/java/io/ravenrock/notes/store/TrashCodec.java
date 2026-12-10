package io.ravenrock.notes.store;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import io.ravenrock.notes.model.TrashItem;

public final class TrashCodec {
    private TrashCodec() {
    }

    public static JSONObject toJson(TrashItem t) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", t.id);
        o.put("type", t.type);
        o.put("originPath", t.originPath == null ? "" : t.originPath);
        o.put("deletedAt", t.deletedAt);
        o.put("sectionId", t.sectionId == null ? "" : t.sectionId);
        o.put("branchId", t.branchId == null ? "" : t.branchId);
        o.put("originalIndex", t.originalIndex);
        if (t.section != null) {
            o.put("section", JsonCodec.toJson(t.section));
        }
        if (t.branch != null) {
            o.put("branch", JsonCodec.toJson(t.branch));
        }
        if (t.message != null) {
            o.put("message", JsonCodec.toJson(t.message));
        }
        JSONArray arr = new JSONArray();
        if (t.branches != null) {
            for (int i = 0; i < t.branches.size(); i++) {
                arr.put(JsonCodec.toJson(t.branches.get(i)));
            }
        }
        o.put("branches", arr);
        return o;
    }

    public static TrashItem fromJson(JSONObject o) {
        TrashItem t = new TrashItem(
            o.optString("id", ""),
            o.optString("type", ""),
            o.optString("originPath", ""),
            o.optLong("deletedAt", 0L)
        );
        t.sectionId = o.optString("sectionId", "");
        t.branchId = o.optString("branchId", "");
        t.originalIndex = o.optInt("originalIndex", -1);
        JSONObject sec = o.optJSONObject("section");
        if (sec != null) {
            t.section = JsonCodec.sectionFromJson(sec);
        }
        JSONObject br = o.optJSONObject("branch");
        if (br != null) {
            t.branch = JsonCodec.branchFromJson(br);
        }
        JSONObject msg = o.optJSONObject("message");
        if (msg != null) {
            t.message = JsonCodec.messageFromJson(msg);
        }
        JSONArray arr = o.optJSONArray("branches");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item != null) {
                    t.branches.add(JsonCodec.branchFromJson(item));
                }
            }
        }
        return t;
    }
}
