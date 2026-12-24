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

/** Decides when the alarms for a fast change and for the end of a sensor ring. Times are in seconds, glucose is in mg/dL. */
public final class ExtraRules {
    /** Five minutes, because that is how people talk about a change. */
    public static final int PER_MINUTES = 5;

    private ExtraRules() {}

    /**
     * @param rate       change per minute, NaN when it is not known
     * @param level      change in five minutes from which the alarm rings, as a positive number
     * @param quietUntil the alarm keeps quiet before this moment
     */
    public static boolean fallsFast(float rate, float level, long reading, long quietUntil) {
        return !Float.isNaN(rate) && level > 0 && rate * PER_MINUTES <= -level + 0.001f && reading >= quietUntil;
    }

    public static boolean risesFast(float rate, float level, long reading, long quietUntil) {
        return fallsFast(-rate, level, reading, quietUntil);
    }

    /** Half the level, so that a rate around the level does not end the alarm. An unknown rate does not end it either. */
    public static boolean fallIsOver(float rate, float level) {
        return rate * PER_MINUTES > -level / 2;
    }

    public static boolean riseIsOver(float rate, float level) {
        return fallIsOver(-rate, level);
    }

    /**
     * Whether an alarm for a low or high value says enough for a while. After a low alarm a rise is expected,
     * but a fast fall after a high alarm is news.
     */
    public static boolean quietAfter(boolean falling, boolean lowAlarm) {
        return lowAlarm || !falling;
    }

    /** Rings once for each sensor, when it enters its last hours. */
    public static boolean sensorEnds(SensorState sensor, long now, int hoursBefore, long warnedForStart) {
        return sensor.used && sensor.end > now && sensor.end - now <= hoursBefore * 3600L && sensor.start != warnedForStart;
    }
}
