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

import java.math.BigDecimal;
import java.math.MathContext;

/** The text typed on the keypad of the add sheet. */
public final class AmountInput {
    public static final char DELETE = '<';
    private static final int MAX_LENGTH = 5;

    private AmountInput() {}

    public static String press(String text, char key) {
        if (key == DELETE) return text.isEmpty() ? text : text.substring(0, text.length() - 1);
        if (key == '.' && text.contains(".")) return text;
        if (key == '.' && text.isEmpty()) return "0.";
        if (text.equals("0") && key != '.') return String.valueOf(key);
        return text.length() < MAX_LENGTH ? text + key : text;
    }

    public static float value(String text) {
        try {
            return Float.parseFloat(text);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static boolean canSave(String text) {
        float value = value(text);
        return value > 0 && !Float.isInfinite(value);
    }

    /** Amounts that deserve a second look. They can still be saved. */
    public static boolean unusual(EntryKind kind, float value, boolean mmol) {
        switch (kind) {
            case INSULIN: return value > 30;
            case CARBS: return value > 200;
            case BLOOD: return mmol ? value < 1 || value > 33 : value < 20 || value > 600;
            default: return false;
        }
    }

    public static String format(float value) {
        BigDecimal rounded = new BigDecimal(value).round(new MathContext(6)).stripTrailingZeros();
        return rounded.toPlainString();
    }
}
