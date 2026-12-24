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

/** What a label of the user stands for. It only decides the icon, the unit shown and the check on large amounts. */
public enum EntryKind {
    INSULIN, CARBS, ACTIVITY, BLOOD, OTHER;

    private static final String[] INSULIN_WORDS = {"insul", "rapid", "long", "fiasp", "aspart", "lispro", "levemir", "lantus",
            "novorapid", "humalog", "tresiba", "toujeo", "lyumjev", "bolus", "basal"};
    private static final String[] CARB_WORDS = {"carb", "dextr", "gluco", "koolhy", "kohlen", "gluc"};
    private static final String[] ACTIVITY_WORDS = {"bike", "walk", "run", "sport", "activ", "exerc", "cycl", "swim"};

    /**
     * @param insulinType type chosen for insulin on board, 0 for none
     * @param sentAs      what the label is sent as: 1 rapid insulin, 2 long insulin, 3 carbs, 0 not chosen
     */
    public static EntryKind of(String label, int index, int bloodIndex, int insulinType, int sentAs, boolean isMeal) {
        if (index == bloodIndex) return BLOOD;
        if (insulinType > 0 || sentAs == 1 || sentAs == 2) return INSULIN;
        if (sentAs == 3 || isMeal) return CARBS;
        String name = label.toLowerCase(Locale.ROOT);
        if (startsAWord(name, INSULIN_WORDS)) return INSULIN;
        if (startsAWord(name, CARB_WORDS)) return CARBS;
        if (startsAWord(name, ACTIVITY_WORDS)) return ACTIVITY;
        return OTHER;
    }

    private static boolean startsAWord(String name, String[] words) {
        for (String word : words)
            if (name.startsWith(word) || name.contains(" " + word)) return true;
        return false;
    }

    public String unit(boolean mmol) {
        switch (this) {
            case INSULIN: return "U";
            case CARBS: return "g";
            case BLOOD: return GlucoseText.unit(mmol);
            default: return "";
        }
    }
}
