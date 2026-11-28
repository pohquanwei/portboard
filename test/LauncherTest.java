package xiaoke.portboard;

import android.view.*;
import android.widget.Button;
import android.Manifest;
import android.bluetooth.*;
import android.content.Intent;
import android.os.Looper;
import java.util.*;
import java.util.concurrent.Executor;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowAlertDialog;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, manifest="AndroidManifest.xml", shadows=LauncherTest.Hid.class)
public class LauncherTest {
    static Button button(View view,String text) {
        if(view instanceof Button && ((Button)view).getText().toString().equalsIgnoreCase(text)) return (Button)view;
        if(view instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++) {
                Button child=button(group.getChildAt(i),text);
                if(child!=null) return child;
            }
        }
        return null;
    }
    @Test public void launchAndRequestBluetooth() {
        KeyboardActivity activity=Robolectric.buildActivity(KeyboardActivity.class).setup().get();
        View root=activity.getWindow().getDecorView();
        assertFalse(button(root,"a").isEnabled());
        assertFalse(button(root,"Pair a new iPad").isEnabled());
        assertFalse(button(root,"Disconnect").isEnabled());
        assertTrue(button(root,"Enable keyboard").performClick());
        assertArrayEquals(new String[]{Manifest.permission.BLUETOOTH_CONNECT,Manifest.permission.BLUETOOTH_ADVERTISE},
            Shadows.shadowOf(activity).getLastRequestedPermission().requestedPermissions);
    }

    @Implements(BluetoothHidDevice.class)
    public static class Hid {
        BluetoothHidDevice.Callback callback;
        List<byte[]> reports = new ArrayList<>();
        BluetoothDevice requested, disconnected;
        @Implementation protected boolean registerApp(BluetoothHidDeviceAppSdpSettings record,
            BluetoothHidDeviceAppQosSettings in,BluetoothHidDeviceAppQosSettings out,
            Executor executor,BluetoothHidDevice.Callback cb) {
            callback=cb;
            return true;
        }
        @Implementation protected List<BluetoothDevice> getConnectedDevices() {return Collections.emptyList();}
        @Implementation protected int getConnectionState(BluetoothDevice d) {return BluetoothProfile.STATE_DISCONNECTED;}
        @Implementation protected boolean connect(BluetoothDevice d) {requested=d;return true;}
        @Implementation protected boolean disconnect(BluetoothDevice d) {disconnected=d;return true;}
        @Implementation protected boolean sendReport(BluetoothDevice d,int id,byte[] data) {
            assertEquals(requested,d); assertEquals(0,id); reports.add(data.clone());return true;
        }
    }
    @Test public void pairSelectTypeDisconnectAndReconnect() {
        KeyboardActivity app=Robolectric.buildActivity(KeyboardActivity.class).setup().get();
        Shadows.shadowOf(app.getApplication()).grantPermissions(Manifest.permission.BLUETOOTH_CONNECT,Manifest.permission.BLUETOOTH_ADVERTISE);
        BluetoothAdapter adapter=BluetoothAdapter.getDefaultAdapter();
        Shadows.shadowOf(adapter).setEnabled(true);
        BluetoothHidDevice proxy=Shadow.newInstanceOf(BluetoothHidDevice.class);
        Hid hid=Shadow.extract(proxy);
        Shadows.shadowOf(adapter).setProfileProxy(BluetoothProfile.HID_DEVICE,proxy);
        BluetoothDevice pad=adapter.getRemoteDevice("00:11:22:33:44:55");
        View root=app.getWindow().getDecorView();
        button(root,"Enable keyboard").performClick();
        hid.callback.onAppStatusChanged(null,true);
        button(root,"Pair a new iPad").performClick();
        Intent discover=Shadows.shadowOf(app).getNextStartedActivityForResult().intent;
        assertEquals(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE,discover.getAction());
        assertEquals(120,discover.getIntExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION,0));
        Shadows.shadowOf(adapter).setBondedDevices(Collections.singleton(pad));
        for(int cycle=0;cycle<2;cycle++) {
            button(root,"Select paired host").performClick();
            Shadows.shadowOf(ShadowAlertDialog.getLatestAlertDialog()).clickOnItem(0);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            assertEquals(pad,hid.requested);
            assertFalse(button(root,"a").isEnabled());
            hid.callback.onConnectionStateChanged(pad,BluetoothProfile.STATE_CONNECTED);
            assertTrue(button(root,"a").isEnabled());
            hid.reports.clear();
            button(root,"Shift").performClick();
            button(root,"a").performClick();
            button(root,"a").performClick();
            assertEquals(4,hid.reports.size());
            assertArrayEquals(new byte[]{2,0,4,0,0,0,0,0},hid.reports.get(0));
            assertArrayEquals(new byte[8],hid.reports.get(1));
            assertArrayEquals(new byte[]{0,0,4,0,0,0,0,0},hid.reports.get(2));
            assertArrayEquals(new byte[8],hid.reports.get(3));
            button(root,"Disconnect").performClick();
            assertEquals(pad,hid.disconnected);
            assertFalse(button(root,"a").isEnabled());
            hid.callback.onConnectionStateChanged(pad,BluetoothProfile.STATE_DISCONNECTED);
        }
    }
}
