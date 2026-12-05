import com.slimenull.customsidebuttonfunctions.gesture.PowerSafetyFence;
public class PowerSafetyFenceTest {
 static void ck(boolean b,String m){if(!b)throw new AssertionError(m);}
 static boolean ev(PowerSafetyFence f,int action,int repeat,int dev,long t,long down){return f.observe(action,repeat,0,dev,t,down);}
 public static void main(String[] args) {
  var f=new PowerSafetyFence(); ck(!f.isBlocked(),"initially no observed power");
  ck(ev(f,0,0,3,100,100)&&f.isBlocked(),"power down blocks");
  ck(ev(f,0,1,3,200,100)&&f.isBlocked(),"valid repeat");
  ck(ev(f,0,0,4,210,210),"second power");
  ck(ev(f,1,0,3,220,100)&&f.isBlocked(),"first release still blocked");
  ck(ev(f,1,0,4,230,210)&&!f.isBlocked(),"all releases");
  ck(!ev(f,1,0,3,240,100)&&f.isBlocked(),"orphan release latches");
  ck(!ev(f,0,0,3,300,300)&&f.isBlocked(),"poison permanent");
  f=new PowerSafetyFence(); ck(!ev(f,0,1,3,100,100)&&f.isBlocked(),"orphan repeat");
  f=new PowerSafetyFence(); ev(f,0,0,3,100,100); ck(!f.observe(1,0,32,3,200,100)&&f.isBlocked(),"cancel");
  f=new PowerSafetyFence(); ck(!ev(f,0,0,3,100,101)&&f.isBlocked(),"invalid time");
  f=new PowerSafetyFence(); for(int i=0;i<16;i++) ck(ev(f,0,0,i,100,100),"within bound");
  ck(!ev(f,0,0,17,100,100)&&f.isBlocked(),"overflow latches");
  System.out.println("PowerSafetyFence: matching, ambiguity and capacity checks passed");
 }
}
