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

    /** The same for every version of one entry. */
    public final String key;
    public final long time;
    public final float amount;
    public final boolean insulin, automatic, valid;

    public AapsEntry(String key, long time, float amount, boolean insulin, boolean automatic, boolean valid) {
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
        double amount = one.optDouble(name, 0);
        long msec = one.optLong("date", 0);
        if (Double.isNaN(amount) || amount <= 0 || amount > (insulin ? 100 : 1000) || msec <= 0) return;
        String type = one.optString("type");
        // Insulin that only fills the tube of the pump.
        if (insulin && type.equals("PRIMING")) return;
        boolean automatic = insulin && (one.optBoolean("isSMB") || type.equals("SMB"));
        entries.add(new AapsEntry((insulin ? "i" : "c") + id(one, msec), msec / 1000, (float) amount, insulin, automatic, one.optBoolean("isValid", true)));
    }

    /** The number from the pump stays when AAPS changes an entry. Other entries are known by their time. */
    private static String id(JSONObject one, long msec) {
        String pump = one.optString("pumpId");
        return pump.isEmpty() || pump.equals("0") ? "t" + msec : "p" + one.optString("pumpSerial") + "/" + pump;
    }
}
