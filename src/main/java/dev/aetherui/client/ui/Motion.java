package dev.aetherui.client.ui;

/** Exponential easing. The half-life is in seconds. */
public final class Motion {
    private float value;
    private final float halfLife;
    public Motion(float initial, float halfLife) {
        if (!(halfLife > 0) || !Float.isFinite(halfLife)) throw new IllegalArgumentException("Invalid half-life");
        this.value = initial;
        this.halfLife = halfLife;
    }
    public float value() { return value; }
    public void snap(float next) { value = next; }
    public boolean advance(float target, double seconds) {
        if(target==value)return false;
        float last = value;
        double k = Math.pow(.5, Math.max(0,seconds)/halfLife);
        value = (float) (target + (value-target) * k);
        if (Math.abs(target-value) < .001f) value = target;
        return last != value;
    }
}
