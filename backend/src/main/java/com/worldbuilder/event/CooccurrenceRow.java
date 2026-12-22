package com.worldbuilder.event;

/** A pair of characters that share events, with the shared-event count. */
public class CooccurrenceRow {

    private long source;
    private long target;
    private long weight;

    public CooccurrenceRow() {
    }

    public long getSource() {
        return source;
    }

    public void setSource(long source) {
        this.source = source;
    }

    public long getTarget() {
        return target;
    }

    public void setTarget(long target) {
        this.target = target;
    }

    public long getWeight() {
        return weight;
    }

    public void setWeight(long weight) {
        this.weight = weight;
    }
}
