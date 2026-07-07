package com.goblinc4.block;

import java.util.concurrent.ScheduledFuture;

public class GoblinC4BlockEntity {

    public enum State { INACTIVE, ACTIVE }

    public static final int COUNTDOWN_TICKS = 5;

    private volatile State state = State.INACTIVE;
    private volatile int ticksRemaining = 0;
    private ScheduledFuture<?> countdownFuture;

    /** Returns true if the entity was INACTIVE and is now ACTIVE. */
    public boolean activate() {
        if (state != State.INACTIVE) return false;
        state = State.ACTIVE;
        ticksRemaining = COUNTDOWN_TICKS;
        return true;
    }

    /** Decrements the countdown. Returns true when the countdown reaches zero. */
    public boolean tick() {
        if (state != State.ACTIVE) return false;
        ticksRemaining--;
        return ticksRemaining <= 0;
    }

    /** Cancels the countdown and resets state to INACTIVE. */
    public void cancel() {
        state = State.INACTIVE;
        ticksRemaining = 0;
    }

    public State getState() { return state; }
    public int getTicksRemaining() { return ticksRemaining; }
    public int getElapsedTicks() { return COUNTDOWN_TICKS - ticksRemaining; }

    public void setCountdownFuture(ScheduledFuture<?> future) { this.countdownFuture = future; }
    public void cancelFuture() { if (countdownFuture != null) countdownFuture.cancel(false); }
}
