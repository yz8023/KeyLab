import com.slimenull.customsidebuttonfunctions.gesture.GuidedLogParser;
import com.slimenull.customsidebuttonfunctions.gesture.KeyPairAudit;
public class KeyPairAuditTest {
 static String ev(String source,int key,int scan,int action,long time,long down,int device,int flags) {
  return "I/KeyLabDiag: source="+source+" keyCode="+key+" scanCode="+scan+" action="+action+" repeat=0 time="+time+" downTime="+down+" deviceId="+device+" inputSource=257 flags="+flags+"\n";
 }
 static void ck(boolean v,String m){if(!v)throw new AssertionError(m);}
 static KeyPairAudit.Summary get(KeyPairAudit.Result r,String src,int code){return r.summaries.stream().filter(s->s.source.equals(src)&&s.key==code).findFirst().orElseThrow();}
 public static void main(String[] args){
  String log=ev("policy",24,115,0,100,100,3,8)+ev("policy",24,115,1,200,100,3,8)
   +ev("policy",782,0,0,300,300,-1,0)+ev("policy",782,0,1,800,800,-1,0)
   +ev("app-window",782,0,0,300,300,-1,0)+ev("app-window",782,0,1,400,300,-1,32);
  var r=KeyPairAudit.analyze(GuidedLogParser.events(log,0,1000));
  var vol=get(r,"policy",24);ck(vol.paired==1 && vol.pendingDowns==0 && vol.orphanUps==0,"matched volume");
  var p=get(r,"policy",782);ck(p.paired==0 && p.pendingDowns==1 && p.orphanUps==1,"semantic mismatched time not paired");
  var app=get(r,"app-window",782);ck(app.canceled==1 && app.paired==0 && app.pendingDowns==0,"cancel is not a release");
  var missing=KeyPairAudit.analyze(GuidedLogParser.events("I/KeyLabDiag: source=policy keyCode=26 scanCode=116 action=0 repeat=0 time=5\n",0,10));
  ck(get(missing,"policy",26).unknownMetadata==1,"old logs lack pair metadata");
  var both=KeyPairAudit.analyze(GuidedLogParser.events(ev("policy",24,115,0,1,1,3,8)+ev("app-window",24,115,0,1,1,3,8)+ev("policy",24,115,1,2,1,3,8),0,10));
  ck(get(both,"policy",24).paired==1 && get(both,"app-window",24).pendingDowns==1,"source-specific");
  String repeat=ev("policy",24,115,0,1,1,3,8)+ev("policy",24,115,0,2,1,3,8).replace("repeat=0", "repeat=1")+ev("policy",24,115,1,3,1,3,8);
  var rr=get(KeyPairAudit.analyze(GuidedLogParser.events(repeat,0,10)),"policy",24);
  ck(rr.paired==1 && rr.repeats==1 && rr.invalid==0, "repeat is not another initial down");
  System.out.println("KeyPairAudit: per-source pairs, canceled edges and missing metadata passed");
 }
}
