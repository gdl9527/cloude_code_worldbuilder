package com.worldbuilder.map;

import java.time.LocalDateTime;

/** Map row (MyBatis-mapped). imageWidth/imageHeight come from a join with uploads. */
public class Map {

    private Long id;
    private Long worldId;
    private String name;
    private String description;
    private Long imageId;
    private Integer imageWidth;
    private Integer imageHeight;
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

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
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
