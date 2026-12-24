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

package tk.glucodata;

/** The tabbed screens exist only on phones. */
public class NewUi {
static final int NO_ORIENTATION=Integer.MIN_VALUE;
static public boolean enabled() { return false; }
static boolean welcome() { return false; }
static boolean needsUnit() { return false; }
static void attach(MainActivity act) { }
static void detach(MainActivity act) { }
static void started(MainActivity act) { }
static void stopped(MainActivity act) { }
static void configurationChanged(MainActivity act) { }
static boolean back() { return false; }
static int orientation() { return NO_ORIENTATION; }
static boolean showsAlarm() { return false; }
}
