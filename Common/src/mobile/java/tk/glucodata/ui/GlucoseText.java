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

import java.util.Locale;

/** Converts and writes glucose values. Everything on the screens is kept in mg/dL and converted here. */
public final class GlucoseText {
    private static final float MGDL_PER_MMOL = 18f;
    private static final char MINUS = '−';

    private GlucoseText() {}

    public static float fromMgdl(float mgdl, boolean mmol) {
        return mmol ? mgdl / MGDL_PER_MMOL : mgdl;
    }

    public static float toMgdl(float value, boolean mmol) {
        return mmol ? value * MGDL_PER_MMOL : value;
    }

    public static String format(float mgdl, boolean mmol) {
        return inUnit(fromMgdl(mgdl, mmol), mmol);
    }

    /** Writes a value that already is in the unit of the user. */
    public static String inUnit(float value, boolean mmol) {
        if (Float.isNaN(value)) return "-";
        return mmol ? String.format(Locale.US, "%.1f", value) : Integer.toString(Math.round(value));
    }

    /** A change with its sign, or null when the change is not known. */
    public static String delta(float mgdl, boolean mmol) {
        if (Float.isNaN(mgdl)) return null;
        String size = format(Math.abs(mgdl), mmol);
        boolean zero = size.equals("0") || size.equals("0.0");
        return (mgdl < 0 && !zero ? MINUS : '+') + size;
    }

    public static String unit(boolean mmol) {
        return mmol ? "mmol/L" : "mg/dL";
    }

    /** The next round value above or below a value in the unit of the user. */
    public static float step(float value, int direction, boolean mmol, float min, float max) {
        float grid = mmol ? 0.1f : 5f;
        float units = value / grid;
        float near = Math.round(units);
        boolean onGrid = Math.abs(units - near) < 0.02f;
        float next = onGrid ? near + direction : direction > 0 ? (float) Math.ceil(units) : (float) Math.floor(units);
        float result = mmol ? Math.round(next) / 10f : next * grid;
        return Math.max(min, Math.min(max, result));
    }
}
