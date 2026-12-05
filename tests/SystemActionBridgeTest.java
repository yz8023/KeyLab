import com.slimenull.customsidebuttonfunctions.xposed.SystemActionBridge;
import com.slimenull.customsidebuttonfunctions.xposed.SystemActionBridge.Result;

public class SystemActionBridgeTest {
    public static class BundleStub {}
    public static class LockService {
        int calls;
        public void lockNow(BundleStub opts) { if (opts != null) throw new AssertionError("expected null options"); calls++; }
        public void lockNow(String wrong) { throw new AssertionError("wrong overload"); }
    }
    public static class StatusService { int calls; public void expandSettingsPanel() { calls++; } }
    public static class Throwing { int calls; public void expandSettingsPanel() { calls++; throw new RuntimeException("after side effect"); } }
    public static class WrongReturn { public boolean expandSettingsPanel() { throw new AssertionError("wrong return type called"); } }
    public static class WrongSignature { public void expandSettingsPanel(String value) { throw new AssertionError("wrong signature called"); } }
    static void check(boolean yes) { if (!yes) throw new AssertionError(); }
    public static void main(String[] args) {
        LockService l=new LockService(); check(SystemActionBridge.requestLock(l,BundleStub.class)==Result.REQUESTED); check(l.calls==1);
        StatusService s=new StatusService(); check(SystemActionBridge.requestQuickSettings(s)==Result.REQUESTED); check(s.calls==1);
        Throwing x=new Throwing(); check(SystemActionBridge.requestQuickSettings(x)==Result.FAILED); check(x.calls==1);
        check(SystemActionBridge.requestLock(null,BundleStub.class)==Result.UNAVAILABLE);
        check(SystemActionBridge.requestLock(l,null)==Result.UNAVAILABLE);
        check(SystemActionBridge.requestLock(l,Integer.class)==Result.UNAVAILABLE); check(l.calls==1);
        check(SystemActionBridge.requestQuickSettings(new WrongReturn())==Result.UNAVAILABLE);
        check(SystemActionBridge.requestQuickSettings(new WrongSignature())==Result.UNAVAILABLE);
        check(SystemActionBridge.requestQuickSettings(null)==Result.UNAVAILABLE);
        System.out.println("SystemActionBridge: 9 scenarios passed");
    }
}
