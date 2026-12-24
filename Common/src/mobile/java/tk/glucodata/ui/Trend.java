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

/** Direction of the glucose change, from a rate in mg/dL per minute. */
public enum Trend {
    FALLING_FAST(75), FALLING(40), STEADY(0), RISING(-40), RISING_FAST(-75), UNKNOWN(0);

    /** Rotation of an arrow that points right when it is not turned. */
    public final int degrees;

    Trend(int degrees) {
        this.degrees = degrees;
    }

    public static Trend of(float rate) {
        if (Float.isNaN(rate)) return UNKNOWN;
        if (rate >= 2f) return RISING_FAST;
        if (rate >= 1f) return RISING;
        if (rate > -1f) return STEADY;
        if (rate > -2f) return FALLING;
        return FALLING_FAST;
    }
}
