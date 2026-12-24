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

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

import tk.glucodata.Natives;
import tk.glucodata.R;
import tk.glucodata.UiLink;

/** Nightscout and the web server of the app. */
final class Online {
    private Online() {}

    static Screen nightscout(final Shell shell) {
        final Ui ui = shell.ui;
        Page page = new Page(shell, ui.str(R.string.ui_nightscout), true);
        page.section(R.string.ui_your_site);
        final EditText url = page.field(R.string.ui_address, empty(Natives.getnightuploadurl()), "https://", false, Pages.URL);
        final EditText secret = page.field(R.string.ui_api_secret, empty(Natives.getnightuploadsecret()), "", true, 0);
        final Runnable save = () -> {
            String address = NightscoutAddress.clean(Pages.textOf(url));
            Natives.setNightUploader(address == null ? Pages.textOf(url) : address, secret.getText().toString(), Natives.getuseuploader(),
                    Natives.getnightscoutV3());
        };
        page.primary(R.string.ui_test_connection, () -> {
            shell.hideKeyboard();
            String address = NightscoutAddress.clean(Pages.textOf(url));
            if (address == null) {
                shell.say(ui.str(R.string.ui_enter_address), null);
                return;
            }
            shell.say(ui.str(R.string.ui_testing), null);
            String key = secret.getText().toString();
            shell.worker.execute(() -> {
                String result = test(ui, address, key);
                shell.inFront(() -> shell.say(result, null));
            });
        });
        page.section(R.string.ui_send);
        page.toggle(R.string.ui_send_glucose, null, Natives::getuseuploader, on -> {
            String address = NightscoutAddress.clean(Pages.textOf(url));
            if (on && address == null) {
                shell.say(ui.str(R.string.ui_enter_address), null);
                return;
            }
            Natives.setNightUploader(address == null ? "" : address, secret.getText().toString(), on, Natives.getnightscoutV3());
        });
        page.toggle(R.string.ui_send_entries, null, Natives::getpostTreatments, on -> UiLink.setSendTreatments(shell.act, on));
        page.nav(R.string.ui_what_labels_mean, null, () -> UiLink.chooseMeaning(shell.act));
        page.section(0);
        page.note(R.string.ui_nightscout_double);
        page.action(R.string.ui_send_now, null, () -> {
            save.run();
            Natives.wakeuploader();
            shell.say(ui.str(R.string.ui_sending), null);
        });
        page.nav(R.string.ui_uploader_status, ui.str(R.string.ui_uploader_status_sub), () -> {
            save.run();
            UiLink.openUploader(shell.act);
        });
        page.section(0);
        page.danger(R.string.ui_send_everything, () -> shell.ask(ui.str(R.string.ui_send_everything_ask), ui.str(R.string.ui_send_everything_text),
                ui.str(R.string.ui_send_everything_yes), () -> {
                    Natives.resetuploader();
                    shell.say(ui.str(R.string.ui_sending), null);
                }));
        // The address and the secret are used only when something is sent, so they are kept as they are typed.
        TextWatcher typed = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override public void afterTextChanged(Editable s) {
                if (!Natives.getuseuploader()) save.run();
            }
        };
        url.addTextChangedListener(typed);
        secret.addTextChangedListener(typed);
        android.view.View.OnFocusChangeListener left = (v, focus) -> {
            if (!focus) save.run();
        };
        url.setOnFocusChangeListener(left);
        secret.setOnFocusChangeListener(left);
        return page;
    }

    private static String empty(String text) {
        return text == null ? "" : text;
    }

    private static int ask(String address, String header, String value) throws java.io.IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        try {
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);
            if (header != null) connection.setRequestProperty(header, value);
            return connection.getResponseCode();
        } finally {
            connection.disconnect();
        }
    }

    /** Asks the site whether it accepts the secret, without sending any data. */
    private static String test(Ui ui, String address, String secret) {
        try {
            int code = Natives.getnightscoutV3() ? ask(address + "/api/v2/authorization/request/" + secret, null, null)
                    : ask(address + "/api/v1/experiments/test", "api-secret", sha1(secret));
            if (code == 200) return ui.str(R.string.ui_connected);
            if (code == 401 || code == 403) return ui.str(R.string.ui_secret_refused);
            return ui.str(R.string.ui_site_answered, code);
        } catch (Throwable th) {
            return ui.str(R.string.ui_site_unreachable);
        }
    }

    static String sha1(String text) throws java.security.NoSuchAlgorithmException {
        StringBuilder hex = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-1").digest(text.getBytes(StandardCharsets.UTF_8))) hex.append(String.format(Locale.ROOT, "%02x", b));
        return hex.toString();
    }

    static Screen webServer(final Shell shell) {
        final Ui ui = shell.ui;
        Page page = new Page(shell, ui.str(R.string.ui_web_server), true);
        page.section(0);
        page.toggle(R.string.ui_web_run, ui.str(R.string.ui_web_run_sub), Natives::getusexdripwebserver, Natives::setusexdripwebserver);
        page.toggle(R.string.ui_web_local, null, Natives::getXdripServerLocal, Natives::setXdripServerLocal);
        page.toggle(R.string.ui_web_ssl, null, Natives::getuseSSL, on -> {
            String error = Natives.setuseSSL(on);
            if (error != null) shell.say(error, null);
        });
        page.info(R.string.ui_address, "http://127.0.0.1:" + Natives.gethttpport());
        page.section(0);
        page.nav(R.string.ui_web_more, ui.str(R.string.ui_web_more_sub), () -> UiLink.openWebServer(shell.act));
        return page;
    }
}
