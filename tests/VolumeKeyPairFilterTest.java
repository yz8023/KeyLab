import com.slimenull.customsidebuttonfunctions.gesture.VolumeKeyPairFilter;
import com.slimenull.customsidebuttonfunctions.gesture.VolumeKeyPairFilter.Result;
import static com.slimenull.customsidebuttonfunctions.gesture.VolumeKeyPairFilter.*;
public class VolumeKeyPairFilterTest {
 static void ck(boolean b,String msg){if(!b)throw new AssertionError(msg);}
 static Result ev(VolumeKeyPairFilter f,int key,int scan,int device,int action,int repeat,long t,long down) {
  return f.observe(key,scan,device,257,action,repeat,8,0,t,down);
 }
 public static void main(String[] args){
  var f=new VolumeKeyPairFilter();
  ck(ev(f,24,115,3,0,0,1000,1000)==Result.VOLUME_UP_PRESS,"matching up down");
  ck(ev(f,24,115,3,0,1,1010,1000)==Result.IGNORE,"repeat");
  ck(ev(f,25,114,3,0,0,1020,1020)==Result.VOLUME_DOWN_PRESS,"both keys");
  ck(ev(f,24,115,3,1,0,1100,1000)==Result.VOLUME_UP_RELEASE,"up pair");
  ck(ev(f,25,114,3,1,0,1120,1020)==Result.VOLUME_DOWN_RELEASE,"down pair");
  ck(ev(f,25,114,3,1,0,1120,1020)==Result.CANCEL_ALL,"orphan poisons");
  f=new VolumeKeyPairFilter(); ck(ev(f,24,114,3,0,0,100,100)==Result.CANCEL_ALL,"conflicting scan");
  f=new VolumeKeyPairFilter(); ck(ev(f,24,115,-1,0,0,100,100)==Result.CANCEL_ALL,"negative device");
  f=new VolumeKeyPairFilter(); ck(f.observe(24,115,3,257,0,0,8,POLICY_INJECTED,100,100)==Result.CANCEL_ALL,"injected");
  f=new VolumeKeyPairFilter(); ck(f.observe(24,115,3,257,0,0,8,POLICY_INJECTED_ACCESSIBILITY,100,100)==Result.CANCEL_ALL,"accessibility injected");
  f=new VolumeKeyPairFilter(); ck(f.observe(24,115,3,257,0,0,FLAG_FALLBACK,0,100,100)==Result.CANCEL_ALL,"fallback");
  f=new VolumeKeyPairFilter(); ck(f.observe(24,115,3,2,0,0,8,0,100,100)==Result.CANCEL_ALL,"other input source");
  f=new VolumeKeyPairFilter(); ck(ev(f,26,116,3,0,0,100,100)==Result.IGNORE,"power handled independently");
  ck(ev(f,24,115,3,0,0,100,101)==Result.CANCEL_ALL,"future down time");
  f=new VolumeKeyPairFilter();
  ck(ev(f,24,115,3,0,0,100,100)==Result.VOLUME_UP_PRESS,"valid after ignored");
  ck(ev(f,24,115,3,0,0,100,100)==Result.IGNORE,"duplicate down ignored");
  ck(ev(f,24,115,4,1,0,200,100)==Result.CANCEL_ALL,"mismatched device cancels");
  ck(f.isPoisoned(),"fail closed after ambiguity");
  ck(ev(f,24,115,3,1,0,200,100)==Result.IGNORE,"no later release emitted");
  f=new VolumeKeyPairFilter(); ev(f,24,115,3,0,0,100,100);
  ck(f.observe(24,115,3,257,1,0,FLAG_CANCELED,0,200,100)==Result.CANCEL_ALL,"cancelled edge");
  f=new VolumeKeyPairFilter(); ev(f,24,115,3,0,0,100,100);
  ck(ev(f,24,115,3,0,0,200,200)==Result.CANCEL_ALL,"overlapping key sequences cancel");
  f=new VolumeKeyPairFilter(); ev(f,25,114,3,0,0,100,100);
  ck(ev(f,25,114,3,1,0,200,199)==Result.CANCEL_ALL,"different downTime cancels");
  System.out.println("VolumeKeyPairFilter: protected pass-through pairing and ambiguity checks passed");
 }
}
