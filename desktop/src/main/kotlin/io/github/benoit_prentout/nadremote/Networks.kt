package io.github.benoit_prentout.nadremote

import java.net.InetAddress
import java.net.NetworkInterface

/** A network adapter of this computer. [label] is the name Windows shows. */
class Adapter(val name: String, val label: String, val up: Boolean, val loopback: Boolean, val pointToPoint: Boolean, val addresses: List<InetAddress>)

private val VPN = Regex("tap|tun|wireguard|vpn|ppp|^wg|tailscale|zerotier", RegexOption.IGNORE_CASE)
private val VIRTUAL = Regex("virtual|vmware|vmnet|vbox|hyper-v|wsl|docker|^br-|^virbr|^veth|bridge", RegexOption.IGNORE_CASE)

/**
 * The computer's own addresses at home: never those of a VPN, nor those of virtual machines and containers.
 * Unless there is nothing else: sharing a connection with virtual machines can put the real address on a "virtual" adapter.
 */
fun homeAddresses(adapters: List<Adapter>): List<InetAddress> {
    fun Adapter.named(r: Regex) = r.containsMatchIn(name) || r.containsMatchIn(label)
    val (virtual, real) = adapters.filter { it.up && !it.loopback && !it.pointToPoint && !it.named(VPN) }.partition { it.named(VIRTUAL) }
    return real.flatMap { it.addresses }.ifEmpty { virtual.flatMap { it.addresses } }
}

fun adapters(): List<Adapter> = NetworkInterface.getNetworkInterfaces().toList().mapNotNull { n ->
    runCatching { Adapter(n.name, n.displayName ?: "", n.isUp, n.isLoopback, n.isPointToPoint, n.inetAddresses.toList()) }.getOrNull()
}
