"""Offline JVM checks. Tests never install an APK and never use the phone or radio."""
import pathlib,subprocess,tempfile,xml.etree.ElementTree as ET
root=pathlib.Path(__file__).parent.resolve()
java=root/'app/src/ink/wrist/page'
manifest=ET.parse(root/'app/AndroidManifest.xml').getroot()
attr='{http://schemas.android.com/apk/res/android}'
assert manifest.attrib['package']=='ink.wrist.page.lab'
svc=manifest.find('application/service')
assert svc.attrib[attr+'exported']=='false' and svc.attrib[attr+'foregroundServiceType']=='connectedDevice'
perms={p.attrib[attr+'name'].split('.')[-1] for p in manifest.findall('uses-permission')}
assert {'FOREGROUND_SERVICE','FOREGROUND_SERVICE_CONNECTED_DEVICE','BLUETOOTH_ADVERTISE','BLUETOOTH_CONNECT','POST_NOTIFICATIONS','WAKE_LOCK'}<=perms
assert 'INTERNET' not in perms
activity=(java/'ReaderActivity.java').read_text()
stop=activity.split('void onStop(){',1)[1].split('super.onStop()',1)[0]
assert 'unbindService' in stop and '.detach(' in stop and '.end(' not in stop and 'stopService(' not in stop
s=(java/'ReaderService.java').read_text()
assert 'PendingIntent.getService' in s and '.setAction(STOP)' in s
assert 'return START_NOT_STICKY' in s
with tempfile.TemporaryDirectory() as td:
    dest=pathlib.Path(td)
    # Same service and relay methods, with framework classes replaced with test-only fakes.
    s='\n'.join(line for line in s.splitlines() if not line.startswith('import ') or line.startswith('import java.'))
    (dest/'ReaderService.java').write_text(s.replace('android.R.drawable.ic_menu_close_clear_cancel','0'))
    subprocess.run(['java','-jar',str(root/'ecj.jar'),'-proc:none','-nowarn','-1.8','-encoding','UTF-8','-d',td,
        str(dest/'ReaderService.java'),str(java/'Relay.java'),str(root/'tests/Fakes.java'),str(root/'tests/ServiceTest.java')],check=True)
    subprocess.run(['java','-ea','-cp',td,'ink.wrist.page.ServiceTest'],check=True)
# Compile the production callback-driven writer directly (no Android or mock writer logic).
with tempfile.TemporaryDirectory() as td:
    subprocess.run(['java','-jar',str(root/'ecj.jar'),'-proc:none','-nowarn','-1.8','-d',td,
        str(root/'app/src/jp/kshoji/blehid/ReportPipe.java'),str(root/'tests/PipeTest.java')],check=True)
    subprocess.run(['java','-ea','-cp',td,'jp.kshoji.blehid.PipeTest'],check=True)
