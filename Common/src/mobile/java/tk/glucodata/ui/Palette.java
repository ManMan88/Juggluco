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

/** Colours of the screens, for a light and a dark background. */
public final class Palette {
    public final boolean dark;
    public final int bg, surface, soft, ink, muted, line, track, accent, onAccent, ok, high, low, highSoft, lowSoft, band, mark,
            markInk, alarm, onAlarm;

    private Palette(boolean dark, int... c) {
        this.dark = dark;
        int i = 0;
        bg = c[i++];
        surface = c[i++];
        soft = c[i++];
        ink = c[i++];
        muted = c[i++];
        line = c[i++];
        track = c[i++];
        accent = c[i++];
        onAccent = c[i++];
        ok = c[i++];
        high = c[i++];
        low = c[i++];
        highSoft = c[i++];
        lowSoft = c[i++];
        band = c[i++];
        mark = c[i++];
        markInk = c[i++];
        alarm = c[i++];
        onAlarm = c[i];
    }

    public static final Palette LIGHT = new Palette(false, 0xFFEEF3F4, 0xFFFFFFFF, 0xFFE8EEF0, 0xFF0E2128, 0xFF526770, 0xFFE1E9EB,
            0xFF8A9BA2, 0xFF0A6470, 0xFFFFFFFF, 0xFF0E7C86, 0xFFB85A00, 0xFFB3202C, 0xFFE9A25B, 0xFFDE7580, 0xFFE4F2F2, 0xFFE3E8F8,
            0xFF36479A, 0xFFA81C28, 0xFFFFFFFF);
    public static final Palette DARK = new Palette(true, 0xFF0C1518, 0xFF162226, 0xFF223237, 0xFFEDF5F6, 0xFF9DB1B8, 0xFF24343A,
            0xFF5D7078, 0xFF6FD3DC, 0xFF06272B, 0xFF4FC4CE, 0xFFFFB05C, 0xFFFF7F88, 0xFFC98746, 0xFFC95F68, 0xFF15302F, 0xFF2A345E,
            0xFFC3CEFF, 0xFFFF7F88, 0xFF33060A);

    public int zone(Zone zone) {
        return zone == Zone.LOW ? low : zone == Zone.HIGH ? high : ok;
    }
}
