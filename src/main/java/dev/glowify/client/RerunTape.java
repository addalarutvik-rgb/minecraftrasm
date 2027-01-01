package dev.glowify.client;

import java.util.ArrayList;
import java.util.List;

/** One input frame per client tick. Reaching the end in midair is not a landing. */
final class RerunTape<T> {
    enum Result { RUNNING, LANDED, TIMEOUT }
    private final List<T> frames = new ArrayList<>();
    private int cursor, airborne;

    void add(T frame) { frames.add(frame); }
    List<T> snapshot() { return List.copyOf(frames); }
    int size() { return frames.size(); }
    boolean updateTimer() { return !frames.isEmpty() && size() % 20 == 0; }
    T next() { return cursor < size() ? frames.get(cursor++) : null; }

    Result finishTick(boolean grounded) {
        if (cursor < size()) return Result.RUNNING;
        if (grounded) return Result.LANDED;
        return ++airborne >= 600 ? Result.TIMEOUT : Result.RUNNING;
    }

    void clear() {
        frames.clear();
        cursor = airborne = 0;
    }
}
