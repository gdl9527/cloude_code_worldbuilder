package com.worldbuilder.event;

/** Event participant row (MyBatis-mapped; composite primary key). */
public class EventParticipant {

    private Long eventId;
    private Long characterId;
    private String roleNote;

    public EventParticipant() {
    }

    public EventParticipant(Long eventId, Long characterId, String roleNote) {
        this.eventId = eventId;
        this.characterId = characterId;
        this.roleNote = roleNote;
    }

    public Long getEventId() {
        return eventId;
    }

    public void setEventId(Long eventId) {
        this.eventId = eventId;
    }

    public Long getCharacterId() {
        return characterId;
    }

    public void setCharacterId(Long characterId) {
        this.characterId = characterId;
    }

    public String getRoleNote() {
        return roleNote;
    }

    public void setRoleNote(String roleNote) {
        this.roleNote = roleNote;
    }
}
