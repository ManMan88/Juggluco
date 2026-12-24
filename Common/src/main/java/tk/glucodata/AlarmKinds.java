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

/** Numbers of the alarms, as used in the settings and in Notify. */
public final class AlarmKinds {
    public static final int LOW=0,HIGH=1,AVAILABLE=2,REMINDER=3,LOSS=4,VERY_LOW=5,VERY_HIGH=6,PRE_LOW=7,PRE_HIGH=8,
        FALLING=9,RISING=10,SENSOR_ENDS=11;

    private AlarmKinds() {}

    /** Alarms that have their settings in Java. A reading in range does not end them. */
    public static boolean isExtra(int kind) {
        return kind>=FALLING&&kind<=SENSOR_ENDS;
        }

    /** A snoozed alarm also silences the milder alarms on the same side, never a more serious one. */
    public static int[] silencedWith(int kind) {
        switch(kind) {
            case VERY_LOW: return new int[]{VERY_LOW,LOW,PRE_LOW};
            case LOW: return new int[]{LOW,PRE_LOW};
            case PRE_LOW: return new int[]{PRE_LOW};
            case VERY_HIGH: return new int[]{VERY_HIGH,HIGH,PRE_HIGH};
            case HIGH: return new int[]{HIGH,PRE_HIGH};
            case PRE_HIGH: return new int[]{PRE_HIGH};
            default: return new int[0];
            }
        }
    }
