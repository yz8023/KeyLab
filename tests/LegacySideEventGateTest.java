import com.slimenull.customsidebuttonfunctions.gesture.LegacySideEventGate;
import com.slimenull.customsidebuttonfunctions.gesture.LegacySideEventGate.Decision;
import com.slimenull.customsidebuttonfunctions.gesture.LegacySideEventGate.Token;
import static com.slimenull.customsidebuttonfunctions.gesture.LegacySideEventGate.*;
public class LegacySideEventGateTest {
 static void ck(boolean b,String what){if(!b)throw new AssertionError(what);}
 static Token t(int device,int key,long down){return new Token(device,key,722,down);}
 static Decision d(LegacySideEventGate g,Token t,int a,int rep,boolean candidate,boolean eligible){return g.decide(t,a,rep,candidate,eligible);}
 public static void main(String[] args){
  var g=new LegacySideEventGate();var t=t(1,767,10);
  ck(d(g,t,DOWN,0,true,false)==Decision.PASS,"off down pass");
  ck(d(g,t,DOWN,2,true,true)==Decision.PASS,"off repeat still pass");
  ck(d(g,t,UP,0,true,true)==Decision.PASS,"off up still pass after settings change");
  ck(d(g,t,DOWN,0,true,true)==Decision.CAPTURE_START,"captured down");
  ck(d(g,t,DOWN,4,false,false)==Decision.CAPTURE_CONTINUE,"repeat remains consumed");
  ck(d(g,t,UP,0,false,false)==Decision.CAPTURE_END,"up consumed after disable/remap");
  ck(d(g,t,UP,0,true,true)==Decision.PASS,"orphan up passed");
  ck(d(g,t,DOWN,1,true,true)==Decision.PASS,"orphan repeat passed");
  ck(d(g,t,2,0,true,true)==Decision.PASS,"unknown action passed");
  ck(d(g,t,DOWN,0,false,true)==Decision.PASS,"noncandidate down passed");
  ck(d(g,t(1,767,-1),DOWN,0,true,true)==Decision.PASS,"bad time");
  var a=t(1,767,20);var b=t(2,767,20);ck(d(g,a,DOWN,0,true,true)==Decision.CAPTURE_START,"device a");
  ck(d(g,b,UP,0,true,true)==Decision.PASS,"device b cannot end a");
  ck(d(g,a,UP,0,true,true)==Decision.CAPTURE_END,"device a ends");
  // Observed semantic vendor events: virtual device, DOWN and UP have different
  // downTime. Never seize the first edge of a stream we cannot pair safely.
  var virtual = new LegacySideEventGate();
  var semanticDown = new Token(-1,782,0,1000);
  var semanticUp = new Token(-1,782,0,2100);
  ck(d(virtual,semanticDown,DOWN,0,true,true)==Decision.PASS,"virtual semantic down must pass");
  ck(d(virtual,semanticUp,UP,0,true,true)==Decision.PASS,"unpaired semantic up must pass");
  ck(d(virtual,t(3,767,2200),DOWN,0,true,true)==Decision.CAPTURE_START,"virtual traffic does not latch gate");
  ck(d(virtual,t(3,767,2200),UP,0,true,true)==Decision.CAPTURE_END,"ordinary pair remains intact");
  var h=new LegacySideEventGate();ck(d(h,t(0,767,50),DOWN,0,true,true)==Decision.CAPTURE_START,"first capture");
  for(int i=1;i<64;i++)ck(d(h,t(i,767,50),DOWN,0,true,true)==Decision.PASS,"other streams pass");
  ck(d(h,t(99,767,50),DOWN,0,true,true)==Decision.PASS,"additional streams fail open");
  ck(d(h,t(0,767,50),UP,0,false,false)==Decision.CAPTURE_END,"captured entry not evicted");
  var j=new LegacySideEventGate();for(int i=0;i<64;i++)ck(d(j,t(i,767,60),DOWN,0,true,false)==Decision.PASS,"fill pass");
  ck(d(j,t(99,767,60),DOWN,0,true,true)==Decision.PASS,"saturated fails open");
  ck(d(j,t(0,767,60),UP,0,true,true)==Decision.PASS,"tracked passed pair remains passed");
  ck(d(j,t(99,767,60),DOWN,0,true,true)==Decision.PASS,"fail open remains latched after overflow");
  System.out.println("LegacySideEventGate: pairing, remap, screen, orphan and bounded-state scenarios passed");
 }
}
