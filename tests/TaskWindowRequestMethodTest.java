import com.slimenull.customsidebuttonfunctions.xposed.TaskWindowRequestMethod;
import com.slimenull.customsidebuttonfunctions.xposed.TaskWindowRequestMethod.Ack;
import com.slimenull.customsidebuttonfunctions.xposed.TaskWindowRequestMethod.Prepared;
import java.util.ArrayList;
import java.util.List;

public class TaskWindowRequestMethodTest {
    public static class Token {}
    public static class Bounds { public Bounds() {} }
    public static class Bundle {}
    public static class VoidMini {
        int calls;
        public void notifyFlexibleTaskEvent(int task, int event, Bundle bundle) {
            check(task == 42 && event == 2002 && bundle != null, "MINI arguments");
            calls++;
        }
    }
    public static class Entry {
        int calls;
        boolean answer = true, fail;
        public boolean startFlexibleWindowForRecentTasks(int task, Bounds bounds) {
            check(task == 42 && bounds != null, "bounds arguments");
            calls++;
            if (fail) throw new IllegalStateException("after side effect");
            return answer;
        }
    }
    public static class VoidToggle {
        int calls;
        public void toggleFlexibleWindow(Token token, int task, boolean enabled, boolean enter) {
            check(token == null && task == 42 && enabled && enter, "entry-only toggle arguments");
            calls++;
        }
    }
    public static class BooleanMini {
        int calls;
        public boolean notifyFlexibleTaskEvent(int task, int event, Bundle bundle) { calls++; return false; }
    }
    public static class BoxedMini {
        public Boolean notifyFlexibleTaskEvent(int task, int event, Bundle bundle) { return Boolean.TRUE; }
    }
    public static class NullMini {
        public Boolean notifyFlexibleTaskEvent(int task, int event, Bundle bundle) { return null; }
    }
    public static class WrongMini {
        public int notifyFlexibleTaskEvent(int task, int event, Bundle bundle) { return 1; }
    }
    public static class ThrowingMini extends VoidMini {
        public void notifyFlexibleTaskEvent(int task, int event, Bundle bundle) {
            super.notifyFlexibleTaskEvent(task, event, bundle);
            throw new IllegalStateException("after side effect");
        }
    }
    public static class Transaction {
        final List<String> operations = new ArrayList<>();
        Token token;
        public Transaction() {}
        void bind(Token value) {
            check(token == null || token == value, "same container across transaction"); token = value;
        }
        public Transaction setWindowingMode(Token value, int mode) {
            bind(value); check(mode == 1, "fullscreen mode"); operations.add("full"); return this;
        }
        public Transaction setBounds(Token value, Bounds bounds) {
            bind(value); check(bounds != null, "empty bounds supplied"); operations.add("bounds"); return this;
        }
        public Transaction setHidden(Token value, boolean hidden) {
            bind(value); operations.add("hidden=" + hidden); return this;
        }
        public Transaction reorder(Token value, boolean top) {
            bind(value); operations.add("top=" + top); return this;
        }
    }
    public static class Organizer {
        static int calls;
        static Transaction applied;
        public Organizer() {}
        public void applyTransaction(Transaction tx) { calls++; applied = tx; }
    }
    public static class RejectingOrganizer {
        static int calls;
        public RejectingOrganizer() {}
        public boolean applyTransaction(Transaction tx) { calls++; return false; }
    }
    static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    static Prepared mini(Object backend) throws Exception {
        return TaskWindowRequestMethod.mini(backend.getClass(), backend, 42, new Bundle(), Bundle.class);
    }
    static Prepared entry(Object backend, Bounds bounds) throws Exception {
        return TaskWindowRequestMethod.entry(backend.getClass(), backend, 42, bounds, Token.class, Bounds.class);
    }
    public static void main(String[] args) throws Exception {
        VoidMini backend = new VoidMini();
        Prepared call = mini(backend);
        check(!call.attempted() && backend.calls == 0, "preparation has no remote side effect");
        check(call.invoke() == Ack.SENT && call.attempted() && backend.calls == 1, "void is sent, not verified");
        try { call.invoke(); throw new AssertionError("duplicate allowed"); }
        catch (IllegalStateException expected) { check(backend.calls == 1, "single invocation enforced"); }
        BooleanMini rejected = new BooleanMini();
        check(mini(rejected).invoke() == Ack.REJECTED && rejected.calls == 1, "false acknowledgement preserved");
        check(mini(new BoxedMini()).invoke() == Ack.ACCEPTED, "boxed boolean supported");
        try { mini(new WrongMini()); throw new AssertionError("wrong return accepted"); }
        catch (NoSuchMethodException expected) { }
        try { mini(new NullMini()).invoke(); throw new AssertionError("null accepted"); }
        catch (IllegalStateException expected) { }
        ThrowingMini throwing = new ThrowingMini();
        call = mini(throwing);
        try { call.invoke(); throw new AssertionError("throw lost"); }
        catch (IllegalStateException expected) {
            check(expected.getMessage().equals("after side effect") && call.attempted() && throwing.calls == 1,
                "underlying cause retained after attempted invocation");
        }
        Entry bounds = new Entry();
        check(entry(bounds, new Bounds()).invoke() == Ack.ACCEPTED && bounds.calls == 1, "bounds branch standalone");
        bounds.answer = false;
        check(entry(bounds, new Bounds()).invoke() == Ack.REJECTED && bounds.calls == 2, "entry false retained");
        VoidToggle toggle = new VoidToggle();
        check(entry(toggle, null).invoke() == Ack.SENT && toggle.calls == 1, "void toggle supported");
        try { entry(toggle, new Bounds()); throw new AssertionError("fallback used"); }
        catch (NoSuchMethodException expected) { check(toggle.calls == 1, "missing bounds never invokes toggle"); }
        Token token = new Token();
        call = TaskWindowRequestMethod.transaction(Transaction.class, Organizer.class, Token.class, Bounds.class, token, true, true);
        check(Organizer.calls == 0, "WCT preparation local only");
        check(call.invoke() == Ack.SENT && Organizer.calls == 1, "one fullscreen transaction applied");
        check(Organizer.applied.token == token && Organizer.applied.operations.equals(
            List.of("full", "bounds", "hidden=false", "top=true")), "full clears bounds, unhides and raises exact task");
        TaskWindowRequestMethod.transaction(Transaction.class, Organizer.class, Token.class, Bounds.class, token, false, false).invoke();
        check(Organizer.applied.operations.equals(List.of("hidden=true", "top=false")), "hide forces hidden and lowers without changing mode");
        try {
            TaskWindowRequestMethod.transaction(Transaction.class, Organizer.class, Token.class, Bounds.class, null, true, true);
            throw new AssertionError("null token accepted");
        } catch (IllegalArgumentException expected) { check(Organizer.calls == 2, "invalid token never applies"); }
        call = TaskWindowRequestMethod.transaction(Transaction.class, RejectingOrganizer.class, Token.class,
            Bounds.class, token, false, false);
        check(call.invoke() == Ack.REJECTED && RejectingOrganizer.calls == 1,
            "boolean transaction rejection remains distinct from void dispatch");
        System.out.println("TaskWindowRequestMethod: acknowledgement, single dispatch and WCT plans passed");
    }
}
