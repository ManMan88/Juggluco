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

/** What the first screen has to tell. */
public enum HomeState {
    LIVE, LOST, WARMING_UP, NO_SENSOR;

    /** A reading older than this is not shown as the current value. */
    public static final int STALE_AFTER = 11 * 60;

    public static HomeState of(SensorState sensor, long lastReading, long now) {
        boolean fresh = lastReading > 0 && now - lastReading < STALE_AFTER;
        boolean newSensorSilent = sensor.used && sensor.last == 0 && lastReading < sensor.start;
        if (newSensorSilent && sensor.warmupLeft(now) > 0) return WARMING_UP;
        if (fresh) return LIVE;
        return sensor.used ? LOST : NO_SENSOR;
    }
}
