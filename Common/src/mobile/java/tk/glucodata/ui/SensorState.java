/*      This file is part of Juggluco, an Android app to receive and display         */
/*      glucose values from Freestyle Libre 2 and 3 sensors.                         */
/*                                                                                   */
/*      Juggluco is free software: you can redistribute it and/or modify             */
/*      it under the terms of the GNU General Public License as published            */
/*      by the Free Software Foundation, either version 3 of the License, or         */
/*      (at your option) any later version.                                          */
/*                                                                                   */
/*      Juggluco is distributed in the hope that it will be useful, but              */
/*      WITHOUT ANY WARRANTY; without even the implied warranty of                   */
/*      MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.                         */
/*      See the GNU General Public License for more details.                         */
/*                                                                                   */
/*      You should have received a copy of the GNU General Public License            */
/*      along with Juggluco. If not, see <https://www.gnu.org/licenses/>.            */

package tk.glucodata.ui;

/** The sensor in use, or the last one. Times are in seconds. */
public final class SensorState {
    private static final int FIELDS = 7;
    public final boolean known, used;
    public final int generation, warmupMinutes;
    public final long start, end, last;

    private SensorState(long[] raw) {
        known = raw != null && raw.length >= FIELDS;
        used = known && raw[0] != 0;
        generation = known ? (int) raw[1] : 0;
        start = known ? raw[2] : 0;
        end = known ? raw[3] : 0;
        last = known ? raw[4] : 0;
        warmupMinutes = known ? (int) raw[5] : 0;
    }

    public static SensorState decode(long[] raw) {
        return new SensorState(raw);
    }

    public int daysLeft(long now) {
        return (int) Math.max(0, (end - now) / 86400);
    }

    public int daysTotal() {
        return (int) ((end - start) / 86400);
    }

    /** 1 on the first day, and never more than the number of days. */
    public int dayOfUse(long now) {
        return (int) Math.max(1, Math.min(daysTotal(), (now - start) / 86400 + 1));
    }

    /** From 0 for a new sensor to 1 at its end. */
    public float partUsed(long now) {
        return end <= start ? 0 : Math.max(0, Math.min(1, (now - start) / (float) (end - start)));
    }

    public boolean expired(long now) {
        return end <= now;
    }

    public int warmupLeft(long now) {
        return (int) Math.max(0, (start + warmupMinutes * 60L - now + 59) / 60);
    }

    public static String name(int generation) {
        switch (generation) {
            case 3: return "Libre 3";
            case 0x10: return "Sibionics";
            case 0x15: return "Sibionics GS3";
            case 0x20: return "Accu-Chek SmartGuide";
            case 0x30: return "CareSens Air";
            case 0x40: return "Dexcom G7";
            case 0x50: return "Aidex X";
            default: return "Libre 2";
        }
    }
}
