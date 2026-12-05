package com.slimenull.customsidebuttonfunctions.gesture;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Diagnostic-only allowlist; logcat is unauthenticated and dispatch is not success. */
public final class ActionRouteStatusLog {
    private static final Pattern ROUTE=Pattern.compile("\\baction_route route=(legacy|physical|volume|camera) action=([A-Z_]+) uptime=([0-9]{1,19})\\s*$");
    private static final Pattern WINDOW=Pattern.compile("\\bwindow_result result=(VERIFIED|REQUESTED|UNSAFE_OR_UNSUPPORTED|TARGET_CHANGED|SERVICE_UNAVAILABLE|REJECTED|FAILED) uptime=([0-9]{1,19})\\s*$");
    private static final Pattern SWAP=Pattern.compile("\\bswap_result result=(VERIFIED|UNSAFE|CHANGED|FIRST_REJECTED|PARTIAL|FAILED) uptime=([0-9]{1,19})\\s*$");
    private static final Set<String> ACTIONS=Collections.unmodifiableSet(new HashSet<>(Arrays.asList("NONE","SHOW_RINGER","CYCLE_RINGER","MEDIA_PREVIOUS","MEDIA_NEXT","MEDIA_PLAY_PAUSE","TOGGLE_DND","CAMERA","FLASHLIGHT","RECORDING","SCREENSHOT","LOCK_SCREEN","QUICK_SETTINGS","TOGGLE_CURRENT_TASK_WINDOW","RESTORE_VISIBLE_SMALL_WINDOW","SWAP_CURRENT_WITH_SMALL","HIDE_SMALL_WINDOW_BACKGROUND","NATIVE_MINIMIZE_SMALL_WINDOW","COMMON_FUNCTION","XIAOBU_SHORTCUT","CUSTOM_ACTIVITY","CUSTOM_URL","SHELL_COMMAND")));
    private ActionRouteStatusLog() {}
    public static List<String> events(String text,long begin,long end){
        List<String> out=new ArrayList<>(); if(text==null||begin<0||end<begin)return out;
        Set<String> seen=new HashSet<>();
        for(String line:text.split("\\r?\\n")){
            if(!line.contains("KeyLabDiag"))continue;
            Matcher route=ROUTE.matcher(line), window=WINDOW.matcher(line), swap=SWAP.matcher(line); String value;long time;
            try {
                if(route.find()&&ACTIONS.contains(route.group(2))){time=Long.parseLong(route.group(3));value="route="+route.group(1)+" action="+route.group(2)+" uptime="+time;}
                else if(window.find()){time=Long.parseLong(window.group(2));value="window_result="+window.group(1)+" uptime="+time;}
                else if(swap.find()){time=Long.parseLong(swap.group(2));value="swap_result="+swap.group(1)+" uptime="+time;}
                else continue;
            } catch(NumberFormatException e){continue;}
            if(time>=begin&&time<=end&&seen.add(value)){out.add(value);if(out.size()>=50)break;}
        }
        return out;
    }
}
