package tk.glucodata.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class NightscoutAddressTest {
    @Test public void removesSpacesAndSlashes() {
        assertEquals("https://my.site.org", NightscoutAddress.clean(" https://my.site.org// "));
        assertEquals("http://192.168.1.4:1337", NightscoutAddress.clean("http://192.168.1.4:1337"));
    }

    @Test public void refusesWhatCanNotBeAnAddress() {
        for (String text : new String[]{null, "", "my.site.org", "https://", "https:///", "https://a b"}) assertNull(NightscoutAddress.clean(text));
    }

    @Test public void hashesTheSecretLikeNightscout() throws Exception {
        assertEquals("a94a8fe5ccb19ba61c4c0873d391e987982fbbd3", Online.sha1("test"));
    }
}
