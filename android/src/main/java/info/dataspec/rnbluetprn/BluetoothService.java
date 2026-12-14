
package info.dataspec.rnbluetprn;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.*;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * This class does all the work for setting up and managing Bluetooth
 * connections with other devices.
 */
public class BluetoothService {
    // Debugging
    private static final String TAG = "BluetoothService";


    // Name for the SDP record when creating server socket
    private static final String NAME = "BTPrinter";
    //UUID must be this
    // Unique UUID for this application
    private static final UUID MY_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    // Member fields
    private BluetoothAdapter mAdapter;

    private ConnectedThread mConnectedThread;
    private int mState;

    // Constants that indicate the current connection state
    public static final int STATE_NONE = 0;       // we're doing nothing
    // public static final int STATE_LISTEN = 1;     // now listening for incoming connections //feature removed.
    public static final int STATE_CONNECTING = 2; // now initiating an outgoing connection
    public static final int STATE_CONNECTED = 3;  // now connected to a remote device


    public static final int MESSAGE_STATE_CHANGE = 4;
    public static final int MESSAGE_READ = 5;
    public static final int MESSAGE_WRITE = 6;
    public static final int MESSAGE_DEVICE_NAME = 7;
    public static final int MESSAGE_CONNECTION_LOST = 8;
    public static final int MESSAGE_UNABLE_CONNECT = 9;

    // Key names received from the BluetoothService Handler
    public static final String DEVICE_NAME = "device_name";
    public static final String DEVICE_ADDRESS = "device_address";
    public static final String TOAST = "toast";

    public static String ErrorMessage = "No_Error_Message";

    private final List<BluetoothServiceStateObserver> observers = new java.util.concurrent.CopyOnWriteArrayList<BluetoothServiceStateObserver>();
    private String mLastConnectedDeviceAddress = "";

    /**
     * Constructor. Prepares a new BTPrinter session.
     *
     * @param context The UI Activity Context
     */
    public BluetoothService(Context context) {
        mAdapter = BluetoothAdapter.getDefaultAdapter();
        mState = STATE_NONE;

    }

    public void addStateObserver(BluetoothServiceStateObserver observer) {
        observers.add(observer);
    }

    public void removeStateObserver(BluetoothServiceStateObserver observer) {
        observers.remove(observer);
    }

    /**
     * Set the current state of the connection
     *
     * @param state An integer defining the current connection state
     */
    private synchronized void setState(int state, Map<String, Object> bundle) {
        mState = state;
        infoObervers(state, bundle);
    }

    private synchronized void infoObervers(int code, Map<String, Object> bundle) {
        for (BluetoothServiceStateObserver ob : observers) {
            ob.onBluetoothServiceStateChanged(code, bundle);
        }
    }

    /**
     * Return the current connection state.
     */
    //todo: get the method in react to check the current connection state
    public synchronized int getState() {
        return mState;
    }


    /**
     * Start the ConnectThread to initiate a connection to a remote device.
     *
     * @param device The BluetoothDevice to connect
     */
    public synchronized void connect(BluetoothDevice device) {
        BluetoothDevice connectedDevice = null;
        if (mConnectedThread != null) {
            connectedDevice = mConnectedThread.bluetoothDevice();
        }
        if (mState == STATE_CONNECTED && connectedDevice != null && connectedDevice.getAddress().equals(device.getAddress())) {
            // connected already
            Map<String, Object> bundle = new HashMap<String, Object>();
            bundle.put(DEVICE_NAME, device.getName());
            bundle.put(DEVICE_ADDRESS, device.getAddress());
            setState(STATE_CONNECTED, bundle);
        } else {
            // Cancel any thread currently running a connection
            this.stop();
            // Start the thread to manage the connection and perform transmissions
            mConnectedThread = new ConnectedThread(device);
            mConnectedThread.start();
            setState(STATE_CONNECTING, null);
        }
    }

    /**
     * Stop all threads
     */
    public synchronized void stop() {
        if (mConnectedThread != null) {
            mConnectedThread.cancel();
            mConnectedThread = null;
        }
    }

    public static final int WRITE_OK = 0;
    public static final int WRITE_NOT_CONNECTED = 1;
    public static final int WRITE_FAILED = 2;

    /** Longest a disconnect waits for queued writes before it closes the socket under them. */
    private static final long DISCONNECT_TIMEOUT_MS = 15000;

    public interface WriteCallback {
        void onResult(int result);
    }

    // One thread, so bytes reach the printer in call order. It exits when idle.
    private final ThreadPoolExecutor mWriter =
            new ThreadPoolExecutor(1, 1, 30, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>());

    {
        mWriter.allowCoreThreadTimeOut(true);
    }

    /**
     * Queues bytes for the current connection and returns at once.
     *
     * @param out      The bytes to write
     * @param callback WRITE_OK only if every byte was written and flushed to the socket;
     *                 after WRITE_FAILED the connection is dropped and a connection-lost
     *                 event is emitted
     */
    public void write(final byte[] out, final WriteCallback callback) {
        final ConnectedThread r;
        synchronized (this) {
            r = mState == STATE_CONNECTED ? mConnectedThread : null;
        }
        if (r == null) {
            callback.onResult(WRITE_NOT_CONNECTED);
            return;
        }
        mWriter.execute(new Runnable() {
            @Override
            public void run() {
                if (r.mCancelled) {
                    callback.onResult(WRITE_NOT_CONNECTED);
                } else {
                    callback.onResult(r.write(out) ? WRITE_OK : WRITE_FAILED);
                }
            }
        });
    }

    /**
     * Disconnects once the writes already queued are done. A stalled printer cannot hold
     * the link: after DISCONNECT_TIMEOUT_MS the socket is closed, which fails the write.
     */
    public void stopAfterWrites(final Runnable done) {
        final ConnectedThread r;
        synchronized (this) {
            r = mConnectedThread;
        }
        if (r == null) {
            done.run();
            return;
        }
        final AtomicBoolean finished = new AtomicBoolean(false);
        final Handler handler = new Handler(Looper.getMainLooper());
        final Runnable finish = new Runnable() {
            @Override
            public void run() {
                if (finished.compareAndSet(false, true)) {
                    handler.removeCallbacks(this);
                    synchronized (BluetoothService.this) {
                        if (mConnectedThread == r) {
                            BluetoothService.this.stop();
                        }
                    }
                    done.run();
                }
            }
        };
        handler.postDelayed(finish, DISCONNECT_TIMEOUT_MS);
        mWriter.execute(finish);
    }

    /**
     * Indicate that the connection attempt failed.
     */
    private void connectionFailed() {
        setState(STATE_NONE, null);
        infoObervers(MESSAGE_UNABLE_CONNECT, null);
    }

    /**
     * Indicate that the connection was lost and notify the UI Activity.
     */
    private void connectionLost() {
        setState(STATE_NONE, null);
        infoObervers(MESSAGE_CONNECTION_LOST, null);
    }

    /**
     * This thread runs during a connection with a remote device.
     * It handles all incoming and outgoing transmissions.
     */
    private class ConnectedThread extends Thread {
        private final BluetoothDevice mmDevice;
        private volatile BluetoothSocket mmSocket;
        private volatile boolean mCancelled;
        private InputStream mmInStream;
        private OutputStream mmOutStream;
        // connection-lost must be reported once per thread, whichever path detects it first
        private final java.util.concurrent.atomic.AtomicBoolean mLostNotified =
                new java.util.concurrent.atomic.AtomicBoolean(false);

        private void notifyLost() {
            if (mLostNotified.compareAndSet(false, true)) {
                connectionLost();
            }
        }

        public ConnectedThread(BluetoothDevice device) {
            mmDevice = device;
            device.getAddress();
        }

        @Override
        public void run() {
            setName("ConnectThread");
            Map<String, Object> bundle = new HashMap<String, Object>();

            try {
                // Always cancel discovery because it will slow down a connection
                try {
                    mAdapter.cancelDiscovery();
                } catch (Exception e) {
                    Log.e(TAG, "cancelDiscovery failed", e);
                }

                // Channel 1 first (what most printers need), then the channel the printer
                // advertises for the SPP UUID. connect() blocks until success or an exception.
                BluetoothSocket direct = null;
                try {
                    direct = (BluetoothSocket) mmDevice.getClass()
                            .getMethod("createRfcommSocket", int.class).invoke(mmDevice, 1);
                } catch (Exception e) {
                    Log.w(TAG, "createRfcommSocket is not available", e);
                }

                boolean connected = false;
                if (direct != null) {
                    try {
                        connectSocket(direct);
                        connected = true;
                    } catch (IOException e) {
                        if (mCancelled) {
                            throw e;
                        }
                        Log.w(TAG, "channel 1 failed, trying the SPP UUID", e);
                        try {
                            direct.close();
                        } catch (IOException ignored) {
                        }
                    }
                }
                if (!connected) {
                    connectSocket(mmDevice.createRfcommSocketToServiceRecord(MY_UUID));
                }

                InputStream tmpIn = null;
                OutputStream tmpOut = null;

                // Get the BluetoothSocket input and output streams
                tmpIn = mmSocket.getInputStream();
                tmpOut = mmSocket.getOutputStream();

                mmInStream = tmpIn;
                mmOutStream = tmpOut;

                String deviceName = "";
                try {
                    deviceName = mmDevice.getName();
                } catch (SecurityException se) {
                    deviceName = mmDevice.getAddress();
                }
                bundle.put(DEVICE_NAME, deviceName);
                bundle.put(DEVICE_ADDRESS, mmDevice.getAddress());
                synchronized (BluetoothService.this) {
                    if (mConnectedThread != this) {
                        // cancelled or replaced while connecting
                        reportConnectFailure();
                        mmSocket.close();
                        return;
                    }
                    setState(STATE_CONNECTED, bundle);
                }

                int bytes;

                //keep the address of last connected device and get this address directly in the .js code
                mLastConnectedDeviceAddress = mmDevice.getAddress();

                // Keep listening to the InputStream while connected
                while (true) {
                    try {
                        byte[] buffer = new byte[256];
                        // Read from the InputStream
                        bytes = mmInStream.read(buffer);
                        if (bytes > 0) {
                            // Send the obtained bytes to the UI Activity
                            bundle = new HashMap<String, Object>();
                            bundle.put("bytes", bytes);
                            infoObervers(MESSAGE_READ, bundle);
                        } else {
                            Log.e(TAG, "disconnected");
                            notifyLost();
                            break;
                        }
                    } catch (IOException e) {
                        Log.e(TAG, "disconnected", e);
                        notifyLost();
                        break;
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "ConnectThread failed", e);
                reportConnectFailure();
                if (mmSocket != null) {
                    try {
                        mmSocket.close();
                    } catch (Exception e2) {
                        Log.e(TAG, "unable to close() socket during connection failure", e2);
                    }
                }
            }
        }

        private void connectSocket(BluetoothSocket socket) throws IOException {
            mmSocket = socket;
            if (mCancelled) {
                // cancel() may have run before it could see this socket
                socket.close();
                throw new IOException("Connection cancelled");
            }
            socket.connect();
        }

        /** Silent when a newer attempt owns the service, so it cannot fail that attempt. */
        private void reportConnectFailure() {
            synchronized (BluetoothService.this) {
                if (mConnectedThread == this || mConnectedThread == null) {
                    connectionFailed();
                }
            }
        }

        /**
         * Write to the connected OutStream.
         *
         * @param buffer The bytes to write
         * @return true if written and flushed; false on failure (socket is closed and
         *         the connection-lost event is emitted)
         */
        public synchronized boolean write(byte[] buffer) {
            if (mmOutStream == null) {
                return false;
            }
            try {
                mmOutStream.write(buffer);
                mmOutStream.flush();// Flush output stream buffer
                Map<String, Object> bundle = new HashMap<String, Object>();
                bundle.put("bytes", buffer);
                infoObervers(MESSAGE_WRITE, bundle);
                return true;
            } catch (IOException e) {
                Log.e(TAG, "Exception during write", e);
                try {
                    mmSocket.close();
                } catch (Exception ignored) {
                }
                notifyLost();
                return false;
            }
        }

        public BluetoothDevice bluetoothDevice() {
            if (mmSocket != null && mmSocket.isConnected()) {
                return mmSocket.getRemoteDevice();
            } else {
                return null;
            }
        }

        public void cancel() {
            mCancelled = true;
            try {
                if (mmSocket != null) {
                    mmSocket.close();
                }
            } catch (IOException e) {
                Log.e(TAG, "close() of connect socket failed", e);
            }
            if (mmOutStream != null) {
                notifyLost();
            }
        }
    }


    //Method to get the address of the last connected device
    public String getLastConnectedDeviceAddress() {
        return mLastConnectedDeviceAddress;
    }
}
