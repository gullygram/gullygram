-- V49: Add parent-facing nudge notification types (managed kids have no app, so
-- check-in / skill-up / session-reminder / membership nudges are delivered to the
-- guardian both as a push AND as an in-app Alerts entry via NudgeService).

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
        'HUDDLE_REMINDER_OWNER',
        'CHILD_CHECKED_IN',
        'SKILL_LEVEL_UP',
        'SESSION_REMINDER',
        'MEMBERSHIP'
    ));
