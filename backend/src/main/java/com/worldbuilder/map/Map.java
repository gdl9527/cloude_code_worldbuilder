package com.worldbuilder.map;

import java.time.LocalDateTime;

/** Map row (MyBatis-mapped). Terrain is generated from seed + tags on the client. */
public class Map {

    private Long id;
    private Long worldId;
    private String name;
    private String mapStyle;
    private String description;
    private Long terrainSeed;
    private String terrainTags; // comma-separated
    private String sketchJson;
    private Long imageId;
    private Integer imageWidth;  // from a join with uploads
    private Integer imageHeight; // from a join with uploads
    private Double boardX;
    private Double boardY;
    private Double boardWidth;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Map() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getWorldId() {
        return worldId;
    }

    public void setWorldId(Long worldId) {
        this.worldId = worldId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getMapStyle() {
        return mapStyle;
    }

    public void setMapStyle(String mapStyle) {
        this.mapStyle = mapStyle;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Long getTerrainSeed() {
        return terrainSeed;
    }

    public void setTerrainSeed(Long terrainSeed) {
        this.terrainSeed = terrainSeed;
    }

    public String getTerrainTags() {
        return terrainTags;
    }

    public void setTerrainTags(String terrainTags) {
        this.terrainTags = terrainTags;
    }

    public String getSketchJson() {
        return sketchJson;
    }

    public void setSketchJson(String sketchJson) {
        this.sketchJson = sketchJson;
    }

    public Long getImageId() {
        return imageId;
    }

    public void setImageId(Long imageId) {
        this.imageId = imageId;
    }

    public Integer getImageWidth() {
        return imageWidth;
    }

    public void setImageWidth(Integer imageWidth) {
        this.imageWidth = imageWidth;
    }

    public Integer getImageHeight() {
        return imageHeight;
    }

    public void setImageHeight(Integer imageHeight) {
        this.imageHeight = imageHeight;
    }

    public Double getBoardX() {
        return boardX;
    }

    public void setBoardX(Double boardX) {
        this.boardX = boardX;
    }

    public Double getBoardY() {
        return boardY;
    }

    public void setBoardY(Double boardY) {
        this.boardY = boardY;
    }

    public Double getBoardWidth() {
        return boardWidth;
    }

    public void setBoardWidth(Double boardWidth) {
        this.boardWidth = boardWidth;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
