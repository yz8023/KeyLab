import com.slimenull.customsidebuttonfunctions.gesture.MultiKeyGestureEngine;
import com.slimenull.customsidebuttonfunctions.gesture.MultiKeyGestureEngine.Button;
import com.slimenull.customsidebuttonfunctions.gesture.MultiKeyGestureEngine.Config;
import com.slimenull.customsidebuttonfunctions.gesture.MultiKeyGestureEngine.Result;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class MultiKeyGestureEngineTest {
    static Config cfg(boolean dbl, boolean lng) { return new Config(300, 500, dbl, lng); }
    static MultiKeyGestureEngine setup(Map<Button, Config> m) { MultiKeyGestureEngine e=new MultiKeyGestureEngine(); e.configure(m,0); return e; }
    static void eq(List<Result> results, String... expected) {
        List<String> actual=results.stream().map(Object::toString).collect(java.util.stream.Collectors.toList());
        if (!actual.equals(List.of(expected))) throw new AssertionError("expected="+List.of(expected)+" actual="+actual);
    }
    static void fails(Runnable r) { try {r.run(); throw new AssertionError("expected failure");} catch(IllegalArgumentException | NullPointerException expected) {} }
    public static void main(String[] args) {
        MultiKeyGestureEngine e=setup(Map.of(Button.LEFT,cfg(true,true),Button.RIGHT,cfg(true,true)));
        eq(e.down(Button.LEFT,10)); eq(e.up(Button.LEFT,20)); eq(e.down(Button.RIGHT,30)); eq(e.up(Button.RIGHT,40));
        eq(e.advanceTo(340),"LEFT:SINGLE@320","RIGHT:SINGLE@340");
        e=setup(Map.of(Button.LEFT,cfg(true,true),Button.RIGHT,cfg(true,true)));
        eq(e.down(Button.LEFT,10)); eq(e.up(Button.LEFT,20)); eq(e.down(Button.LEFT,30)); eq(e.up(Button.LEFT,40),"LEFT:DOUBLE@40"); eq(e.advanceTo(600));
        e=setup(Map.of(Button.LEFT,cfg(false,true),Button.RIGHT,cfg(false,true)));
        eq(e.down(Button.RIGHT,20)); eq(e.down(Button.LEFT,20)); eq(e.advanceTo(520),"LEFT:LONG@520","RIGHT:LONG@520"); eq(e.up(Button.LEFT,521));
        e=setup(Map.of(Button.VOLUME_UP,cfg(false,false))); eq(e.down(Button.VOLUME_UP,1)); eq(e.up(Button.VOLUME_UP,5),"VOLUME_UP:SINGLE@5");
        e=setup(Map.of(Button.LEFT,cfg(true,true))); eq(e.down(Button.RIGHT,1)); eq(e.up(Button.RIGHT,2)); eq(e.advanceTo(600));
        e=setup(Map.of(Button.LEFT,cfg(true,true))); eq(e.down(Button.LEFT,1)); eq(e.up(Button.LEFT,20)); e.configure(Map.of(Button.LEFT,cfg(true,true)),21); eq(e.advanceTo(900));
        e=setup(Map.of(Button.LEFT,cfg(true,true))); eq(e.down(Button.LEFT,1)); e.cancel(Button.LEFT,100); eq(e.up(Button.LEFT,200)); eq(e.advanceTo(900));
        e=setup(Map.of(Button.LEFT,cfg(true,true),Button.RIGHT,cfg(true,true))); eq(e.down(Button.LEFT,1)); eq(e.up(Button.LEFT,2)); eq(e.down(Button.RIGHT,3)); e.cancel(Button.RIGHT,100); eq(e.advanceTo(302),"LEFT:SINGLE@302");
        e=setup(Map.of(Button.LEFT,cfg(true,true))); eq(e.down(Button.LEFT,1)); eq(e.up(Button.LEFT,50)); eq(e.down(Button.LEFT,350),"LEFT:SINGLE@350"); eq(e.up(Button.LEFT,351)); eq(e.advanceTo(651),"LEFT:SINGLE@651");
        e=setup(Map.of(Button.LEFT,cfg(true,true))); eq(e.down(Button.LEFT,1)); eq(e.down(Button.LEFT,2)); eq(e.advanceTo(501),"LEFT:LONG@501");
        MultiKeyGestureEngine bad=e; fails(()->bad.up(Button.LEFT,500)); fails(()->new Config(0,500,true,true)); fails(()->new Config(301,10001,true,true));
        // Rejected reconfiguration must not replace the existing configuration.
        e=setup(Map.of(Button.LEFT,cfg(false,false))); Map<Button,Config> invalid=new EnumMap<>(Button.class); invalid.put(Button.RIGHT,null); MultiKeyGestureEngine a=e; fails(()->a.configure(invalid,1)); eq(e.down(Button.LEFT,2)); eq(e.up(Button.LEFT,3),"LEFT:SINGLE@3");
        System.out.println("MultiKeyGestureEngine: 12 scenarios passed");
    }
}
