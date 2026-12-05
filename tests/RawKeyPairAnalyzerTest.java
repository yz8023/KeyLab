import com.slimenull.customsidebuttonfunctions.gesture.RawKeyPairAnalyzer;
public class RawKeyPairAnalyzerTest {
 static void ck(boolean ok,String msg) { if(!ok) throw new AssertionError(msg); }
 static String ev(String t,int dev,int code,int value) {
  return String.format("[%s] /dev/input/event%d: 0001 %04x %08x\n",t,dev,code,value);
 }
 public static void main(String[] args) {
  String sample=ev("10.200111",0,735,1)+ev("11.825222",0,735,0)
   +ev("13.033111",4,722,1)+ev("13.033222",4,722,0)
   +ev("14.073333",4,724,1)+ev("14.073444",4,724,0);
  var r=RawKeyPairAnalyzer.analyze(sample);
  ck(r.pairs.size()==3,"three synthetic within-device pairs");
  ck(r.pairs.get(0).code==735 && r.pairs.get(0).upMs-r.pairs.get(0).downMs==1625,"ms duration rounding");
  ck(r.pairs.get(1).code==722 && r.pairs.get(1).upMs-r.pairs.get(1).downMs==0,"instant pulses not long presses");
  ck(r.pairs.get(2).code==724,"another candidate, no direction inferred");
  ck(r.unmatched==0 && r.invalidated==0 && !r.limited,"valid capture");
  r=RawKeyPairAnalyzer.analyze(ev("1.001",0,735,1)+ev("1.002",1,735,0));
  ck(r.pairs.isEmpty() && r.unmatched==2,"devices cannot be mixed");
  r=RawKeyPairAnalyzer.analyze(ev("1.001",0,735,1)+ev("1.002",0,735,1)+ev("1.003",0,735,1)+ev("1.004",0,735,0));
  ck(r.pairs.isEmpty() && r.invalidated==1,"duplicate down poisons sequence until up");
  r=RawKeyPairAnalyzer.analyze(ev("2.000",0,735,1)+ev("2.001",0,735,2)+ev("2.010",0,735,0));
  ck(r.pairs.size()==1 && r.pairs.get(0).upMs-r.pairs.get(0).downMs==10,"repeat ignored");
  r=RawKeyPairAnalyzer.analyze(ev("3.000",0,735,1)+ev("2.000",0,735,0));
  ck(r.pairs.isEmpty() && r.invalidated==1,"backwards time rejected");
  r=RawKeyPairAnalyzer.analyze(ev("2.000",0,735,1)+ev("63.000",0,735,0));
  ck(r.pairs.isEmpty() && r.invalidated==1,"excessively long pairs rejected");
  r=RawKeyPairAnalyzer.analyze(ev("1.000",0,30,1)+ev("1.100",0,30,0));
  ck(r.pairs.isEmpty(),"text keys excluded");
  StringBuilder flood=new StringBuilder();
  for(int i=0;i<5001;i++) flood.append(ev("1.000",0,735,1));
  r=RawKeyPairAnalyzer.analyze(flood.toString());
  ck(r.limited && r.pairs.isEmpty(),"event cap, flood never emits a pair");
  StringBuilder devices=new StringBuilder();
  for(int i=0;i<129;i++) devices.append(ev("1.000",i,735,1));
  r=RawKeyPairAnalyzer.analyze(devices.toString());
  ck(r.limited && r.unmatched==128 && r.invalidated==1,"active device cap");
  System.out.println("RawKeyPairAnalyzer: passive pairing, ambiguity, filtering and bounds passed");
 }
}
