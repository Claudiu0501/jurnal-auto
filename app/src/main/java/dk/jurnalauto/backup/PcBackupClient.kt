package dk.jurnalauto.backup

import android.content.Context
import android.net.wifi.WifiManager
import dk.jurnalauto.domain.BackupJson
import dk.jurnalauto.domain.BackupPostPayload
import dk.jurnalauto.domain.BackupProtocol
import dk.jurnalauto.domain.DiscoveredPc
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.URL

data class PcBackupResult(
    val success: Boolean,
    val pcName: String = "",
    val message: String,
)

class PcBackupClient(private val context: Context) {
    fun discover(timeoutMs: Int = BackupProtocol.DISCOVER_TIMEOUT_MS): DiscoveredPc? {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val lock = wifi.createMulticastLock("jurnalauto-backup").apply {
            setReferenceCounted(false)
            acquire()
        }
        return try {
            DatagramSocket().use { socket ->
                socket.broadcast = true
                socket.soTimeout = timeoutMs
                val payload = BackupProtocol.DISCOVER_PAYLOAD.toByteArray(Charsets.UTF_8)
                broadcastTargets().forEach { address ->
                    runCatching {
                        socket.send(DatagramPacket(payload, payload.size, address, BackupProtocol.DISCOVER_PORT))
                    }
                }
                val deadline = System.currentTimeMillis() + timeoutMs
                val buffer = ByteArray(2048)
                while (System.currentTimeMillis() < deadline) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    val received = runCatching { socket.receive(packet) }.isSuccess
                    if (!received) break
                    val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    val address = packet.address?.hostAddress ?: continue
                    BackupJson.parseDiscoveryReply(text, address)?.let { return it }
                }
                null
            }
        } finally {
            runCatching { lock.release() }
        }
    }

    fun postBackup(target: DiscoveredPc, key: String, payload: BackupPostPayload): PcBackupResult {
        val url = URL("http://${target.address}:${target.port}/backup")
        val body = BackupJson.encodePostPayload(payload).toByteArray(Charsets.UTF_8)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 8_000
            readTimeout = 20_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("X-Backup-Key", key)
        }
        return try {
            connection.outputStream.use { it.write(body) }
            val code = connection.responseCode
            if (code in 200..299) {
                PcBackupResult(true, target.host, "Backup trimis către ${target.host}")
            } else {
                PcBackupResult(false, target.host, "PC-ul ${target.host} a răspuns cu codul $code")
            }
        } catch (error: Exception) {
            PcBackupResult(false, target.host, error.message ?: "Nu s-a putut trimite backup-ul")
        } finally {
            connection.disconnect()
        }
    }

    fun resolveTargets(manualAddresses: String): List<DiscoveredPc> {
        val discovered = discover()
        val manuals = BackupJson.parseManualAddresses(manualAddresses).map { host ->
            DiscoveredPc(host = host, port = BackupProtocol.HTTP_PORT, address = host)
        }
        return listOfNotNull(discovered) + manuals.filter { manual ->
            discovered == null || manual.address != discovered.address
        }
    }

    private fun broadcastTargets(): List<InetAddress> {
        val targets = mutableListOf(InetAddress.getByName("255.255.255.255"))
        runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().forEach { nif ->
                if (!nif.isUp || nif.isLoopback) return@forEach
                nif.interfaceAddresses.forEach { addr ->
                    addr.broadcast?.let { targets += it }
                }
            }
        }
        return targets.distinctBy { it.hostAddress }
    }
}
