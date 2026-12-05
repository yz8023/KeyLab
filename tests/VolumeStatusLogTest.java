import com.slimenull.customsidebuttonfunctions.gesture.VolumeStatusLog;
public class VolumeStatusLogTest {
 static void ck(boolean b,String s){if(!b)throw new AssertionError(s);}
 public static void main(String[] args) {
  String good="12-03 I/KeyLabDiag: volume_route status=armed reason=opt_in uptime=100\n";
  String blocked="12-03 I/KeyLabDiag: volume_route status=blocked reason=device_unverified uptime=200\n";
  String text=good+good+blocked+"I/KeyLabDiag: volume_route status=armed reason=device_unverified uptime=150\n"
   +"I/KeyLabDiag: volume_route status=blocked reason=private_data uptime=150\n"
   +"I/OtherTag: volume_route status=blocked reason=power_unpaired uptime=150\n"
   +"I/KeyLabDiag: volume_route status=blocked reason=router_invalid uptime=9999999999999999999\n";
  var r=VolumeStatusLog.events(text,100,200);
  ck(r.size()==2,"only unique whitelist entries within window");
  ck(r.get(0).equals("status=armed reason=opt_in uptime=100"),"normalised fixed fields only");
  ck(r.get(1).equals("status=blocked reason=device_unverified uptime=200"),"blocked reason");
  ck(VolumeStatusLog.events(text,101,199).isEmpty(),"exclude other times");
  ck(VolumeStatusLog.events(text,200,100).isEmpty(),"invalid range");
  StringBuilder many=new StringBuilder();for(int i=0;i<60;i++)many.append("I/KeyLabDiag: volume_route status=blocked reason=router_invalid uptime=").append(i).append('\n');
  ck(VolumeStatusLog.events(many.toString(),0,100).size()==50,"bounded result");
  System.out.println("VolumeStatusLog: fixed whitelist, dedup and session bounds passed");
 }
}
