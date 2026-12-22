-- Per-user settings; currently holds the user's own AI API key when they opt in.

CREATE TABLE user_settings (
    user_id    BIGINT UNSIGNED PRIMARY KEY,
    ai_api_key VARCHAR(255) NULL,
    updated_at TIMESTAMP(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_user_settings_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
