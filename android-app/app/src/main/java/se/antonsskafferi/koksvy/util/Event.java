package se.antonsskafferi.koksvy.util;

import androidx.annotation.Nullable;

/** Engångshändelse för LiveData (t.ex. "Ny beställning") så att den inte visas två gånger. */
public final class Event<T> {

    private final T content;
    private boolean handled;

    public Event(T content) {
        this.content = content;
    }

    /** Returnerar innehållet första gången, därefter null. */
    @Nullable
    public T getContentIfNotHandled() {
        if (handled) return null;
        handled = true;
        return content;
    }

    public T peekContent() {
        return content;
    }
}
