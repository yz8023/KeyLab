package com.slimenull.customsidebuttonfunctions.gesture;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Collections;

/** Passive diagnostics: audit pair metadata per observation source. It neither
 * proves physical origin nor normalizes vendor semantic events for action routing. */
public final class KeyPairAudit {
    private static final Set<String> SOURCES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList("policy", "policy-relay", "oplus-observer", "vendor-strategy", "app-window")));
    private static final int MAX_EVENTS = 5000, MAX_GROUPS = 200, MAX_ACTIVE = 256, FLAG_CANCELED = 0x20;
    private KeyPairAudit() {}
    public static final class Summary {
        public final String source;
        public final int key, scan;
        public int paired, canceled, repeats, orphanUps, pendingDowns, invalid, unknownMetadata;
        private Summary(String source, int key, int scan) { this.source=source; this.key=key; this.scan=scan; }
    }
    public static final class Result {
        public final List<Summary> summaries;
        public final boolean limited;
        private Result(List<Summary> summaries,boolean limited){this.summaries=Collections.unmodifiableList(new ArrayList<>(summaries));this.limited=limited;}
    }
    private static final class Active {
        final Summary summary;
        Active(Summary summary){this.summary=summary;}
    }
    public static Result analyze(List<GuidedLogParser.Event> events) {
        Map<String,Summary> groups=new LinkedHashMap<>();
        Map<String,Active> active=new LinkedHashMap<>();
        boolean limited=false;
        int seen=0;
        if(events == null)return new Result(new ArrayList<>(),false);
        for(GuidedLogParser.Event event:events) {
            if(event==null) continue;
            if(++seen > MAX_EVENTS){limited=true;break;}
            for(String source:event.sources.split(",")) {
                if(!SOURCES.contains(source))continue;
                String groupId=source+":"+event.keyCode+":"+event.scanCode;
                Summary s=groups.get(groupId);
                if(s==null){
                    if(groups.size()>=MAX_GROUPS){limited=true;continue;}
                    s=new Summary(source,event.keyCode,event.scanCode);groups.put(groupId,s);
                }
                if(event.deviceId==null || event.downTime==null || event.flags==null){s.unknownMetadata++;continue;}
                if(event.downTime<0 || event.time<event.downTime){s.invalid++;continue;}
                String token=groupId+":"+event.deviceId+":"+event.downTime;
                if((event.flags & FLAG_CANCELED)!=0){s.canceled++;active.remove(token);continue;}
                if(event.action==0){
                    if(event.repeat > 0){s.repeats++;continue;}
                    if(active.containsKey(token)){s.invalid++;continue;}
                    if(active.size()>=MAX_ACTIVE){limited=true;s.invalid++;continue;}
                    active.put(token,new Active(s));
                } else if(event.action==1) {
                    if(active.remove(token)==null)s.orphanUps++;else s.paired++;
                } else s.invalid++;
            }
        }
        for(Active a:active.values())a.summary.pendingDowns++;
        return new Result(new ArrayList<>(groups.values()),limited);
    }
}
