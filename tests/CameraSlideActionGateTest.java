import com.slimenull.customsidebuttonfunctions.gesture.CameraSlideActionGate;
import com.slimenull.customsidebuttonfunctions.gesture.CameraSlideActionGate.Decision;
public class CameraSlideActionGateTest {
 static void ck(boolean x,String m){if(!x)throw new AssertionError(m);}
 static Decision e(CameraSlideActionGate g,boolean enabled,int key,int scan,int action,int dev,long t,long d){return g.observe(enabled,"PLG110",36,key,scan,action,dev,257,8,t,d);}
 public static void main(String[] args){
  CameraSlideActionGate g=new CameraSlideActionGate();
  ck(e(g,true,770,725,1,4,1,1)==Decision.NONE,"no contact");
  e(g,true,772,727,0,4,100,100);
  ck(e(g,true,770,725,0,4,101,101)==Decision.NONE,"pulse down");
  ck(e(g,true,770,725,1,4,102,101)==Decision.NONE,"pulse up delayed");
  ck(e(g,true,772,727,1,4,110,100)==Decision.UP,"release emits once");
  ck(e(g,true,772,727,1,4,111,100)==Decision.NONE,"no repeat");
  e(g,true,772,727,0,4,200,200); e(g,true,770,725,1,4,201,201); e(g,true,771,726,1,4,202,202);
  ck(e(g,true,772,727,1,4,203,200)==Decision.NONE,"reversal cancelled");
  e(g,true,772,727,0,4,300,300);e(g,true,771,726,1,4,301,301);
  ck(e(g,true,772,727,1,4,302,300)==Decision.DOWN,"down release");
  e(g,true,772,727,0,4,400,400);e(g,true,770,725,1,4,401,401);e(g,true,777,722,0,4,402,402);
  ck(e(g,true,772,727,1,4,403,400)==Decision.NONE,"press cancels");
  e(g,true,772,727,0,4,500,500);e(g,true,770,725,1,9,501,501);
  ck(e(g,true,772,727,1,4,502,500)==Decision.NONE,"device mismatch");
  System.out.println("CameraSlideActionGate: release, reversal, press, paired pulses and identity guards passed");
 }
}
