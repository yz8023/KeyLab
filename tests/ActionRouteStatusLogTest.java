import com.slimenull.customsidebuttonfunctions.gesture.ActionRouteStatusLog;

public class ActionRouteStatusLogTest {
    static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    public static void main(String[] args) {
        String text = "I/KeyLabDiag: action_route route=legacy action=RECORDING uptime=100\n"
            + "I/KeyLabDiag: action_route route=legacy action=RECORDING uptime=100\n"
            + "I/KeyLabDiag: action_route route=physical action=RESTORE_VISIBLE_SMALL_WINDOW uptime=101\n"
            + "I/KeyLabDiag: window_result result=UNSAFE_OR_UNSUPPORTED uptime=102\n"
            + "I/KeyLabDiag: action_route route=legacy action=PRIVATE_PAYLOAD uptime=103\n"
            + "I/KeyLabDiag: action_route route=unknown action=RECORDING uptime=104\n"
            + "I/OtherTag: action_route route=legacy action=RECORDING uptime=105\n"
            + "I/KeyLabDiag: window_result result=FAILED uptime=9999999999999999999\n";
        var events = ActionRouteStatusLog.events(text,100,102);
        check(events.size()==3,"whitelist, range and deduplication");
        check(events.get(0).equals("route=legacy action=RECORDING uptime=100"),"actual dispatched action");
        check(events.get(1).equals("route=physical action=RESTORE_VISIBLE_SMALL_WINDOW uptime=101"),"route preserved");
        check(events.get(2).equals("window_result=UNSAFE_OR_UNSUPPORTED uptime=102"),"window result");
        check(ActionRouteStatusLog.events(text,103,102).isEmpty(),"invalid interval");
        check(ActionRouteStatusLog.events("I/KeyLabDiag: swap_result result=PARTIAL uptime=4",0,4).get(0).equals("swap_result=PARTIAL uptime=4"),"partial swap diagnosis");
        StringBuilder many=new StringBuilder();
        for(int i=0;i<60;i++)many.append("I/KeyLabDiag: action_route route=volume action=RECORDING uptime=").append(i).append('\n');
        check(ActionRouteStatusLog.events(many.toString(),0,100).size()==50,"bounded");
        System.out.println("ActionRouteStatusLog: whitelisted diagnostic routes, results and bounds passed");
    }
}
