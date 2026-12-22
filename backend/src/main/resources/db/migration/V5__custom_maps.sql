-- Custom (hand-drawn) maps: style flag, sketch data, and an optional base image
-- (sketch PNG or AI-rendered map).

ALTER TABLE maps
    ADD COLUMN map_style VARCHAR(20) NOT NULL DEFAULT 'terrain' AFTER world_id,
    ADD COLUMN sketch_json MEDIUMTEXT NULL AFTER terrain_tags,
    ADD COLUMN image_id BIGINT UNSIGNED NULL AFTER sketch_json,
    ADD CONSTRAINT fk_maps_image_custom FOREIGN KEY (image_id) REFERENCES uploads (id) ON DELETE SET NULL;

ALTER TABLE maps
    ADD CONSTRAINT chk_maps_map_style CHECK (map_style IN ('terrain', 'custom'));
