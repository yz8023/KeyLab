import com.slimenull.customsidebuttonfunctions.gesture.KeySafetyPolicy;
public class KeySafetyPolicyTest {
    static void require(boolean b, String s) { if (!b) throw new AssertionError(s); }
    public static void main(String[] args) {
        require(KeySafetyPolicy.matches(782, 782, 0), "left key code");
        require(KeySafetyPolicy.matches(722, 767, 722), "vendor scan code");
        require(!KeySafetyPolicy.matches(0, 782, 0), "zero scan must not match");
        require(!KeySafetyPolicy.matches(26, 26, 116), "power key never matched");
        require(!KeySafetyPolicy.matches(114, 25, 114), "linux volume down never matched");
        require(!KeySafetyPolicy.matches(735, 25, 735), "protected android key never matched via scan");
        require(!KeySafetyPolicy.matches(735, 735, 116), "protected linux scan never matched via keycode");
        require(!KeySafetyPolicy.matchesRaw(116, 116), "raw power never matched");
        require(KeySafetyPolicy.matchesRaw(735, 735), "vendor raw allowed");
        require(!KeySafetyPolicy.matchesRaw(-1, -1), "negative key never matched");
        System.out.println("KeySafetyPolicy: 10 checks passed");
    }
}
