import com.slimenull.customsidebuttonfunctions.gesture.GuidedLogParser;
import com.slimenull.customsidebuttonfunctions.gesture.GuidedLogParser.Event;
import java.util.List;
public class GuidedLogParserTest {
    public static void main(String[] a) {
        String s = "01-01 I/KeyLabDiag: source=policy keyCode=25 scanCode=114 action=0 repeat=0 time=20181 downTime=20181 deviceId=2 inputSource=257 flags=8\n"+
                "01-01 I/KeyLabDiag: source=oplus-observer keyCode=25 scanCode=114 action=0 repeat=0 time=20181 downTime=20181 deviceId=2 inputSource=257 flags=8\n"+
                "01-01 I/KeyLabDiag: source=policy keyCode=25 scanCode=114 action=1 repeat=0 time=20294\n"+
                "01-01 I/KeyLabDiag: source=policy keyCode=767 scanCode=722 action=0 repeat=0 time=25312\n"+
                "01-01 I/KeyLabDiag: source=policy keyCode=4 scanCode=1 action=0 repeat=0 time=25320\n";
        List<Event> volume=GuidedLogParser.events(s,20000,20300);
        if (volume.size()!=2 || !volume.get(0).sources.equals("policy,oplus-observer")) throw new AssertionError("dedupe/timestamp");
        if (!GuidedLogParser.isCandidate(volume.get(0),25) || GuidedLogParser.isCandidate(volume.get(0),24)) throw new AssertionError("expected key");
        List<Event> vendor=GuidedLogParser.events(s,25000,25400);
        if (vendor.size()!=2 || !GuidedLogParser.isCandidate(vendor.get(0),-1) || GuidedLogParser.isCandidate(vendor.get(1),-1)) throw new AssertionError("candidates");
        if (!GuidedLogParser.events(s,26000,25000).isEmpty()) throw new AssertionError("invalid window");
        String fp = GuidedLogParser.fingerprint(volume);
        if (!fp.equals("25/114/0;25/114/1")) throw new AssertionError("canonical fingerprint: " + fp);
        if (GuidedLogParser.compareCameraFingerprints("767/722/1","767/722/1","767/722/1") != GuidedLogParser.Comparison.INDISTINGUISHABLE) throw new AssertionError("same event is ambiguous");
        if (GuidedLogParser.compareCameraFingerprints("767/722/0","768/722/1","768/722/0") != GuidedLogParser.Comparison.INDISTINGUISHABLE) throw new AssertionError("partial collision");
        if (GuidedLogParser.compareCameraFingerprints("767/722/0","768/722/0","") != GuidedLogParser.Comparison.NOT_ENOUGH) throw new AssertionError("missing");
        if (GuidedLogParser.compareCameraFingerprints("767/722/0","768/723/0","769/724/0") != GuidedLogParser.Comparison.DIFFERENT_CANDIDATES) throw new AssertionError("distinct not proof");
        if (volume.get(0).deviceId != 2 || volume.get(0).downTime != 20181L) throw new AssertionError("metadata");
        String device2 = s.substring(0, s.indexOf('\n')).replace("deviceId=2", "deviceId=3");
        if (GuidedLogParser.events(s + device2,20000,20300).size()!=3) throw new AssertionError("distinct devices not deduplicated");
        if (GuidedLogParser.events(s,25000,25400).get(0).deviceId != null) throw new AssertionError("legacy metadata absent");
        String differentFlags = s.substring(0, s.indexOf('\n')).replace("flags=8", "flags=32");
        if (GuidedLogParser.events(s + differentFlags,20000,20300).size()!=3) throw new AssertionError("different flags must not merge");
        String repeated = s.substring(0, s.indexOf('\n')).replace("repeat=0", "repeat=1");
        if (GuidedLogParser.events(repeated,20000,20300).get(0).repeat != 1) throw new AssertionError("repeat preserved");
        System.out.println("GuidedLogParser: dedupe, metadata and repeats passed");
    }
}
