package com.example.struk58mm;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Base64;
import androidx.core.app.ActivityCompat;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

import java.io.OutputStream;
import java.util.Set;
import java.util.UUID;

@CapacitorPlugin(
    name = "BluetoothPrinter",
    permissions = {
        @Permission(strings = { Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN }, alias = "bluetooth"),
        @Permission(strings = { Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN }, alias = "bluetoothLegacy")
    }
)
public class BluetoothPrinterPlugin extends Plugin {
    private static final UUID SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    @PluginMethod
    public void getPairedDevices(PluginCall call) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ActivityCompat.checkSelfPermission(getContext(), Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissionForAlias("bluetooth", call, "permCallback");
            return;
        }
        listDevices(call);
    }

    @PermissionCallback
    private void permCallback(PluginCall call) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ActivityCompat.checkSelfPermission(getContext(), Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            call.reject("Izin Bluetooth ditolak oleh pengguna");
            return;
        }
        listDevices(call);
    }

    private void listDevices(PluginCall call) {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null || !adapter.isEnabled()) {
            call.reject("Bluetooth tidak aktif atau tidak didukung");
            return;
        }
        Set<BluetoothDevice> pairedDevices = adapter.getBondedDevices();
        JSArray list = new JSArray();
        for (BluetoothDevice device : pairedDevices) {
            JSObject obj = new JSObject();
            obj.put("name", device.getName());
            obj.put("address", device.getAddress());
            list.put(obj);
        }
        JSObject ret = new JSObject();
        ret.put("devices", list);
        call.resolve(ret);
    }

    @PluginMethod
    public void printBase64(PluginCall call) {
        String address = call.getString("address");
        String base64Data = call.getString("data");

        if (address == null || base64Data == null) {
            call.reject("Address atau data kosong");
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ActivityCompat.checkSelfPermission(getContext(), Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            call.reject("Izin BLUETOOTH_CONNECT belum diberikan");
            return;
        }

        new Thread(() -> {
            BluetoothSocket socket = null;
            try {
                BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
                if (adapter == null || !adapter.isEnabled()) {
                    call.reject("Bluetooth HP belum dinyalakan");
                    return;
                }
                if (adapter.isDiscovering()) {
                    adapter.cancelDiscovery();
                }
                BluetoothDevice device = adapter.getRemoteDevice(address);
                socket = device.createRfcommSocketToServiceRecord(SPP_UUID);
                socket.connect();

                OutputStream out = socket.getOutputStream();
                byte[] bytes = Base64.decode(base64Data, Base64.DEFAULT);
                out.write(bytes);
                out.flush();

                Thread.sleep(600);
                socket.close();
                call.resolve();
            } catch (Exception e) {
                if (socket != null) {
                    try { socket.close(); } catch (Exception ignored) {}
                }
                call.reject("Gagal cetak: " + e.getMessage());
            }
        }).start();
    }
}
