-- Worldbuilder initial schema

CREATE TABLE users (
    id            BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    email         VARCHAR(255)  NOT NULL,
    password_hash VARCHAR(100)  NOT NULL,
    display_name  VARCHAR(100)  NOT NULL,
    created_at    TIMESTAMP(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at    TIMESTAMP(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT uk_users_email UNIQUE (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE worlds (
    id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT UNSIGNED NOT NULL,
    name        VARCHAR(200) NOT NULL,
    description TEXT         NULL,
    created_at  TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at  TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_worlds_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    INDEX idx_worlds_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE uploads (
    id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT UNSIGNED NOT NULL,
    storage_key VARCHAR(255)  NOT NULL,
    mime        VARCHAR(100)  NOT NULL,
    byte_size   BIGINT        NOT NULL,
    width       INT           NULL,
    height      INT           NULL,
    created_at  TIMESTAMP(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_uploads_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uk_uploads_storage_key UNIQUE (storage_key),
    INDEX idx_uploads_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE maps (
    id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    world_id    BIGINT UNSIGNED NOT NULL,
    name        VARCHAR(200) NOT NULL,
    description TEXT         NULL,
    image_id    BIGINT UNSIGNED NULL,
    board_x     DOUBLE       NOT NULL DEFAULT 0,
    board_y     DOUBLE       NOT NULL DEFAULT 0,
    board_width DOUBLE       NOT NULL DEFAULT 800,
    created_at  TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at  TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_maps_world FOREIGN KEY (world_id) REFERENCES worlds (id) ON DELETE CASCADE,
    CONSTRAINT fk_maps_image FOREIGN KEY (image_id) REFERENCES uploads (id) ON DELETE SET NULL,
    INDEX idx_maps_world (world_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE characters (
    id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    world_id    BIGINT UNSIGNED NOT NULL,
    name        VARCHAR(200) NOT NULL,
    avatar_id   BIGINT UNSIGNED NULL,
    summary     VARCHAR(1000) NULL,
    details_md  MEDIUMTEXT   NULL,
    created_at  TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at  TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_characters_world FOREIGN KEY (world_id) REFERENCES worlds (id) ON DELETE CASCADE,
    CONSTRAINT fk_characters_avatar FOREIGN KEY (avatar_id) REFERENCES uploads (id) ON DELETE SET NULL,
    INDEX idx_characters_world (world_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE events (
    id            BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    world_id      BIGINT UNSIGNED NOT NULL,
    title         VARCHAR(200)  NOT NULL,
    details_md    MEDIUMTEXT    NULL,
    time_label    VARCHAR(200)  NOT NULL,
    time_order    DECIMAL(20,6) NOT NULL,
    map_id        BIGINT UNSIGNED NULL,
    location_text VARCHAR(500)  NULL,
    created_at    TIMESTAMP(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at    TIMESTAMP(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_events_world FOREIGN KEY (world_id) REFERENCES worlds (id) ON DELETE CASCADE,
    CONSTRAINT fk_events_map FOREIGN KEY (map_id) REFERENCES maps (id) ON DELETE SET NULL,
    INDEX idx_events_world_order (world_id, time_order, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE event_participants (
    event_id     BIGINT UNSIGNED NOT NULL,
    character_id BIGINT UNSIGNED NOT NULL,
    role_note    VARCHAR(500) NULL,
    PRIMARY KEY (event_id, character_id),
    CONSTRAINT fk_ep_event FOREIGN KEY (event_id) REFERENCES events (id) ON DELETE CASCADE,
    CONSTRAINT fk_ep_character FOREIGN KEY (character_id) REFERENCES characters (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE placements (
    id           BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    character_id BIGINT UNSIGNED NOT NULL,
    map_id       BIGINT UNSIGNED NOT NULL,
    x            DECIMAL(8,6)  NOT NULL,
    y            DECIMAL(8,6)  NOT NULL,
    created_at   TIMESTAMP(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at   TIMESTAMP(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_placements_character FOREIGN KEY (character_id) REFERENCES characters (id) ON DELETE CASCADE,
    CONSTRAINT fk_placements_map FOREIGN KEY (map_id) REFERENCES maps (id) ON DELETE CASCADE,
    CONSTRAINT uk_placements_character UNIQUE (character_id),
    CONSTRAINT chk_placements_x CHECK (x >= 0 AND x <= 1),
    CONSTRAINT chk_placements_y CHECK (y >= 0 AND y <= 1),
    INDEX idx_placements_map (map_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
