package dev.aetherui.client.ui;

/** Damped harmonic motion solved analytically, independent of frame rate. */
public record Spring(double frequency,double damping) {
    public static final Spring SMOOTH=new Spring(4.2,1);
    public static final Spring BOUNCY=new Spring(3.4,.62);
    public Spring {
        if(!Double.isFinite(frequency)||frequency<=0||!(damping>0&&damping<=1))
            throw new IllegalArgumentException("Expected positive Hz and damping in (0,1]");
    }
    public static final class Value {
        private double value,velocity;
        public Value(float initial){snap(initial);}
        public float get(){return (float)value;}
        public void snap(float target){value=target;velocity=0;}
        public boolean advance(Spring spring,float target,double seconds) {
            if(value==target && velocity==0)return false;
            double dt=Math.max(0,seconds);
            double w=2*Math.PI*spring.frequency, k=spring.damping*w, decay=Math.exp(-k*dt);
            double omega=Math.sqrt(Math.max(0,w*w-k*k));
            double c=Math.cos(omega*dt), s=omega<1e-7?dt:Math.sin(omega*dt)/omega;
            double error=value-target;
            value=target+decay*(error*c+(velocity+k*error)*s);
            velocity=decay*(velocity*c-(k*velocity+w*w*error)*s);
            if(Math.abs(value-target)<.0005 && Math.abs(velocity)<.005)snap(target);
            return true;
        }
    }
}
