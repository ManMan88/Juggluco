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
import java.util.Collections;
import java.util.List;

import tk.glucodata.AlarmKinds;
import tk.glucodata.ExtraAlarms;
import tk.glucodata.Natives;
import tk.glucodata.R;
import tk.glucodata.UiLink;
import tk.glucodata.settings.Settings;

import static tk.glucodata.AlarmKinds.FALLING;
import static tk.glucodata.AlarmKinds.HIGH;
import static tk.glucodata.AlarmKinds.LOSS;
import static tk.glucodata.AlarmKinds.LOW;
import static tk.glucodata.AlarmKinds.PRE_HIGH;
import static tk.glucodata.AlarmKinds.PRE_LOW;
import static tk.glucodata.AlarmKinds.RISING;
import static tk.glucodata.AlarmKinds.SENSOR_ENDS;
import static tk.glucodata.AlarmKinds.VERY_HIGH;
import static tk.glucodata.AlarmKinds.VERY_LOW;

/** The pages about alarms. */
final class Alarms {
    /** Rings until it is stopped, as far as the settings can hold. */
    private static final int ENDLESS = 65535, MAX_SECONDS = 600;
    private static final int DAY = 0, NIGHT = 1, PROFILES = 6, MAX_CHANGES = 10;

    private Alarms() {}

    static int name(int kind) {
        switch (kind) {
            case LOW: return R.string.ui_zone_low;
            case HIGH: return R.string.ui_zone_high;
            case LOSS: return R.string.ui_no_readings;
            case VERY_LOW: return R.string.ui_very_low;
            case VERY_HIGH: return R.string.ui_very_high;
            case PRE_LOW: return R.string.ui_soon_low;
            case PRE_HIGH: return R.string.ui_soon_high;
            case FALLING: return R.string.ui_falling_fast;
            case RISING: return R.string.ui_rising_fast;
            case SENSOR_ENDS: return R.string.ui_sensor_ends;
            case AlarmKinds.REMINDER: return R.string.ui_reminders;
            default: return R.string.ui_new_value;
        }
    }

    /** Title of the banner while an alarm rings. */
    static int title(int kind) {
        switch (kind) {
            case LOW: return R.string.ui_alarm_low;
            case HIGH: return R.string.ui_alarm_high;
            case LOSS: return R.string.ui_alarm_loss;
            case VERY_LOW: return R.string.ui_alarm_very_low;
            case VERY_HIGH: return R.string.ui_alarm_very_high;
            case PRE_LOW: return R.string.ui_alarm_soon_low;
            case PRE_HIGH: return R.string.ui_alarm_soon_high;
            case FALLING: return R.string.ui_alarm_falling;
            case RISING: return R.string.ui_alarm_rising;
            case SENSOR_ENDS: return R.string.ui_alarm_sensor_ends;
            case AlarmKinds.REMINDER: return R.string.ui_alarm_reminder;
            default: return R.string.ui_new_value;
        }
    }

    private static boolean isHigh(int kind) {
        return kind == HIGH || kind == VERY_HIGH || kind == PRE_HIGH;
    }

    static Screen overview(final Shell shell) {
        final Ui ui = shell.ui;
        final boolean mmol = UiLink.mmol();
        Page page = new Page(shell, ui.str(R.string.ui_alarms), true);
        page.section(R.string.ui_glucose);
        for (final int kind : new int[]{VERY_LOW, LOW, PRE_LOW, PRE_HIGH, HIGH, VERY_HIGH}) {
            String level = GlucoseText.inUnit(UiLink.alarmLevel(kind), mmol);
            page.split(null, ui.str(name(kind)), ui.str(isHigh(kind) ? R.string.ui_above : R.string.ui_below, level),
                    () -> UiLink.alarmOn(kind), on -> UiLink.setAlarm(kind, on, UiLink.alarmLevel(kind)), () -> shell.open("alarm:" + kind));
        }
        page.section(R.string.ui_fast_changes);
        for (final int kind : new int[]{FALLING, RISING}) extraRow(shell, page, kind, change(ui, kind, mmol));
        page.section(R.string.ui_sensor);
        page.split(null, ui.str(R.string.ui_no_readings), ui.str(R.string.ui_after_minutes, UiLink.quietMinutes(LOSS)),
                () -> UiLink.alarmOn(LOSS), on -> UiLink.setAlarm(LOSS, on, Float.NaN), () -> shell.open("alarm:" + LOSS));
        extraRow(shell, page, SENSOR_ENDS, ui.str(R.string.ui_hours_before, ExtraAlarms.level(SENSOR_ENDS)));
        page.section(R.string.ui_day_and_night);
        final List<Integer> shown = profiles();
        String[] names = new String[shown.size()];
        for (int i = 0; i < names.length; i++) names[i] = profileName(ui, shown.get(i));
        Ui.Pick pick = i -> {
            Settings.setProfile(shell.act, shown.get(i));
            shell.render();
        };
        int current = shown.indexOf(Natives.getProfile());
        if (names.length == 2) page.choice(R.string.ui_now_using, names, current, pick);
        else page.choices(R.string.ui_now_using, names, current, pick);
        page.nav(R.string.ui_schedule, ui.str(Natives.nrScheduledProfiles() > 0 ? R.string.ui_switches_by_itself : R.string.ui_off),
                () -> shell.open("schedule"));
        page.section(0);
        page.nav(R.string.ui_more_alarm_options, ui.str(R.string.ui_more_alarm_options_sub), () -> UiLink.openAlarms(shell.act));
        return page;
    }

    private static void extraRow(Shell shell, Page page, int kind, String sub) {
        page.split(null, shell.ui.str(name(kind)), sub, () -> UiLink.alarmOn(kind), on -> UiLink.setAlarm(kind, on, Float.NaN), () -> shell.open("alarm:" + kind));
    }

    private static String change(Ui ui, int kind, boolean mmol) {
        return ui.str(R.string.ui_change_in_minutes, (kind == FALLING ? "\u2212" : "+") + GlucoseText.format(ExtraAlarms.level(kind), mmol), ExtraRules.PER_MINUTES);
    }

    /** Day and night, and the other profiles only when they are used. */
    private static List<Integer> profiles() {
        List<Integer> shown = new ArrayList<>();
        shown.add(DAY);
        shown.add(NIGHT);
        for (int i = 0; i < Natives.nrScheduledProfiles(); i++) addProfile(shown, Natives.getScheduleProfile(i)[1]);
        addProfile(shown, Natives.getProfile());
        Collections.sort(shown);
        return shown;
    }

    private static void addProfile(List<Integer> shown, int profile) {
        if (profile > NIGHT && profile < PROFILES && !shown.contains(profile)) shown.add(profile);
    }

    private static String profileName(Ui ui, int profile) {
        return profile == DAY ? ui.str(R.string.ui_day) : profile == NIGHT ? ui.str(R.string.ui_night) : ui.str(R.string.ui_profile, profile);
    }

    static Screen one(final Shell shell, final int kind) {
        final Ui ui = shell.ui;
        final boolean mmol = UiLink.mmol(), loss = kind == LOSS;
        final Page page = new Page(shell, ui.str(name(kind)), true);
        page.section(0);
        page.toggle(R.string.ui_alarm_on, null, () -> UiLink.alarmOn(kind), on -> UiLink.setAlarm(kind, on, UiLink.alarmLevel(kind)));
        if (loss)
            page.step(R.string.ui_after, null, new Page.Stepper() {
                @Override public String text() {
                    return ui.str(R.string.ui_minutes, UiLink.quietMinutes(LOSS));
                }

                @Override public void step(int direction) {
                    UiLink.setQuietMinutes(LOSS, Math.max(5, Math.min(240, onGrid(UiLink.quietMinutes(LOSS), 5, direction))));
                }
            });
        else if (kind == SENSOR_ENDS)
            page.step(R.string.ui_before_end, null, new Page.Stepper() {
                @Override public String text() {
                    return ui.str(R.string.ui_hours, ExtraAlarms.level(SENSOR_ENDS));
                }

                @Override public void step(int direction) {
                    ExtraAlarms.setLevel(SENSOR_ENDS, Math.max(2, Math.min(72, onGrid(ExtraAlarms.level(SENSOR_ENDS), 2, direction))));
                }
            });
        else if (kind == FALLING || kind == RISING)
            page.step(R.string.ui_change, ui.str(R.string.ui_change_text), new Page.Stepper() {
                @Override public String text() {
                    return change(ui, kind, mmol);
                }

                @Override public void step(int direction) {
                    ExtraAlarms.setLevel(kind, Math.max(5, Math.min(40, onGrid(ExtraAlarms.level(kind), 5, direction))));
                }
            });
        else {
            boolean soon = kind == PRE_LOW || kind == PRE_HIGH;
            page.step(isHigh(kind) ? R.string.ui_above_label : R.string.ui_below_label,
                    soon ? ui.str(isHigh(kind) ? R.string.ui_soon_high_text : R.string.ui_soon_low_text) : null, new Page.Stepper() {
                        @Override public String text() {
                            return GlucoseText.inUnit(UiLink.alarmLevel(kind), mmol);
                        }

                        @Override public void step(int direction) {
                            float level = GlucoseText.step(UiLink.alarmLevel(kind), direction, mmol, mmol ? 2.2f : 40f, mmol ? 22f : 400f);
                            UiLink.setAlarm(kind, UiLink.alarmOn(kind), level);
                        }
                    });
        }
        page.section(R.string.ui_sound);
        page.toggle(R.string.ui_play_sound, null, () -> UiLink.sound(kind), on -> UiLink.setSound(kind, on));
        page.nav(null, ui.str(R.string.ui_sound), null, UiLink.ringName(shell.act, kind), () -> shell.open("sound:" + kind));
        page.toggle(R.string.ui_ring_in_dnd, null, () -> UiLink.disturb(kind), on -> {
            UiLink.setDisturb(kind, on);
            if (on) shell.act.asknotificationAccess();
        });
        page.step(R.string.ui_ring_for, null, new Page.Stepper() {
            @Override public String text() {
                int seconds = UiLink.duration(kind);
                return seconds > MAX_SECONDS ? ui.str(R.string.ui_until_stopped) : ui.str(R.string.ui_seconds, seconds);
            }

            @Override public void step(int direction) {
                int seconds = UiLink.duration(kind);
                int next = seconds > MAX_SECONDS ? (direction > 0 ? ENDLESS : MAX_SECONDS) : onGrid(seconds, 10, direction);
                UiLink.setDuration(kind, next > MAX_SECONDS ? ENDLESS : Math.max(10, next));
            }
        });
        if (!loss && kind != SENSOR_ENDS)
            page.step(R.string.ui_quiet_after, null, new Page.Stepper() {
                @Override public String text() {
                    return ui.str(R.string.ui_minutes, UiLink.quietMinutes(kind));
                }

                @Override public void step(int direction) {
                    UiLink.setQuietMinutes(kind, Math.max(0, Math.min(240, onGrid(UiLink.quietMinutes(kind), 5, direction))));
                }
            });
        page.section(R.string.ui_also);
        page.toggle(R.string.ui_vibrate, null, () -> UiLink.vibrate(kind), on -> UiLink.setVibrate(kind, on));
        if (UiLink.hasFlash(shell.act))
            page.toggle(R.string.ui_flash, null, () -> UiLink.flash(kind), on -> UiLink.setFlash(kind, on));
        page.section(0);
        page.action(R.string.ui_test_alarm, null, () -> shell.testAlarm(kind));
        return page;
    }

    static int onGrid(int value, int grid, int direction) {
        return direction > 0 ? (value / grid + 1) * grid : ((value + grid - 1) / grid - 1) * grid;
    }

    static Screen sound(final Shell shell, final int kind) {
        final Ui ui = shell.ui;
        boolean own = !UiLink.ring(kind).isEmpty();
        Page page = new Page(shell, ui.str(R.string.ui_sound), true);
        page.section(0);
        page.radio(ui.str(R.string.ui_juggluco_sound), !own, () -> {
            UiLink.setRing(kind, "", UiLink.sound(kind), UiLink.flash(kind), UiLink.vibrate(kind));
            shell.render();
        });
        if (own) page.radio(UiLink.ringName(shell.act, kind), true, () -> {});
        page.nav(R.string.ui_choose_sound, null, () -> UiLink.pickRing(shell.act, kind, shell::render));
        page.section(0);
        page.action(R.string.ui_test_alarm, null, () -> shell.testAlarm(kind));
        return page;
    }

    static Screen schedule(final Shell shell) {
        final Ui ui = shell.ui;
        Page page = new Page(shell, ui.str(R.string.ui_schedule), true);
        page.section(0);
        page.toggle(R.string.ui_switch_by_schedule, null, () -> Natives.nrScheduledProfiles() > 0, on -> {
            if (on) {
                Natives.setScheduleProfile(-1, 7 * 60, DAY);
                Natives.setScheduleProfile(-1, 23 * 60, NIGHT);
            } else
                for (int i = Natives.nrScheduledProfiles() - 1; i >= 0; i--) Natives.removeScheduleProfile(i);
            UiLink.scheduleChanged();
            shell.render();
        });
        int count = Math.min(MAX_CHANGES, Natives.nrScheduledProfiles());
        if (count > 0) {
            page.section(R.string.ui_starts_at);
            for (int i = 0; i < count; i++) {
                final short[] change = Natives.getScheduleProfile(i);
                final int[] minutes = {change[0]};
                page.step(profileName(ui, change[1]), null, new Page.Stepper() {
                    @Override public String text() {
                        return shell.minutesOfDay(minutes[0]);
                    }

                    @Override public void step(int direction) {
                        int next = Math.floorMod(onGrid(minutes[0], 30, direction), 1440);
                        int index = find(minutes[0], change[1]);
                        if (index < 0 || taken(next)) return;
                        Natives.setScheduleProfile(index, next, change[1]);
                        minutes[0] = next;
                        UiLink.scheduleChanged();
                    }
                });
            }
        }
        page.section(0);
        page.note(R.string.ui_schedule_text);
        page.nav(R.string.ui_edit_schedule, null, () -> UiLink.openSchedule(shell.act));
        return page;
    }

    /** The changes are kept in order of time, so their numbers move. */
    private static int find(int minutes, int profile) {
        for (int i = 0; i < Natives.nrScheduledProfiles(); i++) {
            short[] change = Natives.getScheduleProfile(i);
            if (change[0] == minutes && change[1] == profile) return i;
        }
        return -1;
    }

    private static boolean taken(int minutes) {
        for (int i = 0; i < Natives.nrScheduledProfiles(); i++) if (Natives.getScheduleProfile(i)[0] == minutes) return true;
        return false;
    }
}
