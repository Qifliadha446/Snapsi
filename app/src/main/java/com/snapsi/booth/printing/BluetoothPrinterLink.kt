package com.snapsi.booth.printing

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.snapsi.booth.core.print.EscPos
import com.snapsi.booth.core.print.Segment
import com.snapsi.booth.data.files.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID

enum class PrinterError { BLUETOOTH_OFF, NO_PERMISSION, NOT_SET_UP, NOT_CONNECTED, PAPER_OUT, INTERRUPTED, NOT_RESPONDING }

class PrinterException(val error: PrinterError, cause: Throwable? = null) : Exception(error.name, cause)

data class PairedDevice(val name: String, val address: String, val looksLikePrinter: Boolean)

/**
 * Bluetooth Classic SPP link to an ESC/POS printer (F41 Connection). One socket, held open while the event
 * runs; 8 s connect timeout; discovery cancelled before connecting.
 */
@SuppressLint("MissingPermission")
class BluetoothPrinterLink(private val context: Context) {
    private var socket: BluetoothSocket? = null
    private var address: String? = null

    val adapter: BluetoothAdapter? get() = context.getSystemService(BluetoothManager::class.java)?.adapter

    fun hasPermission(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    fun isEnabled(): Boolean = adapter?.isEnabled == true

    val isConnected: Boolean get() = socket?.isConnected == true

    /** Paired devices, printers first (named or classed as printers). */
    fun bondedDevices(): List<PairedDevice> {
        if (!hasPermission()) return emptyList()
        val list = runCatching { adapter?.bondedDevices?.toList() }.getOrNull() ?: return emptyList()
        return list.map { d ->
            val name = runCatching { d.name }.getOrNull() ?: d.address
            val cls = runCatching { d.bluetoothClass }.getOrNull()
            val printerClass = cls?.majorDeviceClass == BluetoothClass.Device.Major.IMAGING
            val printerName = PRINTER_HINTS.any { name.contains(it, ignoreCase = true) }
            PairedDevice(name, d.address, printerClass || printerName)
        }.sortedWith(compareByDescending<PairedDevice> { it.looksLikePrinter }.thenBy { it.name.lowercase() })
    }

    fun isPaired(addr: String): Boolean = hasPermission() && runCatching { adapter?.bondedDevices?.any { it.address == addr } }.getOrNull() == true

    /** Connects if needed; throws [PrinterException] with the mapped error (F41 error table). */
    suspend fun ensureConnected(addr: String) {
        if (!hasPermission()) throw PrinterException(PrinterError.NO_PERMISSION)
        val a = adapter ?: throw PrinterException(PrinterError.BLUETOOTH_OFF)
        if (!a.isEnabled) throw PrinterException(PrinterError.BLUETOOTH_OFF)
        if (socket?.isConnected == true && address == addr) return
        close()
        if (!isPaired(addr)) throw PrinterException(PrinterError.NOT_SET_UP)
        val device = a.getRemoteDevice(addr)
        runCatching { a.cancelDiscovery() }
        val s = connectWithTimeout { device.createRfcommSocketToServiceRecord(SPP) }
            ?: connectWithTimeout { device.createInsecureRfcommSocketToServiceRecord(SPP) }
            ?: throw PrinterException(PrinterError.NOT_CONNECTED)
        socket = s
        address = addr
        AppLog.i("Printer", "Connected")
    }

    private suspend fun connectWithTimeout(make: () -> BluetoothSocket): BluetoothSocket? = coroutineScope {
        val s = runCatching { make() }.getOrNull() ?: return@coroutineScope null
        val timer = launch { delay(CONNECT_TIMEOUT_MS); runCatching { s.close() } }
        try {
            withContext(Dispatchers.IO) { s.connect() }
            s
        } catch (e: IOException) {
            AppLog.w("Printer", "Connect failed: ${e.message}")
            runCatching { s.close() }
            null
        } finally {
            timer.cancel()
        }
    }

    /**
     * Real-time paper status (DLE EOT 4), waiting up to 500 ms for one byte. Null = no reply (unsupported).
     */
    suspend fun paperStatus(): EscPos.PaperStatus? = withContext(Dispatchers.IO) {
        val s = socket ?: return@withContext null
        try {
            val input = s.inputStream
            while (input.available() > 0) input.read()
            s.outputStream.write(EscPos.STATUS_PAPER)
            s.outputStream.flush()
            val deadline = System.currentTimeMillis() + 500
            while (System.currentTimeMillis() < deadline) {
                if (input.available() > 0) return@withContext EscPos.parsePaperStatus(input.read())
                delay(20)
            }
            null
        } catch (e: IOException) {
            close()
            throw PrinterException(PrinterError.INTERRUPTED, e)
        }
    }

    /**
     * Writes the segments with their pauses. A watchdog closes the socket when [budgetMs] is exceeded,
     * which is reported as NOT_RESPONDING (uncertain outcome); other write failures as INTERRUPTED.
     */
    suspend fun send(segments: List<Segment>, budgetMs: Long, onSegment: (Int) -> Unit) = coroutineScope {
        val s = socket ?: throw PrinterException(PrinterError.NOT_CONNECTED)
        var timedOut = false
        val watchdog = launch { delay(budgetMs); timedOut = true; runCatching { s.close() } }
        try {
            val out = s.outputStream
            segments.forEachIndexed { i, seg ->
                withContext(Dispatchers.IO) {
                    out.write(seg.bytes)
                    out.flush()
                }
                onSegment(i)
                if (seg.pauseAfterMs > 0) delay(seg.pauseAfterMs.toLong())
            }
        } catch (e: IOException) {
            close()
            throw PrinterException(if (timedOut) PrinterError.NOT_RESPONDING else PrinterError.INTERRUPTED, e)
        } finally {
            watchdog.cancel()
        }
    }

    fun close() {
        runCatching { socket?.close() }
        socket = null
        address = null
    }

    companion object {
        val SPP: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        const val CONNECT_TIMEOUT_MS = 8_000L
        private val PRINTER_HINTS = listOf("print", "pos", "rpp", "mtp", "thermal", "receipt", "xp-", "tp-", "pt-")
    }
}
