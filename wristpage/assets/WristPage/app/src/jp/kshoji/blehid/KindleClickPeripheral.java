// Wrist Page modification: inlined the two USB HID page usage constants.
// Wrist Page modification: AndroidX nullability annotations removed for standalone compilation.
package jp.kshoji.blehid;

import android.bluetooth.le.AdvertiseData;
import android.content.Context;
import android.os.Build;


/**
 * BLE page turner that a Kindle accepts as a Kindle Click (Amazon VID 0x0171, PID 0x0443)
 */
public final class KindleClickPeripheral extends HidPeripheral {

    /**
     * Characteristic Data(Report Map)
     */
    private static final byte[] REPORT_MAP = {
            USAGE_PAGE(1),      0x01,       // Generic Desktop Ctrls
            USAGE(1),           0x06,       // Keyboard
            COLLECTION(1),      0x01,       // Application
            REPORT_ID(1),       0x01,       //   Report ID 1 (a Kindle ignores Report ID 0)
            USAGE_PAGE(1),      0x07,       //   Kbrd/Keypad
            USAGE_MINIMUM(1), (byte) 0xE0,
            USAGE_MAXIMUM(1), (byte) 0xE7,
            LOGICAL_MINIMUM(1), 0x00,
            LOGICAL_MAXIMUM(1), 0x01,
            REPORT_SIZE(1),     0x01,       //   1 byte (Modifier)
            REPORT_COUNT(1),    0x08,
            INPUT(1),           0x02,       //   Data,Var,Abs
            REPORT_COUNT(1),    0x01,       //   1 byte (Reserved)
            REPORT_SIZE(1),     0x08,
            INPUT(1),           0x01,       //   Const
            REPORT_COUNT(1),    0x06,       //   6 bytes (Keys)
            REPORT_SIZE(1),     0x08,
            LOGICAL_MINIMUM(1), 0x00,
            LOGICAL_MAXIMUM(1), 0x65,       //   101 keys
            USAGE_PAGE(1),      0x07,       //   Kbrd/Keypad
            USAGE_MINIMUM(1),   0x00,
            USAGE_MAXIMUM(1),   0x65,
            INPUT(1),           0x00,       //   Data,Array,Abs
            // Consumer keys share the keyboard's collection, so the Kindle repeats a held light key
            USAGE_PAGE(1),      0x0C,       //   Consumer
            REPORT_COUNT(1),    0x01,       //   2 bytes (Consumer usage)
            REPORT_SIZE(1),     0x10,
            LOGICAL_MINIMUM(1), 0x00,
            LOGICAL_MAXIMUM(2), (byte) 0xFF, 0x03,
            USAGE_MINIMUM(1),   0x00,
            USAGE_MAXIMUM(2), (byte) 0xFF, 0x03,
            INPUT(1),           0x00,       //   Data,Array,Abs
            END_COLLECTION(0),
    };

    /**
     * PnP ID: vendor ID source Bluetooth SIG, VID 0x0171 (Amazon), PID 0x0443 (Kindle Click), version 0x0100
     */
    private static final byte[] PNP_ID = {0x01, 0x71, 0x01, 0x43, 0x04, 0x00, 0x01};

    /**
     * Constructor<br />
     * Before constructing the instance, check the Bluetooth availability.
     *
     * @param context the applicationContext
     */
    public KindleClickPeripheral(final Context context) throws UnsupportedOperationException {
        super(context.getApplicationContext(), true, false, false, 20);
    }

    @Override
    protected byte[] getReportMap() {
        return REPORT_MAP;
    }

    @Override
    protected int getReportId() {
        return 1;
    }

    @Override
    protected byte[] getPnpId() {
        return PNP_ID;
    }

    @Override
    protected String getFirmwareRevision() {
        // Shown as "Firmware version" in the Kindle's Settings › Accessories: the phone's model
        return Build.MODEL.length() > 20 ? Build.MODEL.substring(0, 20) : Build.MODEL;
    }

    @Override
    protected void addAdvertiseData( final AdvertiseData.Builder advertiseData) {
        // The Kindle's pairing scan looks for Amazon's company ID followed by the PID (big-endian)
        advertiseData.addManufacturerData(0x0171, new byte[]{0x04, 0x43});
    }

    // Lab 0.3: send only the requested page. Re-subscribing never replays keys.
    public boolean pageNext(){return tap(0x4e);}
    public boolean pagePrevious(){return tap(0x4b);}
    private boolean tap(int code){
        return sendTap(new byte[]{0,0,(byte)code,0,0,0,0,0,0,0});
    }

    @Override
    protected void onOutputReport(final byte[] outputReport) {
        // no output reports
    }
}
