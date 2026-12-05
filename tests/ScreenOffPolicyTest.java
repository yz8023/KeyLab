import com.slimenull.customsidebuttonfunctions.gesture.ScreenOffPolicy;
public class ScreenOffPolicyTest {
    public static void main(String[] args) {
        int n=0;
        for (boolean at : new boolean[]{false,true})
            for (boolean now : new boolean[]{false,true})
                for (boolean allow : new boolean[]{false,true}) {
                    boolean expected = allow || (at && now);
                    if (ScreenOffPolicy.mayExecute(at,now,allow) != expected) throw new AssertionError();
                    n++;
                }
        System.out.println("ScreenOffPolicy: " + n + " checks passed");
    }
}
