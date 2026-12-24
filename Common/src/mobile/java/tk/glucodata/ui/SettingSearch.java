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

/** Finds settings by the start of a word. */
public final class SettingSearch {
    private SettingSearch() {}

    public static boolean matches(String query, String... texts) {
        String wanted = words(query);
        if (wanted.trim().isEmpty()) return true;
        StringBuilder all = new StringBuilder();
        for (String text : texts) all.append(words(text));
        return all.toString().contains(wanted.substring(0, wanted.length() - 1));
    }

    /** Lower case words, each after one space, with a space at the end. */
    private static String words(String text) {
        if (text == null) return " ";
        String plain = text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}+]+", " ").trim();
        return " " + plain + " ";
    }
}
