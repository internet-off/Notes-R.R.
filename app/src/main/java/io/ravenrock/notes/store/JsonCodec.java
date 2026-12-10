package io.ravenrock.notes.store;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import io.ravenrock.notes.model.Attachment;
import io.ravenrock.notes.model.Branch;
import io.ravenrock.notes.model.Message;
import io.ravenrock.notes.model.Section;
import io.ravenrock.notes.model.TrashItem;

public final class JsonCodec {
    private JsonCodec() {
    }

    public static JSONObject toJson(Section s) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", s.id);
        o.put("title", s.title == null ? "" : s.title);
        o.put("description", s.description == null ? "" : s.description);
        return o;
    }

    public static Section sectionFromJson(JSONObject o) {
        return new Section(
            o.optString("id", ""),
            o.optString("title", ""),
            o.optString("description", "")
        );
    }

    public static JSONObject toJson(Branch b) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", b.id);
        o.put("sectionId", b.sectionId == null ? "" : b.sectionId);
        o.put("title", b.title == null ? "" : b.title);
        o.put("pinned", b.pinned);
        o.put("messageCount", b.messageCount);
        return o;
    }

    public static Branch branchFromJson(JSONObject o) {
        return new Branch(
            o.optString("id", ""),
            o.optString("sectionId", ""),
            o.optString("title", ""),
            o.optBoolean("pinned", false),
            o.optInt("messageCount", 0)
        );
    }

    public static JSONObject toJson(Attachment a) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", a.id);
        o.put("name", a.name == null ? "" : a.name);
        o.put("mime", a.mime == null ? "" : a.mime);
        o.put("size", a.size);
        return o;
    }

    public static Attachment attachmentFromJson(JSONObject o) {
        return new Attachment(
            o.optString("id", ""),
            o.optString("name", ""),
            o.optString("mime", ""),
            o.optLong("size", 0L)
        );
    }

    public static JSONObject toJson(Message m) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", m.id);
        o.put("text", m.text == null ? "" : m.text);
        o.put("createdAt", m.createdAt);
        o.put("updatedAt", m.updatedAt);
        JSONArray arr = new JSONArray();
        if (m.attachments != null) {
            for (int i = 0; i < m.attachments.size(); i++) {
                arr.put(toJson(m.attachments.get(i)));
            }
        }
        o.put("attachments", arr);
        return o;
    }

    public static Message messageFromJson(JSONObject o) {
        List<Attachment> list = new ArrayList<Attachment>();
        JSONArray arr = o.optJSONArray("attachments");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item != null) {
                    list.add(attachmentFromJson(item));
                }
            }
        }
        long created = o.optLong("createdAt", 0L);
        return new Message(
            o.optString("id", ""),
            o.optString("text", ""),
            created,
            o.optLong("updatedAt", created),
            list
        );
    }
}
