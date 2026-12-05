import com.slimenull.customsidebuttonfunctions.gesture.CameraAxisEvidenceGate;

public class CameraAxisEvidenceGateTest {
    static String add(int id) { return "add device 3: /dev/input/event"+id; }
    static String name(String name) { return "  name:     \""+name+"\""; }
    static String event(int id, String type, String code, String value) {
        return "[ 12.345678] /dev/input/event"+id+": "+type+" "+code+" "+value;
    }
    static void ck(boolean v,String msg){if(!v)throw new AssertionError(msg);}
    public static void main(String[] args) {
        CameraAxisEvidenceGate gate = new CameraAxisEvidenceGate();
        String good = event(4,"0003","0000","00000032");
        ck(gate.accept(good)==null,"never trust an event path alone");
        gate.accept(add(2)); gate.accept(name("touchscreen"));
        ck(gate.accept(event(2,"0003","0000","00000032"))==null,"no touchscreen x");
        gate.accept(add(4)); gate.accept(name("cs_press"));
        ck(gate.accept(good)!=null && gate.status().equals("identified"),"known candidate");
        ck(gate.accept(event(4,"0003","0019","ffffffec"))!=null,"signed minimum");
        ck(gate.accept(event(4,"0003","0019","00000014"))!=null,"signed maximum");
        ck(gate.accept(event(4,"0003","0019","ffffffeb"))==null,"negative out of range");
        ck(gate.accept(event(4,"0003","0000","00000065"))==null,"position out of range");
        ck(gate.accept(event(4,"0003","0035","00000032"))==null,"reject multi touch coordinate");
        ck(gate.accept(event(2,"0003","0000","00000032"))==null,"unrelated device");
        ck(gate.accept(event(4,"0001","0000","00000001"))==null,"reject other event types");
        gate.accept("remove device 4: /dev/input/event4");
        ck(gate.accept(good)==null,"removed device");
        gate.accept(add(4)); gate.accept(name("touchscreen"));
        ck(gate.accept(good)==null,"reused path needs exact name");
        gate.accept(add(4)); gate.accept("unrecognized metadata"); gate.accept(name("cs_press"));
        ck(gate.accept(good)==null,"unrelated metadata cannot bless path");
        gate.accept(add(4)); gate.accept(name("cs_press"));
        gate.accept(add(5)); gate.accept(name("cs_press"));
        ck(gate.status().equals("ambiguous") && gate.accept(good)==null,"multiple candidates stop recording");
        gate.accept("remove device 5: /dev/input/event5");
        ck(gate.accept(good)==null,"ambiguity latches until next session");
        System.out.println("CameraAxisEvidenceGate: device identity, range, removal and ambiguity passed");
    }
}
