package tk.glucodata;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import tk.glucodata.nums.numio;

/** Fills an empty app with made-up sensors, readings and entries. */
public final class TestData {
    public static final String OLD_SENSOR = "UITESTAAA", SENSOR = "UITESTBBB";
    static final int DAY = 24 * 60;
    static final int CARBS = 0, RAPID = 2, LONG = 3, BIKE = 4, BLOOD = 6;

    private TestData() {}

    static double bump(double x, double center, double width) {
        return Math.exp(-(x - center) * (x - center) / (2 * width * width));
    }

    /** A likely day: three meals, and a dip in some of the nights. */
    static int glucose(long minute) {
        long day = Math.floorDiv(minute, DAY);
        double m = Math.floorMod(minute, DAY), v = 106 + 5 * Math.sin(minute / 47.0);
        v += (50 + 20 * (day % 4)) * bump(m, 550, 48) + (42 + 15 * (day % 5)) * bump(m, 832, 55) + (40 + 30 * (day % 4)) * bump(m, 1235, 62);
        v -= (12 + 12 * (day % 5)) * bump(m, 190, 60);
        return (int) Math.max(45, Math.min(320, v));
    }

    static byte[] minute(int life, int mgdl, float rate, int history) {
        ByteBuffer b = ByteBuffer.allocate(29).order(ByteOrder.LITTLE_ENDIAN);
        b.putShort((short) life).putShort((short) mgdl).putShort((short) Math.round(rate * 100)).putShort((short) 0).putShort((short) 0);
        b.putShort((short) (life / 5 * 5)).putShort((short) history).put((byte) 3);
        b.putShort((short) mgdl).putShort((short) history).putShort((short) 0);
        return b.array();
    }

    static long sensor(String name, long startsec) {
        return Natives.getLibre3Sensorptr(name, startsec * 1000);
    }

    /** One reading, as if the sensor sent it at that moment. Returns what the Bluetooth class passes on. */
    static long reading(long sensor, long startsec, int life, int mgdl, float rate) {
        return Natives.saveLibre3MinuteL(sensor, minute(life, mgdl, rate, mgdl), (startsec + life * 60L) * 1000);
    }

    static void fill(String name, long startsec, int fromLife, int toLife, int step) {
        long sensor = sensor(name, startsec);
        int zone = java.util.TimeZone.getDefault().getOffset(startsec * 1000) / 60000;
        for (int life = fromLife; life <= toLife; life += step) {
            long minute = startsec / 60 + life + zone;
            reading(sensor, startsec, life, glucose(minute), (glucose(minute) - glucose(minute - 5)) / 5f);
        }
    }

    static void entry(long sec, float value, int label) {
        Natives.saveNum(numio.numptrs[1], sec, value, label, 0);
    }

    /** Nineteen days of readings, of which the last five come from the sensor in use. */
    static void fillAll() {
        long now = System.currentTimeMillis() / 1000, start = now - 5L * DAY * 60;
        fill(OLD_SENSOR, start - 14L * DAY * 60 - 600, 60, 14 * DAY - 60, 5);
        fill(SENSOR, start, 60, 5 * DAY, 1);
        long midnight = tk.glucodata.ui.TimeAxis.dayStart(now, 0, java.util.TimeZone.getDefault());
        for (int day = -3; day <= 0; day++) {
            long d = midnight + day * 86400L;
            addPast(now, d + 7 * 3600, 14, LONG);
            addPast(now, d + 8 * 3600 + 780, 3.5f, RAPID);
            addPast(now, d + 8 * 3600 + 1200, 38, CARBS);
            addPast(now, d + 11 * 3600 + 420, 25, BIKE);
            addPast(now, d + 13 * 3600 + 360, 4.5f, RAPID);
            addPast(now, d + 13 * 3600 + 840, 52, CARBS);
        }
    }

    private static void addPast(long now, long sec, float value, int label) {
        if (sec < now) entry(sec, value, label);
    }
}
