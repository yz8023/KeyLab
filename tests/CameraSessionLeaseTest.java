import com.slimenull.customsidebuttonfunctions.zoom.*;
import java.util.concurrent.atomic.*;

public class CameraSessionLeaseTest {
    static void ck(boolean x,String m){if(!x)throw new AssertionError(m);}
    static final class Maker {
        int task=10,uid=10123,user=0,display=0,rotation=0,width=1080,height=2400;
        String component="camera/.Main"; Object window=new Object();
        float l=100,t=200,r=900,b=1800;
        long observed=100,focus=5,touch=7,settings=8;
        boolean enabled=true, interactive=true, unlocked=true, foreground=true, camera=true, preview=true, monitor=true, idle=true;
        CameraSessionLease.Snapshot make(){return new CameraSessionLease.Snapshot(task,uid,user,display,rotation,width,height,component,window,l,t,r,b,observed,focus,touch,settings,enabled,interactive,unlocked,foreground,camera,preview,monitor,idle);}
    }
    public static void main(String[] x) {
        var m=new Maker(); var n=new AtomicLong(110); var current=new AtomicReference<>(m.make());
        var lease=CameraSessionLease.acquire(current.get(),current::get,n::get);
        ck(lease!=null && lease.uid()==10123 && lease.isStillSafe(),"verified snapshot");
        var p=lease.plan(PinchZoomPlanner.Direction.IN,.3f,160);
        ck(p.x1Start>=m.l && p.x2End<=m.r && p.y>=m.t && p.y<=m.b,"plan bound to supplied preview");
        m.touch++; current.set(m.make()); ck(!lease.isStillSafe(),"touch epoch changed");
        m.touch--;current.set(m.make());ck(!lease.isStillSafe(),"unsafe lease latches");
        m=new Maker(); m.monitor=false; ck(CameraSessionLease.acquire(m.make(),()->null,n::get)==null,"untrusted monitor");
        m.monitor=true;m.preview=false;ck(CameraSessionLease.acquire(m.make(),()->null,n::get)==null,"unverified preview");
        m.preview=true;m.camera=false;ck(CameraSessionLease.acquire(m.make(),()->null,n::get)==null,"unverified camera");
        m.camera=true;m.idle=false;ck(CameraSessionLease.acquire(m.make(),()->null,n::get)==null,"active user touch");
        m.idle=true;m.user=1;ck(CameraSessionLease.acquire(m.make(),()->null,n::get)==null,"uid/user mismatch");
        m.user=0;m.r=1100;ck(CameraSessionLease.acquire(m.make(),()->null,n::get)==null,"preview outside display");
        m.r=900;m.observed=29;ck(CameraSessionLease.acquire(m.make(),()->null,n::get)==null,"stale initial");
        m.observed=111;ck(CameraSessionLease.acquire(m.make(),()->null,n::get)==null,"future initial");
        m.observed=100;current.set(m.make()); lease=CameraSessionLease.acquire(current.get(),current::get,n::get);
        m.focus++;current.set(m.make());ck(!lease.isStillSafe(),"focus epoch changed");
        m.focus--;current.set(m.make());lease=CameraSessionLease.acquire(current.get(),current::get,n::get);
        m.window=new Object();current.set(m.make());ck(!lease.isStillSafe(),"different window same uid");
        current.set(m.make());lease=CameraSessionLease.acquire(current.get(),current::get,n::get);
        m.r=850;current.set(m.make());ck(!lease.isStillSafe(),"preview changed");
        m.r=900;current.set(m.make());lease=CameraSessionLease.acquire(current.get(),current::get,n::get);
        m.settings++;current.set(m.make());ck(!lease.isStillSafe(),"settings changed");
        m.settings--;current.set(m.make());lease=CameraSessionLease.acquire(current.get(),current::get,n::get);
        n.set(181);ck(!lease.isStillSafe(),"stale recheck");
        n.set(110);current.set(m.make());lease=CameraSessionLease.acquire(current.get(),current::get,n::get);
        n.set(105);ck(!lease.isStillSafe(),"clock moved backwards");
        n.set(110); m.observed=105;current.set(m.make());lease=CameraSessionLease.acquire(current.get(),current::get,n::get);
        m.observed=104;current.set(m.make());ck(!lease.isStillSafe(),"older observations must not revalidate a session");
        m.observed=100;current.set(m.make());lease=CameraSessionLease.acquire(current.get(),()->{throw new Exception();},n::get);
        ck(!lease.isStillSafe()&&!lease.isStillSafe(),"probe failure latches");
        System.out.println("CameraSessionLease: identity, freshness, focus, touch and preview guards passed");
    }
}
