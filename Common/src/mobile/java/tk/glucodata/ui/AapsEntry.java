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

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A dose or an amount of carbs that AAPS sent. */
public final class AapsEntry {
    private static final int MAX = 5000;
    /** Seconds between the times of an unconfirmed dose and the confirmed one. */
    public static final long CONFIRMED_WITHIN = 300;

    /** The same for every version of one entry. */
    public final String key;
    public final long time;
    public final float amount;
    public final boolean insulin, automatic, valid;
    /** The serial number of the pump, or empty. */
    public final String pump;
    /** The pump did not confirm this dose yet. The confirmed one comes with another key, and often another time. */
    public final boolean temporary;

    public AapsEntry(String key, long time, float amount, boolean insulin, boolean automatic, boolean valid) {
        this(key, time, amount, insulin, automatic, valid, "", false);
    }

    private AapsEntry(String key, long time, float amount, boolean insulin, boolean automatic, boolean valid, String pump, boolean temporary) {
        this.pump = pump;
        this.temporary = temporary;
        this.key = key;
        this.time = time;
        this.amount = amount;
        this.insulin = insulin;
        this.automatic = automatic;
        this.valid = valid;
    }

    /** Reads the treatments of one message. Everything that is not a dose or carbs is left out. */
    public static List<AapsEntry> read(String json) {
        JSONArray all;
        try {
            all = new JSONArray(json);
        } catch (JSONException | NullPointerException e) {
            return Collections.emptyList();
        }
        List<AapsEntry> entries = new ArrayList<>();
        for (int i = 0; i < all.length() && i < MAX; i++) {
            JSONObject one = all.optJSONObject(i);
            if (one == null) continue;
            add(entries, one, "insulin", true);
            add(entries, one, "carbs", false);
        }
        return entries;
    }

    private static void add(List<AapsEntry> entries, JSONObject one, String name, boolean insulin) {
        double amount = one.optDouble(name);
        long msec = one.optLong("date", 0);
        if (Double.isNaN(amount) || amount > (insulin ? 100 : 1000) || msec <= 0) return;
        String type = one.optString("type");
        // Insulin that only fills the tube of the pump.
        if (insulin && type.equals("PRIMING")) return;
        boolean automatic = insulin && (one.optBoolean("isSMB") || type.equals("SMB"));
        String pump = one.optString("pumpSerial");
        // A dose that was stopped before anything was given becomes zero, and then an earlier version of it has to go.
        entries.add(new AapsEntry((insulin ? "i" : "c") + id(one, msec), msec / 1000, (float) amount, insulin, automatic,
                amount > 0 && one.optBoolean("isValid", true), pump, !pump.isEmpty() && !hasPumpId(one)));
    }

    /** The number from the pump stays when AAPS changes an entry. Other entries are known by their time. */
    private static String id(JSONObject one, long msec) {
        return hasPumpId(one) ? "p" + one.optString("pumpSerial") + "/" + one.optString("pumpId") : "t" + msec;
    }

    private static boolean hasPumpId(JSONObject one) {
        String id = one.optString("pumpId");
        return !id.isEmpty() && !id.equals("0");
    }

    /**
     * Finds the unconfirmed dose that a new, confirmed one replaces, or null. The pump can have another clock
     * and can give less than was asked, but not more.
     */
    public static AapsEntry replacedBy(AapsEntry confirmed, List<AapsEntry> unconfirmed) {
        if (confirmed.temporary || confirmed.pump.isEmpty()) return null;
        AapsEntry best = null;
        for (AapsEntry one : unconfirmed) {
            if (one.insulin != confirmed.insulin || one.amount < confirmed.amount - 0.001f) continue;
            long apart = Math.abs(one.time - confirmed.time);
            if (apart <= CONFIRMED_WITHIN && (best == null || apart < Math.abs(best.time - confirmed.time))) best = one;
        }
        return best;
    }
}
