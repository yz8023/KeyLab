import com.slimenull.customsidebuttonfunctions.data.SettingsSyncPolicy;
import com.slimenull.customsidebuttonfunctions.data.SettingsSyncPolicy.RemoteRead;

public class SettingsSyncPolicyTest {
    static void check(boolean actual, boolean expected) { if (actual != expected) throw new AssertionError(); }
    public static void main(String[] args) {
        check(SettingsSyncPolicy.shouldPublishLocal(false,false,false),false);
        check(SettingsSyncPolicy.shouldPublishLocal(false,true,false),false);
        check(SettingsSyncPolicy.shouldPublishLocal(true,false,false),false);
        check(SettingsSyncPolicy.shouldPublishLocal(true,true,false),true);
        check(SettingsSyncPolicy.shouldPublishLocal(true,true,true),false);
        check(SettingsSyncPolicy.shouldTryLegacy(RemoteRead.ABSENT),true);
        check(SettingsSyncPolicy.shouldTryLegacy(RemoteRead.VALID),false);
        check(SettingsSyncPolicy.shouldTryLegacy(RemoteRead.INVALID_OR_UNAVAILABLE),false);
        check(SettingsSyncPolicy.shouldTryLegacy(null),false);
        System.out.println("SettingsSyncPolicy: 9 checks passed");
    }
}
