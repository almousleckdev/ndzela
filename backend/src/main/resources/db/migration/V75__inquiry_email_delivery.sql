-- V75__inquiry_email_delivery.sql: what really happened to the e-mails sent to candidates and website visitors.
-- UNVERIFIED marks e-mails sent before this change: their failures were never reported.
ALTER TABLE driver_applications ADD COLUMN email_status VARCHAR(20) NOT NULL DEFAULT 'NONE';
ALTER TABLE driver_applications ADD COLUMN emailed_at TIMESTAMP WITH TIME ZONE;
UPDATE driver_applications SET email_status = CASE WHEN email IS NULL THEN 'NO_EMAIL' WHEN notification_failed THEN 'FAILED' ELSE 'UNVERIFIED' END
WHERE status IN ('ACCEPTED', 'REJECTED');

CREATE TABLE contact_replies (
    id UUID PRIMARY KEY,
    country_id UUID NOT NULL REFERENCES countries(id),
    message_id UUID NOT NULL REFERENCES contact_messages(id) ON DELETE CASCADE,
    body TEXT NOT NULL,
    sent_by VARCHAR(255),
    delivery_status VARCHAR(20) NOT NULL,
    sent_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_contact_replies_message ON contact_replies (country_id, message_id, sent_at);

INSERT INTO contact_replies (id, country_id, message_id, body, sent_by, delivery_status, sent_at)
SELECT gen_random_uuid(), country_id, id, reply_message, replied_by, CASE WHEN reply_failed THEN 'FAILED' ELSE 'UNVERIFIED' END, replied_at
FROM contact_messages WHERE replied_at IS NOT NULL AND reply_message IS NOT NULL;
