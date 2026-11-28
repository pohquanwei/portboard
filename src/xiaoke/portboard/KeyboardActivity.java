package xiaoke.portboard;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.*;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.widget.*;
import android.view.View;
import java.util.*;

public final class KeyboardActivity extends Activity implements BluetoothProfile.ServiceListener {
    private BluetoothAdapter adapter;
    private BluetoothHidDevice hid;
    private BluetoothDevice target;
    private boolean registered, registering, opening, typing;
    private final Handler timer = new Handler();
    private final List<Button> keys = new ArrayList<>();
    private final Map<Integer,Button> mods = new LinkedHashMap<>();
    private LinearLayout layout;
    private TextView status;
    private Button setup, pair, select, disconnect;
    private int mask;
    private byte leds;
    private final Runnable registrationTimeout = () -> {
        if (opening || registering) {
            stopProfile();
            note("Keyboard profile did not respond. Tap Enable keyboard to retry.");
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        BluetoothManager manager = getSystemService(BluetoothManager.class);
        adapter = manager == null ? null : manager.getAdapter();
        ScrollView scroll = new ScrollView(this);
        layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int)(12 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad,pad,pad,pad);
        scroll.addView(layout);
        setContentView(scroll);
        TextView title = new TextView(this);
        title.setText("PortBoard");
        title.setTextSize(28);
        layout.addView(title);
        status = new TextView(this);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        layout.addView(status);
        setup = action("Enable keyboard", this::enable);
        pair = action("Pair a new iPad", this::discover);
        select = action("Select paired host", this::chooseHost);
        disconnect = action("Disconnect", () -> drop("Disconnected. Select a host to reconnect."));
        LinearLayout modifiers = row();
        String[] labels = {"Ctrl","Shift","Alt","⌘"};
        for (int i=0; i<labels.length; i++) {
            final int bit = 1 << i;
            Button b = keyButton(modifiers, labels[i], () -> {mask ^= bit; render();});
            b.setTag(labels[i]);
            mods.put(bit,b);
        }
        for (String line : new String[]{"1234567890","qwertyuiop","asdfghjkl","zxcvbnm,."}) {
            LinearLayout r = row();
            for (char c : line.toCharArray()) keyButton(r, String.valueOf(c), () -> tap(Keyboard.usage(c)));
        }
        LinearLayout r = row();
        keyButton(r,"Space",() -> tap(44));
        keyButton(r,"Return",() -> tap(40));
        keyButton(r,"⌫",() -> tap(42));
        note(adapter == null ? "Bluetooth is unavailable on this device." : "Enable the keyboard to begin.");
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        layout.addView(r);
        return r;
    }
    private Button action(String label, Runnable run) {
        Button b = new Button(this);
        b.setText(label);
        layout.addView(b);
        b.setOnClickListener(v -> run.run());
        return b;
    }
    private Button keyButton(LinearLayout row, String label, Runnable run) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setPadding(0,0,0,0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setText(label);
        row.addView(b,new LinearLayout.LayoutParams(0,-2,1));
        b.setOnClickListener(v -> run.run());
        keys.add(b);
        return b;
    }
    private void note(String message) { status.setText(message); render(); }
    private void render() {
        setup.setEnabled(adapter != null && !opening && !registered && !registering);
        pair.setEnabled(registered && target == null);
        select.setEnabled(registered && target == null);
        disconnect.setEnabled(target != null);
        for (Button b : keys) b.setEnabled(typing);
        for (Map.Entry<Integer,Button> entry : mods.entrySet()) {
            Button b = entry.getValue();
            b.setText(b.getTag() + ((mask & entry.getKey()) != 0 ? " ✓" : ""));
        }
    }
    private boolean permitted() {
        return Build.VERSION.SDK_INT < 31 ||
            (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
             checkSelfPermission(Manifest.permission.BLUETOOTH_ADVERTISE) == PackageManager.PERMISSION_GRANTED);
    }
    private void enable() {
        if (!permitted()) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT,Manifest.permission.BLUETOOTH_ADVERTISE},1);
            return;
        }
        if (!adapter.isEnabled()) {
            startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),2);
            return;
        }
        if (hid != null) { register(); return; }
        opening = true;
        note("Opening keyboard profile…");
        timer.postDelayed(registrationTimeout,15000);
        if (!adapter.getProfileProxy(this,this,BluetoothProfile.HID_DEVICE)) {
            opening = false;
            timer.removeCallbacks(registrationTimeout);
            note("HID Device profile unavailable.");
        }
    }
    @Override public void onRequestPermissionsResult(int request,String[] names,int[] grants) {
        super.onRequestPermissionsResult(request,names,grants);
        if (request == 1 && permitted()) enable(); else note("Nearby devices permission is required.");
    }
    @Override public void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if (request == 2 && result == RESULT_OK) enable();
        if (request == 3 && target == null)
            note(result > 0 ? "Select this phone in iPad Settings → Bluetooth. Then select the paired host here." : "Discoverability was cancelled.");
    }
    private void discover() {
        Intent intent = new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE);
        intent.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION,120);
        startActivityForResult(intent,3);
    }
    @Override public void onServiceConnected(int profile,BluetoothProfile proxy) {
        if (!opening || isDestroyed()) { adapter.closeProfileProxy(profile,proxy); return; }
        opening = false;
        hid = (BluetoothHidDevice)proxy;
        register();
    }
    private void register() {
        BluetoothHidDevice proxy = hid;
        BluetoothHidDeviceAppSdpSettings record = new BluetoothHidDeviceAppSdpSettings(
            "PortBoard","Phone keyboard","PortBoard",BluetoothHidDevice.SUBCLASS1_KEYBOARD,Keyboard.DESCRIPTOR);
        registering = hid.registerApp(record,null,null,getMainExecutor(),new BluetoothHidDevice.Callback() {
            @Override public void onAppStatusChanged(BluetoothDevice plugged,boolean ok) {
                if (hid != proxy || isDestroyed()) return;
                timer.removeCallbacks(registrationTimeout);
                registering = false;
                registered = ok;
                if (!ok) clearHost();
                note(ok ? "Ready. Pair a new iPad or select a paired host." : "Keyboard registration ended. Tap Enable keyboard to retry.");
            }
            @Override public void onConnectionStateChanged(BluetoothDevice d,int state) {
                if (hid != proxy || !registered) return;
                if (!d.equals(target)) {
                    if (state == BluetoothProfile.STATE_CONNECTED && target == null)
                        note("A host connected. Select the paired host to enable typing.");
                    else if (state == BluetoothProfile.STATE_CONNECTED) proxy.disconnect(d);
                    return;
                }
                if (state == BluetoothProfile.STATE_CONNECTED) connected();
                else if (state == BluetoothProfile.STATE_DISCONNECTED) { clearHost(); note("Host disconnected."); }
                else {typing = false; mask = 0; render();}
            }
            @Override public void onGetReport(BluetoothDevice d,byte type,byte id,int size) {
                if (hid != proxy) return;
                byte[] data = type == BluetoothHidDevice.REPORT_TYPE_INPUT ? new byte[8] :
                        type == BluetoothHidDevice.REPORT_TYPE_OUTPUT ? new byte[]{leds} : null;
                if (id != 0 || data == null) proxy.reportError(d,BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID);
                else proxy.replyReport(d,type,id,size > 0 && size < data.length ? Arrays.copyOf(data,size) : data);
            }
            @Override public void onSetReport(BluetoothDevice d,byte type,byte id,byte[] data) {
                if (hid != proxy) return;
                if (type == BluetoothHidDevice.REPORT_TYPE_OUTPUT && id == 0 && data.length == 1) leds = data[0];
                else proxy.reportError(d,BluetoothHidDevice.ERROR_RSP_INVALID_PARAM);
            }
            @Override public void onInterruptData(BluetoothDevice d,byte id,byte[] data) {
                if (hid == proxy && id == 0 && data.length == 1) leds = data[0];
            }
        });
        timer.removeCallbacks(registrationTimeout);
        if (registering) timer.postDelayed(registrationTimeout,15000);
        note(registering ? "Registering keyboard…" : "HID registration refused. Close any other Bluetooth keyboard app and retry.");
    }
    @Override public void onServiceDisconnected(int profile) {
        stopProfile();
        note("Bluetooth profile disconnected. Tap Enable keyboard to retry.");
    }
    private String name(BluetoothDevice d) {
        String name = d.getName();
        return (name == null ? "Paired device" : name) + " (" + d.getAddress() + ")";
    }
    private void chooseHost() {
        List<BluetoothDevice> hosts = new ArrayList<>(adapter.getBondedDevices());
        if (hosts.isEmpty()) {note("No paired hosts. Pair the iPad first."); return;}
        String[] names = new String[hosts.size()];
        for (int i=0;i<hosts.size();i++) names[i] = name(hosts.get(i));
        new AlertDialog.Builder(this).setTitle("Type into which device?").setItems(names,(dialog,i) -> {
            if (!registered || hid == null) return;
            target = hosts.get(i);
            for (BluetoothDevice other : hid.getConnectedDevices())
                if (!other.equals(target)) hid.disconnect(other);
            int state = hid.getConnectionState(target);
            if (state == BluetoothProfile.STATE_CONNECTED) connected();
            else if (state == BluetoothProfile.STATE_CONNECTING || hid.connect(target)) note("Connecting to " + name(target) + "…");
            else {clearHost(); note("Connection request failed. Select the host to retry.");}
        }).show();
    }
    private void connected() {
        if (!hid.sendReport(target,0,new byte[8])) {drop("Keyboard link unavailable. Select the host to retry."); return;}
        typing = true; mask = 0;
        note("Typing into " + name(target));
    }
    private void tap(int usage) {
        if (!typing || target == null || hid == null) return;
        boolean sent = Keyboard.tap(data -> hid.sendReport(target,0,data),mask,usage);
        mask = 0;
        if (sent) render(); else drop("Report failed. Select the host to reconnect.");
    }
    private void clearHost() {target = null; typing = false; mask = 0; leds = 0;}
    private void drop(String message) {
        if (hid != null && target != null) {
            hid.sendReport(target,0,new byte[8]);
            hid.disconnect(target);
        }
        clearHost(); note(message);
    }
    private void stopProfile() {
        timer.removeCallbacks(registrationTimeout);
        if (hid != null && permitted()) {
            if (target != null) { hid.sendReport(target,0,new byte[8]); hid.disconnect(target); }
            hid.unregisterApp();
            adapter.closeProfileProxy(BluetoothProfile.HID_DEVICE,hid);
        }
        hid = null; opening = false; registering = false; registered = false; clearHost();
    }
    @Override public void onPause() {super.onPause(); mask = 0; render();}
    @Override public void onDestroy() { stopProfile(); super.onDestroy(); }
}
