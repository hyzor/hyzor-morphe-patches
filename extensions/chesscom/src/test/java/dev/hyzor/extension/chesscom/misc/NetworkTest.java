/*
 * Copyright 2026 Showshin
 * https://github.com/Showshin/Showshin-Patches
 *
 * Ported into hyzor's chess.com patches (GPL-3.0).
 */

package dev.hyzor.extension.chesscom.misc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class NetworkTest {
    private static InetAddress v4(String host) throws Exception {
        return InetAddress.getByAddress(host, new byte[] {1, 2, 3, 4});
    }

    private static InetAddress v6(String host) throws Exception {
        return InetAddress.getByAddress(host,
            new byte[] {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1});
    }

    @Test
    public void putsIpv4BeforeIpv6AndKeepsOrder() throws Exception {
        InetAddress v6a = v6("v6a");
        InetAddress v6b = v6("v6b");
        InetAddress v4a = v4("v4a");
        InetAddress v4b = v4("v4b");
        List<InetAddress> ordered = Network.preferIpv4(Arrays.asList(v6a, v4a, v6b, v4b));
        assertEquals(Arrays.asList(v4a, v4b, v6a, v6b), ordered);
    }

    @Test
    public void leavesSingleFamilyAndEmptyListsAlone() throws Exception {
        List<InetAddress> onlyV4 = new ArrayList<>(Arrays.asList(v4("a"), v4("b")));
        assertEquals(onlyV4, Network.preferIpv4(onlyV4));
        List<InetAddress> onlyV6 = new ArrayList<>(Arrays.asList(v6("a"), v6("b")));
        assertEquals(onlyV6, Network.preferIpv4(onlyV6));
        assertTrue(Network.preferIpv4(Collections.emptyList()).isEmpty());
    }

    @Test
    public void recognisesIpLiterals() {
        assertTrue(Network.isIpLiteral("127.0.0.1"));
        assertTrue(Network.isIpLiteral("2001:db8::1"));
        assertFalse(Network.isIpLiteral("lichess.org"));
        assertFalse(Network.isIpLiteral("1.2.3"));
    }
}
