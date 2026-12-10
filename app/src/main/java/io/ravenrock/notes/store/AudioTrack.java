package io.ravenrock.notes.store;

import io.ravenrock.notes.model.Attachment;

public class AudioTrack {
    public final Attachment attachment;
    public final String sectionId;
    public final String branchId;
    public final String messageId;
    public final String sourceLabel;

    public AudioTrack(Attachment attachment, String sectionId,
            String branchId, String messageId, String sourceLabel) {
        this.attachment = attachment;
        this.sectionId = sectionId;
        this.branchId = branchId;
        this.messageId = messageId;
        this.sourceLabel = sourceLabel == null ? "" : sourceLabel;
    }
}
