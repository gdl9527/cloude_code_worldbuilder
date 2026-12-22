package com.worldbuilder.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Event row (MyBatis-mapped). */
public class Event {

    private Long id;
    private Long worldId;
    private String title;
    private String detailsMd;
    private String timeLabel;
    private BigDecimal timeOrder;
    private Long mapId;
    private Long coverId;
    private String locationText;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Event() {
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

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDetailsMd() {
        return detailsMd;
    }

    public void setDetailsMd(String detailsMd) {
        this.detailsMd = detailsMd;
    }

    public String getTimeLabel() {
        return timeLabel;
    }

    public void setTimeLabel(String timeLabel) {
        this.timeLabel = timeLabel;
    }

    public BigDecimal getTimeOrder() {
        return timeOrder;
    }

    public void setTimeOrder(BigDecimal timeOrder) {
        this.timeOrder = timeOrder;
    }

    public Long getMapId() {
        return mapId;
    }

    public void setMapId(Long mapId) {
        this.mapId = mapId;
    }

    public Long getCoverId() {
        return coverId;
    }

    public void setCoverId(Long coverId) {
        this.coverId = coverId;
    }

    public String getLocationText() {
        return locationText;
    }

    public void setLocationText(String locationText) {
        this.locationText = locationText;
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
