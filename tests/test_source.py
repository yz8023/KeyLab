from pathlib import Path
import re,zipfile
root=Path('app/src/main/java/dev/keylab/nativepages')
m=(root/'MainActivity.java').read_text(); e=(root/'Entry.java').read_text();d=(root/'DexResolver.java').read_text();p=(root/'Pages.java').read_text()
assert 'new ProcessBuilder("su","-c",command)' in m
assert m.count('am force-stop --user 0')==2
assert 'am force-stop --user 0 android' not in m
assert 'waitFor(60,java.util.concurrent.TimeUnit.SECONDS)' in m
assert 'destroyForcibly' in m
assert 'DexResolver.resolve' in e
assert 'TopMagicCubeKeyController' not in e
assert 'ActionButtonSettingsActivity' not in e
assert 'Activity.class.isAssignableFrom(c)' in d
assert 'candidates.size()==1' in d
assert 'apk.lastModified()' in d and 'apk.length()' in d
assert 'single","double","long' in p
assert '.commit()' in p
print('PASS: 13 static regression checks')
