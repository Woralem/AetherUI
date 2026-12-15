package dev.aetherui.client.ui;

import java.util.IdentityHashMap;
import java.util.Objects;
import java.util.function.Supplier;

/** UI-thread value. Reads made while drawing a screen bind that screen to this value. */
public final class State<T> implements Supplier<T> {
    private static final ThreadLocal<Reads> TRACKER = new ThreadLocal<>();
    private T value;
    private long version;
    private State(T value) { this.value = Objects.requireNonNull(value); }
    public static <T> State<T> of(T value) { return new State<>(value); }
    public void update(java.util.function.UnaryOperator<T> change){set(change.apply(value));}
    /** A lazy computed value. Propagate dependencies even on a cache hit. */
    public static <V> Supplier<V> derived(Supplier<V> compute){
        Objects.requireNonNull(compute);
        return new Supplier<>(){
            final Reads deps=new Reads();
            boolean computing;
            V cached;
            public V get(){
                if(computing)throw new IllegalStateException("Circular state dependency");
                if(cached==null || deps.changed()){
                    computing=true;cached=null;
                    try {deps.track(()->cached=Objects.requireNonNull(compute.get()));}
                    finally {computing=false;}
                }
                Reads outer=TRACKER.get();
                if(outer!=null)outer.values.putAll(deps.values);
                return cached;
            }
        };
    }
    public void set(T next) {
        if (!Objects.equals(value, Objects.requireNonNull(next))) { value = next; version++; }
    }
    @Override public T get() {
        var reads = TRACKER.get();
        if (reads != null) reads.values.put(this, version);
        return value;
    }

    static final class Reads {
        private final IdentityHashMap<State<?>,Long> values = new IdentityHashMap<>();
        boolean changed() {
            for (var entry : values.entrySet()) if (entry.getKey().version != entry.getValue()) return true;
            return false;
        }
        void track(Runnable callback) {
            Reads old = TRACKER.get();
            values.clear();
            TRACKER.set(this);
            try { callback.run(); }
            finally { if (old == null) TRACKER.remove(); else TRACKER.set(old); }
        }
    }
}
