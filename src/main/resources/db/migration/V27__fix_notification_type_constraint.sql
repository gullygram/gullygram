-- Drop the existing check constraint and recreate it with all current notification types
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
        'HUDDLE_UPDATE'
    ));
