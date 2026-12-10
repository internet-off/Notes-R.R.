package io.ravenrock.notes.ui;

import io.ravenrock.notes.model.Attachment;

public class BranchImage {
    public final Attachment attachment;
    public final String messageId;
    public final int messageNumber;

    public BranchImage(Attachment attachment, String messageId, int messageNumber) {
        this.attachment = attachment;
        this.messageId = messageId;
        this.messageNumber = messageNumber;
    }
}
