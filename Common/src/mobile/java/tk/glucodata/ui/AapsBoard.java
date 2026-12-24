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

/** Insulin and carbs on board as AAPS worked them out, and the moment they arrived in msec. */
public final class AapsBoard {
    /** AAPS sends new numbers with every glucose value. Older ones are not shown. */
    public static final long STALE_AFTER = 15 * 60 * 1000L;

    public final double iob, cob;
    public final long received;

    public AapsBoard(double iob, double cob, long received) {
        this.iob = iob;
        this.cob = cob;
        this.received = received;
    }

    /** Null when the message holds no insulin on board. AAPS sends -1 for carbs that it does not know. */
    public static AapsBoard of(double iob, double cob, long now) {
        if (Double.isNaN(iob) || Double.isInfinite(iob) || Math.abs(iob) > 200) return null;
        return new AapsBoard(iob, cob >= 0 && cob <= 2000 ? cob : Double.NaN, now);
    }

    /** Also false when the clock was set back. */
    public boolean fresh(long now) {
        long age = now - received;
        return age >= -60000 && age < STALE_AFTER;
    }
}
