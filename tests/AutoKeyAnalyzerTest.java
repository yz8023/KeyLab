import com.slimenull.customsidebuttonfunctions.gesture.AutoKeyAnalyzer;
import com.slimenull.customsidebuttonfunctions.gesture.GuidedLogParser;

public class AutoKeyAnalyzerTest {
    static String e(String source, int key, int scan, int action, int time) {
        return "I/KeyLabDiag: source="+source+" keyCode="+key+" scanCode="+scan+" action="+action+" repeat=0 time="+time+" downTime=1 deviceId=2 inputSource=257 flags=8\n";
    }
    static void check(boolean b, String m) { if (!b) throw new AssertionError(m); }
    public static void main(String[] args) {
        String log=e("policy",24,115,0,100)+e("oplus-observer",24,115,0,100)+e("policy",24,115,1,120)
            +e("policy",25,114,1,130)+e("policy",26,116,1,140)+e("oplus-observer",782,0,1,150)
            +e("policy",767,722,0,160)+e("policy",767,722,1,160)
            +e("policy",770,722,1,170)+e("policy",771,722,1,180)
            +e("policy",24,114,0,190)+e("policy",999,116,0,200)+e("policy",4,0,0,210);
        AutoKeyAnalyzer.Report r=AutoKeyAnalyzer.analyze(log,99,220);
        check(r.events.size()==12,"dedupe");
        check(r.groups.get(AutoKeyAnalyzer.Category.VOLUME_UP).total()==2,"volume up");
        check(r.groups.get(AutoKeyAnalyzer.Category.VOLUME_DOWN).up==1,"volume down only up");
        check(r.groups.get(AutoKeyAnalyzer.Category.POWER).up==1,"power only up");
        check(r.groups.get(AutoKeyAnalyzer.Category.LEFT_CANDIDATE).up==1,"left candidate");
        check(r.groups.get(AutoKeyAnalyzer.Category.CAMERA_CANDIDATE).total()==4,"camera all one ambiguous group");
        check(r.groups.get(AutoKeyAnalyzer.Category.OTHER_OR_CONFLICT).total()==3,"conflicts + other");
        check(r.events.get(0).sources.equals("policy,oplus-observer"),"sources");
        check(AutoKeyAnalyzer.analyze(log,160,160).events.size()==2,"inclusive window");
        check(AutoKeyAnalyzer.analyze(log,200,100).events.isEmpty(),"invalid interval");
        check(AutoKeyAnalyzer.analyze("junk\n"+e("policy",767,722,1,5),0,10).events.size()==1,"ignore unrelated");
        for (GuidedLogParser.Event event : r.events) {
            AutoKeyAnalyzer.CameraCodeHint hint = AutoKeyAnalyzer.cameraCodeHint(event);
            if (event.keyCode == 767) check(hint == AutoKeyAnalyzer.CameraCodeHint.VENDOR_NAMED_SHORT, "767 constant hint only");
            else if (event.keyCode == 770) check(hint == AutoKeyAnalyzer.CameraCodeHint.VENDOR_NAMED_UP, "770 constant hint only");
            else if (event.keyCode == 771) check(hint == AutoKeyAnalyzer.CameraCodeHint.VENDOR_NAMED_DOWN, "771 constant hint only");
            else check(hint == AutoKeyAnalyzer.CameraCodeHint.AMBIGUOUS_OR_OTHER, "do not infer direction");
        }
        // A real device report included 769/724; it is a camera-family candidate,
        // but an unlabelled observation is not a direction or proof of a gesture.
        var observedCandidate = AutoKeyAnalyzer.analyze(e("policy",769,724,0,3),0,5).events.get(0);
        check(AutoKeyAnalyzer.classify(observedCandidate)==AutoKeyAnalyzer.Category.CAMERA_CANDIDATE,"769 candidate");
        check(AutoKeyAnalyzer.cameraCodeHint(observedCandidate)==AutoKeyAnalyzer.CameraCodeHint.VENDOR_NAMED_DOUBLE,"769 constant hint only, not physical proof");
        var contradictory = AutoKeyAnalyzer.analyze(e("policy",770,116,0,3),0,5).events.get(0);
        check(AutoKeyAnalyzer.cameraCodeHint(contradictory)==AutoKeyAnalyzer.CameraCodeHint.AMBIGUOUS_OR_OTHER,"protected scan conflict");
        System.out.println("AutoKeyAnalyzer: classification and vendor hints passed");
    }
}
