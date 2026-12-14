package dev.aetherui.client.ui;

import java.util.ArrayList;
import java.util.Objects;

/** A sequence of interpolated values in seconds. Advance it from UiScreen.onFrame. */
public final class Timeline {
    public enum Curve { LINEAR, SMOOTH, EASE_OUT }
    private record Step(float from,float to,double start,double end,Curve curve){}
    private final ArrayList<Step> steps=new ArrayList<>();
    private final State<Float> current;
    private final float initial;
    private double duration,position;
    private boolean loop;
    private float last;
    public Timeline(float start) {
        if(!Float.isFinite(start))throw new IllegalArgumentException("Invalid value");
        initial=last=start;current=State.of(start);
    }
    public Timeline to(float value,double seconds,Curve curve) {
        if(!Float.isFinite(value)||!(seconds>0)||!Double.isFinite(duration+seconds))
            throw new IllegalArgumentException("Invalid keyframe");
        steps.add(new Step(last,value,duration,duration+seconds,Objects.requireNonNull(curve)));
        last=value;duration+=seconds;return this;
    }
    public Timeline hold(double seconds){return to(last,seconds,Curve.LINEAR);}
    public Timeline loop(){loop=true;return this;}
    public float get(){return current.get();}
    public void restart(){position=0;current.set(initial);}
    public void finish(){position=duration;current.set(last);}
    public void advance(double dt){
        if(!(dt>0)||!Double.isFinite(dt)||duration==0)return;
        position+=dt;
        if(loop)position%=duration;
        else if(position>=duration){finish();return;}
        for(var step:steps)if(position<=step.end){
            double x=(position-step.start)/(step.end-step.start);
            double ratio=switch(step.curve){
                case LINEAR->x;
                case SMOOTH->x*x*(3-2*x);
                case EASE_OUT->1-Math.pow(1-x,3);
            };
            current.set((float)(step.from+(step.to-step.from)*ratio));
            return;
        }
    }
}
