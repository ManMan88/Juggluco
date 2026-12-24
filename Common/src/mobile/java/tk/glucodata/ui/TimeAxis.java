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

import java.util.Arrays;
import java.util.Calendar;
import java.util.TimeZone;

/** Round local times. Moments are in seconds. */
public final class TimeAxis {
    private TimeAxis() {}

    public static int stepMinutes(long spanSeconds) {
        double hours = spanSeconds / 3600.0;
        return hours <= 3.5 ? 30 : hours <= 7.5 ? 60 : hours <= 14 ? 180 : hours <= 30 ? 360 : 1440;
    }

    public static long[] ticks(long start, long end, TimeZone zone) {
        long step = stepMinutes(end - start) * 60L;
        long[] ticks = new long[(int) ((end - start) / step) + 2];
        int count = 0;
        long offset = zone.getOffset(start * 1000) / 1000;
        for (long local = Math.floorDiv(start + offset + step - 1, step) * step; ; local += step) {
            long moment = local - offset;
            long shift = zone.getOffset(moment * 1000) / 1000 - offset;
            moment -= shift;
            if (moment > end || count == ticks.length) break;
            if (moment >= start) ticks[count++] = moment;
        }
        return Arrays.copyOf(ticks, count);
    }

    /** Local midnight of the day that lies a number of days from the day of a moment. */
    public static long dayStart(long moment, int days, TimeZone zone) {
        Calendar cal = Calendar.getInstance(zone);
        cal.setTimeInMillis(moment * 1000);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        cal.add(Calendar.DAY_OF_MONTH, days);
        return cal.getTimeInMillis() / 1000;
    }

    public static int daysBetween(long from, long to, TimeZone zone) {
        return (int) Math.round((dayStart(to, 0, zone) - dayStart(from, 0, zone)) / 86400.0);
    }
}
