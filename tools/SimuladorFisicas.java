import com.webswing.physics.*;
import com.webswing.physics.SwingPhysics.Controls;

public class SimuladorFisicas {
    static V3 look = new V3(0,0,1);
    static void pendulum(String name, Controls c, int ticks, double L, double startDeg) {
        V3 a = new V3(0,60,0);
        double t = Math.toRadians(startDeg);
        V3 p = a.add(new V3(0, -Math.cos(t)*L, -Math.sin(t)*L)), v = V3.ZERO;
        double len = L, maxS = 0, maxT = 0, maxStretch = 0, period = -1, lastHigh = 0;
        double[] amp = new double[ticks];
        for (int i=0;i<ticks;i++) {
            var r = SwingPhysics.swing(p, v, a, len, 1e9, c);
            p = r.position; v = r.velocity; len = r.ropeLength;
            maxS = Math.max(maxS, v.length()); maxT = Math.max(maxT, r.tension);
            maxStretch = Math.max(maxStretch, p.sub(a).length() - len);
            amp[i] = Math.toDegrees(Math.acos(Math.max(-1,Math.min(1,(a.y()-p.y())/p.sub(a).length()))));
            if (Double.isNaN(p.x()+p.y()+p.z())) throw new RuntimeException("NaN");
        }
        StringBuilder sb = new StringBuilder();
        for (int w=0; w<ticks; w+=200) { double m=0; for (int i=w;i<Math.min(ticks,w+200);i++) m=Math.max(m,amp[i]); sb.append(String.format("%.0f ",m)); }
        System.out.printf("%-22s maxV=%.1f b/s  maxG=%.2f  stretch=%.2f  len=%.1f  amplitud por 10s: %s%n", name, maxS*20, maxT, maxStretch, len, sb);
    }
    /** Ciudad sintética: anclajes a 30 bloques de altura, soltando en la subida. */
    static void travel(String name, boolean jumpRelease, boolean pump) {
        V3 p = new V3(0,25,0), v = new V3(0,0,0.4);
        V3 anchor = null; double len = 0, start = p.z(); int ticks = 1200, swings = 0, cool=0;
        double minY = 1e9, maxY = -1e9, sumV=0; int side=1; int grounded=0;
        for (int i=0;i<ticks;i++) {
            var c = new Controls(pump?1:0, 0, false, look);
            if (anchor == null && cool<=0 && v.y() < 0.1 && p.y() < 34) {
                anchor = new V3(p.x()*0.0 + side*7, Math.max(p.y()+14, 32), p.z()+17); side=-side;
                len = anchor.sub(p).length(); swings++;
            }
            if (anchor != null) {
                double safe = anchor.y() - 2.6 - 1.0;
                var r = SwingPhysics.swing(p, v, anchor, len, safe, c);
                p = r.position; v = r.velocity; len = r.ropeLength;
                boolean rising = v.y() > 0 && p.z() > anchor.z() && (v.y() < v.z()*0.75 || p.y() > anchor.y()-6);
                if (rising && v.y() > 0.25 || p.y() > anchor.y()-1.5 || p.z() > anchor.z()+14) {
                    v = jumpRelease ? SwingPhysics.releaseBoost(v, look) : SwingPhysics.release(v);
                    anchor = null; cool = 4;
                }
            } else { v = SwingPhysics.fly(v, c); p = p.add(v); cool--; }
            if (p.y() <= 1) { p = p.withY(1); v = v.withY(0); grounded++; }
            minY = Math.min(minY,p.y()); maxY = Math.max(maxY,p.y()); sumV+=v.length();
        }
        System.out.printf("%-22s media=%.1f b/s horizontal=%.1f b/s columpios=%d alturas %.0f..%.0f ticksSuelo=%d%n",
            name, sumV/ticks*20, (p.z()-start)/(ticks/20.0), swings, minY, maxY, grounded);
    }
    public static void main(String[] args) {
        Controls none = new Controls(0,0,false,look);
        pendulum("pendulo libre L20", none, 1200, 20, 60);
        pendulum("pendulo libre L40", none, 1200, 40, 75);
        pendulum("colgado + W", new Controls(1,0,false,look), 1200, 20, 0);
        pendulum("impulsando W", new Controls(1,0,false,look), 1200, 20, 30);
        pendulum("recogiendo", new Controls(0,0,true,look), 100, 25, 60);
        pendulum("frenando S", new Controls(-1,0,false,look), 600, 20, 60);
        travel("viaje sin teclas", false, false);
        travel("viaje con W", false, true);
        travel("viaje W + salto", true, true);
        V3 v = new V3(0,0,2.0); for (int i=0;i<200;i++) v = SwingPhysics.fly(v, none);
        System.out.printf("caida terminal %.1f b/s%n", -v.y()*20);
    }
}
