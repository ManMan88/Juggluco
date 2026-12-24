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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Which apps get the xDrip broadcast. */
public final class Receivers {
    /** Size of the list in the native settings. */
    public static final int MAX = 10;

    public interface App {
        boolean is(String packageName);
    }

    private Receivers() {}

    public static boolean isAaps(String name) {
        return name != null && (name.startsWith("info.nightscout.androidaps") || name.startsWith("info.nightscout.aaps")
                || name.contains(".androidaps"));
    }

    public static boolean isXdrip(String name) {
        return name != null && name.startsWith("com.eveningoutpost.dexdrip");
    }

    public static boolean any(String[] selected, App app) {
        if (selected != null) for (String name : selected) if (app.is(name)) return true;
        return false;
    }

    /** The selection with an app added, or null when the app does not listen or the list is full. */
    public static String[] with(String[] selected, List<String> listening, App app) {
        List<String> result = new ArrayList<>();
        if (selected != null) result.addAll(Arrays.asList(selected));
        boolean found = false;
        for (String name : listening) {
            if (!app.is(name)) continue;
            found = true;
            if (!result.contains(name)) result.add(name);
        }
        return found && result.size() <= MAX ? result.toArray(new String[0]) : null;
    }

    public static String[] without(String[] selected, App app) {
        List<String> result = new ArrayList<>();
        if (selected != null) for (String name : selected) if (!app.is(name)) result.add(name);
        return result.toArray(new String[0]);
    }
}
