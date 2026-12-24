package io.github.queqian1961.relaxer;

final class CoverMotion {
    // Damped spring, normalized at the last frame so opacity and clipping stay bounded.
    static float spring(float t,boolean opening){
        double damping=opening?.88:.92;
        double span=opening?6.45:6.05;
        return (float)Math.min(1,step(t*span,damping)/step(span,damping));
    }
    private static double step(double t,double damping){
        double w=Math.sqrt(1-damping*damping);
        return 1-Math.exp(-damping*t)*(Math.cos(w*t)+damping*Math.sin(w*t)/w);
    }
    static float across(float t){return t+.78f*t*(1-t);}
    static float size(float t){return t-.48f*t*(1-t);}
}
