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

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

/** The page on screen and the way back to the first tab. */
public final class PageStack {
    public static final String NOW = "now", HISTORY = "history", STATISTICS = "statistics", MORE = "more";
    private static final List<String> TABS = Arrays.asList(NOW, HISTORY, STATISTICS, MORE);

    private final Deque<String> pages = new ArrayDeque<>();

    public PageStack() {
        pages.push(NOW);
    }

    public static boolean isTab(String page) {
        return TABS.contains(page);
    }

    public String current() {
        return pages.peek();
    }

    public String highlighted() {
        return isTab(current()) ? current() : MORE;
    }

    public void tab(String tab) {
        pages.clear();
        pages.push(NOW);
        if (!tab.equals(NOW)) pages.push(tab);
    }

    public void open(String page) {
        if (!page.equals(current())) pages.push(page);
    }

    public boolean back() {
        if (pages.size() == 1) return false;
        pages.pop();
        return true;
    }
}
