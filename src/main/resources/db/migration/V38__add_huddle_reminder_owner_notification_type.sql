-- V38: Add HUDDLE_REMINDER_OWNER to the notification type check constraint.
-- Fires from HuddleReminderScheduler (T-2h push to the huddle creator/host).

ALTER TABLE notification DROP CONSTRAINT IF EXISTS notification_type_check;

ALTER TABLE notification
    ADD CONSTRAINT notification_type_check
    CHECK (type IN (
        'FRIEND_REQUEST',
        'FRIEND_ACCEPT',
        'POST_LIKE',
        'POST_COMMENT',
        'NEW_MESSAGE',
        'HUDDLE_NEARBY',
        'HUDDLE_CREATED',
        'HUDDLE_UPDATE',
        'HUDDLE_ENDED',
        'HUDDLE_REMINDER_OWNER'
    ));
