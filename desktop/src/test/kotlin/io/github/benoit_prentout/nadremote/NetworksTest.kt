package io.github.benoit_prentout.nadremote

import java.net.InetAddress
import kotlin.test.Test
import kotlin.test.assertEquals

class NetworksTest {
    private fun a(name: String, label: String, ip: String, up: Boolean = true, loopback: Boolean = false, ptp: Boolean = false) =
        Adapter(name, label, up, loopback, ptp, listOf(InetAddress.getByName(ip)))

    @Test fun onlyRealNetworksAreSearched() {
        val found = homeAddresses(listOf(
            a("ethernet_32769", "Realtek PCIe GbE Family Controller", "192.168.1.20"),
            a("wireless_32768", "Intel(R) Wi-Fi 6 AX201", "192.168.1.21"),
            a("en0", "en0", "192.168.1.22"), a("wlp2s0", "wlp2s0", "192.168.1.23"),
            a("ethernet_32770", "Hyper-V Virtual Ethernet Adapter (WSL)", "172.20.0.1"),
            a("ethernet_5", "VirtualBox Host-Only Ethernet Adapter", "192.168.56.1"),
            a("ethernet_6", "VMware Virtual Ethernet Adapter for VMnet8", "192.168.80.1"),
            a("docker0", "docker0", "172.17.0.1"), a("br-1f2e3d", "br-1f2e3d", "172.18.0.1"), a("virbr0", "virbr0", "192.168.122.1"),
            a("ethernet_7", "TAP-Windows Adapter V9", "10.8.0.2"), a("tun0", "tun0", "10.8.0.3"), a("utun3", "utun3", "10.8.0.4"),
            a("wg0", "WireGuard Tunnel", "10.9.0.2"), a("ppp0", "ppp0", "10.0.0.9", ptp = true),
            a("ethernet_8", "Realtek USB", "192.168.7.2", up = false), a("lo", "lo", "127.0.0.1", loopback = true),
        ))
        assertEquals(listOf("192.168.1.20", "192.168.1.21", "192.168.1.22", "192.168.1.23"), found.map { it.hostAddress })
    }

    /** Windows sharing its connection with virtual machines puts the real address on a "Virtual Ethernet" adapter. */
    @Test fun aVirtualAdapterIsBetterThanNothing() {
        assertEquals(listOf("192.168.1.20"), homeAddresses(listOf(a("ethernet_9", "Hyper-V Virtual Ethernet Adapter #2", "192.168.1.20"))).map { it.hostAddress })
    }
}
