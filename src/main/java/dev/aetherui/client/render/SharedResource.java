package dev.aetherui.client.render;

import java.util.Objects;
import java.util.function.*;

/** Reference counting is confined to the render thread. */
final class SharedResource<T> {
    private final Supplier<T> factory;
    private final Consumer<T> dispose;
    private T resource;
    private int references;
    SharedResource(Supplier<T> factory,Consumer<T> dispose){this.factory=factory;this.dispose=dispose;}
    T acquire(){
        if(resource==null)resource=Objects.requireNonNull(factory.get());
        references++;return resource;
    }
    void release(){
        if(references<=0)throw new IllegalStateException("Unbalanced release");
        if(--references==0){
            T old=resource;resource=null;
            dispose.accept(old);
        }
    }
    int references(){return references;}
}
