package com.chemiera.chera.previous;

/** The narrow per-channel state touched by old-host migration. */
public interface OldLane {
    /** Locked recipe. */
    String chera$selection();

    /** Running recipe. */
    String chera$operation();

    /** Completed recipe ticks. */
    int chera$progress();

    /** Restores a suspended operation after the old host clears an unmatched job. */
    void chera$restore(String id, int ticks);

    /** Explicit operator acknowledgement. */
    void chera$unlock();
}
