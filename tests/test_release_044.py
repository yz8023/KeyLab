from pathlib import Path
import zipfile,re,xml.etree.ElementTree as ET
r=Path('app/src/main/java/dev/keylab/nativepages');m=(r/'MainActivity.java').read_text();e=(r/'Entry.java').read_text();w=(r/'WindowActions.java').read_text();s=(r/'ShellSpec.java').read_text()
assert 'Entry.' not in m and 'KEYLAB_ROOT_UID=0' in m and 'Status: ok' in m
assert '--activity-exclude-from-recents' in m and '--activity-multiple-task' in m and 'dev.keylab.FROM_MODULE true' in m
assert 'registerActivityLifecycleCallbacks' in e and 'onActivityPostResumed' in e and 'HostPages.stopped' in e
h=(r/'HostPages.java').read_text();assert 'finishAndRemoveTask()' in h and 'isChangingConfigurations()' in h and 'ShellEditor.pending.containsKey(a)' in h
b=w[w.index(' static String background('):w.index(' static String run(Context c,String id)')]
assert '"moveTaskToBack"' in b
assert not re.search(r'\benter\s*\(|"toggleFlexibleWindow"|"setHidden"',b)
assert 'setTaskForceExcludedFromRecents' in w and 'BACKGROUND_RECORD_RECOVERED' in w
assert 'RECENTS_EXCLUDE' in w and 'inRecents(c,now)' in w
assert '!"com.oplus.gesture".equals(Application.getProcessName())' in w
assert 'BackgroundSpec.show' in (r/'Pages.java').read_text() and 'WindowActions.submit(c,id,arg)' in (r/'Actions.java').read_text()
assert 'MtShell.launch(this' in s and 'MT Bash' in (r/'ShellEditor.java').read_text()
assert 'nsenter -t 1 -m' in (r/'MtShell.java').read_text()
for p in r.glob('*.java'):
 for token in ['input swipe','input tap','input keyevent','injectInputEvent','sendevent','dispatchGesture']:assert token not in p.read_text(),(p,token)
for char in ['↑','↓','↗','›','→']:assert char not in m
with zipfile.ZipFile('build/KeyLab-NativePages-0.4.4.apk') as z:
 assert z.testzip() is None
 assert len([n for n in z.namelist() if n.startswith('assets/icons/') and n.endswith('.svg')])==10
print('PASS: 0.4.4 direct-background/recents/config/MT/host-lifecycle/SVG regressions')
