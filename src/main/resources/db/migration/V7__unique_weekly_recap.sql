CREATE UNIQUE INDEX idx_notification_weekly_recap
    ON notification(user_id, ref_id)
    WHERE type = 'RECAP_HEBDO' AND ref_type = 'SEMAINE';
