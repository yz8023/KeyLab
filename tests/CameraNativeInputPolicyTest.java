import com.slimenull.customsidebuttonfunctions.gesture.CameraNativeInputPolicy;
public class CameraNativeInputPolicyTest {
    static void ck(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args) {
        for(int key=765;key<=773;key++) ck(CameraNativeInputPolicy.preserveKeyEvent("PLG110",36,key,0),"vendor candidate "+key);
        for(int scan:new int[]{722,724}) {
            ck(CameraNativeInputPolicy.preserveKeyEvent("PLG110",36,0,scan),"observed scan");
            ck(CameraNativeInputPolicy.preserveRawKey("PLG110",36,scan),"observed raw key");
        }
        ck(!CameraNativeInputPolicy.preserveKeyEvent("PLG110",36,781,0),"left candidate unaffected");
        ck(!CameraNativeInputPolicy.preserveKeyEvent("PLG110",36,24,115),"normal volume unaffected");
        ck(!CameraNativeInputPolicy.preserveKeyEvent("PLG110",36,26,116),"normal power unaffected");
        ck(!CameraNativeInputPolicy.preserveKeyEvent("other",36,767,722),"other model unaffected");
        ck(!CameraNativeInputPolicy.preserveKeyEvent("PLG110",35,767,722),"other OS unaffected");
        ck(!CameraNativeInputPolicy.preserveKeyEvent(null,36,767,722),"null model");
        ck(!CameraNativeInputPolicy.preserveRawKey("other",36,722),"other raw input unaffected");
        System.out.println("CameraNativeInputPolicy: target-specific camera candidates and non-target keys passed");
    }
}
